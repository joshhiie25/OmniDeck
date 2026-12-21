# OmniDeck 0.8.20

## Quinto núcleo integrado: Mega Drive con ClownMDEmu

- Los archivos `.md` y `.gen` se ejecutan dentro de OmniDeck con [ClownMDEmu](https://github.com/Clownacy/clownmdemu-libretro) (AGPL-3.0 o posterior), cargado como biblioteca aparte con el mismo puente que FCEUmm y bsnes. Se eligió porque su licencia es compatible con la GPL de OmniDeck; Genesis Plus GX y PicoDrive se descartaron por su cláusula no comercial.
- Mando de seis botones: A (izquierda), B (abajo), C (derecha) e Y (arriba) en pantalla, X y Z en los gatillos, Mode en Select. En un mando físico: Y→A, B→B, A→C, X→Y, L→X, R→Z.
- Imagen en 4:3 (320 × 224), audio a la frecuencia del núcleo, guardado de partida y de memoria de respaldo.
- Mega CD (discos) no está cubierto. Cada juego sigue permitiendo elegir el motor con «Modo».

## Verificación en la AYN Thor

Con una ROM mínima propia (fondo azul que solo ejecuta un programa de 68000): el juego se detecta como «ClownMDEmu · Integrado», arranca, muestra el color correcto en 4:3, 628 fotogramas en 10 s con 0 irregulares, los controles A/B/C/Y/X/Z aparecen bien y «Guardar partida» responde «Partida guardada». No se ha probado ningún juego comercial, el rendimiento real (con la ROM trivial el hilo del emulador usa ~21 % de un núcleo; el resto del consumo es interfaz) ni el sonido con música.
