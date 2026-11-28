package com.juan.reproductor;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.text.InputType;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.format.DateFormat;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity implements Musica.Oyente, Obd.Oyente, Clima.Oyente,
        Letra.Oyente, Navegacion.Oyente {
    private static final Locale ES = new Locale("es");
    private static final int PEDIR_APP = 10;
    private static final int PEDIR_PERMISOS = 11;

    // Botones de abajo: clave, texto, icono
    private static final String[][] BOTONES = {
            {"navegar", "Navegar"}, {"musica", "Música"}, {"radio", "Radio"},
            {"telefono", "Teléfono"}, {"carplay", "CarPlay / AA"}, {"obd", "OBD2"}, {"apps", "Apps"}};
    private static final int[] ICONOS = {
            R.drawable.ic_nav, R.drawable.ic_music, R.drawable.ic_radio, R.drawable.ic_phone,
            R.drawable.ic_mirror, R.drawable.ic_gauge, R.drawable.ic_apps};

    private final Handler h = new Handler(Looper.getMainLooper());
    private Prefs prefs;
    private Musica musica;
    private Obd obd;
    private Clima clima;
    private String botonEligiendo;

    private TextView saludo, hora, fecha, temperatura, climaTxt, fuente, titulo, artista, tiempo, duracion;
    private TextView estadoObd, velocidad, consumo, tituloConsumo, motor, bateria, rpm;
    private ImageView iconoClima, portada, portadaIcono;
    private ImageButton reproducir;
    private ProgressBar progreso;
    private View puntoObd;
    private int ultimoMinuto = -1;
    private Letra letra;
    private View panelLetra, filaCancion, contenidoHora, contenidoNav;
    private TextView btnLetra, letraInfo, letraPrev, letraActual, letraSig;
    private TextView navTitulo, navTexto, navSub, navHora;
    private ImageView navFlecha;
    private MapaView mapa;
    private LocationManager lm;
    private boolean siguiendoGps;
    private final LocationListener oyenteGps = new LocationListener() {
        @Override public void onLocationChanged(Location l) {
            mapa.posicion(l.getLatitude(), l.getLongitude(), l.getBearing(), l.hasBearing() && l.getSpeed() > 1.5f);
        }
        @Override public void onStatusChanged(String p, int st, Bundle b) {}
        @Override public void onProviderEnabled(String p) {}
        @Override public void onProviderDisabled(String p) {}
    };
    /** Ya se activó el canal de audio Bluetooth para la sesión actual. */
    private static boolean canalBtHecho;
    private boolean visible;
    private final Runnable volverInicio = new Runnable() {
        @Override
        public void run() {
            Intent i = new Intent(MainActivity.this, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
            Apps.lanzar(MainActivity.this, i);
        }
    };

    private final Runnable tic = new Runnable() {
        @Override
        public void run() {
            Calendar c = Calendar.getInstance();
            int min = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
            if (min != ultimoMinuto) {
                ultimoMinuto = min;
                pintarHora(c);
                if (c.get(Calendar.MINUTE) % 30 == 0) clima.actualizar(MainActivity.this, false);
            }
            pintarProgreso();
            pintarLetra();
            h.postDelayed(this, 300);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_main);
        prefs = new Prefs(this);
        musica = new Musica(this, this);
        obd = new Obd(prefs, this);
        clima = new Clima(this, prefs);

        saludo = findViewById(R.id.saludo);
        hora = findViewById(R.id.hora);
        fecha = findViewById(R.id.fecha);
        temperatura = findViewById(R.id.temperatura);
        climaTxt = findViewById(R.id.clima);
        iconoClima = findViewById(R.id.icono_clima);
        fuente = findViewById(R.id.fuente);
        titulo = findViewById(R.id.titulo);
        artista = findViewById(R.id.artista);
        tiempo = findViewById(R.id.tiempo);
        duracion = findViewById(R.id.duracion);
        portada = findViewById(R.id.portada);
        portadaIcono = findViewById(R.id.portada_icono);
        progreso = findViewById(R.id.progreso);
        reproducir = findViewById(R.id.reproducir);
        estadoObd = findViewById(R.id.estado_obd);
        puntoObd = findViewById(R.id.punto_obd);
        velocidad = findViewById(R.id.velocidad);
        consumo = findViewById(R.id.consumo);
        tituloConsumo = findViewById(R.id.titulo_consumo);
        motor = findViewById(R.id.motor);
        bateria = findViewById(R.id.bateria);
        rpm = findViewById(R.id.rpm);
        panelLetra = findViewById(R.id.panel_letra);
        filaCancion = findViewById(R.id.fila_cancion);
        btnLetra = findViewById(R.id.btn_letra);
        letraInfo = findViewById(R.id.letra_info);
        letraPrev = findViewById(R.id.letra_prev);
        letraActual = findViewById(R.id.letra_actual);
        letraSig = findViewById(R.id.letra_sig);
        contenidoHora = findViewById(R.id.contenido_hora);
        contenidoNav = findViewById(R.id.contenido_nav);
        navTitulo = findViewById(R.id.nav_titulo);
        navTexto = findViewById(R.id.nav_texto);
        navSub = findViewById(R.id.nav_sub);
        navHora = findViewById(R.id.nav_hora);
        navFlecha = findViewById(R.id.nav_flecha);
        mapa = findViewById(R.id.mapa);
        findViewById(R.id.tarjeta_hora).setClipToOutline(true);
        lm = (LocationManager) getSystemService(LOCATION_SERVICE);
        letra = new Letra(this);
        btnLetra.setOnClickListener(v -> {
            prefs.modoLetra(!prefs.modoLetra());
            aplicarModoLetra();
        });
        findViewById(R.id.tarjeta_hora).setOnClickListener(v -> {
            if (Navegacion.activa) Apps.abrir(this, Navegacion.paquete);
        });
        aplicarModoLetra();

        reproducir.setOnClickListener(v -> {
            if (musica.hay()) musica.playPausa(); else abrirMusica();
        });
        findViewById(R.id.siguiente).setOnClickListener(v -> musica.siguiente());
        findViewById(R.id.anterior).setOnClickListener(v -> musica.anterior());
        findViewById(R.id.tarjeta_musica).setOnClickListener(v -> {
            if (!musica.tienePermiso()) pedirAccesoMusica(); else abrirMusica();
        });
        findViewById(R.id.tarjeta_hora).setOnLongClickListener(v -> { menuAjustes(); return true; });
        findViewById(R.id.fila_clima).setOnClickListener(v -> clima.actualizar(this, true));
        findViewById(R.id.tarjeta_obd).setOnClickListener(v -> pulsar("obd"));
        findViewById(R.id.tarjeta_obd).setOnLongClickListener(v -> { elegirAdaptador(); return true; });

        crearDock();
        primeraVez();
    }

    @Override
    protected void onResume() {
        super.onResume();
        ultimoMinuto = -1;
        visible = true;
        h.post(tic);
        Navegacion.oyente = this;
        musica.iniciar();
        navegacion();
        clima.actualizar(this, false);
        obd.iniciar();
    }

    @Override
    protected void onPause() {
        super.onPause();
        visible = false;
        h.removeCallbacks(tic);
        Navegacion.oyente = null;
        musica.detener();
        obd.detener();
        seguirGps(false);
        puntoObd.setVisibility(View.GONE);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        mapa.cerrar();
    }

    @Override
    public void onTrimMemory(int nivel) {
        super.onTrimMemory(nivel);
        if (nivel >= TRIM_MEMORY_BACKGROUND) mapa.liberar();
    }

    @Override
    public void onBackPressed() {
        // Es la pantalla de inicio: atrás no hace nada.
    }

    // ---------- Hora ----------

    private void pintarHora(Calendar c) {
        boolean h24 = DateFormat.is24HourFormat(this);
        hora.setText(new SimpleDateFormat(h24 ? "H:mm" : "h:mm", ES).format(c.getTime()));
        String f = new SimpleDateFormat("EEEE, d 'de' MMMM", ES).format(c.getTime());
        fecha.setText(f);
        int hh = c.get(Calendar.HOUR_OF_DAY);
        String s = hh < 6 ? "Buenas noches" : hh < 12 ? "Buenos días" : hh < 20 ? "Buenas tardes" : "Buenas noches";
        String n = prefs.nombre();
        saludo.setText(n.isEmpty() ? s : s + ", " + n);
        navHora.setText(hora.getText());
    }

    // ---------- Clima ----------

    @Override
    public void clima(int temp, int codigo) {
        temperatura.setText(temp + "°");
        climaTxt.setText(Clima.descripcion(codigo));
        iconoClima.setImageResource(Clima.icono(codigo));
    }

    @Override
    public void sinClima(String motivo) {
        temperatura.setText("--°");
        climaTxt.setText(motivo);
    }

    // ---------- Música ----------

    @Override
    public void cambio() {
        if (!musica.tienePermiso()) {
            titulo.setText("Ver lo que suena");
            artista.setText("Toca aquí para dar permiso");
            fuente.setText("");
            mostrarPortada(null);
            reproducir.setImageResource(R.drawable.ic_play);
            progreso.setProgress(0);
            tiempo.setText("");
            duracion.setText("");
            return;
        }
        if (!musica.hay()) {
            letra.cancion(null, null, 0);
            titulo.setText("Nada sonando");
            artista.setText("Toca aquí para abrir la música");
            fuente.setText("");
            mostrarPortada(null);
            reproducir.setImageResource(R.drawable.ic_play);
            progreso.setProgress(0);
            tiempo.setText("");
            duracion.setText("");
            return;
        }
        String t = musica.titulo();
        String a = musica.artista();
        titulo.setText(t == null || t.isEmpty() ? "Sin título" : t);
        artista.setText(a == null ? "" : a);
        fuente.setText(Apps.nombreDe(this, musica.paquete()));
        letra.cancion(t, a, musica.duracion());
        mostrarPortada(musica.portada());
        reproducir.setImageResource(musica.sonando() ? R.drawable.ic_pause : R.drawable.ic_play);
        pintarProgreso();
        revisarCanalBt();
    }

    /**
     * Si suena música por Bluetooth, abre un momento la app de música BT de
     * fábrica (es la que pasa el audio a los parlantes) y vuelve al inicio.
     */
    private void revisarCanalBt() {
        boolean bt = Apps.esBluetooth(musica.paquete());
        if (!bt) { canalBtHecho = false; return; }
        if (canalBtHecho || !musica.sonando() || !prefs.autoBt() || !visible) return;
        String destino = destinoMusicaBt();
        if (destino == null) return;
        canalBtHecho = true;
        if (Apps.abrir(this, destino)) h.postDelayed(volverInicio, 1800);
    }

    private String destinoMusicaBt() {
        String d = prefs.boton("musica_bt");
        if (!d.isEmpty()) return d;
        return Apps.buscarMusicaBt(this);
    }

    private void mostrarPortada(Bitmap bm) {
        if (bm == null) {
            portada.setImageDrawable(null);
            portada.setVisibility(View.GONE);
            portadaIcono.setVisibility(View.VISIBLE);
        } else {
            portada.setImageBitmap(bm);
            portada.setVisibility(View.VISIBLE);
            portadaIcono.setVisibility(View.GONE);
        }
    }

    private void pintarProgreso() {
        if (musica == null || !musica.hay()) return;
        long d = musica.duracion();
        long p = musica.posicion();
        if (d > 0) {
            progreso.setProgress((int) (p * 1000 / d));
            tiempo.setText(mmss(p));
            duracion.setText(mmss(d));
        } else {
            progreso.setProgress(0);
            tiempo.setText("");
            duracion.setText("");
        }
    }

    private static String mmss(long ms) {
        long s = ms / 1000;
        return String.format(Locale.US, "%d:%02d", s / 60, s % 60);
    }

    private void abrirMusica() {
        if (musica.hay() && Apps.esBluetooth(musica.paquete()) && Apps.abrir(this, destinoMusicaBt())) return;
        if (musica.hay() && Apps.abrir(this, musica.paquete())) return;
        pulsar("musica");
    }

    private void pedirAccesoMusica() {
        new AlertDialog.Builder(this)
                .setTitle("Ver lo que suena")
                .setMessage("Para mostrar la canción y controlar la música, Android pide que actives "
                        + "\"Inicio Auto\" en Acceso a notificaciones. Solo se usa para la música y para ver los giros de Waze o Maps.")
                .setPositiveButton("Abrir ajustes", (d, w) -> {
                    if (!Apps.lanzar(this, new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")))
                        Apps.lanzar(this, new Intent(Settings.ACTION_SETTINGS));
                })
                .setNegativeButton("Ahora no", null)
                .show();
    }

    // ---------- Letra ----------

    private void aplicarModoLetra() {
        boolean on = prefs.modoLetra();
        panelLetra.setVisibility(on ? View.VISIBLE : View.GONE);
        filaCancion.setVisibility(on ? View.GONE : View.VISIBLE);
        btnLetra.setBackgroundResource(on ? R.drawable.fondo_boton_acento : R.drawable.fondo_boton);
        btnLetra.setTextColor(getColor(on ? R.color.fondo : R.color.texto));
        pintarLetra();
    }

    @Override
    public void letraLista() { pintarLetra(); }

    private void pintarLetra() {
        if (!prefs.modoLetra() || letra == null) return;
        if (musica == null || !musica.hay()) {
            letraInfo.setText("");
            letraPrev.setText("");
            letraActual.setText(musica != null && musica.tienePermiso() ? "Pon una canción para ver la letra" : "Toca aquí para dar permiso");
            letraSig.setText("");
            return;
        }
        String t = musica.titulo(), a = musica.artista();
        letraInfo.setText((t == null ? "" : t) + (a == null || a.isEmpty() ? "" : "  ·  " + a));
        switch (letra.estado) {
            case Letra.BUSCANDO: fijarLetra("", "Buscando letra…", ""); break;
            case Letra.SIN_INTERNET: fijarLetra("", "Sin internet para buscar la letra", ""); break;
            case Letra.NO_HAY:
                fijarLetra("", letra.texto.isEmpty() ? "No encontré la letra de esta canción" : letra.texto, "");
                break;
            case Letra.LISTA: {
                int i = letra.indice(musica.posicion() + 350);
                fijarLetra(linea(i - 1), i < 0 ? "· · ·" : linea(i), linea(i + 1));
                break;
            }
            case Letra.SIN_SINCRONIZAR: {
                // Sin tiempos: se avanza según lo que lleva la canción.
                String[] ls = letra.texto.split("\n");
                List<String> no = new ArrayList<>();
                for (String l : ls) if (!l.trim().isEmpty()) no.add(l.trim());
                long d = musica.duracion();
                int i = d > 0 && !no.isEmpty() ? (int) Math.min(no.size() - 1, musica.posicion() * no.size() / d) : 0;
                fijarLetra(i > 0 ? no.get(i - 1) : "", no.isEmpty() ? "" : no.get(i), i + 1 < no.size() ? no.get(i + 1) : "");
                break;
            }
        }
    }

    private String linea(int i) {
        if (i < 0 || i >= letra.lineas.size()) return "";
        String l = letra.lineas.get(i);
        return l.isEmpty() ? "· · ·" : l;
    }

    private void fijarLetra(String a, String b, String c) {
        if (!a.contentEquals(letraPrev.getText())) letraPrev.setText(a);
        if (!b.contentEquals(letraActual.getText())) letraActual.setText(b);
        if (!c.contentEquals(letraSig.getText())) letraSig.setText(c);
    }

    // ---------- Navegación ----------

    @Override
    public void navegacion() {
        boolean on = Navegacion.activa;
        contenidoNav.setVisibility(on ? View.VISIBLE : View.GONE);
        contenidoHora.setVisibility(on ? View.GONE : View.VISIBLE);
        if (on) {
            navTitulo.setText(Navegacion.titulo);
            navTexto.setText(Navegacion.texto);
            navTexto.setVisibility(Navegacion.texto == null || Navegacion.texto.isEmpty() ? View.GONE : View.VISIBLE);
            String sub = Navegacion.sub;
            navSub.setText(sub == null || sub.isEmpty() ? Apps.nombreDe(this, Navegacion.paquete) : sub);
            navHora.setText(hora.getText());
            if (Navegacion.flecha != null) {
                navFlecha.setImageTintList(null);
                navFlecha.setImageBitmap(Navegacion.flecha);
            } else {
                navFlecha.setImageResource(R.drawable.ic_nav);
                navFlecha.setImageTintList(android.content.res.ColorStateList.valueOf(getColor(R.color.acento)));
            }
        }
        seguirGps(on && visible);
    }

    private void seguirGps(boolean on) {
        if (lm == null || on == siguiendoGps) return;
        if (on) {
            if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) return;
            try {
                Location ult = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER);
                if (ult == null) ult = lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
                if (ult != null) oyenteGps.onLocationChanged(ult);
                if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER))
                    lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 2, oyenteGps);
                if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER))
                    lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 3000, 10, oyenteGps);
                siguiendoGps = true;
            } catch (SecurityException | IllegalArgumentException ignored) {}
        } else {
            lm.removeUpdates(oyenteGps);
            siguiendoGps = false;
        }
    }

    // ---------- OBD2 ----------

    @Override
    public void estado(String texto, boolean conectado) {
        estadoObd.setText(texto);
        estadoObd.setTextColor(getColor(conectado ? R.color.verde : R.color.texto3));
        puntoObd.setVisibility(conectado ? View.VISIBLE : View.GONE);
        if (!conectado) {
            velocidad.setText("--");
            consumo.setText("--");
            motor.setText("--");
            bateria.setText("--");
            rpm.setText("--");
        }
    }

    @Override
    public void datos(Obd.Datos d) {
        velocidad.setText(d.velocidad >= 0 ? String.valueOf(d.velocidad) : "--");
        rpm.setText(d.rpm >= 0 ? String.valueOf(d.rpm) : "--");
        if (d.motor != Integer.MIN_VALUE) valor(motor, String.valueOf(d.motor), "°C"); else motor.setText("--");
        if (d.voltaje > 0) valor(bateria, String.format(ES, "%.1f", d.voltaje), "V"); else bateria.setText("--");
        if (d.litrosHora < 0) {
            consumo.setText("--");
        } else if (d.velocidad > 5) {
            tituloConsumo.setText("Consumo");
            valor(consumo, String.format(ES, "%.1f", d.litrosHora / d.velocidad * 100.0), "L/100");
        } else {
            tituloConsumo.setText("Consumo parado");
            valor(consumo, String.format(ES, "%.1f", d.litrosHora), "L/h");
        }
    }

    private void valor(TextView tv, String numero, String unidad) {
        SpannableString s = new SpannableString(numero + " " + unidad);
        int i = numero.length() + 1;
        s.setSpan(new RelativeSizeSpan(0.58f), i, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        s.setSpan(new ForegroundColorSpan(getColor(R.color.texto3)), i, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        tv.setText(s);
    }

    private void elegirAdaptador() {
        BluetoothAdapter bt = BluetoothAdapter.getDefaultAdapter();
        if (bt == null) { Apps.aviso(this, "Este equipo no tiene Bluetooth"); return; }
        final List<String> nombres = new ArrayList<>();
        final List<String> dirs = new ArrayList<>();
        nombres.add("Buscar solo (nombres con OBD, ELM, Vgate…)");
        dirs.add("");
        try {
            for (BluetoothDevice d : bt.getBondedDevices()) {
                nombres.add((d.getName() == null ? "Sin nombre" : d.getName()) + "  ·  " + d.getAddress());
                dirs.add(d.getAddress());
            }
        } catch (SecurityException ignored) {}
        nombres.add(prefs.obdActivo() ? "Apagar OBD2 en el inicio" : "Encender OBD2 en el inicio");
        dirs.add(null);
        new AlertDialog.Builder(this)
                .setTitle("Adaptador OBD2 (emparejado antes por Bluetooth)")
                .setItems(nombres.toArray(new String[0]), (dlg, w) -> {
                    String dir = dirs.get(w);
                    obd.detener();
                    if (dir == null) prefs.obdActivo(!prefs.obdActivo());
                    else { prefs.obd(dir); prefs.obdActivo(true); }
                    obd.iniciar();
                })
                .show();
    }

    // ---------- Botones de abajo ----------

    private void crearDock() {
        LinearLayout dock = findViewById(R.id.dock);
        float dp = getResources().getDisplayMetrics().density;
        for (int i = 0; i < BOTONES.length; i++) {
            final String clave = BOTONES[i][0];
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setBackgroundResource(i == 0 ? R.drawable.fondo_dock_activo : R.drawable.fondo_dock_item);
            item.setClickable(true);
            item.setContentDescription(BOTONES[i][1]);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, (int) (84 * dp), 1f);
            lp.leftMargin = lp.rightMargin = (int) (4 * dp);
            item.setLayoutParams(lp);

            int color = i == 0 ? getColor(R.color.fondo) : getColor(R.color.texto);
            ImageView ic = new ImageView(this);
            ic.setImageResource(ICONOS[i]);
            ic.setColorFilter(color);
            item.addView(ic, new LinearLayout.LayoutParams((int) (30 * dp), (int) (30 * dp)));

            TextView tv = new TextView(this);
            tv.setText(BOTONES[i][1]);
            tv.setTextColor(color);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            tv.setSingleLine(true);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            tlp.topMargin = (int) (6 * dp);
            item.addView(tv, tlp);

            item.setOnClickListener(v -> pulsar(clave));
            item.setOnLongClickListener(v -> {
                if (clave.equals("apps")) menuAjustes(); else elegirApp(clave, true);
                return true;
            });
            dock.addView(item);
        }
    }

    private void pulsar(String clave) {
        if (clave.equals("apps")) {
            startActivity(new Intent(this, AppsActivity.class));
            return;
        }
        if (Apps.abrir(this, prefs.boton(clave))) return;
        String p = null;
        switch (clave) {
            case "navegar":
                p = Apps.primeraInstalada(this, Apps.NAVEGAR);
                if (p == null && Apps.abrirMapa(this)) return;
                break;
            case "musica":
                if (Apps.abrir(this, destinoMusicaBt())) return;
                p = Apps.primeraInstalada(this, Apps.MUSICA);
                if (p == null) p = Apps.buscarPorPista(this, Apps.PISTAS_MUSICA);
                if (p == null && Apps.abrirMusicaGenerica(this)) return;
                break;
            case "radio":
                p = Apps.buscarPorPista(this, Apps.PISTAS_RADIO);
                break;
            case "telefono":
                p = Apps.buscarPorPista(this, Apps.PISTAS_TELEFONO);
                if (p == null && Apps.abrirMarcador(this)) return;
                break;
            case "carplay":
                p = Apps.primeraInstalada(this, Apps.CARPLAY);
                if (p == null) p = Apps.buscarPorPista(this, Apps.PISTAS_CARPLAY);
                break;
            case "obd":
                p = Apps.primeraInstalada(this, Apps.OBD);
                break;
        }
        if (p != null && Apps.abrir(this, p)) return;
        elegirApp(clave, false);
    }

    private void elegirApp(String clave, boolean cambiar) {
        botonEligiendo = clave;
        String texto = clave.equals("musica_bt") ? "Música Bluetooth" : clave;
        for (String[] b : BOTONES) if (b[0].equals(clave)) texto = b[1];
        if (!cambiar) Apps.aviso(this, "No encontré una app para \"" + texto + "\". Elige cuál abre este botón.");
        Intent i = new Intent(this, AppsActivity.class)
                .putExtra(AppsActivity.EXTRA_ELEGIR, true)
                .putExtra(AppsActivity.EXTRA_TITULO, "¿Qué app abre \"" + texto + "\"?");
        startActivityForResult(i, PEDIR_APP);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == PEDIR_APP && res == RESULT_OK && data != null && botonEligiendo != null) {
            String destino = data.getStringExtra(AppsActivity.RESULTADO);
            prefs.boton(botonEligiendo, destino);
            Apps.aviso(this, "Listo. Mantén pulsado el botón para cambiarlo.");
            Apps.abrir(this, destino);
        }
        botonEligiendo = null;
    }

    // ---------- Ajustes y primera vez ----------

    private void menuAjustes() {
        String[] op = {"Limpieza: acelerar el reproductor", "Cambiar mi nombre", "Permiso para ver lo que suena", "Adaptador OBD2",
                "Música Bluetooth: elegir la app de fábrica",
                prefs.autoBt() ? "Música Bluetooth: no activar el sonido sola" : "Música Bluetooth: activar el sonido sola",
                "Elegir pantalla de inicio (volver a la de fábrica)", "Ajustes de Android"};
        new AlertDialog.Builder(this)
                .setTitle("Inicio Auto")
                .setItems(op, (d, w) -> {
                    switch (w) {
                        case 0: startActivity(new Intent(this, LimpiezaActivity.class)); break;
                        case 1: pedirNombre(); break;
                        case 2: pedirAccesoMusica(); break;
                        case 3: elegirAdaptador(); break;
                        case 4: elegirApp("musica_bt", true); break;
                        case 5:
                            prefs.autoBt(!prefs.autoBt());
                            Apps.aviso(this, prefs.autoBt() ? "Activado" : "Desactivado");
                            break;
                        case 6:
                            if (!Apps.lanzar(this, new Intent(Settings.ACTION_HOME_SETTINGS)))
                                Apps.lanzar(this, new Intent(Settings.ACTION_SETTINGS));
                            break;
                        default: Apps.lanzar(this, new Intent(Settings.ACTION_SETTINGS));
                    }
                })
                .show();
    }

    private void pedirNombre() {
        final EditText et = new EditText(this);
        et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        et.setText(prefs.nombre());
        et.setSingleLine(true);
        FrameLayout marco = new FrameLayout(this);
        int pad = (int) (24 * getResources().getDisplayMetrics().density);
        marco.setPadding(pad, pad / 2, pad, 0);
        marco.addView(et);
        new AlertDialog.Builder(this)
                .setTitle("¿Cómo te llamas?")
                .setView(marco)
                .setPositiveButton("Guardar", (d, w) -> {
                    prefs.nombre(et.getText().toString().trim());
                    ultimoMinuto = -1;
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void primeraVez() {
        if (prefs.pidioPermisos()) return;
        prefs.pidioPermisos(true);
        if (prefs.nombre().isEmpty()) prefs.nombre("Juan");
        if (Build.VERSION.SDK_INT >= 23
                && checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.ACCESS_FINE_LOCATION}, PEDIR_PERMISOS);
        } else if (!musica.tienePermiso()) {
            pedirAccesoMusica();
        }
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] perms, int[] res) {
        super.onRequestPermissionsResult(req, perms, res);
        if (req == PEDIR_PERMISOS) {
            clima.actualizar(this, true);
            if (!musica.tienePermiso()) pedirAccesoMusica();
        }
    }
}
