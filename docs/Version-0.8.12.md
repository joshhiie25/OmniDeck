# OmniDeck 0.8.12 Alpha

versionCode 20. Modo avanzado experimental.

## Cambios

- **Modo avanzado (Ajustes).** Cliente ADB propio sobre `libadb-android` 3.1.1 (GPL-3.0+/Apache-2.0, sin auditoría de seguridad según su autor). Empareja con la depuración inalámbrica del propio dispositivo y ejecuta comandos de shell. Pide consentimiento explícito y no instala nada en silencio.
- **Acciones:** conceder o revertir el acceso a todos los archivos (`appops MANAGE_EXTERNAL_STORAGE`) de los emuladores instalados que OmniDeck conoce. Cada comando se muestra completo antes de ejecutarse.
- **Emparejar desde notificación:** el código de seis dígitos se escribe en una notificación con campo de respuesta, para no salir de la pantalla de vinculación de Android.
- **Activar depuración inalámbrica** desde la app, si se concede `WRITE_SECURE_SETTINGS` por ADB.
- El APK pasa de 8,9 a 16,5 MB por las librerías nativas de Conscrypt.

## Límites conocidos

- Emparejamiento, conexión y comandos reales sin verificar en la Thor: el código de vinculación lo debe teclear el usuario.
- No sustituye la configuración propia de WatermelonDS: su carpeta de ROMs es privada. Falta probar si el acceso a todos los archivos basta.
- No se copió de otras apps la instalación silenciosa ni el servicio de accesibilidad.
