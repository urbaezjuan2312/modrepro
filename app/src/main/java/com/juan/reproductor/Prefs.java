package com.juan.reproductor;

import android.content.Context;
import android.content.SharedPreferences;

/** Ajustes guardados en el reproductor. */
final class Prefs {
    private final SharedPreferences sp;

    Prefs(Context c) {
        sp = c.getSharedPreferences("inicio_auto", Context.MODE_PRIVATE);
    }

    String nombre() { return sp.getString("nombre", ""); }
    void nombre(String v) { sp.edit().putString("nombre", v).apply(); }

    /** Dirección Bluetooth del adaptador OBD2 elegido ("" = buscar solo). */
    String obd() { return sp.getString("obd", ""); }
    void obd(String v) { sp.edit().putString("obd", v).apply(); }

    boolean obdActivo() { return sp.getBoolean("obd_activo", true); }
    void obdActivo(boolean v) { sp.edit().putBoolean("obd_activo", v).apply(); }

    /** App asignada a un botón de abajo ("paquete/actividad" o ""). */
    String boton(String clave) { return sp.getString("boton_" + clave, ""); }
    void boton(String clave, String v) { sp.edit().putString("boton_" + clave, v).apply(); }

    /** Abrir solo la app de música BT de fábrica para activar el sonido. */
    boolean autoBt() { return sp.getBoolean("auto_bt", true); }
    void autoBt(boolean v) { sp.edit().putBoolean("auto_bt", v).apply(); }

    boolean modoLetra() { return sp.getBoolean("modo_letra", false); }
    void modoLetra(boolean v) { sp.edit().putBoolean("modo_letra", v).apply(); }

    boolean pidioPermisos() { return sp.getBoolean("pidio_permisos", false); }
    void pidioPermisos(boolean v) { sp.edit().putBoolean("pidio_permisos", v).apply(); }

    String climaCache() { return sp.getString("clima", ""); }
    long climaHora() { return sp.getLong("clima_hora", 0); }
    void clima(String v) { sp.edit().putString("clima", v).putLong("clima_hora", System.currentTimeMillis()).apply(); }
}
