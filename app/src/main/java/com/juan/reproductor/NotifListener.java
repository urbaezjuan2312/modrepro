package com.juan.reproductor;

import android.service.notification.NotificationListenerService;

/**
 * Servicio vacío: Android solo deja leer "lo que está sonando" (sesiones
 * multimedia de Spotify, YouTube Music, la radio, etc.) a las apps que tienen
 * acceso a las notificaciones. No leemos ni guardamos notificaciones.
 */
public class NotifListener extends NotificationListenerService {
}
