# OmniDeck 0.9.1

## Perfiles para Eden y Cemu

- Nuevos sistemas **Nintendo Switch** (`.nsp`, `.xci`, `.nro`) y **Nintendo Wii U** (`.wua`, `.wud`, `.wux`, `.wuhb`, `.rpx`) con emulador externo: **Eden** y **Eden Nightly** (actividad `EmulationActivity`, VIEW con `application/octet-stream`) y **Cemu** (`EmulationActivity`, VIEW con la URI del archivo). Se añadieron a las consultas de paquetes del manifiesto.
- No se ofrece descargarlos desde OmniDeck (`downloadable` los excluye): se instalan por tu cuenta. Aviso en Ver detalles: claves y firmware los aportas tú.
- No se leen estos archivos al escanear (pueden pesar decenas de GB; solo se registran nombre y tamaño) ni se buscan portadas para ellos.
- **Vita3K sin perfil:** su manifiesto no tiene ningún filtro para abrir un juego desde otra app, solo el icono del lanzador.
- 3 pruebas unitarias nuevas (extensiones, exclusión de descargas, nombre de cada sistema).

## Verificación (AYN Thor, variante debug, archivos de prueba de 2 bytes)

- `PruebaSwitch.nsp` aparece como Nintendo Switch con Eden; al pulsar Jugar, Eden recibió el archivo (registró su nombre y lo rechazó por contenido falso, como corresponde).
- `PruebaWiiU.wua` aparece como Nintendo Wii U con Cemu; al pulsar Jugar, Cemu abrió su `EmulationActivity`.
- **Sin probar:** un juego real en ninguno de los dos (claves, firmware, rendimiento), Eden Nightly, y el comportamiento con archivos de varios GB elegidos por el selector de Android.
