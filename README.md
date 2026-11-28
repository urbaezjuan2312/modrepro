# Inicio Auto

Pantalla de inicio (launcher) ligera para el reproductor Android del carro
(MediaTek MT8163, 1 GB de RAM, 1280x720, Android 9). No necesita root.

## Qué trae

- Hora, fecha, saludo y clima (Open-Meteo, sin cuenta).
- Lo que suena en cualquier app (Spotify, YouTube Music, música Bluetooth…), con portada y botones grandes.
- Datos del carro por OBD2 con un adaptador ELM327 Bluetooth: velocidad, consumo, temperatura del motor, batería y RPM.
- Botones grandes: Navegar, Música, Radio, Teléfono, CarPlay/Android Auto, OBD2 y Apps.
- **Letra sincronizada** de lo que suena (LRCLIB), con el botón "Letra" de la tarjeta de música.
- **Navegación en el inicio:** al navegar con Waze o Google Maps en el reproductor, la tarjeta de la hora muestra un mapa oscuro (OpenStreetMap) con el próximo giro y la llegada. Toca la tarjeta para volver al mapa de la app.
- Cajón con todas las apps.
- **Limpieza:** te dice qué apps sobran y te lleva a desactivarlas, cierra apps de fondo y quita animaciones. Se abre con el engranaje del cajón de Apps o manteniendo pulsada la hora.

## Cómo se usa

- **Toca un botón de abajo** para abrir su app. Si no encuentra una, te deja elegirla.
- **Mantén pulsado un botón** para cambiar qué app abre.
- **Mantén pulsada la hora** para los ajustes: tu nombre, permisos, adaptador OBD2 y volver al launcher de fábrica.
- **Mantén pulsada la tarjeta del carro** para elegir el adaptador OBD2 o apagarlo.

El OBD2 solo se conecta mientras ves la pantalla de inicio, para dejar el
adaptador libre cuando abres Car Scanner o Torque.

## Instalar

1. Descarga `InicioAuto.apk` de la pestaña **Releases** del repositorio.
2. Cópialo a una memoria USB, ábrelo en el reproductor con el explorador de archivos y permite "orígenes desconocidos".
3. Pulsa el botón de inicio y elige **Inicio Auto → Siempre**.
4. Acepta la ubicación (para el clima) y activa **Inicio Auto** en *Acceso a notificaciones* (para ver lo que suena).

No desinstales el launcher de fábrica: maneja los botones del volante.
Para volver a él: mantén pulsada la hora → *Elegir pantalla de inicio*.

## Compilar

GitHub lo compila solo en cada cambio (pestaña **Actions**). En una PC:
`./gradlew assembleRelease` con JDK 17 y el Android SDK, o abriendo la carpeta en Android Studio.
