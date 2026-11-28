package com.juan.reproductor;

import android.app.Notification;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.service.notification.StatusBarNotification;

/**
 * Lee la notificación de navegación de Google Maps, Waze, etc. (la flecha del
 * giro, la distancia, la calle y la llegada) para mostrarla en el inicio.
 */
final class Navegacion {
    interface Oyente { void navegacion(); }

    static final String[] APPS = {
            "com.google.android.apps.maps", "com.waze", "app.organicmaps",
            "com.mapswithme.maps.pro", "net.osmand", "net.osmand.plus", "com.sygic.aura",
            "com.here.app.maps", "com.google.android.apps.mapslite"};

    static volatile boolean activa;
    static volatile String paquete, titulo, texto, sub;
    static volatile Bitmap flecha;
    static Oyente oyente;
    private static final Handler H = new Handler(Looper.getMainLooper());

    static boolean esNav(String p) {
        for (String a : APPS) if (a.equals(p)) return true;
        return false;
    }

    static void publicada(Context c, StatusBarNotification sbn) {
        Notification n = sbn.getNotification();
        if (n == null) return;
        // Solo la notificación fija de "navegando", no avisos sueltos.
        if ((n.flags & Notification.FLAG_ONGOING_EVENT) == 0) return;
        Bundle e = n.extras;
        if (e == null) return;
        String t = txt(e.getCharSequence(Notification.EXTRA_TITLE));
        String x = txt(e.getCharSequence(Notification.EXTRA_TEXT));
        if (x.isEmpty()) x = txt(e.getCharSequence(Notification.EXTRA_BIG_TEXT));
        String s = txt(e.getCharSequence(Notification.EXTRA_SUB_TEXT));
        if (t.isEmpty() && x.isEmpty()) return;
        Bitmap b = null;
        try {
            Icon ic = n.getLargeIcon();
            if (ic != null) b = aBitmap(ic.loadDrawable(c));
        } catch (Exception ignored) {}
        if (b == null) {
            Object o = e.get(Notification.EXTRA_LARGE_ICON);
            if (o instanceof Bitmap) b = (Bitmap) o;
        }
        paquete = sbn.getPackageName();
        titulo = t;
        texto = x;
        sub = s;
        flecha = b;
        activa = true;
        avisar();
    }

    static void quitada(StatusBarNotification sbn) {
        if (activa && sbn.getPackageName().equals(paquete)
                && (sbn.getNotification().flags & Notification.FLAG_ONGOING_EVENT) != 0) {
            activa = false;
            flecha = null;
            avisar();
        }
    }

    private static void avisar() {
        H.post(() -> { if (oyente != null) oyente.navegacion(); });
    }

    private static String txt(CharSequence c) { return c == null ? "" : c.toString().trim(); }

    private static Bitmap aBitmap(Drawable d) {
        if (d == null) return null;
        if (d instanceof BitmapDrawable) return ((BitmapDrawable) d).getBitmap();
        int w = Math.max(1, Math.min(256, d.getIntrinsicWidth()));
        int h = Math.max(1, Math.min(256, d.getIntrinsicHeight()));
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        d.setBounds(0, 0, w, h);
        d.draw(cv);
        return b;
    }
}
