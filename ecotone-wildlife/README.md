# Ecotone: Wildlife

Aplica el motor Ecotone API a las criaturas de Minecraft.

- **Mod ID:** `ecotone_wildlife`
- **Versión:** 0.1.0+26.3
- **Licencia:** GPL-3.0 (texto en `COPYING`)
- **Paquete Java:** `dev.ecotone.wildlife`
- **Necesita:** Ecotone API 0.1.x

## Estado

Primera especie: la **oveja**. Pasta cuando tiene hambre (la hierba se vuelve tierra y le crece la lana, como en el juego original), pasea de día, descansa, duerme de noche, busca a su rebaño y huye de los monstruos y de quien la golpea. Conserva de la IA original solo nadar, criar, seguir al jugador con trigo y seguir a sus padres.

Faltan lobo, conejo, vaca y zorro.

## Probar

Desde la carpeta `Ecotone`:

```
gradlew :ecotone-wildlife:runClient
```

En el juego (con trucos activados):

- `/ecotone inspect @e[type=sheep,limit=1,sort=nearest]` muestra qué piensa la oveja más cercana: acción, necesidades, personalidad, puntuación de cada acción y lo que recuerda.
- `/ecotone setneed @e[type=sheep] ecotone:hunger 0.9` cambia una necesidad para ver cómo reacciona.

El servidor de pruebas (`runServer`) arranca con `ecotone.debug.alwaysThink=true`, para que las criaturas piensen aunque no haya ningún jugador conectado.
