package com.frako.portarretrato;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Conversación con el ejecutable "cargador" (ver jni/cargador.c), que corre como root.
 * Al cerrar su entrada estándar, el ayudante restaura la carga normal y termina.
 */
final class Ayudante {
    private static final String FIN = "";

    private final Process proceso;
    private final OutputStream entrada;
    private final BlockingQueue<String> lineas = new LinkedBlockingQueue<>();
    private volatile String aviso = "permiso denegado";   // lo último que dijo su, el intérprete o el enlazador

    /**
     * @param comando intérprete que recibe la orden por su entrada, normalmente {"su"}
     * @throws SinRoot si no hay su, el permiso fue denegado o nadie respondió al diálogo
     * @throws IOException si hay root pero el ayudante no puede manejar este chip
     */
    Ayudante(String[] comando, String ejecutable, long esperaMs) throws IOException {
        try {
            proceso = new ProcessBuilder(comando).redirectErrorStream(true).start();
        } catch (IOException e) {
            throw new SinRoot("no hay su");
        }
        entrada = proceso.getOutputStream();
        Thread lector = new Thread(this::leer, "cargador");
        lector.setDaemon(true);
        lector.start();
        try {
            try {
                escribir("exec '" + ejecutable + "'\n");
            } catch (IOException e) {
                throw new SinRoot(aviso);   // su se cerró sin leer la orden
            }
            String r = esperar(esperaMs);
            if (r.equals(FIN)) throw new SinRoot(aviso);
            if (!r.startsWith("OK")) throw new IOException(r);
        } catch (IOException e) {
            cerrar();
            throw e;
        }
    }

    static final class SinRoot extends IOException {
        SinRoot(String motivo) { super(motivo); }
    }

    private void leer() {
        try (BufferedReader r = new BufferedReader(
                new InputStreamReader(proceso.getInputStream(), StandardCharsets.UTF_8))) {
            String s;
            // Android 7 avisa "WARNING: linker: ..." al lanzar el ayudante: solo cuentan OK y ERR.
            while ((s = r.readLine()) != null) {
                if (s.startsWith("OK") || s.startsWith("ERR")) lineas.add(s);
                else if (!s.trim().isEmpty()) aviso = s.trim();
            }
        } catch (IOException ignorada) {
            // el proceso terminó
        }
        lineas.add(FIN);
    }

    private void escribir(String s) throws IOException {
        entrada.write(s.getBytes(StandardCharsets.UTF_8));
        entrada.flush();
    }

    private String esperar(long ms) throws IOException {
        try {
            String r = lineas.poll(ms, TimeUnit.MILLISECONDS);
            if (r == null) throw new SinRoot("sin respuesta");
            return r;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException(e);
        }
    }

    /** Envía una orden (E, P o C) y devuelve los campos "clave=valor" de la respuesta. */
    Map<String, String> pedir(char orden) throws IOException {
        lineas.clear();
        escribir(orden + "\n");
        String r = esperar(10000);
        if (!r.startsWith("OK")) throw new IOException(r.equals(FIN) ? "el ayudante terminó" : r);
        Map<String, String> m = new HashMap<>();
        for (String campo : r.split(" ")) {
            int i = campo.indexOf('=');
            if (i > 0) m.put(campo.substring(0, i), campo.substring(i + 1));
        }
        return m;
    }

    /** Cierra la entrada: el ayudante lo toma como orden de restaurar la carga normal y salir. */
    void cerrar() {
        try { entrada.close(); } catch (IOException ignorada) { /* ya estaba cerrado */ }
    }
}
