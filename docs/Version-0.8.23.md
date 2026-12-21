# OmniDeck 0.8.23

## Perfiles por juego

- Nuevo botón **Perfil** en Ver detalles (solo juegos internos) con escala (original / pantalla completa / píxeles enteros), suavizado, paleta (GB/GBC) y sonido por ROM. Valores por defecto = comportamiento anterior; un perfil sin cambios no se guarda.
- Se guardan en preferencias privadas (`profiles`) por id del juego. Datos dañados vuelven al perfil por defecto.
- La escala y el suavizado también se aplican a la segunda pantalla. Paleta y sonido se leen al iniciar.
- El botón Modo/Perfil usa ahora una fila que baja de línea si no caben.

## Verificación

- 5 pruebas unitarias nuevas (codificación, datos dañados, cálculo de escala) y lint limpio.
- En la AYN Thor (debug): el diálogo se abre, el cambio a «Píxeles enteros» se guardó (`Integer,0,0,-1`) y el juego se mostró a 7× exacto (1120×1008 para 160×144).
- **Sin probar:** pantalla completa y suavizado a la vista, paleta y sonido por juego en partida, segunda pantalla, y perfiles en NES/SNES/MD/GBA (comparten el mismo código).
