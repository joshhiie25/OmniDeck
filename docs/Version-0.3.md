# OmniDeck 0.3.0 alfa · Compilación 5

Abre **Ajustes → Emuladores** y elige una consola. Desplázate hacia abajo para ver todas las opciones. Cada consola guarda su propia preferencia.

- **Automático** selecciona la primera actividad disponible de la lista. Si falta, al intentar jugar se abre la configuración.
- **Aplicación detectada** fija esa aplicación. Si la desinstalas, vuelve a elegir una opción.
- **Elegir al abrir** usa el selector de Android. Puede ofrecer aplicaciones que no sean emuladores.
- **Conseguir** abre la página del proyecto o F-Droid. Elige el APK para tu dispositivo, extráelo si viene comprimido y confirma en Android. La Thor usa arm64-v8a. Si Android pide autorización para instalar desde esa fuente, decide si confías en ella. OmniDeck vuelve a buscar emuladores al regresar.

| Consola | Perfiles por orden de preferencia | Fuente |
| --- | --- | --- |
| Nintendo DS | melonDualDS, melonDS | [melonDS](https://github.com/rafaelvcaetano/melonDS-android/releases/latest) |
| Nintendo 64 | Mupen64Plus AE, M64Plus FZ, M64Plus FZ Pro | [Mupen64Plus AE en F-Droid](https://f-droid.org/packages/org.mupen64plusae.v3.alpha/) |
| Game Boy Advance | GBA.emu | [GbaEmu.zip](https://github.com/Rakashazi/emu-ex-plus-alpha/releases/tag/Pre-release) |
| NES | NES.emu | [NesEmu.zip](https://github.com/Rakashazi/emu-ex-plus-alpha/releases/tag/Pre-release) |
| Super Nintendo | Snes9x EX+ | [Snes9xEXPlus.zip](https://github.com/Rakashazi/emu-ex-plus-alpha/releases/tag/Pre-release) |
| Mega Drive | MD.emu | [MdEmu.zip](https://github.com/Rakashazi/emu-ex-plus-alpha/releases/tag/Pre-release) |

Para Nintendo DS, [escanea la carpeta en el emulador](https://github.com/rafaelvcaetano/melonDS-android#readme) antes de abrir un juego. OmniDeck envía la URI del archivo seleccionado con lectura temporal. Los permisos adicionales que pida el emulador se gestionan allí. La detección comprueba el paquete y la actividad disponible. La aplicación receptora puede rechazar el formato o necesitar configuración. Recientes registra el envío de la solicitud, incluso si el selector se cancela después.

## Pruebas

La AYN Thor detectó melonDualDS. Se comprobó la selección manual, se volvió a abrir el menú y se restauró Automático. No se detectaron perfiles de GBA ni N64. No se instalaron aplicaciones de terceros ni se verificó la ejecución de ROM externas. Se superaron diez pruebas unitarias, incluidas tres sobre prioridad, selección manual, perfiles y visibilidad en Android.
