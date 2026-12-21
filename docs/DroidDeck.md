# Qué tomamos de DroidDeck

La referencia es el lanzador de [Droid-Deck/DroidDeck](https://github.com/Droid-Deck/DroidDeck) para consolas Android. Revisé sus capturas de biblioteca, ficha, modo vertical y fondos translúcidos, junto con las notas públicas de las versiones 0.6.7, 0.7.11 y 0.8.0. La comparación es visual y documental. No ejecuté DroidDeck.

## Decisiones de interfaz

| Patrón observado | Adaptación a OmniDeck | Motivo |
| --- | --- | --- |
| Barra vertical de iconos en la [biblioteca horizontal](https://github.com/Droid-Deck/DroidDeck/blob/main/docs/releases/media/0.7.11/library-installed.jpg) | Biblioteca, Favoritos, Recientes y Ajustes a la izquierda. La posición activa usa color y fondo. | Destina el espacio horizontal a las carátulas. Con LB y RB se pasa entre secciones. |
| Barra inferior con etiquetas en [vertical](https://github.com/Droid-Deck/DroidDeck/blob/main/docs/releases/media/0.6.7/portrait-library.jpg) | Cuatro destinos con nombre. Al buscar, se libera espacio para el teclado. | Se conserva el espacio para navegar con el pulgar. |
| Una colección con filtros por tienda y portada como elemento principal en la [versión 0.6.7](https://github.com/Droid-Deck/DroidDeck/blob/main/docs/releases/0.6.7.md) | Los filtros representan consolas y procedencia. Cada portada incluye una etiqueta GB o GBC y un degradado bajo el título. | Una persona que importa ROMs necesita saber para qué sistema es cada archivo y cómo abrirlo. |
| Ficha con [ilustración de fondo](https://github.com/Droid-Deck/DroidDeck/blob/main/docs/releases/media/0.6.7/game-page.jpg) y acción principal | La ficha muestra Jugar para el núcleo incorporado y Abrir con otra app para las extensiones externas. Las demos muestran el objetivo y los controles. | La acción comunica el nivel de compatibilidad antes de iniciar el juego. |
| [Transparencias y temas](https://github.com/Droid-Deck/DroidDeck/blob/main/docs/releases/0.8.0.md) | Azul oscuro, capas translúcidas y cian. El borde destaca el foco del mando. En pantallas anchas con una fila corta aparece una franja de inicio rápido. | Mantiene el contraste del texto y evita calcular desenfoque durante el desplazamiento. |
| [Pantalla auxiliar](https://droid-deck.dev/) | Duplicación opcional del fotograma emulado mediante [Presentation](https://developer.android.com/reference/android/app/Presentation). El mando táctil permanece en el dispositivo. | Permite jugar en una pantalla externa y reservar el teléfono para los controles. |

La navegación, las ilustraciones, el emblema y la implementación son propios de OmniDeck. La referencia no aporta código, marcas, capturas ni carátulas al APK.

## Diferencias y próximas pruebas

En DroidDeck los botones superiores pueden recorrer fuentes. OmniDeck asigna LB y RB a las secciones principales y mantiene los filtros al alcance de la cruceta. Conviene comparar las dos asignaciones con una colección grande y medir cuántas pulsaciones se necesitan para reabrir una partida.

El siguiente paso visual sería evaluar una cuadrícula de densidad configurable en una consola 4:3, una pantalla 16:9 y un teléfono compacto. En el modo de doble pantalla falta comprobar el cambio de foco y la desconexión del panel en hardware real. La duplicación no separa las pantallas de Nintendo DS o 3DS.
