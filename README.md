# OmniDeck

[![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)](https://github.com/joshhiie25/OmniDeck/releases)
[![Licencia GPL-3.0-or-later](https://img.shields.io/badge/licencia-GPL--3.0--or--later-blue)](LICENSE)
[![Patreon · OmniDeck](https://img.shields.io/badge/Patreon-OmniDeck-FF424D?logo=patreon&logoColor=white)](https://www.patreon.com/cw/OmniDeck)

OmniDeck es una biblioteca de juegos locales y un lanzador de emuladores de código abierto para teléfonos, tabletas y consolas portátiles con Android 8.0 o posterior. Reúne tus juegos en una interfaz que puedes navegar con el mando o la pantalla táctil. Si Android detecta una segunda pantalla compatible, OmniDeck puede usarla para el asistente, la navegación y el progreso de las descargas.

## Cómo funciona

1. **Elige tu carpeta de juegos.** El asistente usa el selector de Android para pedir acceso. OmniDeck escanea la carpeta y sus subcarpetas y organiza los juegos por sistema. Puedes volver a escanear cuando añadas archivos.
2. **Personaliza la biblioteca.** Busca por título, cambia la vista o marca juegos como favoritos. Puedes añadir imágenes desde el dispositivo o buscar portadas, logos, fondos y descripciones con los proveedores disponibles. La cobertura depende del juego y del proveedor.
3. **Abre un juego y pulsa Jugar.** OmniDeck selecciona un motor según el sistema y tu configuración. Incluye núcleos Libretro para Game Boy, Game Boy Color, Game Boy Advance, NES, Super Nintendo, Mega Drive y PlayStation. Para otros sistemas, como PSP, abre el juego en un emulador externo compatible que tengas instalado, como PPSSPP.

OmniDeck guarda la biblioteca, los ajustes y los favoritos en el dispositivo. La organización y el lanzamiento local funcionan sin cuenta. Las búsquedas de arte y las descargas usan Internet. OmniDeck no incluye juegos comerciales ni BIOS.

## Capturas

Capturas de la compilación actual en un dispositivo Android con dos pantallas.

**Biblioteca** · La pestaña de PSP muestra los juegos y sus portadas.

![Biblioteca de PSP en la pantalla superior](docs/imagenes/actual/biblioteca-psp.png)

**Ficha del juego** · Desde aquí puedes jugar, cambiar el emulador y consultar la información disponible.

![Ficha de un juego con su fondo, logo y botón Jugar](docs/imagenes/actual/ficha.png)

**Pantalla inferior** · El menú permanece disponible mientras navegas en la pantalla superior. El mosaico de Descargas indica el progreso durante una descarga.

![Menú de la pantalla secundaria con una descarga en curso](docs/imagenes/actual/pantalla-inferior.png)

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

## Versiones y licencia

Las novedades se documentan con cada publicación en [GitHub Releases](https://github.com/joshhiie25/OmniDeck/releases). El código de las compilaciones se identifica en [Etiquetas](https://github.com/joshhiie25/OmniDeck/tags).

Puedes seguir los avances y apoyar el desarrollo en [Patreon · OmniDeck](https://www.patreon.com/cw/OmniDeck).

El código de OmniDeck se distribuye bajo [GPL-3.0-or-later](LICENSE). Los componentes de terceros conservan sus licencias y avisos de autoría. Consulta los [créditos](docs/Creditos.md).
