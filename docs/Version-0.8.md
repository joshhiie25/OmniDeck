# OmniDeck 0.8.0 alfa · Compilación 8

## Personalizar la biblioteca

En **Ajustes → Personalización**, pulsa **Color de interfaz** para alternar cian, menta, melocotón y lavanda. **Fondo** alterna Aurora, Bosque, Atardecer y Negro OLED. Se guardan por separado. El fondo afecta a la biblioteca. El carrusel mantiene su ilustración dinámica.

El lápiz de una ficha permite cambiar el título y añadir una descripción personal. En los juegos importados puedes elegir una imagen JPG, PNG o WebP mediante el selector de Android. Mantén la imagen en su ubicación. La aplicación conserva el permiso de lectura. Para quitar la personalización, abre el lápiz y elige **Restablecer ficha original**. Los cambios se guardan localmente, sin modificar archivos ni catálogos. Los juegos externos se identifican por su URI, así que moverlos puede desvincular los cambios. Las demos conservan su ilustración original.

## Copias de partidas de GB y GBC

1. Dentro del juego usa **Pausa → Guardar partida**. Sal a la ficha.
2. Toca el disquete junto al lápiz y pulsa **Exportar**. Elige una ubicación fuera de la aplicación. La opción aparece cuando hay datos disponibles.
3. Para recuperar la partida, abre la ficha del mismo cartucho y elige **Importar**. Selecciona una copia propia con extensión .odeck. Comprueba los componentes y confirma la restauración.
4. Inicia el juego. La memoria de cartucho se carga automáticamente. Para un guardado rápido usa **Pausa → Cargar partida**.

El formato contiene el identificador del juego y datos de Gearboy 3.8.23. Cada componente incluye tamaño y SHA-256. La suma detecta daños accidentales y no autentica al autor. Solo importa archivos propios de confianza. Se comprueba la identidad del cartucho y la versión del formato antes de escribir. Cada archivo se reemplaza de manera atómica. Los componentes ausentes permanecen intactos. **Recuperar copia local** da acceso a los datos que ya existían antes de la última restauración. No incluye archivos de emuladores externos ni ROM. La copia local se pierde al borrar los datos de la aplicación.

## Mando táctil inferior

Durante una partida interna abre **Pausa → Mando en segunda pantalla**. La pantalla principal muestra el juego. Abajo se pueden combinar direcciones y botones, pulsar START o SELECT y pausar o continuar. Para salir usa **Quitar mando inferior**. La duplicación y el mando usan la misma pantalla y son modos alternativos. La selección es por sesión. La disponibilidad depende de las pantallas de presentación de Android.

## Sistemas externos añadidos

| Formatos | Sistema | Perfil |
| --- | --- | --- |
| .pce | PC Engine de cartucho | PCE.emu |
| .lnx | Atari Lynx | Lynx.emu |
| .ngp y .ngc | Neo Geo Pocket y Color | NGP.emu |
| .ws y .wsc | WonderSwan y Color | Swan.emu |

Usa **Ajustes → Volver a escanear** para reconocer archivos nuevos en la carpeta actual. Los perfiles usan paquetes del [proyecto EX](https://github.com/Rakashazi/emu-ex-plus-alpha/releases/tag/Pre-release). La aplicación externa debe aceptar el archivo y estar configurada. Las descargas siguen el [procedimiento de la 0.5](Version-0.5.md).

## Bibliotecas grandes

Se reutilizan títulos normalizados para buscar y ordenar, recuentos por sistema e índices por identificador al navegar. Ahora también puedes buscar abreviaturas como GBA. La prueba con diez mil entradas sintéticas comprueba los resultados, sin medir los tiempos de renderizado o escaneo de una biblioteca real.


## Verificación en la AYN Thor

Se verificó el cambio a Menta y Bosque y se recuperaron Cian y Aurora. Con la demo Brote se abrió el editor, se activó el mando inferior y se probaron A, derecha y pausa desde la pantalla auxiliar. Se creó un guardado rápido nuevo de la demo y se comprobó la disponibilidad de Exportar. La lectura y escritura de copias, la recuperación de datos anteriores y el rechazo de archivos alterados se probaron con datos sintéticos. Queda pendiente completar la transferencia mediante el selector de archivos en Android y probar una imagen personal.

La prueba de Nintendo DS abrió las dos actividades de WatermelonDS. El emulador indicó que no podía verificar el archivo en sus carpetas. Abre **Ajustes → Emuladores → Nintendo DS → Abrir WatermelonDS**, autoriza la carpeta de DS en el propio emulador y deja que complete su escaneo. El [proyecto documenta este requisito](https://github.com/SapphireRhodonite/WatermelonDS#integration-with-third-party-frontends). El intento de apertura puede figurar en Recientes aunque el juego no se haya iniciado.

Los cuatro nuevos paquetes EX se contrastaron mediante SHA-256, firma APK, identificador y actividad de inicio en el equipo de desarrollo. No se instalaron emuladores ni se concedieron permisos. No se han probado juegos de esos sistemas en la Thor.

![Mando en pantalla inferior](imagenes/thor/mando.png)

![Brote en la pantalla superior](imagenes/thor/brote.png)

![Copias](imagenes/thor/copias.png)

![Personalización](imagenes/thor/personalizacion.png)
