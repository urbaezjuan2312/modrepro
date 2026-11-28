package com.juan.reproductor;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Muestra qué apps sobran en el reproductor y lleva al botón "Desactivar" de
 * cada una. Nunca toca nada por sí sola: Android solo deja desactivar apps
 * desde sus ajustes, y así siempre se puede volver a activar.
 */
public class LimpiezaActivity extends Activity {

    private static final int QUITAR = 0, DECIDES = 1, NO_TOCAR = 2;

    /** Apps que casi nunca hacen falta en un reproductor de carro. */
    private static final Map<String, String> SOBRAN = new HashMap<>();
    static {
        String[][] l = {
                {"com.android.chrome", "Navegador pesado; consume mucha RAM"},
                {"com.android.browser", "Navegador"},
                {"com.google.android.youtube", "YouTube; mejor desde el teléfono"},
                {"com.google.android.apps.youtube.kids", "YouTube Kids"},
                {"com.google.android.gm", "Gmail; sincroniza por detrás"},
                {"com.android.email", "Correo"},
                {"com.google.android.videos", "Google TV / Play Películas"},
                {"com.google.android.apps.photos", "Google Fotos; sincroniza por detrás"},
                {"com.google.android.music", "Play Música (ya no existe)"},
                {"com.google.android.apps.docs", "Google Drive"},
                {"com.google.android.apps.docs.editors.docs", "Documentos"},
                {"com.google.android.apps.docs.editors.sheets", "Hojas de cálculo"},
                {"com.google.android.apps.tachyon", "Google Meet / Duo"},
                {"com.google.android.talk", "Hangouts"},
                {"com.google.android.apps.books", "Play Libros"},
                {"com.google.android.apps.magazines", "Google Noticias"},
                {"com.google.android.apps.wellbeing", "Bienestar digital; corre por detrás"},
                {"com.google.android.calendar", "Calendario"},
                {"com.android.calendar", "Calendario"},
                {"com.google.android.feedback", "Envío de comentarios"},
                {"com.google.android.printservice.recommendation", "Impresión"},
                {"com.android.printspooler", "Impresión"},
                {"com.android.bips", "Impresión"},
                {"com.android.wallpaper.livepicker", "Fondos animados"},
                {"com.android.dreams.basic", "Salvapantallas"},
                {"com.android.dreams.phototable", "Salvapantallas"},
                {"com.android.egg", "Juego oculto de Android"},
                {"com.google.android.marvin.talkback", "Lector de pantalla"},
                {"com.android.soundrecorder", "Grabadora"},
                {"com.android.stk", "Menú de la SIM"},
                {"com.facebook.katana", "Facebook"},
                {"com.facebook.appmanager", "Instalador de Facebook"},
                {"com.facebook.services", "Servicios de Facebook"},
                {"com.facebook.system", "Instalador de Facebook"},
                {"com.netflix.mediaclient", "Netflix"},
                {"com.google.android.apps.messaging", "Mensajes"},
        };
        for (String[] p : l) SOBRAN.put(p[0], p[1]);
    }

    /** Apps pesadas que quizá uses: tú decides. */
    private static final Map<String, String> PESADAS = new HashMap<>();
    static {
        PESADAS.put("com.google.android.googlequicksearchbox", "App de Google; pesada. Quítala si no usas \"Ok Google\"");
        PESADAS.put("com.google.android.apps.maps", "Google Maps; pesado. Quítalo si navegas con el teléfono o Organic Maps");
        PESADAS.put("com.waze", "Waze; pesado");
        PESADAS.put("com.google.android.apps.youtube.music", "YouTube Music; quítalo si usas Spotify");
        PESADAS.put("com.spotify.music", "Spotify");
        PESADAS.put("com.google.android.apps.googleassistant", "Asistente de Google");
    }

