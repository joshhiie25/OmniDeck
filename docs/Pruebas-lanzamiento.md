# Comprobación de lanzamiento por sistema (17 dic 2026, AYN Thor)

Se comprobó, sin abrir ningún juego, que la actividad que OmniDeck usa para cada emulador externo existe en el paquete instalado (`dumpsys package`). Esto valida los nombres de actividad, **no** que el juego arranque con la ROM.

| Sistema | Emulador | Estado en la Thor |
|---|---|---|
| NDS | WatermelonDS, melonDS 2.0.1 | instalados, actividad presente |
| GBA | GBA.emu | instalado, actividad presente |
| N64 | Mupen64Plus AE | instalado, actividad presente |
| PCE | PCE.emu | instalado, actividad presente |
| NES / SNES / MD | NES.emu, Snes9x EX+ y EX, MD.emu | instalados, actividad presente |
| Lynx, NGP/NGC, WS/WSC | Lynx.emu, NGP.emu, Swan.emu | no instalados, sin comprobar |

Instalados pero **sin perfil en OmniDeck**: Eden (Switch), Vita3K (PS Vita) y Cemu (Wii U). Añadirlos exige conocer cómo reciben la ROM (extras o URI) y probarlos con un juego real; queda pendiente.

Sin verificar: arranque real con ROM de cada sistema (el usuario probó NES/SNES, sin resultados enviados), y el aviso de permisos de Mupen64Plus y WatermelonDS.
