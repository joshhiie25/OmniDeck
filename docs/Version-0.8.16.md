# OmniDeck 0.8.16 Alpha

versionCode 24. Corrección del audio de mGBA.

## Cambios

- **Audio de GBA a la frecuencia correcta.** Los juegos de GBA cambian la frecuencia de audio mientras corren (Megaman Zero pasa de 32 768 a 65 536 Hz). El puente ignoraba el aviso `SET_SYSTEM_AV_INFO` y el audio se tocaba a la mitad de velocidad: tono grave y música lenta. Ahora el puente sigue la frecuencia y OmniDeck recrea la pista de audio cuando cambia.
- Verificado con el servicio de audio del sistema: la pista de OmniDeck pasa a 65 536 Hz con el juego en marcha.

## Límites conocidos

- Sin confirmar a oído por el usuario tras el cambio. La latencia de audio sigue alta (unos 175 a 220 ms medidos por el sistema); reducir el búfer es el siguiente ajuste si se nota retraso.
