package com.frako.portarretrato;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.BatteryManager;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.os.Process;
import android.os.SystemClock;
import android.util.Log;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.Locale;
import java.util.Map;

/**
 * Vigila la batería cada PERIODO_MS y suspende o reanuda la carga según {@link Cuidador}.
 * Sin root, o con otro chip, solo informa: la carga queda como la maneje el sistema.
 * De paso vigila la interfaz: si se queda bloqueada, reinicia la app.
 */
public class ServicioBateria extends Service {
    private static final String TAG = "Portarretrato";
    private static final String PREFS = "bateria";
    private static final long PERIODO_MS = 20000;       // el ayudante se rinde a los 90 s sin noticias
    private static final long REINTENTO_MS = 5 * 60000;
    private static final long REINTENTO_FALLO_MS = 60 * 60000;
    private static final long ESPERA_ROOT_MS = 60000;   // tiempo para aceptar el diálogo de root
    private static final long COMPROBAR_MS = 120000;    // lo que tarda la corriente media en asentarse
    // Con la carga suspendida deberían ser ~0 mA. Por el USB de un PC, cargando con la pantalla encendida, solo entran ~70.
    private static final int MA_ENTRANDO = 30, MA_SALIENDO = -60;
    private static final long BLOQUEO_MS = 60000;       // sin respuesta de la interfaz tanto tiempo = no va a volver

    /** Último estado para la página, en JSON. Lo lee el puente JavaScript desde otro hilo. */
    private static volatile String ultimo = "null";

    private final Cuidador cuidador = new Cuidador();
    private final Runnable ciclo = this::tic;
    private HandlerThread hilo;
    private Handler handler;
    private Ayudante ayudante;
    private boolean cuidar;
    private long proximoIntento;
    private String problema = "";
    private long suspendidaDesde;   // 0 = la carga no está suspendida
    private final Handler interfaz = new Handler(Looper.getMainLooper());
    private volatile long preguntadaDesde;  // 0 = la interfaz ya contestó

    static String estadoJson() { return ultimo; }

    static void iniciar(Context c) { c.startService(new Intent(c, ServicioBateria.class)); }

