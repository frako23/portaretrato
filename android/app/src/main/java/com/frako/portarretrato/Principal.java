package com.frako.portarretrato;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Intent;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import java.io.IOException;
import java.net.URLConnection;
import java.util.Collections;

/** Muestra index.html a pantalla completa, con la pantalla siempre encendida. */
public class Principal extends Activity {
    // Dominio que Google reserva para contenido local. Con un origen https fijo, IndexedDB (las fotos)
    // y localStorage persisten; todo lo de este dominio sale de assets, nunca de la red.
    private static final String HOST = "appassets.androidplatform.net";
    private static final int PEDIR_FOTOS = 1;

    private WebView web;
    private ValueCallback<Uri[]> esperandoFotos;

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                | WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
                | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        ServicioBateria.iniciar(this);

        web = new WebView(this);
        web.setBackgroundColor(0xFF000000);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(false);
        s.setTextZoom(100);
        // Una alarma suena sola: el sonido no puede depender de que alguien haya tocado la pantalla.
        s.setMediaPlaybackRequiresUserGesture(false);
        // Sin esto, en Android 7.1 los botones de volumen cambian el timbre y no la alarma.
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        web.setWebViewClient(new Paginas());
        web.setWebChromeClient(new Dialogos());
        web.addJavascriptInterface(new Puente(), "PortarretratoApp");
        // El teclado (nombre de una alarma) hace aparecer la barra de navegación y puede dejarla puesta.
        web.setOnSystemUiVisibilityChangeListener(v -> web.postDelayed(this::ocultarBarras, 300));
        web.getViewTreeObserver().addOnGlobalLayoutListener(this::ocultarBarras);
        setContentView(web);
        web.loadUrl("https://" + HOST + "/index.html");
    }

    @Override protected void onDestroy() {
        web.destroy();
        super.onDestroy();
    }

    @Override public void onWindowFocusChanged(boolean conFoco) {
        super.onWindowFocusChanged(conFoco);
        if (conFoco) ocultarBarras();
    }

    private void ocultarBarras() {
        web.setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }

    /** Un portarretrato no se cierra con "atrás"; para salir está el botón de inicio. */
    @Override public void onBackPressed() { }

    @Override protected void onActivityResult(int pedido, int resultado, Intent datos) {
        if (pedido != PEDIR_FOTOS || esperandoFotos == null) return;
        Uri[] fotos = null;
        if (resultado == RESULT_OK && datos != null) {
            ClipData varias = datos.getClipData();
            if (varias != null) {
                fotos = new Uri[varias.getItemCount()];
                for (int i = 0; i < fotos.length; i++) fotos[i] = varias.getItemAt(i).getUri();
            } else if (datos.getData() != null) {
                fotos = new Uri[]{datos.getData()};
            }
        }
        esperandoFotos.onReceiveValue(fotos);
        esperandoFotos = null;
    }

    /** Lo que index.html puede usar de la app, como window.PortarretratoApp. */
    private final class Puente {
        @JavascriptInterface public String estadoBateria() { return ServicioBateria.estadoJson(); }

        @JavascriptInterface public void configurarBateria(boolean cuidar, int min, int max) {
            ServicioBateria.configurar(getApplicationContext(), cuidar, min, max);
        }
    }

    private final class Paginas extends WebViewClient {
        @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
            Uri u = r.getUrl();
            if (!HOST.equals(u.getHost()) || u.getPath() == null) return null;
            String ruta = u.getPath().substring(1);
            String tipo = ruta.endsWith(".html") ? "text/html" : URLConnection.guessContentTypeFromName(ruta);
            try {
                return new WebResourceResponse(tipo, "utf-8", getAssets().open(ruta));
            } catch (IOException e) {
                return new WebResourceResponse("text/plain", "utf-8", 404, "Not Found",
                        Collections.<String, String>emptyMap(), null);
            }
        }

        /** La página nunca navega fuera de sí misma. */
        @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
            return !HOST.equals(r.getUrl().getHost());
        }
    }

    private final class Dialogos extends WebChromeClient {
        @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> respuesta, FileChooserParams p) {
            if (esperandoFotos != null) esperandoFotos.onReceiveValue(null);
            esperandoFotos = respuesta;
            Intent i = new Intent(Intent.ACTION_GET_CONTENT)
                    .addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("image/*")
                    .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, p.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE);
            try {
                startActivityForResult(i, PEDIR_FOTOS);
            } catch (ActivityNotFoundException e) {
                esperandoFotos = null;
                return false;
            }
            return true;
        }
    }
}
