package com.frako.portarretrato;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Con conexiones reales a la propia máquina. La "página" del portarretrato se simula con un hilo. */
public class ServidorFotosTest {
    private static final String TEXTO = "data:image/jpeg;base64,/9j/4AAQSkZJRg==";

    private final AtomicLong extra = new AtomicLong();
    private final Recepcion r = new Recepcion(() -> System.nanoTime() / 1000000 + extra.get());
    private final ServidorFotos.Plazos plazos = new ServidorFotos.Plazos();
    private final AtomicBoolean seguir = new AtomicBoolean(true);
    private final List<Thread> paginas = new ArrayList<>();
    private ServidorFotos s;
    private int base;

    @Before public void abrir() throws IOException {
        plazos.cabeceras = 1000;
        plazos.sinAvance = 500;
        plazos.esperaPagina = 2000;
        plazos.esperaAlCerrar = 1000;
        plazos.revision = 50;
        base = puertoLibre();
        s = servidor(base);
        r.abrir(1280);
        assertEquals(base, s.abrir());
    }

    @After public void cerrar() throws InterruptedException {
        seguir.set(false);
        for (Thread t : paginas) t.join(2000);
        s.cerrar();
    }

    private ServidorFotos servidor(int desde) {
        return new ServidorFotos(r, "<title>enviar</title>".getBytes(StandardCharsets.UTF_8), desde, desde + 5, plazos);
    }

    private static int puertoLibre() throws IOException {
        try (ServerSocket p = new ServerSocket(0)) { return p.getLocalPort(); }
    }

    /** Recoge cada foto pendiente y comunica el resultado, como hará index.html. */
    private void pagina(String resultado) {
        Thread t = new Thread(() -> {
            Pattern p = Pattern.compile("\"pendiente\":\"([0-9a-f]{32})\"");
            while (seguir.get()) {
                Matcher m = p.matcher(r.estadoJson(null));
                if (m.find() && r.tomar(m.group(1)) != null) r.resultado(m.group(1), resultado);
                else dormir(5);
            }
        });
        paginas.add(t);
        t.start();
    }

