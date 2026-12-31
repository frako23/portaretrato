package com.frako.portarretrato;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Abre el portarretrato y el cuidado de la batería al encender la tablet o actualizar la app. */
public class Arranque extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        String a = i.getAction();
        if (!Intent.ACTION_BOOT_COMPLETED.equals(a) && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)) return;
        ServicioBateria.iniciar(c);
        c.startActivity(new Intent(c, Principal.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }
}
