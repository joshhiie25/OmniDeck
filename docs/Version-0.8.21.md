# OmniDeck 0.8.21

## Sistema de actualización

- **Ajustes → Actualizaciones → Buscar actualizaciones** lee las publicaciones (`releases`) del repositorio definido en `UPDATE_REPO` y elige el APK más nuevo que tu versión. Solo se consulta cuando lo pides: sin comprobaciones automáticas, sin cuentas ni telemetría.
- Reglas de confianza al elegir: se ignoran borradores; el archivo debe llamarse `OmniDeck-<versión>-alpha.apk`, tener SHA-256 publicado y estar alojado en `https://github.com/<repositorio>/releases/download/`.
- Al descargar se comprueba SHA-256 y tamaño, que el paquete sea el de esta app, que la versión coincida con la anunciada y que la **firma sea idéntica a la instalada** (con compatibilidad para Android 8). Después se ofrece «Instalar» con el instalador de Android y tu confirmación (con el aviso de «fuentes desconocidas» si falta).
- Los números de versión se comparan numéricamente (0.8.9 < 0.8.10).

## Estado

`UPDATE_REPO` está vacío porque todavía no se ha decidido dónde se publica OmniDeck. Mientras tanto el botón responde «Todavía no hay un repositorio de publicación configurado» y no hace ninguna consulta de red.

## Verificación

- 7 pruebas unitarias nuevas del análisis de versiones y de las reglas de confianza (36 en total, lint limpio; se añadió `org.json` solo como dependencia de pruebas).
- En la AYN Thor: la sección aparece en Ajustes y muestra el mensaje de repositorio no configurado sin fallos.
- **Sin probar:** consulta y descarga reales contra GitHub y la instalación de una actualización, porque aún no existe un repositorio de publicación.
