# Quickening: Nightfall

Los enemigos de Minecraft en las tres dimensiones, y los gólems, con el motor Quickening API. Más listos y más peligrosos que en Minecraft.

- **Mod ID:** `quickening_nightfall`
- **Versión:** 0.38.0+26.3
- **Licencia:** GPL-3.0 (texto en `COPYING`), con un permiso adicional para combinarlo con Minecraft, NeoForge y otros mods (`LICENSE-EXCEPTION.txt`)
- **Paquete Java:** `dev.quickening.nightfall`
- **Necesita:** Quickening API de la misma versión. Funciona sin Quickening: Wildlife; si está, tiene que ser de esta versión o más nueva (antes de la 0.31.0 Wildlife controlaba el husk)

## Estado

Controla el husk, el zombi, el ahogado, los esqueletos (esqueleto, stray, bogged y parched), el creeper, la araña, la araña de cueva, el enderman, la bruja, el slime, el cubo de magma, el phantom, el guardián, el breeze, el creaking, el piglin zombificado, el zoglin, el ghast, el blaze, el esqueleto wither, el endermite y el shulker, y además los gólems de hierro, de nieve y de cobre, el ghast feliz y el allay. El guardián anciano no (irá a Quickening: Bosses). El resto de enemigos siguen con la IA de Minecraft hasta su etapa. Cada enemigo se puede devolver a la IA de Minecraft con su interruptor en la configuración de Quickening API (`hostiles`).

- **Zombi y husk:** cazan por ansia, oyen ruidos, les atraen las luces, gimen y avisan a la horda, rompen puertas en Difícil (con `mobGriefing`), prefieren aldeanos y los convierten. El zombi busca sombra cuando el sol le quemaría.
- **Ahogado:** espera en el agua, sale a la orilla de noche y vuelve de día. Con tridente ataca de lejos. Oye a quien nada o rema encima.
- **Esqueletos:** guardan la distancia, se mueven de lado, buscan línea de tiro y altura, retroceden, no se amontonan y huyen de los lobos.
- **Creeper:** se acerca por la espalda, se para si le miras, se hincha solo al lado y se desinfla si te alejas. Huye de gatos y ocelotes, salvo cargado.
- **Arañas:** cazan animales pequeños con hambre de verdad, saltan, tejen telarañas que avisan y se deshacen solas, esperan emboscadas, siguen la sangre y de día buscan sombra. La de cueva muerde y se aparta.
- **Enderman:** pacífico hasta que le miras a los ojos o le pegas; entonces te guarda rencor, se teletransporta a tu lado y, si le miras de cerca, salta a otro sitio. Colecciona bloques (con `mobGriefing`).
- **Bruja:** vive cerca de su casa, lanza la poción que conviene desde una distancia cómoda, bebe cuando le hace falta y se retira malherida.
- **Slime y cubo de magma:** hambre de verdad, saltan hacia la presa; los pequeños siguen a los grandes y huyen de las ranas.
- **Phantom:** vueltas por encima de la presa y picados en grupo; con un gato cerca no baja.
- **Todos:** si pierden de vista a la presa, la buscan donde la notaron por última vez.

El plan está en [`../docs/nightfall.md`](../docs/nightfall.md) y el diseño completo en [`../docs/hostiles.md`](../docs/hostiles.md). Qué mobs lleva: [`../docs/alcance.md`](../docs/alcance.md).

- Especies en JSON: `src/main/resources/data/quickening_nightfall/quickening/species/` (se generan con `tools/generar_especies.py`).
- Comportamientos propios: `src/main/java/dev/quickening/nightfall/behavior/`.

## Probar

Desde la carpeta `Quickening`:

```
gradlew :quickening-nightfall:runClient
```
