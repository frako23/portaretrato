package com.frako.portarretrato;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Servidor HTTP mínimo para que una laptop envíe fotos. Unas pocas rutas fijas, una petición por
 * conexión, límites en todo y ningún acceso a archivos. Las reglas están en {@link Recepcion}.
 * Una instancia sirve para una sola apertura.
 */
final class ServidorFotos {
    static final int TEXTO_MAXIMO = 8 * 1024 * 1024;
    static final int CABECERAS_MAXIMAS = 8 * 1024;
    static final int CONEXIONES = 8;
    static final int FOTOS_EN_MEMORIA = 2;

    /** En milisegundos. Las pruebas usan otros más cortos. */
    static final class Plazos {
        long cabeceras = 10000;
        long sinAvance = 60000;
        long esperaPagina = 60000;
        long esperaAlCerrar = 5000;
        long revision = 1000;
    }

    private static final String PREFIJO = "data:image/jpeg;base64,";
    private static final Pattern PRIMERA = Pattern.compile("([A-Z]+) (\\S+) HTTP/1\\.[01]");
    private static final String POLITICA = "default-src 'none'; script-src 'unsafe-inline'; "
            + "style-src 'unsafe-inline'; img-src blob:; connect-src 'self'; frame-ancestors 'none'; "
            + "base-uri 'none'; form-action 'none'";

    private final Recepcion recepcion;
    private final byte[] pagina;
    private final int desde, hasta;
    private final Plazos plazos;
    private final Semaphore conexiones = new Semaphore(CONEXIONES);
    private final Semaphore memoria = new Semaphore(FOTOS_EN_MEMORIA, true);
    /** Conexiones cuyo envío está incompleto: al cerrar se cortan. */
    private final Set<Socket> leyendo = new HashSet<>();
    private volatile boolean cerrado;
    private ServerSocket escucha;

    ServidorFotos(Recepcion recepcion, byte[] pagina, int desde, int hasta, Plazos plazos) {
        this.recepcion = recepcion;
        this.pagina = pagina;
        this.desde = desde;
        this.hasta = hasta;
        this.plazos = plazos;
    }

    /** @return el puerto, o 0 si no hay ninguno libre. */
    synchronized int abrir() {
        for (int p = desde; p <= hasta && escucha == null; p++) {
            ServerSocket s = null;
            try {
                s = new ServerSocket();
                s.bind(new InetSocketAddress(p));
                s.setSoTimeout((int) plazos.revision);
                escucha = s;
            } catch (IOException e) {
                cerrarSinQuejas(s);
            }
        }
        if (escucha == null) return 0;
        ServerSocket s = escucha;
        Thread t = new Thread(() -> aceptar(s), "fotos-wifi");
        t.setDaemon(true);
        t.start();
        return s.getLocalPort();
    }

    synchronized int puerto() { return escucha == null ? 0 : escucha.getLocalPort(); }

    /** Deja de aceptar y corta lo incompleto. Lo que ya tiene la página todavía puede confirmarse. */
    void cerrar() {
        synchronized (this) {
            if (cerrado) return;
            cerrado = true;
            try {
                if (escucha != null) escucha.close();
            } catch (IOException ignorada) {
                // ya no escucha
            }
        }
        recepcion.cerrar();
        synchronized (leyendo) {
            for (Socket c : leyendo) cerrarSinQuejas(c);
        }
    }

    private static void cerrarSinQuejas(java.io.Closeable c) {
        try {
            if (c != null) c.close();
        } catch (IOException ignorada) {
            // nada que hacer
        }
    }

    private void aceptar(ServerSocket s) {
        while (!cerrado) {
            try {
                Socket c = s.accept();
                if (conexiones.tryAcquire()) {
                    Thread t = new Thread(() -> atender(c), "fotos-wifi-conexion");
                    t.setDaemon(true);
                    t.start();
                } else {
                    cerrarSinQuejas(c);
                }
            } catch (SocketTimeoutException revisar) {
                // toca mirar el plazo
            } catch (IOException e) {
                if (!cerrado) cerrar();
            }
            // El cierre automático vive aquí, no en la página: así funciona aunque la página falle.
            if (!cerrado && (recepcion.caducar() || !recepcion.abierta())) cerrar();
        }
    }

