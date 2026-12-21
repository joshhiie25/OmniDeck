# OmniDeck 0.8.11 Alpha

versionCode 19. Continuidad de la preparación y de las descargas de emuladores.

## Cambios

- **Servicio en primer plano** (`DownloadService`, tipo `dataSync`). Mantiene vivo el proceso mientras se descarga y muestra el avance. Al terminar avisa «N emuladores listos para instalar». No instala nada: la instalación sigue pasando por el instalador de Android con confirmación del usuario. Permisos nuevos: `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC` y `POST_NOTIFICATIONS`. El permiso de notificaciones se solicita al pulsar Entrar en Android 13 o superior. Sin él la descarga funciona igual, solo sin aviso visible.
- **Estado persistente.** Los APK verificados se recuerdan por tamaño y fecha en la caché privada. Si el proceso muere, la app retoma el Resumen con los APK ya verificados. Si falta un APK, la cola guardada reanuda la descarga sola.
- **Reintentos.** Hasta 3 intentos con espera creciente cuando falla la red. Después queda el botón Descargar.
- **Cancelar y Eliminar descarga** quitan el emulador de la cola, de modo que no se reanuda solo.
- **Mensajes de error.** Un corte de red ya no se presenta como fallo de verificación.
- **Limpieza.** Se borran `pending*.part` y `verify*.apk` huérfanos al iniciar una descarga sin otras en curso.
- **Resumen.** Aviso «Autorizar instalación» cuando falta el permiso de fuentes desconocidas. Filas de información, portadas y fondos con estado «Omitido» en gris cuando la consulta en línea está desactivada.

## Límites conocidos

- No hay reanudación parcial HTTP. Un corte reinicia esa descarga.
- La confianza en un APK recordado se basa en tamaño y fecha, no en repetir el SHA-256. Reverificar si la carpeta de caché deja de ser privada.
- Android 15 limita los servicios `dataSync` a 6 horas.
- El diálogo de permiso de notificaciones no se probó en la Thor: se concedió por ADB en la compilación debug.
- Cortar la red en mitad de una descarga y cancelar una descarga en curso no se probaron en dispositivo.

## Verificación en la AYN Thor (compilación debug, ROMs ficticias)

- Servicio en primer plano activo durante la descarga y detenido al terminar.
- Muerte de la app con la preparación en curso: retoma el Resumen con 2 de 2 APK verificados.
- APK borrados de la caché: la cola reanuda y vuelve a verificar las dos descargas.
- Instalador de Android cancelado: ambos quedan pendientes.
