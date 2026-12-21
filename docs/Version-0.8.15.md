# OmniDeck 0.8.15 Alpha

versionCode 23. Segundo núcleo integrado: mGBA para Game Boy Advance.

## Cambios

- **mGBA 0.11 (MPL-2.0)** como núcleo Libretro integrado para `.gba`. Se compila con el NDK como `libmgba_libretro.so` y un puente nativo propio (`mgba_bridge.cpp`) lo carga en tiempo de ejecución, separado de Gearboy. Las fuentes recortadas están en `app/src/main/cpp/mgba` con su licencia.
- Los juegos de GBA se abren con «Jugar» directamente en mGBA. «Modo» permite elegir GBA.emu u otro emulador externo instalado, por juego.
- Pantalla de 240×160, audio a la frecuencia del núcleo, botones L y R (LB/L2 y RB/R2 en el mando; botones táctiles L y R). En GBA, RB ya no pausa: se pausa con Atrás, el botón de pausa o Mode.
- Guardado de memoria, guardado y carga rápidos con las mismas pantallas que Game Boy.
- El asistente ya no descarga un emulador para GBA, porque lo cubre mGBA.
- Los juegos de GBA conservan su identificador (basado en la ruta): no se pierden favoritos ni historial.
- Motor común (`Engine`) para Gearboy y mGBA.

## Límites conocidos

- Verificado en la Thor con una ROM real: arranque, imagen, Start, pausa, guardado y carga rápidos. Sin verificar: audio (no escuchado), L y R, guardado de memoria entre sesiones, rendimiento sostenido, BIOS real (mGBA usa la BIOS interna), x86_64 y armeabi-v7a (compilan, no se ejecutaron).
- El APK crece de 16,5 a unos 24 MB.
- Las ROM de GBA no se validan por SHA: solo por tamaño (hasta 32 MiB) y cabecera.
