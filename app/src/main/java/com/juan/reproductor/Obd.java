package com.juan.reproductor;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import android.os.Handler;
import android.os.Looper;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Method;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Lee datos del carro con un adaptador ELM327 Bluetooth (Vgate, OBDLink, etc.).
 * El adaptador tiene que estar emparejado antes en los ajustes de Bluetooth.
 * Solo se conecta mientras la pantalla de inicio está visible, para dejar el
 * adaptador libre a Car Scanner o Torque cuando las abres.
 */
final class Obd {
    interface Oyente {
        void estado(String texto, boolean conectado);
        void datos(Datos d);
    }

    static final class Datos {
        int velocidad = -1;      // km/h
        int rpm = -1;
        int motor = Integer.MIN_VALUE; // °C refrigerante
        double voltaje = -1;     // V
        double litrosHora = -1;  // consumo instantáneo
    }

    private static final UUID SPP = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");
    private static final Pattern NOMBRES = Pattern.compile(
            "(?i).*(obd|elm|vgate|v-link|vlink|icar|konnwei|kw9|obdlink|veepeak|carista|scan).*");

    private final Prefs prefs;
    private final Oyente oyente;
    private final Handler h = new Handler(Looper.getMainLooper());
    private volatile boolean corriendo;
    private volatile BluetoothSocket socket;
    private Thread hilo;
    private double consumoSuave = -1;

    Obd(Prefs p, Oyente o) { prefs = p; oyente = o; }

    void iniciar() {
        if (corriendo || !prefs.obdActivo()) {
            if (!prefs.obdActivo()) avisarEstado("apagado", false);
            return;
        }
        corriendo = true;
        hilo = new Thread(this::bucle, "obd");
        hilo.start();
    }

    void detener() {
        corriendo = false;
        cerrar();
        if (hilo != null) hilo.interrupt();
        hilo = null;
    }

    private void bucle() {
        while (corriendo) {
            BluetoothAdapter bt = BluetoothAdapter.getDefaultAdapter();
            if (bt == null) { avisarEstado("sin Bluetooth", false); return; }
            if (!bt.isEnabled()) { avisarEstado("Bluetooth apagado", false); dormir(10000); continue; }
            BluetoothDevice dev = buscar(bt);
            if (dev == null) { avisarEstado("sin adaptador", false); dormir(20000); continue; }
            avisarEstado("conectando…", false);
            try {
                conectar(bt, dev);
                iniciarElm();
                avisarEstado("conectado", true);
                leer();
            } catch (Exception e) {
                if (corriendo) avisarEstado("reintentando…", false);
            } finally {
                cerrar();
            }
            dormir(8000);
        }
    }

    private BluetoothDevice buscar(BluetoothAdapter bt) {
        String dir = prefs.obd();
        try {
            for (BluetoothDevice d : bt.getBondedDevices()) {
                if (!dir.isEmpty()) {
                    if (dir.equals(d.getAddress())) return d;
                } else if (d.getName() != null && NOMBRES.matcher(d.getName()).matches()) {
                    return d;
                }
            }
        } catch (SecurityException ignored) {}
        return null;
    }

    private void conectar(BluetoothAdapter bt, BluetoothDevice dev) throws IOException {
        bt.cancelDiscovery();
        BluetoothSocket s;
        try {
            s = dev.createRfcommSocketToServiceRecord(SPP);
            socket = s;
            s.connect();
        } catch (IOException e1) {
            cerrar();
            try {
                s = dev.createInsecureRfcommSocketToServiceRecord(SPP);
                socket = s;
                s.connect();
            } catch (IOException e2) {
                cerrar();
                // Algunos clones solo funcionan por el canal 1 directo.
                try {
                    Method m = dev.getClass().getMethod("createRfcommSocket", int.class);
                    s = (BluetoothSocket) m.invoke(dev, 1);
                    socket = s;
                    s.connect();
                } catch (Exception e3) {
                    throw new IOException("no conecta", e3);
                }
            }
        }
    }

    private void iniciarElm() throws IOException {
        comando("ATZ", 3000);
        dormir(800);
        for (String c : new String[]{"ATE0", "ATL0", "ATS0", "ATH0", "ATAT1", "ATSP0"}) comando(c, 2000);
        // La primera consulta busca el protocolo del carro y puede tardar.
        comando("0100", 12000);
    }

    private void leer() throws IOException {
        Datos d = new Datos();
        int vuelta = 0;
        boolean sinMaf = false;
        while (corriendo) {
            Integer v = pid("010D", 1, 4000);
            if (v != null) d.velocidad = v;
            Integer r = pid("010C", 2, 4000);
            if (r != null) d.rpm = r / 4;
            if (!sinMaf) {
                Integer maf = pid("0110", 2, 4000);
                if (maf != null) {
                    double gs = maf / 100.0;
                    // gasolina: 14,7 g aire por g de combustible, 745 g por litro
                    double lh = gs * 3600.0 / (14.7 * 745.0);
                    consumoSuave = consumoSuave < 0 ? lh : consumoSuave * 0.7 + lh * 0.3;
                    d.litrosHora = consumoSuave;
                } else {
                    sinMaf = true;
                }
            }
            if (vuelta % 5 == 0) {
                Integer t = pid("0105", 1, 4000);
                if (t != null) d.motor = t - 40;
                String rv = comando("ATRV", 2000);
                try {
                    d.voltaje = Double.parseDouble(rv.replaceAll("[^0-9.]", ""));
                } catch (NumberFormatException ignored) {}
            }
            vuelta++;
            final Datos copia = copiar(d);
            h.post(() -> { if (corriendo) oyente.datos(copia); });
            dormir(400);
        }
    }

    private static Datos copiar(Datos d) {
        Datos c = new Datos();
        c.velocidad = d.velocidad; c.rpm = d.rpm; c.motor = d.motor;
        c.voltaje = d.voltaje; c.litrosHora = d.litrosHora;
        return c;
    }

    /** Envía un PID de modo 01 y devuelve los bytes de datos como número. */
    private Integer pid(String cmd, int bytes, int espera) throws IOException {
        String r = comando(cmd, espera).replace(" ", "").toUpperCase(Locale.ROOT);
        String cab = "41" + cmd.substring(2);
        int i = r.indexOf(cab);
        if (i < 0) return null;
        int ini = i + cab.length();
        if (r.length() < ini + bytes * 2) return null;
        try {
            return Integer.parseInt(r.substring(ini, ini + bytes * 2), 16);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String comando(String cmd, int espera) throws IOException {
        BluetoothSocket s = socket;
        if (s == null) throw new IOException("cerrado");
        OutputStream out = s.getOutputStream();
        InputStream in = s.getInputStream();
        while (in.available() > 0) in.read();
        out.write((cmd + "\r").getBytes("US-ASCII"));
        out.flush();
        StringBuilder sb = new StringBuilder();
        long fin = System.currentTimeMillis() + espera;
        while (System.currentTimeMillis() < fin) {
            if (in.available() > 0) {
                int c = in.read();
                if (c < 0) throw new IOException("fin");
                if (c == '>') return sb.toString().trim();
                sb.append((char) c);
            } else {
                dormir(15);
            }
            if (!corriendo) throw new IOException("detenido");
        }
        return sb.toString().trim();
    }

    private void cerrar() {
        BluetoothSocket s = socket;
        socket = null;
        if (s != null) try { s.close(); } catch (IOException ignored) {}
    }

    private void avisarEstado(final String t, final boolean ok) {
        h.post(() -> oyente.estado(t, ok));
    }

    private static void dormir(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException ignored) {}
    }
}
