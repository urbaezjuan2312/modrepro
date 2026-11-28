package com.juan.reproductor;

import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

/**
 * Con el acceso a notificaciones Android deja leer "lo que está sonando". Además
 * se leen SOLO las notificaciones de navegación (Maps, Waze…) para mostrar los
 * giros en el inicio. Nada se guarda ni se envía.
 */
public class NotifListener extends NotificationListenerService {

    @Override
    public void onListenerConnected() {
        try {
            StatusBarNotification[] activas = getActiveNotifications();
            if (activas == null) return;
            for (StatusBarNotification s : activas) {
                if (Navegacion.esNav(s.getPackageName())) Navegacion.publicada(this, s);
            }
        } catch (Exception ignored) {}
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (Navegacion.esNav(sbn.getPackageName())) Navegacion.publicada(this, sbn);
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        if (Navegacion.esNav(sbn.getPackageName())) Navegacion.quitada(sbn);
    }
}