    private void atender(Socket c) {
        try {
            synchronized (leyendo) {
                if (cerrado) return;
                leyendo.add(c);
            }
            responderA(c, new BufferedInputStream(c.getInputStream()));
        } catch (IOException | RuntimeException e) {
            // un fallo en una conexión solo afecta a esa conexión
        } finally {
            completo(c);
            cerrarSinQuejas(c);
            conexiones.release();
        }
    }

    private void completo(Socket c) {
        synchronized (leyendo) {
            leyendo.remove(c);
        }
    }

    private void responderA(Socket c, InputStream entrada) throws IOException {
        String cabecera = leerCabecera(c, entrada);
        if (cabecera == null) return;
        String[] lineas = cabecera.split("\r\n");
        Matcher m = PRIMERA.matcher(lineas[0]);
        if (!m.matches()) return;
        String metodo = m.group(1), ruta = m.group(2);
        Map<String, String> cab = new HashMap<>();
        for (int i = 1; i < lineas.length; i++) {
            int dosPuntos = lineas[i].indexOf(':');
            if (dosPuntos > 0) {
                cab.put(lineas[i].substring(0, dosPuntos).trim().toLowerCase(Locale.US),
                        lineas[i].substring(dosPuntos + 1).trim());
            }
        }
        long largo = largo(cab.get("content-length"));
        boolean foto = ruta.equals("/foto");
        String esperado = ruta.equals("/") || ruta.equals("/estado") ? "GET"
                : ruta.equals("/entrar") || foto ? "POST" : null;

        if (largo > TEXTO_MAXIMO) {
            responder(c, 413, null);
        } else if (!metodo.equals("GET") && !metodo.equals("POST")) {
            rechazar(c, entrada, largo, 405);
        } else if (esperado == null) {
            rechazar(c, entrada, largo, 404);
        } else if (!esperado.equals(metodo)) {
            rechazar(c, entrada, largo, 405);
        } else if (ruta.equals("/")) {
            responder(c, 200, "text/html; charset=utf-8", pagina, "Content-Security-Policy: " + POLITICA + "\r\n");
        } else if (ruta.equals("/estado")) {
            if (!recepcion.vale(cab.get("x-llave"))) responder(c, 401, null);
            else responder(c, 200, "{\"recibidas\":" + recepcion.recibidas() + "}");
        } else if (ruta.equals("/entrar")) {
            if (largo > 0) descartar(c, entrada, largo);
            Recepcion.Entrada e = recepcion.entrar(cab.get("x-codigo"));
            if (e.llave != null) responder(c, 200, "{\"llave\":\"" + e.llave + "\",\"lado\":" + recepcion.lado() + "}");
            else if (e.espera > 0) responder(c, 429, "{\"segundos\":" + e.espera + "}");
            else responder(c, 403, null);
        } else {
            recibirFoto(c, entrada, cab, largo);
        }
    }

    private void recibirFoto(Socket c, InputStream entrada, Map<String, String> cab, long largo) throws IOException {
        if (largo < 0) {
            responder(c, 411, null);
            return;
        }
        String id = cab.get("x-foto");
        if (!recepcion.vale(cab.get("x-llave"))) {
            rechazar(c, entrada, largo, 401);
            return;
        }
        if (id == null || !id.matches("[0-9a-f]{32}")) {
            rechazar(c, entrada, largo, 400);
            return;
        }
        // Como mucho dos fotos en memoria: las demás esperan su turno antes de leerse.
        if (!turno()) return;
        recepcion.empezar();
        try {
            byte[] datos = leerCuerpo(c, entrada, (int) largo);
            if (!esFoto(datos)) {
                responder(c, 400, null);
                return;
            }
            Recepcion.Entrega e;
            synchronized (leyendo) {
                if (cerrado) return;
                leyendo.remove(c);          // ya está completa: cerrar no la corta
                e = recepcion.entregar(id, datos);
            }
            datos = null;
            responder(c, estadoHttp(recepcion.esperar(e, plazos.esperaPagina, plazos.esperaAlCerrar), e.cortada), null);
        } finally {
            recepcion.terminar();
            memoria.release();
        }
    }