    private static void dormir(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException e) { throw new AssertionError(e); }
    }

    private Socket conectar() throws IOException {
        Socket c = new Socket();
        c.connect(new InetSocketAddress("127.0.0.1", s.puerto()), 1000);
        c.setSoTimeout(5000);
        return c;
    }

    private static String leer(Socket c) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        InputStream e = c.getInputStream();
        byte[] t = new byte[4096];
        try {
            for (int n = e.read(t); n >= 0; n = e.read(t)) b.write(t, 0, n);
        } catch (java.net.SocketException cortada) {
            // el servidor cortó la conexión
        }
        return new String(b.toByteArray(), StandardCharsets.UTF_8);
    }

    private static void escribir(Socket c, String t) throws IOException {
        OutputStream o = c.getOutputStream();
        o.write(t.getBytes(StandardCharsets.ISO_8859_1));
        o.flush();
    }

    private String pedir(String peticion) throws IOException {
        try (Socket c = conectar()) {
            escribir(c, peticion);
            return leer(c);
        }
    }

    private static String get(String ruta, String cabeceras) {
        return "GET " + ruta + " HTTP/1.1\r\nHost: t\r\n" + cabeceras + "\r\n";
    }

    private static String post(String ruta, String cabeceras, String cuerpo) {
        return "POST " + ruta + " HTTP/1.1\r\nHost: t\r\n" + cabeceras + "Content-Length: " + cuerpo.length() + "\r\n\r\n" + cuerpo;
    }

    private static int codigo(String respuesta) {
        assertTrue(respuesta, respuesta.startsWith("HTTP/1.1 "));
        return Integer.parseInt(respuesta.substring(9, 12));
    }

    private String llave() { return r.entrar(r.codigo()).llave; }
    private static String id(int n) { return String.format("%032x", n); }
    private static String cabFoto(String llave, int n) { return "X-Llave: " + llave + "\r\nX-Foto: " + id(n) + "\r\n"; }
    private String enviar(String llave, int n) throws IOException { return pedir(post("/foto", cabFoto(llave, n), TEXTO)); }

    private void noConecta() {
        try (Socket c = new Socket()) {
            c.connect(new InetSocketAddress("127.0.0.1", base), 500);
            fail("el puerto sigue abierto");
        } catch (IOException esperado) {
            // nada escucha
        }
    }

    /* ---- base ---- */

    @Test public void sirveLaPaginaConSusCabeceras() throws IOException {
        String t = pedir(get("/", ""));
        assertEquals(200, codigo(t));
        assertTrue(t.contains("Content-Type: text/html; charset=utf-8\r\n"));
        assertTrue(t.contains("Cache-Control: no-store\r\n"));
        assertTrue(t.contains("X-Content-Type-Options: nosniff\r\n"));
        assertTrue(t.contains("Connection: close\r\n"));
        assertTrue(t.contains("Content-Security-Policy: default-src 'none'"));
        assertTrue(t.contains("frame-ancestors 'none'"));
        assertTrue(t.endsWith("<title>enviar</title>"));
    }

    @Test public void rutasYMetodosDesconocidos() throws IOException {
        assertEquals(404, codigo(pedir(get("/fotos", ""))));
        assertEquals(404, codigo(pedir(get("/../etc/passwd", ""))));
        assertEquals(405, codigo(pedir("DELETE /foto HTTP/1.1\r\n\r\n")));
        assertEquals(405, codigo(pedir(get("/foto", ""))));
        String t = pedir("OPTIONS /foto HTTP/1.1\r\nOrigin: http://mala\r\n\r\n");
        assertEquals(405, codigo(t));
        assertFalse(t.contains("Access-Control-"));
    }

    @Test public void loQueNoEsHttpSeCortaSinRespuesta() throws IOException {
        assertEquals("", pedir("\u0016\u0003\u0001\u0000\u00a5"));
        assertEquals("", pedir("hola que tal\r\n\r\n"));
    }

    @Test public void cabecerasDemasiadoGrandes() throws IOException {
        StringBuilder relleno = new StringBuilder("X-Relleno: ");
        for (int i = 0; i < 9000; i++) relleno.append('a');
        assertEquals("", pedir(get("/", relleno + "\r\n")));
    }

    @Test public void usaElSiguientePuertoSiElPrimeroEstaOcupado() {
        ServidorFotos otro = servidor(base);
        try {
            int p = otro.abrir();
            assertTrue("puerto " + p, p > base && p <= base + 5);
        } finally {
            s.cerrar();
            otro.cerrar();
        }
    }

    @Test public void alCerrarDejaDeEscuchar() {
        s.cerrar();
        noConecta();
        assertFalse(r.abierta());
    }

    /* ---- enviar ---- */

    @Test public void entrarConElCodigo() throws IOException {
        String mal = r.codigo().equals("000000") ? "000001" : "000000";
        assertEquals(403, codigo(pedir(post("/entrar", "X-Codigo: " + mal + "\r\n", ""))));
        String t = pedir(post("/entrar", "X-Codigo: " + r.codigo() + "\r\n", ""));
        assertEquals(200, codigo(t));
        assertTrue(t, t.matches("(?s).*\\{\"llave\":\"[0-9a-f]{32}\",\"lado\":1280\\}"));
    }

    @Test public void estadoPideLlave() throws IOException {
        assertEquals(401, codigo(pedir(get("/estado", ""))));
        String t = pedir(get("/estado", "X-Llave: " + llave() + "\r\n"));
        assertEquals(200, codigo(t));
        assertTrue(t.endsWith("{\"recibidas\":0}"));
    }

    @Test public void laFotoSeConfirmaSoloCuandoEstaGuardada() throws IOException {
        try (Socket c = conectar()) {
            escribir(c, post("/foto", cabFoto(llave(), 1), TEXTO));
            c.setSoTimeout(300);
            try {
                c.getInputStream().read();
                fail("respondió antes de guardarse");
            } catch (java.net.SocketTimeoutException esperado) {
                // sigue esperando
            }
            c.setSoTimeout(5000);
            assertEquals(TEXTO, new String(r.tomar(id(1)), StandardCharsets.US_ASCII));
            r.resultado(id(1), "guardada");
            assertEquals(200, codigo(leer(c)));
        }
    }

    @Test public void respuestasSegunElResultado() throws IOException {
        pagina("ilegible");
        assertEquals(422, codigo(enviar(llave(), 1)));
    }

    @Test public void sinEspacio() throws IOException {
        pagina("lleno");
        assertEquals(507, codigo(enviar(llave(), 1)));
    }

    @Test public void falloAlGuardar() throws IOException {
        pagina("fallo");
        assertEquals(500, codigo(enviar(llave(), 1)));
    }

    @Test public void peticionesDeFotoMalFormadas() throws IOException {
        String k = llave(), c = cabFoto(k, 1);
        assertEquals(400, codigo(pedir(post("/foto", "X-Llave: " + k + "\r\n", TEXTO))));
        assertEquals(400, codigo(pedir(post("/foto", "X-Llave: " + k + "\r\nX-Foto: ../x\r\n", TEXTO))));
        assertEquals(400, codigo(pedir(post("/foto", c, "data:image/png;base64,AAAA"))));
        assertEquals(400, codigo(pedir(post("/foto", c, "data:image/jpeg;base64,AA\")<script>"))));
        assertEquals(400, codigo(pedir(post("/foto", c, "data:image/jpeg;base64,"))));
        assertEquals(400, codigo(pedir(post("/foto", c, "data:image/jpeg;base64,AA=A"))));
        assertEquals(411, codigo(pedir("POST /foto HTTP/1.1\r\n" + c + "\r\n")));
        assertEquals(411, codigo(pedir("POST /foto HTTP/1.1\r\n" + c + "Content-Length: -5\r\n\r\n")));
        assertEquals(413, codigo(pedir("POST /foto HTTP/1.1\r\n" + c + "Content-Length: 9000000\r\n\r\n")));
        assertTrue(r.estadoJson(null).contains("\"pendiente\":null"));
    }

    @Test public void unRechazoDeUnEnvioGrandeLlegaEntero() throws IOException {
        StringBuilder grande = new StringBuilder("data:image/jpeg;base64,");
        while (grande.length() < 3000000) grande.append("AAAAAAAAAAAAAAAA");
        for (int i = 0; i < 5; i++) assertEquals(401, codigo(pedir(post("/foto", cabFoto(id(9), 1), grande.toString()))));
    }

    /* ---- bloqueo y cierre ---- */

    @Test public void bloqueoPorFallos() throws IOException {
        String mal = r.codigo().equals("000000") ? "000001" : "000000";
        for (int i = 0; i < 5; i++) assertEquals(403, codigo(pedir(post("/entrar", "X-Codigo: " + mal + "\r\n", ""))));
        String t = pedir(post("/entrar", "X-Codigo: " + r.codigo() + "\r\n", ""));
        assertEquals(429, codigo(t));
        assertTrue(t, t.matches("(?s).*\\{\"segundos\":(60|59)\\}"));
    }

    @Test public void alCaducarSeCierraSolo() {
        extra.set(10 * 60000);
        dormir(300);
        assertFalse(r.abierta());
        noConecta();
    }

    @Test public void unEnvioQueSeParaSeCortaYNoImpideElCierre() throws IOException {
        try (Socket c = conectar()) {
            escribir(c, "POST /foto HTTP/1.1\r\n" + cabFoto(llave(), 1) + "Content-Length: 100\r\n\r\ndata:");
            assertEquals("", leer(c));
        }
        assertTrue(r.estadoJson(null).contains("\"recibiendo\":false"));
        assertTrue(r.estadoJson(null).contains("\"pendiente\":null"));
        extra.set(10 * 60000);
        dormir(300);
        assertFalse(r.abierta());
    }

    @Test public void cerrarCortaLosEnviosAMedias() throws IOException {
        plazos.sinAvance = 30000;
        try (Socket c = conectar()) {
            escribir(c, "POST /foto HTTP/1.1\r\n" + cabFoto(llave(), 1) + "Content-Length: 100\r\n\r\ndata:");
            dormir(200);
            long antes = System.nanoTime();
            s.cerrar();
            assertEquals("", leer(c));
            assertTrue(System.nanoTime() - antes < 2000000000L);
        }
    }

    @Test public void loYaEntregadoSeConfirmaDespuesDeCerrar() throws IOException {
        try (Socket c = conectar()) {
            escribir(c, post("/foto", cabFoto(llave(), 1), TEXTO));
            while (r.tomar(id(1)) == null) dormir(5);
            s.cerrar();
            dormir(200);
            r.resultado(id(1), "guardada");
            assertEquals(200, codigo(leer(c)));
        }
    }

    @Test public void loNoRecogidoRecibe503AlCerrar() throws IOException {
        try (Socket c = conectar()) {
            escribir(c, post("/foto", cabFoto(llave(), 1), TEXTO));
            while (r.estadoJson(null).contains("\"pendiente\":null")) dormir(5);
            s.cerrar();
            assertEquals(503, codigo(leer(c)));
        }
    }

    /* ---- reintentos y álbumes ---- */

    @Test public void reintentarTrasUnCorteNoRepite() throws IOException {
        String k = llave();
        try (Socket c = conectar()) {
            escribir(c, post("/foto", cabFoto(k, 1), TEXTO));
            while (r.estadoJson(null).contains("\"pendiente\":null")) dormir(5);
        }
        pagina("guardada");
        assertEquals(200, codigo(enviar(k, 1)));
        assertTrue(r.estadoJson(null).contains("\"recibidas\":1"));
    }

    @Test public void sinRespuestaDeLaPaginaDa503() throws IOException {
        plazos.esperaPagina = 200;
        assertEquals(503, codigo(enviar(llave(), 1)));
    }

    @Test public void unResultadoTardioValeParaElReintento() throws IOException {
        plazos.esperaPagina = 500;
        String k = llave();
        try (Socket c = conectar()) {
            escribir(c, post("/foto", cabFoto(k, 1), TEXTO));
            while (r.tomar(id(1)) == null) dormir(5);
            assertEquals(503, codigo(leer(c)));
        }
        r.resultado(id(1), "guardada");
        assertEquals(200, codigo(enviar(k, 1)));
    }

    @Test public void dosEquiposALaVez() throws Exception {
        pagina("guardada");
        String a = llave(), b = llave();
        final int[] mal = {0};
        Thread otro = new Thread(() -> {
            try {
                for (int i = 100; i < 130; i++) if (codigo(enviar(b, i)) != 200) mal[0]++;
            } catch (IOException e) {
                mal[0]++;
            }
        });
        otro.start();
        for (int i = 0; i < 30; i++) assertEquals(200, codigo(enviar(a, i)));
        otro.join(20000);
        assertEquals(0, mal[0]);
        assertTrue(r.estadoJson(null).contains("\"recibidas\":60"));
    }

    @Test public void doscientasSeguidasNoRetienenDatos() throws IOException {
        pagina("guardada");
        String k = llave();
        for (int i = 0; i < 200; i++) assertEquals(200, codigo(enviar(k, i)));
        assertTrue(r.estadoJson(null).contains("\"recibidas\":200"));
        assertEquals(0, r.bytesRetenidos());
    }
}
