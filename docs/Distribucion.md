# Distribución estable de OmniDeck

## Por qué importa la clave

Android solo instala una actualización si va firmada con **la misma clave** que la instalación existente. Las compilaciones `preview` (`org.omnideck.app.alpha`) se firman con la clave de pruebas de cada equipo y **no** son actualizables con una versión de distribución. La versión estable usa otro identificador (`org.omnideck.app`) y la clave de distribución. Si esa clave se pierde o se filtra, no hay recuperación: habría que publicar una app nueva.

## Crear la clave (una sola vez)

```powershell
.\tools\crear-clave.ps1 -Carpeta "D:\Claves\OmniDeck"
```

- Genera una clave RSA de 4096 bits con validez de 10 000 días y escribe `keystore.properties` (ignorado por git; los `.jks` también).
- Guarda el `.jks` y la contraseña en dos lugares distintos y fuera de OneDrive o del repositorio. No los envíes por chat.
- También se aceptan las variables `OMNIDECK_STORE_FILE`, `OMNIDECK_STORE_PASSWORD`, `OMNIDECK_KEY_ALIAS` y `OMNIDECK_KEY_PASSWORD` (útil en integración continua).

## Compilar una versión de distribución

```powershell
.\gradlew.bat :app:testPreviewUnitTest :app:lintRelease :app:assembleRelease
```

Sale en `app/build/outputs/apk/release/`. Sin `keystore.properties` el APK queda **sin firmar** a propósito (nunca se firma con la clave de pruebas). Comprueba la firma con `apksigner verify --print-certs` y anota el SHA-256 del certificado en la publicación para que cualquiera pueda comprobarlo.

## Publicar (cuando exista el repositorio)

1. Crea el repositorio y pon su `propietario/nombre` en `UPDATE_REPO` (`app/src/main/java/org/omnideck/app/Update.kt`).
2. Crea una publicación con la etiqueta `v<versión>` y sube `OmniDeck-<versión>-alpha.apk` (el nombre exacto que espera el actualizador), el ZIP de fuentes y `SHA256SUMS.txt`. GitHub calcula el `digest` SHA-256 del archivo, que es el que verifica la app.
3. Publica el código fuente completo de la misma versión (GPL y AGPL lo exigen para ClownMDEmu).
4. Prueba el ciclo en un equipo con la versión anterior: **Ajustes → Actualizaciones → Buscar**, descargar, instalar.

## Pasar de preview a estable

Las instalaciones `preview` no se convierten en estables. Exporta tus partidas con **.odeck** desde «Ver detalles» del juego, instala la estable y vuelve a importarlas.

## Pendiente de decisión

- Nombre y propietario del repositorio.
- Revisión de licencias de imágenes (portadas generadas con ImageGen) antes de la primera publicación pública.
