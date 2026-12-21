# OmniDeck 0.8.13 Alpha

versionCode 21. Aviso de primer uso por emulador.

## Cambios

- El aviso previo a abrir un emulador (que ya existía para NDS) cubre también Nintendo 64: Mupen64Plus AE pide su propio permiso de almacenamiento. Los textos viven en una tabla por sistema (`setupNotes`). La elección se recuerda y no se vuelve a preguntar.

## Límites conocidos

- Sin probar en la Thor: el aviso de N64, el lanzamiento de NDS tras autorizar la carpeta y exportar o importar `.odeck` con el selector real de Android (las pruebas unitarias cubren restauración, deshacer y archivos inválidos).
- Los `.odeck` solo cubren el núcleo integrado de Game Boy.
- Modo avanzado (0.8.12): el emparejamiento y la conexión por notificación funcionaron en la Thor; falta probar «Comprobar acceso» y conceder acceso a archivos a WatermelonDS.
