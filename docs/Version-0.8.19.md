# OmniDeck 0.8.19

## Descargas de emuladores que continúan solas

- Si una descarga de emulador queda a medias (cierre de la app, reinicio, falta de red), una tarea de WorkManager la retoma en segundo plano cuando hay conexión, sin abrir OmniDeck.
- Al terminar y verificar el APK (SHA-256) aparece un aviso único «listo para instalar». La instalación sigue haciéndose con el instalador oficial de Android y tu confirmación.
- La cola de descargas se guarda de forma síncrona, así que sobrevive a un cierre inmediato de la app.
- Nuevo permiso añadido por WorkManager: `RECEIVE_BOOT_COMPLETED` (para reprogramar la tarea tras reiniciar).

## Verificación en la AYN Thor

Descarga de Lynx.emu (3,9 MB, GitHub) iniciada y app cerrada a la fuerza al instante: la tarea arrancó sola, descargó y verificó el APK en 2 s y publicó el aviso. Sin instalar nada. La descarga de prueba se eliminó después.
