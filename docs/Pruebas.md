# Pruebas de OmniDeck 0.1.0 alfa

## Paquete

El APK optimizado mide 8 410 408 bytes. Su SHA-256 es `493cc652d2c522a6a3b3cf27a92eef7dcd291d5436b81b80457f5251c4a43ec1`. Se verificó la firma local de pruebas con apksigner y la alineación mediante zipalign -c -P 16 4. El manifiesto empaquetado declara API 26 como mínimo y API 36 como objetivo. Las bibliotecas nativas cubren arm64-v8a, armeabi-v7a y x86_64.

## Resultados de compilación

Las tareas `:app:assemblePreview`, `:app:testDebugUnitTest` y `:app:lintDebug` terminaron correctamente. Las cinco pruebas locales validan los seis cartuchos, sus sumas y huellas, el rechazo de una cabecera alterada, los límites de tamaño, las extensiones y la búsqueda con acentos. Lint informó de cero errores y ocho avisos sobre las versiones de Gradle, el SDK objetivo y las dependencias.

## Comprobaciones en Android virtual

Se utilizó un emulador x86-64 con Android API 37, páginas de 16 KiB, pantalla principal de 1600 × 900 en horizontal y 900 × 1600 en vertical. Se realizaron comprobaciones durante el desarrollo y se repitieron el arranque de las seis demos, la pausa, la restauración de estado y la duplicación con el APK optimizado.

| Flujo | Resultado observado |
| --- | --- |
| Biblioteca | Cambio entre [horizontal](imagenes/biblioteca.png) y [vertical](imagenes/vertical.png), filtros, lista, búsqueda, estrella y acceso a [ficha](imagenes/ficha.png). El favorito se conservó al volver a abrir la aplicación. |
| Cartuchos | Arrancaron Neon Drift, Sol de Ámbar, Marea, Órbita, Brote y Nimbo. Se verificó la respuesta de la pantalla de inicio a A. |
| Controles | Navegación por cruceta y eventos de botones simulados. Movimiento con la cruceta táctil en [Neon Drift](imagenes/partida.png). |
| Partida | Guardado rápido, reanudación, carga, retorno a la ficha y apertura de otros juegos. |
| Importación | Carpeta de prueba con dos niveles, tres cartuchos distintos, una copia y un archivo mal formado. Se agregaron tres juegos y se omitieron dos archivos. Se leyó una portada PNG local. Inició un cartucho importado. Al desvincular, los archivos originales siguieron en su carpeta. |
| Pantalla auxiliar | Android simuló un panel de 800 × 600. Los fotogramas aparecieron en ambos paneles con el mando táctil en la pantalla de origen. El juego siguió abierto al retirar el panel. |

## Pendientes de validación

Se realizaron [pruebas físicas en AYN Thor ARM64](AYN-Thor.md). Falta validar manualmente los botones del mando. El emulador se ejecutó sin salida de audio al equipo. Quedan pendientes la escucha del sonido, los juegos con RAM de batería y reloj, la compatibilidad de cartuchos de terceros, los emuladores externos, otras pantallas y las bibliotecas de gran tamaño. Las pruebas no cubren todos los niveles de Android entre el mínimo y el objetivo.
