# OmniDeck 0.1.0 en AYN Thor

## Banco de pruebas físico

Se usó la AYN Thor conectada por ADB con Android 13 (API 33), ARM64 y las dos pantallas activas. La superior funcionó a 1920 × 1080 y la inferior a 1240 × 1080. Android anunció la inferior como pantalla de presentación. La aplicación detectó un controlador identificado por Android como Xbox Wireless Controller y ocultó la cruceta táctil automáticamente.

![Biblioteca en la pantalla superior](imagenes/thor/biblioteca.png)

Las acciones se enviaron con eventos de mando y de pantalla táctil por ADB. Las pruebas usaron las demos originales de OmniDeck. No se eligieron carpetas de juegos del usuario, no se cambiaron los ajustes de Android y no se instalaron aplicaciones de terceros.

## Controles y doble pantalla

En **Marea**, las pulsaciones de dirección y A permitieron pasar de la biblioteca a la ficha e iniciar la partida. RB abrió la pausa. Desde el menú se activó **Duplicar en segunda pantalla**. Al volver a mostrar los botones táctiles se pudo mover la mantarraya y recuperar una posición anterior con el [guardado rápido](imagenes/thor/estado.png).

| Pantalla superior | Pantalla inferior |
| --- | --- |
| ![Partida con controles táctiles](imagenes/thor/controles.png) | ![Partida sin controles](imagenes/thor/secundaria.png) |

Estas capturas son consecutivas. El panel inferior duplica la imagen del juego sin los controles del superior. No se separan las dos vistas de una consola DS o 3DS.

## Muestra de rendimiento

En la compilación 1 se leyeron dos veces los contadores de Android `dumpsys gfxinfo` durante la duplicación de **Marea**. Transcurrieron unos 10,19 segundos entre mediciones.

| Ventana | Fotogramas al comienzo | Al terminar | Promedio aproximado por segundo | Aumento del contador de fotogramas lentos |
| --- | ---: | ---: | ---: | ---: |
| Reproductor | 4928 | 5523 | 58,4 | 0 |
| Presentación | 4552 | 5146 | 58,3 | 0 |

Los contadores miden el dibujo de las ventanas de Android. La muestra es breve y no permite extrapolar el rendimiento sostenido, la latencia de los botones ni el rendimiento de otros juegos. El mezclador de Android registró una pista activa a 44,1 kHz. La escucha del sonido y la respuesta mecánica de los botones requieren una prueba presencial.

## Marcador de las demos

La [captura del fallo](imagenes/thor/meta.png) muestra el mensaje de victoria con 11/12. La rutina saltaba al mensaje antes de pintar el último punto. La compilación 2 actualiza el marcador durante el siguiente intervalo de borrado vertical y después muestra el mensaje. Se regeneraron las seis demos.

La huella SHA-256 de cada demo cambió con la corrección, por lo que la nueva compilación identifica sus estados rápidos y favoritos por separado de los de la compilación 1. Las ROM aportadas por el usuario conservan el mismo sistema de identificación.

## Verificación de la compilación 2

Tras actualizar la alfa en la Thor, completé Neon Drift con la cruceta táctil mediante ADB. El mensaje META apareció con 12/12. La rutina corregida es común a las seis demos. La comprobación final se hizo en Neon Drift.

![Fin de partida con doce puntos](imagenes/thor/victoria.png)
