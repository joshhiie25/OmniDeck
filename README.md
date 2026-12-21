# OmniDeck 0.9.4 · Alfa para Android

Biblioteca local y lanzador gratuito de código abierto con cinco núcleos Libretro integrados (Game Boy y Game Boy Color con Gearboy, Game Boy Advance con mGBA, NES con FCEUmm, Super Nintendo con bsnes, Mega Drive con ClownMDEmu y PlayStation con PCSX ReARMed) y apertura directa en emuladores externos para los demás sistemas. Cada juego tiene su botón **Jugar** y un botón **Modo** para elegir el motor, integrado o externo. La aplicación funciona en español sin cuentas ni conexión de red. El APK se instala manualmente y Android solicita al usuario la autorización correspondiente.

## Capturas de OmniDeck

Biblioteca con los juegos de demostración en la AYN Thor (primera alfa).

![Biblioteca de OmniDeck en horizontal](docs/imagenes/thor/biblioteca.png)

| Bienvenida | Emuladores |
| --- | --- |
| ![Pantalla de bienvenida](docs/imagenes/thor/bienvenida.png) | ![Configuración de emuladores](docs/imagenes/thor/emuladores810.png) |

En dispositivos con dos pantallas, OmniDeck puede mostrar los pasos del asistente y, al entrar en la biblioteca, mantener el menú de navegación en el panel inferior.

## Qué incluye la 0.9

Resumen de la serie 0.8 consolidado en [docs/Version-0.9.0.md](docs/Version-0.9.0.md): cinco núcleos integrados, apertura en emuladores externos, descargas que se reanudan solas, BIOS propias (GBA y comprobación de NDS), perfil por juego, comprobación de actualizaciones, firma de distribución y herramienta de medición de rendimiento.

## Primera apertura

La bienvenida automática solo aparece la primera vez que abres la aplicación tras instalarla. El [asistente de configuración](docs/Version-0.8.4.md) permite ajustar la interfaz al equipo, elegir la carpeta de ROMs y configurar emuladores. Puedes repetirlo desde Ajustes.

## Novedades de la versión 0.8

Consulta la [guía de personalización, copias, mando inferior y sistemas nuevos](docs/Version-0.8.md).

## Carrusel, controles y descargas

Abre **Ajustes → Emuladores** para elegir una aplicación por sistema o acceder a las descargas. En cada juego, **Modo** permite cambiar el motor solo para ese título. Consulta la [guía de configuración y pruebas](docs/Version-0.5.md).

## Pantalla secundaria y portadas

En **Ajustes → Personalización**, activa **Usar segunda pantalla** cuando Android detecte una pantalla compatible. El panel inferior muestra el avance del asistente o el menú de navegación de la biblioteca. La duplicación de partida sigue disponible desde el menú de pausa de los núcleos integrados.

Los juegos de **PSP** aparecen en la pestaña **PlayStation Portable** y usan su propio catálogo de portadas. Para jugar un título de PSP comprimido en ZIP, extrae la imagen del disco y vuelve a escanear la biblioteca.

En **Ajustes → Música de fondo**, usa **Añadir pistas** para importar archivos de audio del dispositivo y ajustar el volumen. El repositorio público no distribuye las pistas de la compilación local.

