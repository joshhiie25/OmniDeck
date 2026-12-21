# OmniDeck 0.8.14 Alpha

versionCode 22. Un solo botón «Jugar» y modo de juego por ROM.

## Cambios

- **«Jugar»** es el botón de todos los juegos, internos o externos. Entra directo, sin avisos previos.
- **«Modo»** en la ficha del juego: elige con qué motor correr esa ROM entre el núcleo integrado (si existe para el sistema) y los emuladores externos instalados. La elección se guarda por juego; sin elección, se usa el integrado si existe.
- Se retira el diálogo de configuración previo de 0.8.13. Los avisos de primer uso (NDS, N64) pasan a texto informativo en la ficha.

## Límites conocidos

- El único núcleo integrado sigue siendo Gearboy (GB y GBC). Más núcleos Libretro integrados son la siguiente fase y requieren compilar cada núcleo y revisar su licencia.
- Los emuladores externos mantienen sus propios permisos: Mupen64Plus AE pide el almacenamiento y WatermelonDS exige su carpeta de ROMs.
