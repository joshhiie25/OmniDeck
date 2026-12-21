# OmniDeck 0.2.0 alfa · Compilación 4

## Qué cambió

La pantalla superior conserva la biblioteca. Al activar la ficha secundaria, el otro panel muestra los datos del juego seleccionado y su portada. La ficha se retira al iniciar la partida y se recupera al volver a la aplicación. La duplicación del juego se controla por separado desde la pausa.

![Ficha en la pantalla inferior de la AYN Thor](imagenes/thor/ficha-auxiliar.png)

La biblioteca admite un proveedor de metadatos y portadas, Libretro. Las dos opciones están en **Ajustes → Personalización**. En una instalación nueva están desactivadas. La consulta automática se ejecuta al activarla y después de los escaneos. Los datos descargados se conservan en el almacenamiento privado.

## Validación

En la AYN Thor se actualizó la alfa 0.1.0 y se conservó la biblioteca de cinco archivos y seis demos. La primera pasada obtuvo dos coincidencias por CRC32. Se añadió una segunda pasada que propone portadas por título cuando la huella no figura en el catálogo. La propuesta conserva el nombre local y evita asignar año, estudio o región sin una coincidencia por contenido.

Las siete pruebas unitarias cubren el catálogo, los cartuchos originales, los límites de tamaño, las extensiones, la búsqueda por acentos, las fichas por CRC32 y la comparación de títulos. El [informe anterior](AYN-Thor.md) corresponde a la versión 0.1.0.

## Límites conocidos

- Una coincidencia por nombre es orientativa. La carátula puede corresponder a otra región o versión. Para corregirla, coloca una portada junto a la ROM con el mismo nombre base y vuelve a escanear.
- Las descargas dependen de que el catálogo y el repositorio de imágenes estén disponibles. Todavía falta la actualización de los índices en caché y la reanudación automática si se termina el proceso.
- El panel secundario de la biblioteca es informativo. Aún no sirve de mando táctil independiente.
- El núcleo integrado se limita a GB y GBC. El resto de sistemas siguen dependiendo de que una aplicación externa acepte el archivo que le entrega Android.

## Resultado de la compilación 4 en la Thor

La búsqueda manual recuperó cinco portadas para cinco archivos. Dos se identificaron por CRC32 y tres por título. Al navegar con la cruceta comprobamos que la ficha inferior cambia y muestra «Posible coincidencia» en una sugerencia por nombre. La prueba de portadas no verifica el arranque en emuladores externos.
