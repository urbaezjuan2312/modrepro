package com.juan.reproductor;

import android.content.ComponentName;
import android.content.Context;
import android.graphics.Bitmap;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;

import java.util.List;

/**
 * Lee lo que está sonando en cualquier app (Spotify, YouTube Music, música
 * Bluetooth, radio de fábrica si publica su sesión) y la controla.
 */
final class Musica {
    interface Oyente { void cambio(); }

    private final Context ctx;
    private final Oyente oyente;
    private final Handler h = new Handler(Looper.getMainLooper());
    private MediaSessionManager msm;
    private MediaController actual;
    private boolean activo;

    private final MediaController.Callback cb = new MediaController.Callback() {
        @Override public void onPlaybackStateChanged(PlaybackState s) { elegir(); }
        @Override public void onMetadataChanged(MediaMetadata m) { oyente.cambio(); }
        @Override public void onSessionDestroyed() { elegir(); }
    };

    private final MediaSessionManager.OnActiveSessionsChangedListener cambioSesiones =
            new MediaSessionManager.OnActiveSessionsChangedListener() {
                @Override public void onActiveSessionsChanged(List<MediaController> l) { elegir(); }
            };

    Musica(Context c, Oyente o) {
        ctx = c.getApplicationContext();
        oyente = o;
        msm = (MediaSessionManager) ctx.getSystemService(Context.MEDIA_SESSION_SERVICE);
    }

    boolean tienePermiso() {
        String s = Settings.Secure.getString(ctx.getContentResolver(), "enabled_notification_listeners");
        return s != null && s.contains(ctx.getPackageName());
    }

    void iniciar() {
        if (activo || msm == null || !tienePermiso()) { oyente.cambio(); return; }
        try {
            msm.addOnActiveSessionsChangedListener(cambioSesiones, componente(), h);
            activo = true;
        } catch (SecurityException e) {
            activo = false;
        }
        elegir();
    }

    void detener() {
        if (activo && msm != null) {
            try { msm.removeOnActiveSessionsChangedListener(cambioSesiones); } catch (Exception ignored) {}
        }
        activo = false;
        cambiarA(null);
    }

    private ComponentName componente() {
        return new ComponentName(ctx, NotifListener.class);
    }

    /** Prefiere la sesión que está sonando; si no, la más reciente. */
    private void elegir() {
        MediaController mejor = null;
        if (activo) {
            try {
                List<MediaController> l = msm.getActiveSessions(componente());
                for (MediaController m : l) {
                    PlaybackState s = m.getPlaybackState();
                    if (s != null && s.getState() == PlaybackState.STATE_PLAYING) { mejor = m; break; }
                }
                if (mejor == null && !l.isEmpty()) mejor = l.get(0);
            } catch (SecurityException e) {
                mejor = null;
            }
        }
        cambiarA(mejor);
    }

    private void cambiarA(MediaController m) {
        boolean igual = actual != null && m != null
                && actual.getSessionToken().equals(m.getSessionToken());
        if (!igual) {
            if (actual != null) actual.unregisterCallback(cb);
            actual = m;
            if (actual != null) actual.registerCallback(cb, h);
        }
        oyente.cambio();
    }

    boolean hay() { return actual != null; }

    String paquete() { return actual == null ? null : actual.getPackageName(); }

    boolean sonando() {
        PlaybackState s = actual == null ? null : actual.getPlaybackState();
        return s != null && (s.getState() == PlaybackState.STATE_PLAYING
                || s.getState() == PlaybackState.STATE_BUFFERING);
    }

    String titulo() { return texto(MediaMetadata.METADATA_KEY_TITLE, MediaMetadata.METADATA_KEY_DISPLAY_TITLE); }

    String artista() { return texto(MediaMetadata.METADATA_KEY_ARTIST, MediaMetadata.METADATA_KEY_ALBUM_ARTIST); }

    private String texto(String a, String b) {
        MediaMetadata md = actual == null ? null : actual.getMetadata();
        if (md == null) return null;
        CharSequence t = md.getText(a);
        if (t == null || t.length() == 0) t = md.getText(b);
        return t == null ? null : t.toString();
    }

    Bitmap portada() {
        MediaMetadata md = actual == null ? null : actual.getMetadata();
        if (md == null) return null;
        Bitmap bm = md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
        if (bm == null) bm = md.getBitmap(MediaMetadata.METADATA_KEY_ART);
        if (bm == null) bm = md.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
        return bm;
    }

    long duracion() {
        MediaMetadata md = actual == null ? null : actual.getMetadata();
        return md == null ? 0 : md.getLong(MediaMetadata.METADATA_KEY_DURATION);
    }

    long posicion() {
        PlaybackState s = actual == null ? null : actual.getPlaybackState();
        if (s == null) return 0;
        long pos = s.getPosition();
        if (s.getState() == PlaybackState.STATE_PLAYING && s.getLastPositionUpdateTime() > 0) {
            pos += (long) ((SystemClock.elapsedRealtime() - s.getLastPositionUpdateTime()) * s.getPlaybackSpeed());
        }
        long d = duracion();
        if (d > 0 && pos > d) pos = d;
        return Math.max(0, pos);
    }

    void playPausa() {
        if (actual == null) return;
        if (sonando()) actual.getTransportControls().pause();
        else actual.getTransportControls().play();
    }

    void siguiente() { if (actual != null) actual.getTransportControls().skipToNext(); }

    void anterior() { if (actual != null) actual.getTransportControls().skipToPrevious(); }
}
