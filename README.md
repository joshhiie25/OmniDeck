# OmniDeck

OmniDeck es una biblioteca de juegos locales y un lanzador de emuladores de código abierto para Android. Reúne tus juegos en una sola interfaz que puedes navegar con el mando o la pantalla táctil. En consolas de dos pantallas como la AYN Thor, el panel inferior puede mostrar el asistente de configuración, el menú de navegación y el progreso de las descargas.

## Cómo funciona

1. **Elige tu carpeta de juegos.** El asistente usa el selector de Android para pedir acceso. OmniDeck escanea la carpeta y sus subcarpetas y organiza los juegos por sistema. Puedes volver a escanear cuando añadas archivos.
2. **Personaliza la biblioteca.** Busca por título, cambia la vista o marca juegos como favoritos. Puedes añadir imágenes desde el dispositivo o buscar portadas, logos, fondos y descripciones con los proveedores disponibles. La cobertura depende del juego y del proveedor.
3. **Abre un juego y pulsa Jugar.** OmniDeck selecciona un motor según el sistema y tu configuración. Incluye núcleos Libretro para Game Boy, Game Boy Color, Game Boy Advance, NES, Super Nintendo, Mega Drive y PlayStation. Para otros sistemas, como PSP, abre el juego en un emulador externo compatible que tengas instalado, como PPSSPP.

OmniDeck guarda la biblioteca, los ajustes y los favoritos en el dispositivo. La organización y el lanzamiento local funcionan sin cuenta. Las búsquedas de arte y las descargas usan Internet. OmniDeck no incluye juegos comerciales ni BIOS.

## Capturas

Capturas de la compilación actual en una AYN Thor.

**Biblioteca** · La pestaña de PSP muestra los juegos y sus portadas.

![Biblioteca de PSP en la pantalla superior](docs/imagenes/actual/biblioteca-psp.png)

**Ficha del juego** · Desde aquí puedes jugar, cambiar el emulador y consultar la información disponible.

![Ficha de un juego con su fondo, logo y botón Jugar](docs/imagenes/actual/ficha.png)

**Pantalla inferior** · El menú permanece disponible mientras navegas en la pantalla superior. El mosaico de Descargas indica el progreso durante una descarga.

![Menú de la pantalla inferior de la AYN Thor con una descarga en curso](docs/imagenes/actual/pantalla-inferior.png)

## Ajustes

- **Apariencia y sonido.** Personaliza el tema y el color. Puedes importar tus propias pistas de música y ajustar el volumen.
- **Emuladores y BIOS.** Elige el motor por sistema o desde la ficha de un juego. Puedes importar tus propias BIOS para los sistemas compatibles.
- **Portadas y medios.** Busca arte por juego o por lote. La sección Descargas muestra el avance.
- **Controles y partidas.** Configura los mandos y usa el guardado rápido con los núcleos integrados compatibles.

## Compilar

Abre el proyecto en Android Studio con JDK 21, Android SDK 36, NDK 28.2.13676358 y CMake 3.31.5. Desde la raíz del proyecto, ejecuta en PowerShell:

~~~powershell
.\gradlew.bat :app:assemblePreview :app:testPreviewUnitTest
~~~

En macOS o Linux, usa el mismo comando con `sh gradlew` en lugar de `.\gradlew.bat`. El APK de prueba se genera en `app/build/outputs/apk/preview/app-preview.apk` y requiere Android 8.0 o posterior.

Las demos incluidas se pueden regenerar con `python tools/demos.py` y RGBDS 1.0.4 en el PATH. El [código de las demos](tools/arcade.asm) está incluido.

## Versiones y licencia

Las novedades de cada publicación se documentan en [GitHub Releases](https://github.com/joshhiie25/OmniDeck/releases).

El código de OmniDeck se distribuye bajo [GPL-3.0-or-later](LICENSE). Los componentes de terceros conservan sus licencias y avisos de autoría. Consulta los [créditos](docs/Creditos.md).
