# OmniDeck 0.9.2

## ROMs en ZIP y carpetas por sistema

Problema: una biblioteca con NES y SNES en `.zip` solo mostraba GBC, GBA, NDS y N64, porque OmniDeck reconocía el sistema únicamente por la extensión.

- El escaneo recuerda el sistema que sugiere el nombre de la carpeta (`nes`, `snes`, `megadrive`/`genesis`, `gba`, `n64`, `pce` y alias) y lo aplica a los `.zip` de su interior, también en subcarpetas. En Mega Drive, además, `.bin` y `.smd`.
- Los núcleos integrados abren el ZIP en memoria y usan la primera entrada que no sea texto, imagen o ini (límite de 32 MiB como antes). Los externos reciben el ZIP.
- Los ZIP de carpetas no reconocidas (arcade: `mame`, `neogeo`, `fbneo`; `switch`, `psp`, `3ds`...) se ignoran.
- Nota: Switch y Wii U se reconocen desde la 0.9.1; si venías de una versión anterior hay que volver a escanear.

## Verificación

- 2 pruebas unitarias nuevas (sistema por carpeta, extracción del ZIP); lint limpio.
- En la AYN Thor (variante debug) con la biblioteca real del usuario (SD, `AGAMES_DATA/ROMs`): 54 juegos detectados, entre ellos Switch 22, Super Nintendo 22, Wii U 2, NES 3, NDS 2, N64 1, GBA 1 y GBC 1.
- Un NES de la biblioteca real, guardado en ZIP (Contra, 90 kB), se asignó a FCEUmm integrado y arrancó: se vio la pantalla de título, sin errores. Solo se comprobó el arranque, no jugarlo.
- **Sin verificar:** SNES, Mega Drive y GBA en ZIP con el núcleo integrado, ni ZIP con emuladores externos.
- **Sin soporte aún:** arcade (MAME/Neo Geo/FBNeo), Master System, Game Gear, PSP, 3DS, PSX, Dreamcast, GameCube/Wii, PS2 y otros presentes en la biblioteca del usuario.
