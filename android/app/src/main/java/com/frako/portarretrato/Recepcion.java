package com.frako.portarretrato;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.LongSupplier;

/**
 * Las reglas de la recepción de fotos: quién puede enviar, cuándo se cierra y qué pasa con cada foto.
 * No sabe nada de la red ni de Android, y recibe el reloj desde fuera para poder probarla.
 */
final class Recepcion {
    static final int FALLOS_MAXIMOS = 5;
    static final long BLOQUEO_MS = 60000;
    static final long SIN_ACTIVIDAD_MS = 10 * 60000;
    static final int LADO_MINIMO = 320, LADO_MAXIMO = 4096;

    enum Estado { ESPERANDO, GUARDANDO, GUARDADA, ILEGIBLE, SIN_ESPACIO, FALLO }

    /** Una foto en camino. {@code datos} se suelta en cuanto la página la recoge. */
    static final class Entrega {
        final String id;
        volatile Estado estado;
        volatile byte[] datos;
        /** Se cerró o nadie la recogió: no llegó a intentarse guardar. */
        volatile boolean cortada;

        private Entrega(String id) { this.id = id; }
    }

    /** Lo que responde {@link #entrar}: una llave, o los segundos que hay que esperar, o ninguna de las dos. */
    static final class Entrada {
        final String llave;
        final int espera;

        private Entrada(String llave, int espera) {
            this.llave = llave;
            this.espera = espera;
        }
    }

    private final LongSupplier reloj;
    private final SecureRandom azar = new SecureRandom();
    private final List<String> llaves = new ArrayList<>();
    private final Map<String, Entrega> entregas = new HashMap<>();
    /** Las que esperan a que la página las recoja, por orden de llegada. */
    private final LinkedHashMap<String, Entrega> cola = new LinkedHashMap<>();
    private boolean abierta;
    private String codigo = "";
    private int lado, fallos, enCurso, recibidas;
    private long bloqueadaHasta, ultimaActividad;

    Recepcion(LongSupplier reloj) { this.reloj = reloj; }

    synchronized void abrir(int lado) {
        cortarPendientes();
        this.lado = Math.max(LADO_MINIMO, Math.min(LADO_MAXIMO, lado));
        codigo = String.format(java.util.Locale.US, "%06d", azar.nextInt(1000000));
        llaves.clear();
        entregas.clear();
        fallos = enCurso = recibidas = 0;
        bloqueadaHasta = 0;
        ultimaActividad = reloj.getAsLong();
        abierta = true;
    }

    synchronized void cerrar() {
        abierta = false;
        llaves.clear();
        cortarPendientes();
    }

    /** Cierra si lleva demasiado sin actividad. Devuelve true solo si la cerró ahora. */
    synchronized boolean caducar() {
        if (!abierta || enCurso > 0 || reloj.getAsLong() - ultimaActividad < SIN_ACTIVIDAD_MS) return false;
        cerrar();
        return true;
    }

    synchronized boolean abierta() { return abierta; }
    synchronized String codigo() { return codigo; }
    synchronized int lado() { return lado; }
    synchronized int recibidas() { return recibidas; }

    synchronized Entrada entrar(String intento) {
        if (!abierta) return new Entrada(null, 0);
        long ahora = reloj.getAsLong();
        if (ahora < bloqueadaHasta) return new Entrada(null, (int) ((bloqueadaHasta - ahora + 999) / 1000));
        if (intento == null || !igual(intento, codigo)) {
            if (++fallos >= FALLOS_MAXIMOS) {
                fallos = 0;
                bloqueadaHasta = ahora + BLOQUEO_MS;
            }
            return new Entrada(null, 0);
        }
        fallos = 0;
        ultimaActividad = ahora;
        byte[] b = new byte[16];
        azar.nextBytes(b);
        StringBuilder llave = new StringBuilder(32);
        for (byte x : b) llave.append(Character.forDigit((x >> 4) & 15, 16)).append(Character.forDigit(x & 15, 16));
        llaves.add(llave.toString());
        return new Entrada(llave.toString(), 0);
    }

    synchronized boolean vale(String llave) {
        if (!abierta || llave == null) return false;
        boolean vale = false;
        for (String k : llaves) vale |= igual(llave, k);
        return vale;
    }

