# OmniDeck 0.8.17 Alpha

versionCode 25. Tercer núcleo integrado: NES con FCEUmm.

## Cambios

- **NES integrado con FCEUmm** (GPL-2.0-o-posterior). Los `.nes` (iNES y UNIF) se juegan dentro de OmniDeck con «Jugar»; «Modo» sigue permitiendo elegir un emulador externo como NES.emu.
- **Pantalla 4:3 para NES** (256×240 con píxeles no cuadrados) y reloj propio de 60,0988 Hz.
- **Puente de núcleos compartido** (`dyn_core.h`): mGBA y FCEUmm usan el mismo código; añade `GET_GAME_INFO_EXT`, registro de mensajes del núcleo en logcat y avisos claros si falla `dlopen`.
- Ajustes: créditos de FCEUmm y mención de los tres núcleos.

## Verificado en la Thor

- Una ROM mínima de prueba (`Prueba NES.nes`, creada para esto) carga, muestra su color en 4:3, audio a 48 000 Hz, sin fotogramas lentos y sin fallos en logcat.

## Límites conocidos

- Sin probar con un juego comercial: controles, guardado de partida (SRAM), estados rápidos, discos FDS (necesitan BIOS y no se aceptan) ni x86_64 / armeabi-v7a (solo compilan).
- Controles NES: A/B, Select, Start y cruceta; sin turbo ni segundo jugador.
- Tamaño del APK crece unos 4 MB por el núcleo.
