# Quickening: Wildlife

Aplica el motor Quickening API a las criaturas de Minecraft.

- **Mod ID:** `quickening_wildlife`
- **Versión:** 0.16.0+26.3
- **Licencia:** GPL-3.0 (texto en `COPYING`), con un permiso adicional para combinarlo con Minecraft, NeoForge y otros mods (`LICENSE-EXCEPTION.txt`)
- **Paquete Java:** `dev.quickening.wildlife`
- **Necesita:** Quickening API de la misma versión

## Estado

Las especies se definen en JSON, en `src/main/resources/data/quickening_wildlife/quickening/species/`:

- **Oveja** (`sheep.json`) y **vaca** (`cow.json`): rebaño; pastan (la hierba se vuelve tierra), beben, pasean de día, duermen de noche y huyen de lobos y monstruos avisándose entre ellas.
- **Conejo** (`rabbit.json`): colonia; come plantas sueltas y huye de lobos, zorros, gatos y jugadores.
- **Lobo** (`wolf.json`): manada que sigue al más dominante; con hambre explora, caza ovejas, conejos y zorros, y comparte la presa.
- **Zorro** (`fox.json`): solitario; caza conejos y gallinas y huye de lobos, osos polares y jugadores. Duerme de día con su IA original.

La domesticación está desactivada para todos los animales hasta que se rehaga. Se configura por animal en Quickening API.

- **Cerdo, gallina y champiñaca:** picotean u hozan el suelo sin cambiar bloques; huyen de sus depredadores.
- **Caballo, burro, mula y llamas:** manada; pastan y beben. Las llamas no huyen: escupen a los lobos.
- **Gato, ocelote y oso polar:** cazadores solitarios.
- **Panda y tortuga:** ramonean bambú y hierba marina.
- **Peces, delfín y loro:** nadan o vuelan; los peces van en banco y el delfín los caza.

Cada especie tiene un nivel de instinto de peligro según su entorno (tabla `INSTINCT` del script): la champiñaca y el oso polar no tienen ninguno.

Los JSON se generan con `tools/generar_especies.py` (`python tools/generar_especies.py src/main/resources/data/quickening_wildlife/quickening/species`). Si editas un JSON a mano, pasa el cambio también al script o se perderá la próxima vez que se genere.

La lista de animales hechos y pendientes está en el documento del proyecto.

Todos beben agua: la buscan con la vista, la recuerdan unos minutos y exploran si no saben dónde hay.

## Probar

Desde la carpeta `Quickening`:

```
gradlew :quickening-wildlife:runClient
```

En el juego (con trucos activados):

- `/quickening inspect @e[type=sheep,limit=1,sort=nearest]` muestra qué piensa la oveja más cercana: acción, necesidades, personalidad, puntuación de cada acción y lo que recuerda.
- `/quickening setneed @e[type=sheep] quickening:hunger 0.9` cambia una necesidad para ver cómo reacciona. Este comando y `goto` solo existen en desarrollo (`runClient`/`runServer` arrancan con `quickening.debug.commands=true`); en las versiones publicadas no aparecen.

El servidor de pruebas (`runServer`) arranca con `quickening.debug.alwaysThink=true`, para que las criaturas piensen aunque no haya ningún jugador conectado.