    /** Pistas de apps del carro o del sistema que NO se tocan. */
    private static final String[] PROTEGIDAS = {
            "radio", ".fm", "tuner", "bluetooth", ".bt", "bt.", "btphone", "mcu", "canbus", ".can.",
            "carservice", "car.", ".car", "setting", "launcher", "systemui", "inputmethod",
            "keyboard", "latin", "camera", "avm", "dvr", "reverse", "backcar", "packageinstaller",
            "webview", "providers", "com.google.android.gms", "com.android.vending",
            "gsf", "mediatek", "mtk", "telephony", "shell", "framework", "ext.services",
            "ext.shared", "permissioncontroller", "documentsui", "externalstorage", "media",
            "audio", "music", "video", "player", "steer", "swc", "key", "ecar", "zlink",
            "autokit", "carlink", "carplay", "phonelink", "mirror", "navi", "gps", "update",
            "ota", "server", "service", "nwd", "syu", "fyt", "microntek", "hct", "ts.", "tw.",
            "wifi", "location", "certinstaller", "defcontainer", "keychain", "proxyhandler",
            "sharedstorage", "statementservice", "storagemanager", "wallpaperbackup", "backup",
            "managedprovisioning", "dialer", "contacts", "phone", "server.telecom", "nfc",
            "htmlviewer", "calculator", "deskclock", "gallery", "filemanager", "fileexplorer",
            "explorer", "file"};

    private static final class App {
        String nombre, paquete, motivo;
        int tipo;
        boolean sistema;
        Drawable icono;
    }