    static void configurar(Context c, boolean cuidar, int min, int max) {
        c.getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putBoolean("cuidar", cuidar).putInt("min", min).putInt("max", max).apply();
        iniciar(c);
    }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        PendingIntent abrir = PendingIntent.getActivity(this, 0, new Intent(this, Principal.class),
                PendingIntent.FLAG_IMMUTABLE);
        startForeground(1, new Notification.Builder(this)
                .setSmallIcon(R.drawable.icono)
                .setContentTitle(getString(R.string.app))
                .setContentText("Cuidando la batería")
                .setContentIntent(abrir)
                .setOngoing(true)
                .build());
        hilo = new HandlerThread("bateria");
        hilo.start();
        handler = new Handler(hilo.getLooper());
    }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        handler.post(() -> {
            SharedPreferences p = getSharedPreferences(PREFS, MODE_PRIVATE);
            cuidar = p.getBoolean("cuidar", true);
            cuidador.limites(p.getInt("min", 50), p.getInt("max", 60));
        });
        handler.removeCallbacks(ciclo);
        handler.post(ciclo);
        return START_STICKY;
    }

    @Override public void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        handler.post(this::soltar);
        hilo.quitSafely();
        super.onDestroy();
    }

    /* Todo lo que sigue corre en el hilo "bateria". */

    private void tic() {
        handler.removeCallbacks(ciclo);
        vigilarInterfaz();
        try {
            if (!cuidar) soltar();
            else if (ayudante == null && SystemClock.elapsedRealtime() >= proximoIntento) conectar();
            if (ayudante == null || !controlar()) publicar(lecturaDelSistema(), null);
        } catch (RuntimeException e) {
            Log.e(TAG, "ciclo de batería", e);
            soltar();
        }
        handler.postDelayed(ciclo, PERIODO_MS);
    }

    /** Android solo avisa de un bloqueo si alguien toca la pantalla, y un portarretrato puede pasar horas sin que lo toquen. */
    private void vigilarInterfaz() {
        long ahora = SystemClock.uptimeMillis();    // no cuenta el tiempo con la tablet dormida
        if (preguntadaDesde == 0) {
            preguntadaDesde = ahora;
            interfaz.post(() -> preguntadaDesde = 0);
        } else if (ahora - preguntadaDesde > BLOQUEO_MS) {
            reiniciar();
        }
    }

    /** Un hilo bloqueado no se puede rescatar: se cierra el proceso y Android vuelve a abrir la página. */
    private void reiniciar() {
        Log.e(TAG, "la interfaz no responde: se reinicia la app");
        PendingIntent abrir = PendingIntent.getActivity(this, 1,
                new Intent(this, Principal.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE);
        getSystemService(AlarmManager.class).setExact(AlarmManager.ELAPSED_REALTIME_WAKEUP,
                SystemClock.elapsedRealtime() + 5000, abrir);
        soltar();
        Process.killProcess(Process.myPid());
    }

    private void conectar() {
        problema = "esperando el permiso root";
        publicar(lecturaDelSistema(), null);
        try {
            ayudante = new Ayudante(new String[]{"su"},
                    getApplicationInfo().nativeLibraryDir + "/libcargador.so", ESPERA_ROOT_MS);
            problema = "";
            Log.i(TAG, "control de carga disponible");
        } catch (Ayudante.SinRoot e) {
            fallar("sin permiso root (" + e.getMessage() + ")", REINTENTO_MS);
        } catch (IOException e) {
            fallar("este equipo no tiene el chip de carga esperado (" + e.getMessage() + ")", REINTENTO_FALLO_MS);
        }
    }

    /** @return false si no se pudo leer o mandar; en ese caso la carga ya quedó en manos del sistema. */
    private boolean controlar() {
        try {
            Map<String, String> r = ayudante.pedir('E');
            Cuidador.Lectura l = lectura(r);
            boolean suspendida = "04".equals(r.get("pin"));
            boolean permitir = cuidador.decidir(l);
            if (permitir == suspendida) {
                ayudante.pedir(permitir ? 'C' : 'P');
                Log.i(TAG, (permitir ? "carga normal: " : "carga suspendida: ") + r);
            }
            // Si el kernel la reactivó (cable reconectado) también se vuelve a contar desde aquí.
            if (permitir) suspendidaDesde = 0;
            else if (suspendidaDesde == 0 || !suspendida) suspendidaDesde = SystemClock.elapsedRealtime();

            if (asentada() && l.ma > MA_ENTRANDO) {
                fallar("el chip no obedece: siguen entrando " + l.ma + " mA", REINTENTO_FALLO_MS);
                return false;
            }
            publicar(l, cuidador.estado());
            return true;
        } catch (IOException | NumberFormatException e) {
            fallar("falló el ayudante (" + e.getMessage() + ")", REINTENTO_MS);
            return false;
        }
    }

    private boolean asentada() {
        return suspendidaDesde > 0 && SystemClock.elapsedRealtime() - suspendidaDesde > COMPROBAR_MS;
    }

    private void fallar(String motivo, long reintentoMs) {
        Log.w(TAG, "sin control de carga: " + motivo);
        soltar();
        problema = motivo;
        proximoIntento = SystemClock.elapsedRealtime() + reintentoMs;
    }

    /** Cierra el ayudante, que restaura la carga normal al salir. */
    private void soltar() {
        if (ayudante != null) ayudante.cerrar();
        ayudante = null;
        suspendidaDesde = 0;
    }

    /** Falta un dato = NumberFormatException: sin todos los datos no se controla nada. */
    private static Cuidador.Lectura lectura(Map<String, String> r) {
        return new Cuidador.Lectura(
                entero(r, "ac") + entero(r, "usb") > 0,
                entero(r, "soc"), entero(r, "mv"), entero(r, "ma"), entero(r, "temp"));
    }

    private static int entero(Map<String, String> r, String clave) {
        String v = r.get(clave);
        if (v == null) throw new NumberFormatException("falta " + clave);
        return Integer.parseInt(v);
    }

    private Cuidador.Lectura lecturaDelSistema() {
        Intent b = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (b == null) return null;
        int escala = Math.max(1, b.getIntExtra(BatteryManager.EXTRA_SCALE, 100));
        // En esta tablet viene en mA. Si el equipo no lo informa llega un número absurdo.
        int ma = getSystemService(BatteryManager.class).getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE);
        return new Cuidador.Lectura(
                b.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0,
                b.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100 / escala,
                b.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0),
                Math.abs((long) ma) > 5000 ? 0 : ma,
                b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0));
    }

    /** @param estado null cuando la app no controla la carga */
    private void publicar(Cuidador.Lectura l, Cuidador.Estado estado) {
        if (l == null) return;
        if (estado == null) cuidador.anotar(l);
        try {
            ultimo = new JSONObject()
                    .put("nivel", cuidador.nivel())
                    .put("cargando", estado == null ? l.enchufada : estado == Cuidador.Estado.CARGANDO)
                    .put("texto", describir(l, estado))
                    .toString();
        } catch (JSONException e) {
            Log.w(TAG, e);
        }
    }

    private String describir(Cuidador.Lectura l, Cuidador.Estado estado) {
        boolean creible = cuidador.medidorCreible();
        String t = "Batería " + (creible ? l.soc + " %" : "≈" + cuidador.nivel() + " % (el medidor marca " + l.soc + " %)")
                + " · " + voltios(l.mv) + " · " + Math.round(l.temp / 10f) + " °C. ";
        String max = creible ? cuidador.max() + " %" : voltios(Cuidador.MV_LLENA);
        String min = creible ? cuidador.min() + " %" : voltios(Cuidador.MV_VACIA);
        if (estado == null) return t + "Sin control de carga: " + (cuidar ? problema : "desactivado en CONFIG") + ".";
        switch (estado) {
            case SIN_CABLE: return t + "Desconectada del cargador.";
            case CARGANDO: return t + "Cargando hasta " + max + ".";
            case PAUSA_TEMPERATURA: return t + "Carga en pausa por la temperatura.";
            default: break;
        }
        if (!asentada()) return t + "Carga suspendida.";
        if (l.ma < MA_SALIENDO) return t + "En reposo hasta " + min + ", usando la batería (" + -l.ma + " mA).";
        // Alimentada por el cargador la batería no baja sola: si está alta, hay que gastarla una vez.
        if (creible ? l.soc > cuidador.max() + 5 : cuidador.mvReposo() > Cuidador.MV_LLENA + 40)
            return t + "En reposo, pero alta: desconecta el cargador hasta que baje a " + max + ".";
        return t + "En reposo: la tablet funciona con el cargador.";
    }

    private static String voltios(int mv) { return String.format(Locale.US, "%.2f V", mv / 1000f); }
}
