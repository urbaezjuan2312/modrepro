package com.juan.reproductor;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Letras sincronizadas desde LRCLIB (lrclib.net, gratis y sin cuenta), con el
 * título y el artista de lo que está sonando.
 */
final class Letra {
    interface Oyente { void letraLista(); }

    static final int BUSCANDO = 0, LISTA = 1, SIN_SINCRONIZAR = 2, NO_HAY = 3, SIN_INTERNET = 4;

    private static final Pattern LINEA = Pattern.compile("\\[(\\d+):(\\d+)(?:[.:](\\d+))?\\](.*)");
    private static final String AGENTE = "InicioAuto/1.3 (https://github.com/urbaezjuan2312/modrepro)";

    private final Handler h = new Handler(Looper.getMainLooper());
    private final Oyente oyente;
    private String clave = "";
    private int pedido;

    int estado = NO_HAY;
    final List<Long> tiempos = new ArrayList<>();
    final List<String> lineas = new ArrayList<>();
    String texto = "";

    Letra(Oyente o) { oyente = o; }

    /** Pide la letra si cambió la canción. */
    void cancion(final String titulo, final String artista, final long duracionMs) {
        if (titulo == null || titulo.trim().isEmpty()) {
            clave = "";
            estado = NO_HAY;
            tiempos.clear(); lineas.clear(); texto = "";
            oyente.letraLista();
            return;
        }
        String k = titulo + "|" + artista;
        if (k.equals(clave)) return;
        clave = k;
        estado = BUSCANDO;
        tiempos.clear(); lineas.clear(); texto = "";
        oyente.letraLista();
        final int este = ++pedido;
        new Thread(() -> {
            final JSONObject r = buscar(limpiarTitulo(titulo), primerArtista(artista), duracionMs);
            h.post(() -> {
                if (este != pedido) return;
                cargar(r);
                oyente.letraLista();
            });
        }, "letra").start();
    }

    private void cargar(JSONObject r) {
        tiempos.clear(); lineas.clear(); texto = "";
        if (r == null) { estado = SIN_INTERNET; return; }
        if (r.optBoolean("_nohay")) { estado = NO_HAY; return; }
        if (r.optBoolean("instrumental")) { estado = NO_HAY; texto = "Instrumental"; return; }
        String sinc = r.optString("syncedLyrics", "");
        if (!sinc.isEmpty() && !sinc.equals("null")) {
            for (String l : sinc.split("\n")) {
                Matcher m = LINEA.matcher(l.trim());
                if (!m.matches()) continue;
                long ms = Long.parseLong(m.group(1)) * 60000L + Long.parseLong(m.group(2)) * 1000L;
                String frac = m.group(3);
                if (frac != null) {
                    if (frac.length() == 1) ms += Long.parseLong(frac) * 100;
                    else if (frac.length() == 2) ms += Long.parseLong(frac) * 10;
                    else ms += Long.parseLong(frac.substring(0, 3));
                }
                tiempos.add(ms);
                lineas.add(m.group(4).trim());
            }
            if (!lineas.isEmpty()) { estado = LISTA; return; }
        }
        String plano = r.optString("plainLyrics", "");
        if (!plano.isEmpty() && !plano.equals("null")) { texto = plano; estado = SIN_SINCRONIZAR; return; }
        estado = NO_HAY;
    }

    /** Índice de la línea que toca ahora (-1 antes de la primera). */
    int indice(long posicionMs) {
        int i = -1;
        for (int j = 0; j < tiempos.size(); j++) {
            if (tiempos.get(j) <= posicionMs) i = j; else break;
        }
        return i;
    }

    private static JSONObject buscar(String titulo, String artista, long durMs) {
        try {
            String q = "track_name=" + enc(titulo) + "&artist_name=" + enc(artista);
            if (durMs > 0) q += "&duration=" + (durMs / 1000);
            String r = get("https://lrclib.net/api/get?" + q);
            if (r != null) {
                JSONObject o = new JSONObject(r);
                if (o.has("syncedLyrics") || o.has("plainLyrics")) return o;
            }
            // Si no coincide exacto, se busca y se prefiere una con letra sincronizada.
            r = get("https://lrclib.net/api/search?track_name=" + enc(titulo) + "&artist_name=" + enc(artista));
            if (r == null || r.trim().equals("[]")) {
                r = get("https://lrclib.net/api/search?q=" + enc(titulo + " " + artista));
            }
            if (r == null) return nohay();
            JSONArray a = new JSONArray(r);
            JSONObject plano = null;
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                String s = o.optString("syncedLyrics", "");
                if (!s.isEmpty() && !s.equals("null")) return o;
                if (plano == null && !o.optString("plainLyrics", "").isEmpty()) plano = o;
            }
            return plano != null ? plano : nohay();
        } catch (java.io.IOException e) {
            return null;
        } catch (Exception e) {
            return nohay();
        }
    }

    private static JSONObject nohay() {
        JSONObject o = new JSONObject();
        try { o.put("_nohay", true); } catch (Exception ignored) {}
        return o;
    }

    /** Devuelve el cuerpo, o null si es 404. Lanza IOException sin internet. */
    private static String get(String u) throws java.io.IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
        try {
            c.setConnectTimeout(8000);
            c.setReadTimeout(10000);
            c.setRequestProperty("User-Agent", AGENTE);
            int code = c.getResponseCode();
            if (code == 404) return null;
            if (code != 200) throw new java.io.IOException("HTTP " + code);
            BufferedReader br = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String l;
            while ((l = br.readLine()) != null) sb.append(l).append('\n');
            br.close();
            return sb.toString();
        } finally {
            c.disconnect();
        }
    }

    private static String enc(String s) {
        try { return URLEncoder.encode(s == null ? "" : s, "UTF-8"); } catch (Exception e) { return ""; }
    }

    static String limpiarTitulo(String t) {
        String s = t.replaceAll("(?i)\\s*[\\(\\[](feat|ft|with|con|prod|remaster|remasterizado|live|en vivo|official|video|audio|explicit)[^\\)\\]]*[\\)\\]]", "");
        s = s.replaceAll("(?i)\\s+-\\s+(remaster|remastered|live|en vivo|radio edit|version|versión|mono|stereo).*$", "");
        return s.trim();
    }

    static String primerArtista(String a) {
        if (a == null) return "";
        String s = a.split("(?i),|&| feat\\.? | ft\\.? | x |;")[0];
        return s.trim().toLowerCase(Locale.ROOT).equals("unknown") ? "" : s.trim();
    }
}
