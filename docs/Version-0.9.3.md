# OmniDeck 0.9.3

## Arcade con MAME4droid

- Nuevo sistema **Arcade**: `.zip` y `.7z` (este solo en carpetas arcade) de las carpetas `mame`, `mame2003`, `mame2010`, `fbneo`, `fba`, `neogeo` y `arcade`. `neogeo.zip` (BIOS) se ignora.
- Emulador externo: **MAME4droid** (`com.seleuco.mame4d2024`, actividad `com.seleuco.mame4droid.MAME4droid`). El manifiesto de la 1.41.2 declara VIEW con `application/zip` / `application/x-7z-compressed` y esquemas `content` y `file`; OmniDeck lo abre así. No se ofrece su descarga desde OmniDeck.
- 5 comprobaciones nuevas en las pruebas unitarias; lint limpio.

## Verificación

- APK de MAME4droid 1.41.2 descargada con permiso del usuario (169 562 047 bytes, SHA-256 `b2e05497…` igual al publicado en GitHub); solo arm64, Android 10 o posterior.
- En la Thor, con la biblioteca real: **1200 juegos Arcade** detectados (más Switch 22, SNES 22, Wii U 2, NES 3, NDS 2, N64 1, GBA 1, GBC 1).
- **Sin probar:** el lanzamiento. MAME4droid no llegó a estar instalado en la Thor durante la prueba, así que no se sabe si acepta el ZIP recibido por URI, si hace falta configurar su carpeta de ROMs ni si el set coincide con su versión de MAME.
- **Sin soporte:** FBNeo por RetroArch (exige lanzar por ruta, no por URI), Naomi/Atomiswave y otras placas.
