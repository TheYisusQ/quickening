# Ecotone: Wildlife

Aplica el motor Ecotone API a las criaturas de Minecraft.

- **Mod ID:** `ecotone_wildlife`
- **Versión:** 0.2.0+26.3
- **Licencia:** GPL-3.0 (texto en `COPYING`)
- **Paquete Java:** `dev.ecotone.wildlife`
- **Necesita:** Ecotone API de la misma versión

## Estado

Las especies se definen en JSON, en `src/main/resources/data/ecotone_wildlife/ecotone/species/`:

- **Oveja** (`sheep.json`): pasta cuando tiene hambre (la hierba se vuelve tierra y le crece la lana), pasea de día, descansa, duerme de noche, busca a su rebaño y huye de lobos y monstruos. Se avisan entre ellas del peligro.
- **Lobo** (`wolf.json`): manada que sigue al más dominante; con hambre explora, caza ovejas, conejos y zorros, y comparte la presa con los que están cerca. Los domesticados conservan su IA original.

Faltan conejo, vaca y zorro.

## Probar

Desde la carpeta `Ecotone`:

```
gradlew :ecotone-wildlife:runClient
```

En el juego (con trucos activados):

- `/ecotone inspect @e[type=sheep,limit=1,sort=nearest]` muestra qué piensa la oveja más cercana: acción, necesidades, personalidad, puntuación de cada acción y lo que recuerda.
- `/ecotone setneed @e[type=sheep] ecotone:hunger 0.9` cambia una necesidad para ver cómo reacciona.

El servidor de pruebas (`runServer`) arranca con `ecotone.debug.alwaysThink=true`, para que las criaturas piensen aunque no haya ningún jugador conectado.
