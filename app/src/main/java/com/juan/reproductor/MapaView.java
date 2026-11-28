package com.juan.reproductor;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.util.LruCache;
import android.view.View;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Mapa pequeño y ligero con teselas de OpenStreetMap, centrado en el carro.
 * Guarda las teselas en disco para gastar pocos datos y poca RAM.
 */
public class MapaView extends View {
    private static final int TAM = 256;
    private static final String AGENTE = "InicioAuto/1.3 (https://github.com/urbaezjuan2312/modrepro)";

    private int zoom = 16;
    private double lat, lon;
    private float rumbo;
    private boolean tienePos;

    private final LruCache<String, Bitmap> cache = new LruCache<String, Bitmap>(5 * 1024 * 1024) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
    };
    private final Set<String> pidiendo = Collections.synchronizedSet(new HashSet<String>());
    private final ExecutorService hilos = Executors.newFixedThreadPool(2);
    private final File carpeta;
    private final Paint pTesela = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint pFondo = new Paint();
    private final Paint pTexto = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pPunto = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pBorde = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path flecha = new Path();

    public MapaView(Context c) { this(c, null); }

    public MapaView(Context c, AttributeSet a) {
        super(c, a);
        carpeta = new File(c.getCacheDir(), "mapa");
        //noinspection ResultOfMethodCallIgnored
        carpeta.mkdirs();
        // Mapa oscuro: se invierten los colores y se apagan un poco.
        ColorMatrix inv = new ColorMatrix(new float[]{
                -1, 0, 0, 0, 255,
                0, -1, 0, 0, 255,
                0, 0, -1, 0, 255,
                0, 0, 0, 1, 0});
        ColorMatrix sat = new ColorMatrix();
        sat.setSaturation(0.35f);
        ColorMatrix brillo = new ColorMatrix(new float[]{
                0.85f, 0, 0, 0, 4,
                0, 0.88f, 0, 0, 8,
                0, 0, 0.95f, 0, 18,
                0, 0, 0, 1, 0});
        inv.postConcat(sat);
        inv.postConcat(brillo);
        pTesela.setColorFilter(new ColorMatrixColorFilter(inv));
        pFondo.setColor(Color.rgb(0x1A, 0x1F, 0x27));
        pTexto.setColor(Color.rgb(0xA7, 0xB0, 0xBE));
        pTexto.setTextSize(18 * getResources().getDisplayMetrics().scaledDensity);
        pTexto.setTextAlign(Paint.Align.CENTER);
        pPunto.setColor(Color.rgb(0x5B, 0x9B, 0xFF));
        pBorde.setColor(Color.WHITE);
        float d = getResources().getDisplayMetrics().density;
        flecha.moveTo(0, -16 * d);
        flecha.lineTo(11 * d, 12 * d);
        flecha.lineTo(0, 6 * d);
        flecha.lineTo(-11 * d, 12 * d);
        flecha.close();
    }

    void posicion(double la, double lo, float r, boolean conRumbo) {
        lat = la;
        lon = lo;
        if (conRumbo) rumbo = r;
        tienePos = true;
        invalidate();
    }

    void cerrar() {
        hilos.shutdownNow();
        cache.evictAll();
    }

    void liberar() { cache.evictAll(); }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        c.drawRect(0, 0, w, h, pFondo);
        if (!tienePos) {
            c.drawText("Buscando GPS…", w / 2f, h / 2f, pTexto);
            return;
        }
        double n = Math.pow(2, zoom);
        double px = (lon + 180.0) / 360.0 * n * TAM;
        double lr = Math.toRadians(lat);
        double py = (1 - Math.log(Math.tan(lr) + 1 / Math.cos(lr)) / Math.PI) / 2 * n * TAM;
        // El carro un poco abajo para ver más camino por delante.
        float cx = w / 2f, cy = h * 0.62f;
        double x0 = px - cx, y0 = py - cy;
        int tx0 = (int) Math.floor(x0 / TAM), ty0 = (int) Math.floor(y0 / TAM);
        int tx1 = (int) Math.floor((x0 + w) / TAM), ty1 = (int) Math.floor((y0 + h) / TAM);
        int max = (int) n;
        for (int tx = tx0; tx <= tx1; tx++) {
            for (int ty = ty0; ty <= ty1; ty++) {
                if (ty < 0 || ty >= max) continue;
                int x = ((tx % max) + max) % max;
                Bitmap b = tesela(zoom, x, ty);
                if (b != null) {
                    c.drawBitmap(b, (float) (tx * TAM - x0), (float) (ty * TAM - y0), pTesela);
                }
            }
        }
        float d = getResources().getDisplayMetrics().density;
        c.drawCircle(cx, cy, 22 * d, pBorde);
        c.drawCircle(cx, cy, 19 * d, pPunto);
        c.save();
        c.translate(cx, cy);
        c.rotate(rumbo);
        c.scale(0.7f, 0.7f);
        c.drawPath(flecha, pBorde);
        c.restore();
    }

    private Bitmap tesela(final int z, final int x, final int y) {
        final String k = z + "_" + x + "_" + y;
        Bitmap b = cache.get(k);
        if (b != null || pidiendo.contains(k) || hilos.isShutdown()) return b;
        pidiendo.add(k);
        try {
            hilos.execute(() -> {
                try {
                    File f = new File(carpeta, k + ".png");
                    if (!f.exists()) descargar(z, x, y, f);
                    BitmapFactory.Options o = new BitmapFactory.Options();
                    o.inPreferredConfig = Bitmap.Config.RGB_565;
                    Bitmap bm = f.exists() ? BitmapFactory.decodeFile(f.getPath(), o) : null;
                    if (bm != null) {
                        cache.put(k, bm);
                        postInvalidate();
                    }
                } catch (Exception ignored) {
                } finally {
                    pidiendo.remove(k);
                }
            });
        } catch (Exception e) {
            pidiendo.remove(k);
        }
        return null;
    }

    private void descargar(int z, int x, int y, File destino) throws Exception {
        HttpURLConnection con = (HttpURLConnection) new URL(
                "https://tile.openstreetmap.org/" + z + "/" + x + "/" + y + ".png").openConnection();
        con.setConnectTimeout(8000);
        con.setReadTimeout(10000);
        con.setRequestProperty("User-Agent", AGENTE);
        try {
            if (con.getResponseCode() != 200) return;
            File tmp = new File(destino.getPath() + ".tmp");
            InputStream in = con.getInputStream();
            OutputStream out = new FileOutputStream(tmp);
            byte[] buf = new byte[8192];
            int r;
            while ((r = in.read(buf)) > 0) out.write(buf, 0, r);
            out.close();
            in.close();
            //noinspection ResultOfMethodCallIgnored
            tmp.renameTo(destino);
        } finally {
            con.disconnect();
        }
        limpiarDisco();
    }

    /** Mantiene la caché del mapa por debajo de ~40 MB. */
    private void limpiarDisco() {
        File[] fs = carpeta.listFiles();
        if (fs == null || fs.length < 1500) return;
        java.util.Arrays.sort(fs, (a, b) -> Long.compare(a.lastModified(), b.lastModified()));
        for (int i = 0; i < fs.length - 1000; i++) {
            //noinspection ResultOfMethodCallIgnored
            fs[i].delete();
        }
    }
}