    private final List<App> apps = new ArrayList<>();
    private Adaptador adaptador;
    private TextView ram, resumen;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_limpieza);
        ram = findViewById(R.id.ram);
        resumen = findViewById(R.id.resumen);
        findViewById(R.id.volver).setOnClickListener(v -> finish());
        findViewById(R.id.liberar).setOnClickListener(v -> liberar());
        findViewById(R.id.animaciones).setOnClickListener(v -> animaciones());
        ListView lista = findViewById(R.id.lista);
        adaptador = new Adaptador();
        lista.setAdapter(adaptador);
    }

    @Override
    protected void onResume() {
        super.onResume();
        pintarRam();
        cargar();
    }

    private long ramLibre() {
        ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(mi);
        return mi.availMem;
    }

    private void pintarRam() {
        ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(mi);
        ram.setText(String.format(Locale.US, "RAM libre: %d MB de %d MB",
                mi.availMem / 1048576, mi.totalMem / 1048576));
    }

    private static int clasificar(String p, boolean sistema, StringBuilder motivo) {
        String m = SOBRAN.get(p);
        if (m != null) { motivo.append(m); return QUITAR; }
        m = PESADAS.get(p);
        if (m != null) { motivo.append(m); return DECIDES; }
        String q = p.toLowerCase(Locale.ROOT);
        if (q.contains("game") || q.contains("juego") || q.contains("demo")) {
            motivo.append("Juego o demo");
            return QUITAR;
        }
        if (q.equals("android")) { motivo.append("Sistema"); return NO_TOCAR; }
        for (String s : PROTEGIDAS) {
            if (q.contains(s)) { motivo.append("Del carro o del sistema: no tocar"); return NO_TOCAR; }
        }
        if (sistema) { motivo.append("Del sistema: solo si sabes qué es"); return NO_TOCAR; }
        motivo.append("Instalada por ti");
        return DECIDES;
    }

    private void cargar() {
        new Thread(() -> {
            PackageManager pm = getPackageManager();
            List<ApplicationInfo> todas = pm.getInstalledApplications(0);
            final List<App> nuevas = new ArrayList<>();
            int quitar = 0;
            for (ApplicationInfo ai : todas) {
                if (!ai.enabled) continue;
                if (ai.packageName.equals(getPackageName())) continue;
                App a = new App();
                a.paquete = ai.packageName;
                a.sistema = (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
                StringBuilder mot = new StringBuilder();
                a.tipo = clasificar(a.paquete, a.sistema, mot);
                // Las apps del sistema sin icono y sin interés no se muestran.
                if (a.tipo == NO_TOCAR && pm.getLaunchIntentForPackage(a.paquete) == null) continue;
                a.motivo = mot.toString();
                a.nombre = pm.getApplicationLabel(ai).toString();
                a.icono = pm.getApplicationIcon(ai);
                if (a.tipo == QUITAR) quitar++;
                nuevas.add(a);
            }
            final Collator col = Collator.getInstance();
            Collections.sort(nuevas, (x, y) -> x.tipo != y.tipo ? x.tipo - y.tipo : col.compare(x.nombre, y.nombre));
            final int n = quitar;
            runOnUiThread(() -> {
                apps.clear();
                apps.addAll(nuevas);
                adaptador.notifyDataSetChanged();
                resumen.setText(n == 0
                        ? "No queda nada recomendado para quitar. ¡Bien!"
                        : n + " apps que sobran. Toca \"Desactivar\" y en la siguiente pantalla pulsa DESACTIVAR (o DESINSTALAR). Se pueden volver a activar cuando quieras.");
            });
        }).start();
    }

    private void accion(App a) {
        if (!a.sistema) {
            Intent i = new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + a.paquete));
            if (Apps.lanzar(this, i)) return;
        }
        if (a.tipo == NO_TOCAR) {
            new AlertDialog.Builder(this)
                    .setTitle("Mejor no tocarla")
                    .setMessage(a.nombre + " parece del carro o del sistema. Si la desactivas puedes perder la radio, "
                            + "el Bluetooth, la cámara o los botones del volante. ¿Abrir sus ajustes igual?")
                    .setPositiveButton("Abrir igual", (d, w) -> abrirAjustes(a.paquete))
                    .setNegativeButton("Cancelar", null)
                    .show();
            return;
        }
        abrirAjustes(a.paquete);
    }

    private void abrirAjustes(String paquete) {
        Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + paquete));
        Apps.lanzar(this, i);
    }

    private void liberar() {
        long antes = ramLibre();
        ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
        PackageManager pm = getPackageManager();
        for (ApplicationInfo ai : pm.getInstalledApplications(0)) {
            if (ai.packageName.equals(getPackageName())) continue;
            StringBuilder sb = new StringBuilder();
            boolean sistema = (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            // Solo se cierran las que no son del carro.
            if (clasificar(ai.packageName, sistema, sb) == NO_TOCAR) continue;
            try { am.killBackgroundProcesses(ai.packageName); } catch (Exception ignored) {}
        }
        ram.postDelayed(() -> {
            long ganado = Math.max(0, ramLibre() - antes) / 1048576;
            pintarRam();
            Apps.aviso(this, ganado > 0 ? "Liberados " + ganado + " MB" : "Ya estaba todo cerrado");
        }, 1500);
    }

    private void animaciones() {
        new AlertDialog.Builder(this)
                .setTitle("Quitar animaciones")
                .setMessage("En la siguiente pantalla busca y pon en \"Animación desactivada\" (o 0,5x):\n\n"
                        + "• Escala de animación de ventana\n• Escala de animación de transición\n• Escala de duración del animador\n\n"
                        + "Si no se abre, primero activa las Opciones de desarrollador: Ajustes > Acerca de > toca 7 veces \"Número de compilación\".")
                .setPositiveButton("Abrir", (d, w) -> {
                    if (!Apps.lanzar(this, new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)))
                        Apps.lanzar(this, new Intent(Settings.ACTION_DEVICE_INFO_SETTINGS));
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private final class Adaptador extends BaseAdapter {
        @Override public int getCount() { return apps.size(); }
        @Override public Object getItem(int p) { return apps.get(p); }
        @Override public long getItemId(int p) { return p; }

        @Override
        public View getView(int pos, View v, ViewGroup padre) {
            if (v == null) v = LayoutInflater.from(LimpiezaActivity.this).inflate(R.layout.item_limpieza, padre, false);
            final App a = apps.get(pos);
            ((ImageView) v.findViewById(R.id.icono)).setImageDrawable(a.icono);
            ((TextView) v.findViewById(R.id.nombre)).setText(a.nombre);
            ((TextView) v.findViewById(R.id.motivo)).setText(a.motivo);
            TextView et = v.findViewById(R.id.etiqueta);
            Button bt = v.findViewById(R.id.accion);
            if (a.tipo == QUITAR) {
                et.setText("Sobra");
                et.setTextColor(getColor(R.color.rojo));
                bt.setBackgroundResource(R.drawable.fondo_boton_acento);
                bt.setTextColor(getColor(R.color.fondo));
            } else if (a.tipo == DECIDES) {
                et.setText("Tú decides");
                et.setTextColor(getColor(R.color.ambar));
                bt.setBackgroundResource(R.drawable.fondo_boton);
                bt.setTextColor(getColor(R.color.texto));
            } else {
                et.setText("No tocar");
                et.setTextColor(getColor(R.color.verde));
                bt.setBackgroundResource(R.drawable.fondo_boton);
                bt.setTextColor(getColor(R.color.texto3));
            }
            bt.setText(a.sistema ? "Desactivar" : "Desinstalar");
            bt.setOnClickListener(x -> accion(a));
            return v;
        }
    }
}
