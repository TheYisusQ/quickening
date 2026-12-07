# Qué va en cada mod

Decidido por el autor el 4 de diciembre de 2026. Sustituye a lo que decían antes `hostiles.md` (apartado 14) y el plan de etapas sobre el Nether y el End.

## Estructura

| Pieza | Qué es | Licencia |
| --- | --- | --- |
| **Quickening API** | El motor. Lo necesitan todos los demás. | LGPL-3.0 |
| **Quickening: Wildlife** | Los animales de las tres dimensiones, incluidos los del Nether. También los que pueden ser agresivos pero son animales (oso polar, lobo, abeja, hoglin…). | GPL-3.0 |
| **Quickening: Nightfall** | Los enemigos de las tres dimensiones, más los gólems. | GPL-3.0 |
| **Quickening: Folk** | Los pueblos con sociedad: aldeanos, piglins e illagers. | GPL-3.0 |
| **Quickening: Bosses** (futuro) | Los jefes: wither, dragón del End, warden y guardián anciano. Se hará después de terminar Wildlife, Nightfall y Folk. | GPL-3.0 |
| **Quickening Bestiary** | Paquete que trae Wildlife, Nightfall, Folk, Bosses y futuros complementos en un solo archivo. | — |

### Bestiary como paquete

NeoForge permite meter mods dentro de otro mod (jar-in-jar). Bestiary sería un .jar casi vacío que lleva dentro los mods de contenido. Quien quiera todo instala Bestiary y la API; quien quiera solo una parte instala ese mod suelto. Si alguien tiene a la vez Bestiary y un mod suelto, NeoForge carga la versión más nueva y no hay conflicto.

La API se puede meter también dentro de Bestiary para que sea un solo archivo, sin dejar de publicarse aparte para otros mods.

### El End

No tiene fauna propia (solo endermans, endermites y shulkers, que van a Nightfall). Wildlife deja preparado el End para **compatibilidad nativa** con mods grandes que añaden criaturas allí, sin hacer falta un addon aparte. Lo mismo vale para los mods grandes del Nether y del Overworld.

## Quickening: Folk (humanoides)

Decidido por el autor el 4 de diciembre. Para los pueblos que viven en sociedad: tienen hogar, trabajo, comercio y jerarquía.

- **Aldeanos** y **vendedor ambulante**.
- **Piglins** y **piglins brutos.** El bruto no parece social, pero es el guardián de los bastiones: forma parte de la sociedad piglin.
- **Illagers** (saqueador, vindicador, invocador, ilusionista y devastador; el vex está pendiente de reparto): **pasan a Folk** (decidido por el autor el 4 de diciembre) con una estructura social. Ahora se comportan casi como zombis organizados. Estructura: un clan con jerarquía (el invocador manda, los vindicadores son guardias y los saqueadores, exploradores y cazadores), la mansión como sede, los puestos como bases avanzadas con prisioneros (el gólem enjaulado, los allays) y las patrullas como partidas de caza que vuelven a su base con lo que consiguen.

Nombre elegido por el autor el 4 de diciembre: **Quickening: Folk** ("gente, pueblo"). Diseño en [folk.md](folk.md).

## Quickening: Bosses (futuro)

Decidido por el autor el 4 de diciembre. Los jefes tendrán su propio mod porque serán bastante complejos: wither, dragón del End, warden y guardián anciano. Queda para después de terminar Wildlife, Nightfall y Folk. Hasta entonces siguen con la IA de Minecraft.

## Reparto de mobs

Criterio: **Wildlife**, los animales. **Nightfall**, los enemigos y lo fantástico que no es un pueblo (gólems). **Folk**, los pueblos con sociedad. **Bosses**, los jefes.

**Nightfall**
- Overworld: zombi, husk, ahogado, esqueleto, stray, bogged, parched, creeper, araña, araña de cueva, enderman, bruja, slime, phantom, guardián, breeze, creaking, caballo zombi, caballo esqueleto, camello husk, nautilo zombi, allay.
- Gólems: de hierro (protector), de nieve y de cobre.
- Nether: piglin zombificado, zoglin, ghast, ghast feliz, blaze, esqueleto wither, cubo de magma.
- End: enderman, endermite, shulker.

**Wildlife** (además de los animales que ya tiene, salvo el allay, que pasa a Nightfall)
- Nether: strider y hoglin.
- Pececillo de plata (lepisma).
- Se confirma que siguen aquí el gato y las llamas, también las del vendedor ambulante (ya estaban entre los 37).

**Folk**
- Aldeano, vendedor ambulante, piglin y piglin bruto.
- Illagers: saqueador, vindicador, invocador, devastador, ilusionista y vex.
- Aldeano zombi.

**Ghast feliz:** en **Nightfall**, junto al ghast (decidido por el autor el 4 de diciembre). Es una criatura fantástica de la familia del ghast, aunque no sea enemiga.

**Bosses** (futuro)
- Wither, dragón del End, warden y guardián anciano. Hasta entonces, con la IA de Minecraft.

Antes de programar cada mob se confirma la lista con el registro de entidades de Minecraft 26.3, por si alguna versión reciente añadió o quitó alguno.
