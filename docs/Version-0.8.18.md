# OmniDeck 0.8.18 Alpha

versionCode 26. Cuarto núcleo integrado: Super Nintendo con bsnes.

## Cambios

- **SNES integrado con bsnes** (GPL-3.0-o-posterior). Los `.sfc` y `.smc` se juegan dentro de OmniDeck con «Jugar»; «Modo» sigue permitiendo elegir Snes9x EX u otro emulador externo.
- **Mando de 4 botones** (A, B, X, Y) más L y R, tanto físico como táctil. En SNES, R1 ya no pausa (se pausa con Modo o Atrás), igual que en GBA.
- **Pantalla 4:3** (256×224). Los modos de alta resolución de bsnes (512 de ancho, entrelazado) se escalan a ese tamaño.
- bsnes se modificó para recibir la ROM en memoria, ya que originalmente solo lee archivos del disco (`need_fullpath`).
- Puente compartido: `dyn_core.h` escala fotogramas de tamaño variable.
- Por licencia se descartaron Snes9x, Genesis Plus GX y PicoDrive (cláusula de uso no comercial, incompatible con la GPL de OmniDeck).

## Verificado en la Thor

- Una ROM LoROM mínima propia (`Prueba SNES.sfc`) arranca, pinta su fondo rojo en 4:3 a unos 60 fps sin fotogramas lentos, el audio abre a 48 000 Hz y «Guardar partida» responde.

## Límites conocidos

- Sin probar con un juego comercial: rendimiento real (bsnes es de los núcleos más exigentes), controles, SRAM, chips especiales (Super FX, SA-1, DSP) y modo de alta resolución. Carga de cartuchos con firmware externo no soportada.
- El tamaño del APK crece unos 5 MB.
- Mega Drive sigue sin núcleo integrado: las opciones disponibles tienen licencia no comercial. Habría que evaluar clownmdemu (AGPL).