    private boolean turno() {
        try {
            while (!cerrado) if (memoria.tryAcquire(200, TimeUnit.MILLISECONDS)) return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return false;
    }

    private static int estadoHttp(Recepcion.Estado e, boolean cortada) {
        switch (e) {
            case GUARDADA: return 200;
            case ILEGIBLE: return 422;
            case SIN_ESPACIO: return 507;
            case FALLO: return cortada ? 503 : 500;
            default: return 503;
        }
    }

    /** El texto que guardará la página: nada más que un JPEG en base64. */
    private static boolean esFoto(byte[] d) {
        if (d.length <= PREFIJO.length()) return false;
        for (int i = 0; i < PREFIJO.length(); i++) if (d[i] != PREFIJO.charAt(i)) return false;
        int fin = d.length;
        while (fin > PREFIJO.length() && d.length - fin < 2 && d[fin - 1] == '=') fin--;
        if (fin == PREFIJO.length()) return false;
        for (int i = PREFIJO.length(); i < fin; i++) {
            byte b = d[i];
            if (!(b >= 'A' && b <= 'Z' || b >= 'a' && b <= 'z' || b >= '0' && b <= '9' || b == '+' || b == '/')) return false;
        }
        return true;
    }

    private static long largo(String s) {
        if (s == null || !s.matches("[0-9]{1,10}")) return -1;
        return Long.parseLong(s);
    }

    /** @return las cabeceras, o null si no parece HTTP, son demasiado grandes o no llegan a tiempo. */
    private String leerCabecera(Socket c, InputStream entrada) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        long limite = System.nanoTime() + plazos.cabeceras * 1000000;
        int fin = 0;    // cuántos de "\r\n\r\n" se han visto
        while (fin < 4) {
            long resta = (limite - System.nanoTime()) / 1000000;
            if (resta <= 0 || b.size() >= CABECERAS_MAXIMAS) return null;
            c.setSoTimeout((int) resta);
            int x = entrada.read();
            // Un método HTTP empieza por mayúscula. Un saludo TLS se corta enseguida y el navegador prueba HTTP.
            if (x < 0 || b.size() == 0 && (x < 'A' || x > 'Z')) return null;
            b.write(x);
            if (x == (fin % 2 == 0 ? '\r' : '\n')) fin++;
            else fin = x == '\r' ? 1 : 0;
        }
        return new String(b.toByteArray(), 0, b.size() - 4, StandardCharsets.ISO_8859_1);
    }

    private byte[] leerCuerpo(Socket c, InputStream entrada, int largo) throws IOException {
        c.setSoTimeout((int) plazos.sinAvance);
        byte[] datos = new byte[largo];
        for (int leidos = 0; leidos < largo; ) {
            int n = entrada.read(datos, leidos, largo - leidos);
            if (n < 0) throw new IOException("envío incompleto");
            leidos += n;
        }
        return datos;
    }

    private void descartar(Socket c, InputStream entrada, long largo) throws IOException {
        c.setSoTimeout((int) plazos.sinAvance);
        byte[] t = new byte[16384];
        while (largo > 0) {
            int n = entrada.read(t, 0, (int) Math.min(t.length, largo));
            if (n < 0) return;
            largo -= n;
        }
    }

    /** Lee el cuerpo antes de responder: si no, el navegador ve un corte en vez del motivo. */
    private void rechazar(Socket c, InputStream entrada, long largo, int estado) throws IOException {
        if (largo > 0) descartar(c, entrada, largo);
        responder(c, estado, null);
    }

    private void responder(Socket c, int estado, String json) throws IOException {
        responder(c, estado, "application/json", json == null ? new byte[0] : json.getBytes(StandardCharsets.UTF_8), "");
    }

    private void responder(Socket c, int estado, String tipo, byte[] cuerpo, String mas) throws IOException {
        String cabecera = "HTTP/1.1 " + estado + " " + (estado == 200 ? "OK" : "Error") + "\r\n"
                + "Content-Type: " + tipo + "\r\nContent-Length: " + cuerpo.length + "\r\n"
                + "Cache-Control: no-store\r\nX-Content-Type-Options: nosniff\r\nConnection: close\r\n" + mas + "\r\n";
        OutputStream salida = c.getOutputStream();
        salida.write(cabecera.getBytes(StandardCharsets.US_ASCII));
        salida.write(cuerpo);
        salida.flush();
        c.shutdownOutput();
    }
}
