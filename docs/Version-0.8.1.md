# Configuración inicial · OmniDeck 0.8.1 alfa

La versión 0.8.1 también mostraba la bienvenida al actualizar desde la 0.8.0. Desde la [0.8.2](Version-0.8.2.md) se muestra automáticamente solo en la primera apertura de una instalación nueva. Puedes omitirla, probar las demos y volver cuando quieras desde **Ajustes → Asistente de configuración**. No requiere cuenta. La detección de hardware y aplicaciones es local.

![Bienvenida en la Thor](imagenes/thor/bienvenida.png)

## 1. Dispositivo

La recomendación estima la gama para la interfaz a partir de memoria que Android informa al sistema, CPU disponibles, arquitectura y modo de baja memoria. No es una prueba de velocidad de la GPU ni una garantía de rendimiento de emulación. El modelo y el chip se muestran como referencia.

| Perfil | Recomendación automática | Cambios en OmniDeck |
| --- | --- | --- |
| Ligero | Modo de baja memoria, menos de 3584 MiB o menos de 4 núcleos disponibles | Lista, portadas externas de 320 × 480 y carrusel sin ilustración de fondo. Ficha secundaria desactivada inicialmente. |
| Equilibrado | Configuraciones intermedias | Cuadrícula y portadas adaptadas al espacio. |
| Visual | 64 bits, 7000 MiB o más y al menos 8 núcleos, sin restricciones del perfil ligero | Carrusel, fondo dinámico y transición de portadas. |

En Equilibrado y Visual se propone activar la ficha auxiliar si Android detecta otra pantalla de presentación. Puedes cambiarla antes de finalizar. En bibliotecas ya vinculadas se ofrece conservar los ajustes. El perfil se aplica al pulsar **Entrar**. No se cambian la frecuencia de la CPU, el modo energético de Android ni los gráficos internos de otros emuladores.

## 2. Biblioteca

Usa el selector del sistema para conceder lectura a la carpeta principal. El escaneo incluye subcarpetas y evita duplicados. En una actualización puedes repetir el escaneo de la carpeta vinculada. Una selección nueva con juegos válidos reemplaza el vínculo anterior, sin borrar los archivos ni las partidas. Una selección vacía no sustituye la biblioteca anterior.

Las demos y las consultas de portadas se pueden activar por separado. Las portadas en línea son opcionales. Consulta el [README](../README.md) para saber qué recibe GitHub. La carpeta y las opciones de biblioteca se guardan al seleccionarlas.

## 3. Emuladores

Se buscan actividades compatibles con los perfiles conocidos por OmniDeck. Los sistemas de tu carpeta aparecen primero. GB y GBC ya tienen Gearboy integrado. Toca una consola para ver las opciones y desplázate por el diálogo hasta Descargas.

- **Automático** usa el primer perfil instalado disponible.
- **Elegir al abrir** utiliza el selector de Android.
- Selecciona una aplicación instalada para fijarla. También puedes usar **Usar al instalarlo** y dejar un predeterminado pendiente. Si falta esa aplicación, se muestra su configuración hasta que la instales o cambies la elección.
- Nintendo DS ofrece WatermelonDS y melonDS. Super Nintendo ofrece Snes9x EX+ y Snes9x EX. Esta última variante requiere ARM de 32 bits. Otros sistemas pueden tener una sola descarga. Algunos perfiles solo se detectan si ya están instalados.
- Al descargar se verifican tamaño, SHA-256 e identificador. Mantén el diálogo abierto. Android solicita autorización de origen y confirmación de instalación. Al volver se revisa el estado. Ningún APK se instala automáticamente.

La elección por sistema se guarda al seleccionarla. Para Nintendo DS, abre el emulador y vincula la misma carpeta antes de lanzar tus juegos.

## 4. Resumen

Comprueba perfil, tamaño de biblioteca y sistemas pendientes. Toca una fila para corregirla o pulsa **Entrar** para continuar. Puedes terminar aunque falten aplicaciones.

## Verificación en AYN Thor

La actualización de la 0.8.0 conservó la configuración previa. Se reconocieron dos pantallas, 14,8 GiB de memoria, 8 núcleos disponibles y una aplicación externa compatible. Se completó el asistente, se volvió a escanear la carpeta previamente autorizada y se reabrió la bienvenida desde Ajustes. El selector de una carpeta nueva en una instalación limpia queda sin probar.

La descarga de Snes9x EX pasó las comprobaciones en la consola y se eliminó sin instalar. Se revisaron en el equipo los paquetes publicados de [WatermelonDS](https://github.com/SapphireRhodonite/WatermelonDS/releases/latest) y [Snes9x EX](https://github.com/Rakashazi/emu-ex-plus-alpha/releases/tag/Pre-release). Las 22 pruebas automatizadas pasaron. Lint indicó dos advertencias de versiones y cero errores.

![Perfil de hardware](imagenes/thor/dispositivo.png)

![Emuladores por sistema](imagenes/thor/emuladores.png)

![Alternativas de SNES](imagenes/thor/alternativas.png)

![Resumen del asistente](imagenes/thor/resumen.png)

