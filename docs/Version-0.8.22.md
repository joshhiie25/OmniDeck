# OmniDeck 0.8.22

## Gestión de BIOS

- **Ajustes → BIOS** importa y verifica las BIOS del propio usuario (no se incluye ni se descarga ninguna). Búsqueda en la carpeta elegida y hasta tres niveles de subcarpetas, sin distinguir mayúsculas; permiso de lectura de un solo uso.
- Catálogo: `gba_bios.bin` (GBA) y `bios7.bin`, `bios9.bin`, `firmware.bin` (NDS). Se comprueba el tamaño y, cuando se conoce, el MD5 (verificada / tamaño correcto pero versión no reconocida / tamaño no válido, que se descarta).
- La BIOS de GBA se copia al almacenamiento privado (`files/system`) y mGBA la recibe por el directorio del sistema de Libretro (nueva respuesta `GET_SYSTEM_DIRECTORY` en `dyn_core.h`). Sin BIOS importada todo funciona igual que antes.
- Las de NDS solo se verifican e informan: los emuladores externos piden la BIOS en su propia carpeta y OmniDeck no cambia ajustes de otras apps en silencio.
- **Quitar BIOS importadas** borra las copias y el estado.

## Verificación

- 5 pruebas unitarias nuevas (catálogo, MD5, tamaños) y lint limpio.
- En la AYN Thor con la variante debug y archivos de prueba sin valor (ceros): `GBA_BIOS.BIN` en una subcarpeta se detectó, se copió a `files/system` (16 384 bytes) y se marcó «en uso por mGBA»; `bios9.bin` se marcó «versión no reconocida»; un `bios7.bin` de 100 bytes se rechazó; «Quitar» borró la carpeta. La carpeta `bios` del dispositivo del usuario no se tocó.
- **Sin probar:** una BIOS GBA real arrancando un juego en mGBA (solo comprobada la ruta hasta el núcleo), los MD5 de las BIOS reales y el comportamiento de los emuladores de DS con ellas.
