package com.juan.reproductor;

import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;

/** Clima actual con Open-Meteo (gratis, sin cuenta). Se actualiza cada 30 min. */
final class Clima {
    interface Oyente { void clima(int temp, int codigo); void sinClima(String motivo); }

    private static final long CADA = 30 * 60 * 1000L;
    private final Context ctx;
    private final Prefs prefs;
    private final Handler h = new Handler(Looper.getMainLooper());
    private boolean pidiendo;

    Clima(Context c, Prefs p) { ctx = c.getApplicationContext(); prefs = p; }

    void actualizar(final Oyente o, boolean forzar) {
        String cache = prefs.climaCache();
        if (!cache.isEmpty()) {
            String[] partes = cache.split(",");
            try { o.clima(Integer.parseInt(partes[0]), Integer.parseInt(partes[1])); } catch (Exception ignored) {}
        }
        if (!forzar && System.currentTimeMillis() - prefs.climaHora() < CADA && !cache.isEmpty()) return;
        if (pidiendo) return;
        final Location loc = ubicacion();
        if (loc == null) {
            if (cache.isEmpty()) o.sinClima("Activa la ubicación para ver el clima");
            return;
        }
        pidiendo = true;
        new Thread(() -> {
            HttpURLConnection con = null;
            try {
                URL url = new URL(String.format(Locale.US,
                        "https://api.open-meteo.com/v1/forecast?latitude=%.3f&longitude=%.3f&current=temperature_2m,weather_code",
                        loc.getLatitude(), loc.getLongitude()));
                con = (HttpURLConnection) url.openConnection();
                con.setConnectTimeout(10000);
                con.setReadTimeout(10000);
                BufferedReader r = new BufferedReader(new InputStreamReader(con.getInputStream(), "UTF-8"));
                StringBuilder sb = new StringBuilder();
                String linea;
                while ((linea = r.readLine()) != null) sb.append(linea);
                r.close();
                JSONObject cur = new JSONObject(sb.toString()).getJSONObject("current");
                final int t = (int) Math.round(cur.getDouble("temperature_2m"));
                final int cod = cur.getInt("weather_code");
                prefs.clima(t + "," + cod);
                h.post(() -> o.clima(t, cod));
            } catch (Exception e) {
                if (prefs.climaCache().isEmpty()) h.post(() -> o.sinClima("Sin internet para el clima"));
            } finally {
                if (con != null) con.disconnect();
                h.post(() -> pidiendo = false);
            }
        }).start();
    }

    private Location ubicacion() {
        if (ctx.checkCallingOrSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) return null;
        LocationManager lm = (LocationManager) ctx.getSystemService(Context.LOCATION_SERVICE);
        if (lm == null) return null;
        Location mejor = null;
        for (String p : new String[]{LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER}) {
            try {
                Location l = lm.getLastKnownLocation(p);
                if (l != null && (mejor == null || l.getTime() > mejor.getTime())) mejor = l;
            } catch (Exception ignored) {}
        }
        return mejor;
    }

    static String descripcion(int c) {
        if (c == 0) return "Despejado";
        if (c <= 2) return "Parcialmente nublado";
        if (c == 3) return "Nublado";
        if (c == 45 || c == 48) return "Niebla";
        if (c >= 51 && c <= 57) return "Llovizna";
        if (c >= 61 && c <= 67) return "Lluvia";
        if (c >= 71 && c <= 77) return "Nieve";
        if (c >= 80 && c <= 82) return "Chubascos";
        if (c >= 85 && c <= 86) return "Chubascos de nieve";
        if (c >= 95) return "Tormenta";
        return "—";
    }

    static int icono(int c) {
        if (c <= 1) return R.drawable.ic_sun;
        if (c <= 48) return R.drawable.ic_cloud;
        return R.drawable.ic_rain;
    }
}