    /** Comparación que no delata cuánto se ha acertado por lo que tarda. */
    private static boolean igual(String a, String b) {
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }

    /* Cuántas fotos se están recibiendo o guardando: mientras haya alguna no se cierra sola. */
    synchronized void empezar() { enCurso++; }
    synchronized void terminar() { if (enCurso > 0) enCurso--; }

    /** La foto llegó completa. Con un id ya conocido devuelve la misma entrega, sin repetirla. */
    synchronized Entrega entregar(String id, byte[] datos) {
        ultimaActividad = reloj.getAsLong();
        Entrega e = entregas.get(id);
        if (e == null) {
            e = new Entrega(id);
            entregas.put(id, e);
        } else if (e.estado != Estado.SIN_ESPACIO && e.estado != Estado.FALLO) {
            return e;
        }
        e.estado = Estado.ESPERANDO;
        e.cortada = false;
        e.datos = datos;
        cola.put(id, e);
        if (!abierta) cortarPendientes();
        return e;
    }

    /** La página recoge la foto. Devuelve null si no está esperando. */
    synchronized byte[] tomar(String id) {
        Entrega e = cola.remove(id);
        if (e == null) return null;
        e.estado = Estado.GUARDANDO;
        byte[] datos = e.datos;
        e.datos = null;
        return datos;
    }

    /** @param r {@code guardada}, {@code ilegible}, {@code lleno} o {@code fallo}. */
    synchronized boolean resultado(String id, String r) {
        Entrega e = id == null ? null : entregas.get(id);
        if (e == null || e.estado != Estado.GUARDANDO || r == null) return false;
        switch (r) {
            case "guardada":
                e.estado = Estado.GUARDADA;
                recibidas++;
                break;
            case "ilegible": e.estado = Estado.ILEGIBLE; break;
            case "lleno": e.estado = Estado.SIN_ESPACIO; break;
            case "fallo": e.estado = Estado.FALLO; break;
            default: return false;
        }
        ultimaActividad = reloj.getAsLong();
        notifyAll();
        return true;
    }

    /**
     * Espera a que la entrega tenga resultado. Si nadie la recogió a tiempo se suelta; si la página la
     * está guardando y no responde, devuelve GUARDANDO y un resultado posterior seguirá valiendo.
     *
     * @param alCerrarMs lo más que se espera una vez cerrada la recepción
     */
    synchronized Estado esperar(Entrega e, long maximoMs, long alCerrarMs) {
        long limite = System.nanoTime() + maximoMs * 1000000;
        boolean acortado = false;
        while (e.estado == Estado.ESPERANDO || e.estado == Estado.GUARDANDO) {
            if (!abierta && !acortado) {
                acortado = true;
                limite = Math.min(limite, System.nanoTime() + alCerrarMs * 1000000);
            }
            long resta = (limite - System.nanoTime()) / 1000000;
            if (resta <= 0) break;
            try {
                wait(resta);
            } catch (InterruptedException x) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        if (e.estado == Estado.ESPERANDO) cortar(e);
        return e.estado;
    }

    private void cortarPendientes() {
        for (Entrega e : new ArrayList<>(cola.values())) cortar(e);
        notifyAll();
    }

    private void cortar(Entrega e) {
        cola.remove(e.id);
        e.datos = null;
        e.cortada = true;
        e.estado = Estado.FALLO;
        notifyAll();
    }

    synchronized long bytesRetenidos() {
        long n = 0;
        for (Entrega e : entregas.values()) if (e.datos != null) n += e.datos.length;
        return n;
    }

    /** El estado que pregunta index.html. */
    synchronized String estadoJson(String direccion) {
        if (!abierta) return "{\"abierta\":false}";
        String pendiente = cola.isEmpty() ? null : cola.keySet().iterator().next();
        return "{\"abierta\":true,\"direccion\":" + texto(direccion) + ",\"codigo\":" + texto(codigo)
                + ",\"equipos\":" + llaves.size() + ",\"recibiendo\":" + (enCurso > 0)
                + ",\"recibidas\":" + recibidas + ",\"pendiente\":" + texto(pendiente) + "}";
    }

    /* Solo recibe direcciones, cifras e identificadores hexadecimales: nada que haya que escapar. */
    private static String texto(String s) { return s == null ? "null" : "\"" + s + "\""; }
}
