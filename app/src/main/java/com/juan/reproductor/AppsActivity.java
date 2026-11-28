package com.juan.reproductor;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.TextView;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Cajón con todas las apps. Si se abre con EXTRA_ELEGIR, sirve para escoger
 * qué app abre un botón de abajo y devuelve "paquete/actividad".
 */
public class AppsActivity extends Activity {
    static final String EXTRA_ELEGIR = "elegir";
    static final String EXTRA_TITULO = "titulo";
    static final String RESULTADO = "destino";

    private static final class App {
        String nombre, paquete, actividad;
        Drawable icono;
    }

    private final List<App> apps = new ArrayList<>();
    private Adaptador adaptador;
    private boolean elegir;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_apps);
        elegir = getIntent().getBooleanExtra(EXTRA_ELEGIR, false);
        String titulo = getIntent().getStringExtra(EXTRA_TITULO);
        if (titulo != null) ((TextView) findViewById(R.id.titulo_apps)).setText(titulo);

        findViewById(R.id.volver).setOnClickListener(v -> finish());
        View ajustes = findViewById(R.id.ajustes);
        if (elegir) {
            ajustes.setVisibility(View.GONE);
        } else {
            ajustes.setOnClickListener(v -> {
                Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName()));
                Apps.lanzar(this, i);
            });
        }

        GridView rejilla = findViewById(R.id.rejilla);
        adaptador = new Adaptador();
        rejilla.setAdapter(adaptador);
        rejilla.setOnItemClickListener((AdapterView<?> p, View v, int pos, long id) -> {
            App a = apps.get(pos);
            String destino = a.paquete + "/" + a.actividad;
            if (elegir) {
                setResult(RESULT_OK, new Intent().putExtra(RESULTADO, destino));
                finish();
            } else {
                Apps.abrir(this, destino);
            }
        });
        rejilla.setOnItemLongClickListener((p, v, pos, id) -> {
            if (elegir) return false;
            Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + apps.get(pos).paquete));
            Apps.lanzar(this, i);
            return true;
        });
        cargar();
    }

    private void cargar() {
        new Thread(() -> {
            PackageManager pm = getPackageManager();
            Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> lista = pm.queryIntentActivities(i, 0);
            final List<App> nuevas = new ArrayList<>();
            for (ResolveInfo r : lista) {
                if (r.activityInfo.packageName.equals(getPackageName())) continue;
                App a = new App();
                a.nombre = r.loadLabel(pm).toString();
                a.paquete = r.activityInfo.packageName;
                a.actividad = r.activityInfo.name;
                a.icono = r.loadIcon(pm);
                nuevas.add(a);
            }
            final Collator col = Collator.getInstance();
            Collections.sort(nuevas, new Comparator<App>() {
                @Override
                public int compare(App x, App y) { return col.compare(x.nombre, y.nombre); }
            });
            runOnUiThread(() -> {
                apps.clear();
                apps.addAll(nuevas);
                adaptador.notifyDataSetChanged();
            });
        }).start();
    }

    private final class Adaptador extends BaseAdapter {
        @Override public int getCount() { return apps.size(); }
        @Override public Object getItem(int p) { return apps.get(p); }
        @Override public long getItemId(int p) { return p; }

        @Override
        public View getView(int pos, View v, ViewGroup padre) {
            if (v == null) v = LayoutInflater.from(AppsActivity.this).inflate(R.layout.item_app, padre, false);
            App a = apps.get(pos);
            ((ImageView) v.findViewById(R.id.icono)).setImageDrawable(a.icono);
            ((TextView) v.findViewById(R.id.nombre)).setText(a.nombre);
            return v;
        }
    }
}
