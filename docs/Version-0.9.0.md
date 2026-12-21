# OmniDeck 0.9.0 (alfa)

Entrega de consolidación: no añade funciones respecto a la 0.8.23, solo sube la versión, repasa textos y reúne el estado. Las notas detalladas de cada paso están en `Version-0.8.*.md`.

## Qué incluye

- **Cinco núcleos integrados (Libretro):** Game Boy/Color (Gearboy), GBA (mGBA), NES (FCEUmm), SNES (bsnes), Mega Drive (ClownMDEmu). Licencias compatibles con GPLv3+ (ver `Creditos.md`).
- **Emuladores externos** para NDS, N64, PCE, Lynx, NGP/NGC, WS/WSC y los de arriba, con botón **Modo** por juego. Descarga de emuladores con verificación y reanudación en segundo plano; la instalación la confirma siempre el usuario en Android.
- **Biblioteca:** escaneo de carpeta, favoritos, recientes, portadas opcionales, segunda pantalla.
- **BIOS propias** (Ajustes → BIOS): GBA usada por mGBA; DS solo verificada.
- **Perfil por juego** (escala, suavizado, paleta, sonido).
- **Actualizaciones** desde GitHub verificadas por SHA-256 y firma (desactivadas hasta fijar `UPDATE_REPO`).
- **Distribución:** variante `release` firmada con una clave propia (`tools/crear-clave.ps1`, ver `Distribucion.md`).
- **Herramientas:** `tools/medir-rendimiento.ps1`.

## Límites conocidos

- NES, SNES y Mega Drive probados solo con ROMs mínimas propias o por el usuario sin informe; ningún juego comercial de MD ni audio de música.
- Sin repositorio de publicación: la actualización por red no se ha probado.
- Eden, Vita3K y Cemu no tienen perfil. Mega CD, discos FDS y PlayStation no están cubiertos.
- x86_64 y ARM de 32 bits compilan pero no se ejecutaron.
- La clave de firma real no existe todavía (la crea el usuario).