**Portadas e información de juegos** es opcional. Al activarlo y después de cada escaneo se descargan catálogos por sistema desde [Libretro Database](https://github.com/libretro/libretro-database/tree/master/metadat). Se compara el CRC32 de cada archivo de hasta 512 MiB con las entradas disponibles. Si existe coincidencia, se utilizan el título y los campos disponibles de región, género, desarrollador o editorial y año. Si la huella no coincide, OmniDeck busca un título único en el catálogo del mismo sistema. Ignora etiquetas entre corchetes, versiones e indicadores de idioma. Estas sugerencias conservan el título del usuario y se identifican como «Posible coincidencia» en la página del juego. La edición de la portada puede diferir de tu archivo. Las portadas locales tienen prioridad. Las restantes se solicitan a [Libretro Thumbnails](https://github.com/libretro-thumbnails) por nombre de catálogo. GitHub recibe el nombre de la plataforma y el título solicitado, nunca el contenido de la ROM, su ruta ni su huella.

El resultado se guarda en el almacenamiento privado de OmniDeck. Usa **Buscar portadas e información** para reintentar descargas incompletas. Desactivar la función detiene las consultas futuras y mantiene la caché. Los catálogos descargados no caducan automáticamente. Una edición modificada, una cabecera adicional, un orden de bytes distinto o un catálogo incompleto pueden impedir la coincidencia. CRC32 puede producir colisiones.

## Prueba en un minuto

1. Abre el APK en un dispositivo con Android 8.0 o posterior. Se incluyen ARM de 32 y 64 bits y x86-64. Confirma la instalación en Android si quieres continuar.
2. Pulsa **Configurar** y elige la carpeta que contiene tus ROMs. OmniDeck las escanea, detecta los sistemas y propone, para cada uno, el motor integrado o el emulador externo instalado.
3. Abre un juego desde la biblioteca, revisa **Modo** si quieres cambiar de motor y pulsa **Jugar**. Con un núcleo integrado: **Atrás**, **RB** o el icono de pausa abren el menú; **Guardar partida** y **Cargar partida** usan la ranura rápida.
4. Regresa a **Ver detalles**, pulsa la estrella y abre **Favoritos**. La biblioteca y las partidas se guardan en el dispositivo.

OmniDeck no incluye juegos comerciales ni BIOS. Los seis cartuchos de `app/src/main/assets` son programas originales usados solo como datos de prueba; ya no se muestran en la interfaz.

## Tu biblioteca

Pulsa el icono de carpeta, elige una carpeta que contenga tus propios juegos y concede acceso en el selector de Android. Se lee una carpeta raíz con todas sus subcarpetas. Elegir otra sustituye la selección anterior tras un escaneo satisfactorio. **Ajustes → Volver a escanear** actualiza la selección. Desvincularla mantiene los originales y las partidas privadas.

| Archivos | Qué hace esta versión |
| --- | --- |
| `.gb`, `.gbc` | Lee la cabecera, comprueba su suma, calcula SHA-256, agrupa duplicados y ejecuta con Gearboy. Se admiten cartuchos de 32 KiB a 8 MiB en múltiplos de 16 KiB. |
| `.gba` | Comprueba la cabecera y ejecuta con mGBA (hasta 32 MiB). |
| `.nes` | Comprueba la cabecera iNES o UNIF y ejecuta con FCEUmm. Los discos FDS no se admiten. |
| `.md`, `.gen` | Ejecuta con ClownMDEmu (512 bytes a 32 MiB). Mando de 6 botones: A/B/C en la cruceta de botones, X/Z en los gatillos y Mode en Select. Mega CD no está cubierto. |
| `.cue`, `.chd`, `.pbp`, `.iso` (carpeta `psx` o `ps1`) | Ejecuta con PCSX ReARMed (recompilador dinámico ARM; en x86_64, lightrec). El disco no se copia: se abre por el selector de archivos y el núcleo lo lee por enlaces a /proc/self/fd. Si el `.cue` apunta a un `.bin` con otro nombre y tiene un solo archivo, se usa el `.bin` que se llama igual que el `.cue`. BIOS opcional (`scph5501.bin`, `scph1001.bin`; sin ella, BIOS HLE). Tarjeta de memoria 1 y guardado rápido por juego. |
| `.sfc`, `.smc` | Ejecuta con bsnes (32 KiB a 8 MiB, con o sin cabecera de copiador). Chips especiales que necesitan firmware no están cubiertos. |
| `.nds`, `.n64`, `.z64`, `.v64`, `.md`, `.gen`, `.pce`, `.lnx`, `.ngp`, `.ngc`, `.ws`, `.wsc` | Cataloga por extensión y abre directamente el emulador externo elegido para el sistema. OmniDeck no controla su sesión. |
| `.png`, `.jpg`, `.jpeg`, `.webp` | Si están junto a la ROM y comparten el nombre base, se usan como portada. Por ejemplo, `Viaje.gbc` y `Viaje.jpg`. |

Extrae los archivos comprimidos antes de seleccionar la carpeta. El selector conserva permiso de lectura. Si un archivo se ha movido, cambia la tarjeta de memoria o se revoca el acceso, vuelve a elegir la carpeta. Un escaneo vacío mantiene el catálogo anterior. Cuando no hay coincidencias, se conserva el título derivado del nombre del archivo.

## Controles

| Acción | Mando | Teclado o pantalla |
| --- | --- | --- |
| Desplazarse por la biblioteca | Cruceta | Flechas o toque |
| Abrir o volver | A o B | Enter o Atrás |
| Favorito o búsqueda | X o Y | Estrella o lupa |
| Cambiar de sección | LB o RB | Barra lateral o inferior |
| Dirección dentro del juego | Cruceta o stick izquierdo | Flechas o cruceta táctil |
| A, B, Start, Select | Botones correspondientes | Z, X, Enter, Espacio |
| Pausa | RB o Atrás | Esc o botón de pausa |

El icono de mando permite mostrar y ocultar los controles táctiles durante la partida. El reproductor admite un jugador. En un dispositivo con una pantalla de presentación compatible, conecta la pantalla y elige **Pausa → Duplicar en segunda pantalla**. Android determina qué pantallas están disponibles. Para desconectar, vuelve a abrir ese menú.

### Guardados

La memoria persistente del cartucho y el reloj se escriben al pausar o salir, cuando el juego lo admite. **Guardar partida** sobrescribe la única ranura de estado rápido de ese juego. **Cargar partida** recupera el estado manual. La ranura está vinculada a la versión del núcleo. Los datos se guardan dentro de la aplicación. Desinstalarla o borrar sus datos puede eliminar las partidas. Desde la página del juego, el disquete permite exportar o importar una copia .odeck propia.

## ROMs en ZIP y carpetas por sistema

Si tus juegos están en archivos `.zip` dentro de carpetas con nombre de sistema (`nes`, `snes`, `megadrive` o `genesis`, `gba`, `n64`, `pce`...), OmniDeck usa el nombre de la carpeta para saber de qué consola son. En Mega Drive también reconoce `.bin` y `.smd` dentro de esas carpetas. Los núcleos integrados (NES, SNES, Mega Drive, GBA) abren el ZIP y toman la primera ROM que contiene; los emuladores externos reciben el ZIP tal cual. Los ZIP de carpetas desconocidas o de arcade (`mame`, `neogeo`, `fbneo`) se ignoran porque OmniDeck aún no tiene emulador para ellos. Game Boy y Game Boy Color en ZIP no están soportados.

## Arcade (MAME4droid)

Los `.zip` y `.7z` de carpetas llamadas `mame`, `mame2003`, `mame2010`, `fbneo`, `fba`, `neogeo` o `arcade` se muestran como **Arcade** y se abren en **MAME4droid** (paquete `com.seleuco.mame4d2024`, versión 1.41.2 o posterior) si está instalado. `neogeo.zip` es la BIOS y no aparece como juego. Cada set debe coincidir con la versión de MAME del emulador, y la carpeta de ROMs se configura en MAME4droid. OmniDeck no ofrece descargarlo. FBNeo mediante RetroArch no está soportado todavía.

## Switch y Wii U (emuladores externos)

OmniDeck reconoce `.nsp`, `.xci` y `.nro` (Nintendo Switch) y `.wua`, `.wud`, `.wux`, `.wuhb` y `.rpx` (Wii U) y los abre en **Eden** (también su versión nocturna) y **Cemu**, si están instalados. Solo les pasa el juego: las claves, el firmware y los ajustes gráficos se configuran en cada emulador, y OmniDeck no los incluye ni los descarga. Tampoco ofrece descargar estos emuladores. No se buscan portadas para estos sistemas. **Vita3K** no tiene perfil porque no admite abrir un juego desde otra app.

## Medir el rendimiento de un emulador externo

Con el juego en marcha y la Thor conectada por ADB, ejecuta desde el PC:

```powershell
.\tools\medir-rendimiento.ps1 -Segundos 20 -Paquete com.explusalpha.Snes9x
```

Informa de CPU media y máxima del proceso, memoria, fotogramas irregulares (solo si la app los reporta; muchos emuladores no) y temperatura. Solo lee datos del dispositivo: no instala ni cambia nada. En la Thor con dos pantallas conviene indicar `-Paquete`, porque la detección automática puede elegir el lanzador.

## Perfil por juego

En **Ver detalles → Perfil** (juegos que se ejecutan dentro de OmniDeck) cada ROM puede tener sus propios ajustes, que se guardan al momento y no afectan a los demás juegos:

- **Escala:** proporción original, pantalla completa (estirada) o píxeles enteros (múltiplos exactos, bordes nítidos).
- **Suavizado de imagen** al ampliar.
- **Paleta** (solo Game Boy / Game Boy Color) y **sonido**, o «el de Ajustes» si no se cambian. Se aplican al iniciar la partida.
- **Restablecer perfil** borra los ajustes de ese juego.

## BIOS

**Ajustes → BIOS → Importar BIOS desde una carpeta** busca (hasta tres niveles de subcarpetas) las BIOS que OmniDeck conoce y las verifica por tamaño y MD5. OmniDeck **no incluye ni descarga ninguna BIOS**: usa las de tu propia consola. El permiso de la carpeta es solo para esa lectura y no se conserva.

| Archivo | Sistema | Uso |
|---|---|---|
| `gba_bios.bin` | Game Boy Advance | Opcional. Se copia al almacenamiento privado de OmniDeck y mGBA la usa; mejora la compatibilidad de algunos juegos. |
| `bios7.bin`, `bios9.bin`, `firmware.bin` | Nintendo DS | Solo se verifican e informan. Los emuladores externos de DS las piden en su propia carpeta, que OmniDeck no puede configurar por ti. |

Una BIOS con el tamaño correcto pero un MD5 desconocido se acepta y se marca «versión no reconocida». **Quitar BIOS importadas** borra las copias. Los núcleos de NES, SNES, Mega Drive y Game Boy no necesitan BIOS; Mega CD y los discos de Famicom (FDS) no están cubiertos.

## Actualizaciones

**Ajustes → Actualizaciones → Buscar actualizaciones** consulta las publicaciones de GitHub solo cuando lo pides (no hay comprobaciones automáticas ni se envía información tuya). Si hay una versión más nueva, se descarga el APK `OmniDeck-<versión>-alpha.apk` de esa publicación y se verifica antes de ofrecerlo: SHA-256 publicado por GitHub, mismo nombre de paquete, versión anunciada y **la misma firma que tu instalación**. La instalación la hace el instalador de Android con tu confirmación. El repositorio se define en `UPDATE_REPO` (`Update.kt`); mientras esté vacío, el botón solo informa de que no hay repositorio configurado. Android solo instala una actualización firmada con la misma clave, así que una compilación de prueba no puede sustituir a una de distribución con otra clave.

La guía para crear la clave de distribución y publicar una versión estable está en [docs/Distribucion.md](docs/Distribucion.md).

## Compilar el proyecto

Abre esta carpeta en Android Studio. El proyecto usa Gradle 8.13, AGP 8.13.0, Kotlin 2.2.20, SDK 36, NDK 28.2.13676358 y CMake 3.31.5. Se ha compilado con JDK 21 y destino JVM 17. Configura Android SDK en Android Studio o define ANDROID_HOME. La primera compilación necesita conexión para resolver las dependencias. El código de los cuatro núcleos (en `app/src/main/cpp`) y los binarios de las demos ya están incluidos.

En PowerShell, desde la raíz del proyecto

```powershell
.\gradlew.bat :app:assemblePreview :app:testPreviewUnitTest :app:lintPreview
```

En macOS y Linux usa `sh gradlew` con las mismas tareas. La variante **preview** genera `app/build/outputs/apk/preview/app-preview.apk` con identificador `org.omnideck.app.alpha`. Se optimiza con R8 y se firma con el certificado local de pruebas. El proyecto no incluye claves privadas. Una compilación en otra máquina puede tener una firma diferente. La variante **debug** usa `org.omnideck.app.debug` y puede instalarse por separado. Para una publicación estable habrá que definir y custodiar una clave de distribución propia.

Para regenerar esos cartuchos de prueba, añade [RGBDS 1.0.4](https://github.com/gbdev/rgbds/releases/tag/v1.0.4) al PATH y ejecuta `python tools/demos.py` con Python 3.10 o posterior. El script compila `tools/arcade.asm` y genera los cartuchos y sus sumas de comprobación sin incluir una ROM comercial.

## Componentes y alcance

- **Catalog y LibraryModel** usan Room, corrutinas, el selector SAF y permisos de lectura persistentes. Las imágenes externas se cargan con Coil.
- **MainActivity, Design y Pages** construyen la navegación adaptable en Compose. El [análisis de DroidDeck](docs/DroidDeck.md) explica las decisiones visuales.
- **PlayerActivity, Session y bridge.cpp** conectan una sesión Libretro con Gearboy, mGBA, FCEUmm, bsnes y ClownMDEmu (los cuatro últimos como bibliotecas aparte cargadas por `dyn_core.h`), vídeo RGB565, audio estéreo a la frecuencia de cada núcleo, entrada, guardado y segunda pantalla.
- **Siguiente etapa propuesta** · validar botones físicos, probar la recuperación en otro dispositivo y probar el arranque con cada emulador externo. Después se podrán integrar más proveedores de arte, perfiles de hardware, BIOS y actualizaciones con autorización del usuario.

El APK usa Internet para consultas y descargas opcionales. Declara REQUEST_INSTALL_PACKAGES para solicitar al usuario la instalación de emuladores mediante Android. No incluye emulación DS en dos paneles, multijugador ni actualización de núcleos. No se ha publicado en ninguna tienda.

## Licencia

Para esta primera versión se eligió [GPL-3.0-or-later](LICENSE). Se conservan las licencias y atribuciones de terceros. Gearboy y bsnes son GPLv3, ClownMDEmu es AGPLv3 o posterior, mGBA es MPL 2.0 y FCEUmm es GPL 2 o posterior; sus licencias están junto a cada código. Consulta [Créditos](docs/Creditos.md), [portadas y proceso de generación](docs/Arte.md) y [pruebas de la 0.1](docs/Pruebas.md) y [pruebas de la 0.2](docs/Version-0.2.md).






## Portadas, fondos y cuentas (0.9.4)
Ajustes → Portadas y medios: Libretro por defecto; TheGamesDB, SteamGridDB e IGDB con tus propias claves (cifradas en el dispositivo). Por juego: Ver detalles → Arte. Masivo: «Descargar portadas, fondos e información». RetroAchievements: inicio de sesión (sin registro de logros todavía). Detalles en `docs/Version-0.9.4.md`.
