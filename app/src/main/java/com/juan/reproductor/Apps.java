package com.juan.reproductor;

import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.widget.Toast;

import java.util.List;
import java.util.Locale;

/** Busca y abre las apps de cada botón. */
final class Apps {
    private Apps() {}

    // Apps conocidas por botón, en orden de preferencia.
    static final String[] NAVEGAR = {
            "app.organicmaps", "com.mapswithme.maps.pro", "com.waze",
            "com.google.android.apps.maps", "net.osmand", "net.osmand.plus",
            "com.sygic.aura", "com.here.app.maps"};
    static final String[] CARPLAY = {
            "cn.manstep.phonemirrorBox", "com.zjinnova.zlink", "com.zjinnova.zlink.carplay",
            "com.carbit.carlink", "com.suding.tlink", "net.easyconn", "com.autokit",
            "com.zlink", "com.carlinkit"};
    static final String[] OBD = {
            "com.ovz.carscanner", "org.prowl.torque", "org.prowl.torquefree",
            "com.obdeleven.service", "com.lemurmonitors.bluedriver"};
    static final String[] MUSICA = {
            "com.spotify.music", "com.google.android.apps.youtube.music",
            "deezer.android.app", "com.amazon.mp3", "com.apple.android.music"};

    // Palabras en el nombre del paquete de las apps de fábrica del reproductor.
    static final String[] PISTAS_RADIO = {"radio", ".fm", "fmradio", "tuner"};
    static final String[] PISTAS_TELEFONO = {"bluetooth", ".bt", "btphone", "bt.", "dialer", "phone", "contacts.bt"};
    static final String[] PISTAS_CARPLAY = {"zlink", "autokit", "carlink", "carbit", "tlink", "easyconn", "phonelink", "mirror", "carplay"};
    static final String[] PISTAS_MUSICA = {"music", "audio", "player", "media"};

    static boolean instalada(Context c, String paquete) {
        return c.getPackageManager().getLaunchIntentForPackage(paquete) != null;
    }

    static String primeraInstalada(Context c, String[] paquetes) {
        for (String p : paquetes) if (instalada(c, p)) return p;
        return null;
    }

    /** Busca entre las apps con icono una cuyo paquete contenga alguna pista. */
    static String buscarPorPista(Context c, String[] pistas) {
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> lista = c.getPackageManager().queryIntentActivities(i, 0);
        for (String pista : pistas) {
            for (ResolveInfo r : lista) {
                String p = r.activityInfo.packageName.toLowerCase(Locale.ROOT);
                if (p.equals(c.getPackageName())) continue;
                if (p.contains(pista)) return r.activityInfo.packageName;
            }
        }
        return null;
    }

    /** Abre "paquete" o "paquete/actividad". */
    static boolean abrir(Context c, String destino) {
        if (destino == null || destino.isEmpty()) return false;
        Intent i;
        int barra = destino.indexOf('/');
        if (barra > 0) {
            i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            i.setComponent(new ComponentName(destino.substring(0, barra), destino.substring(barra + 1)));
        } else {
            i = c.getPackageManager().getLaunchIntentForPackage(destino);
            if (i == null) return false;
        }
        return lanzar(c, i);
    }

    static boolean lanzar(Context c, Intent i) {
        try {
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            c.startActivity(i);
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
    }

    static boolean abrirMapa(Context c) {
        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q="));
        return lanzar(c, i);
    }

    static boolean abrirMarcador(Context c) {
        return lanzar(c, new Intent(Intent.ACTION_DIAL));
    }

    static boolean abrirMusicaGenerica(Context c) {
        Intent i = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC);
        return lanzar(c, i);
    }

    static void aviso(Context c, String texto) {
        Toast.makeText(c, texto, Toast.LENGTH_LONG).show();
    }

    static String nombreDe(Context c, String paquete) {
        try {
            PackageManager pm = c.getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(paquete, 0)).toString();
        } catch (PackageManager.NameNotFoundException e) {
            return paquete;
        }
    }
}
