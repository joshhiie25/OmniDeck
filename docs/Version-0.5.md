# OmniDeck 0.5.0 alfa · Compilación 6

## Carrusel

El botón junto a Ordenar alterna entre cuadrícula, carrusel y lista. La preferencia se conserva. Usa izquierda y derecha o desliza las portadas. Pulsa A o toca la portada central para abrir la ficha. Siguen disponibles los filtros, la búsqueda y el acceso a favoritos con X.

![Carrusel en la Thor](imagenes/thor/carrusel.png)

## Pantalla inferior

Activa **Ajustes → Personalización → Ficha en la segunda pantalla**. El panel permite marcar favoritos, abrir la ficha, volver y pedir el inicio del juego. Si falta un emulador, la configuración aparece arriba. La pantalla auxiliar de biblioteca se retira durante la partida. El mando táctil durante la emulación y la división de las pantallas de Nintendo DS quedan pendientes.

![Controles de biblioteca](imagenes/thor/controles.png)

## Descargas

En **Ajustes → Emuladores** elige la consola y pulsa Descargar. Mantén el diálogo abierto. Puedes cancelar durante la transferencia. Desplázate hacia abajo para ver todas las opciones. Los enlaces al navegador siguen disponibles.

- Para GBA, NES, SNES y Mega Drive se consulta la [compilación preliminar de EX](https://github.com/Rakashazi/emu-ex-plus-alpha/releases/tag/Pre-release). Se admite un único APK en la raíz del ZIP.
- Para DS se consulta la [versión publicada de melonDS](https://github.com/rafaelvcaetano/melonDS-android/releases/latest). Es una aplicación distinta de melonDualDS.
- Los paquetes de GitHub se contrastan con la longitud y el SHA-256 del mismo servicio. Esa comprobación detecta cambios durante la transferencia y depende de la confianza en el publicador.
- Para Nintendo 64 se usa [Mupen64Plus AE de F-Droid](https://f-droid.org/packages/org.mupen64plusae.v3.alpha/), versión 3.0.246 beta, con longitud y hash fijados en la app.
- Se limita el tamaño a 128 MiB y se comprueba el identificador del paquete. Si algo falla, no se presenta el botón de instalación.

Pulsa **Instalar** para solicitar la autorización de esa fuente si hace falta. Tras volver de Ajustes, pulsa de nuevo **Instalar** y revisa la confirmación en Android. Puedes eliminar la descarga desde el diálogo. Los archivos se guardan en caché privada. Si cierras el diálogo o Android reinicia la aplicación tendrás que repetir la descarga. No se reanudan transferencias interrumpidas.

## Validación en AYN Thor

Se conservaron los 11 elementos. Se verificaron la navegación del carrusel mediante eventos de cruceta, la actualización de ambas pantallas y la apertura de la ficha de Sol de Ámbar desde el panel inferior. Se descargaron, verificaron y eliminaron GBA.emu y Mupen64Plus AE. No se autorizó ninguna instalación externa. Faltan pruebas del instalador, de las otras cuatro descargas y del arranque de ROM externas. Las 14 pruebas unitarias pasaron. Android Lint informó de dos advertencias de versión y cero errores.
