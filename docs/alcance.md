# Qué va en cada mod

Decidido por el autor el 4 de diciembre de 2026. Sustituye a lo que decían antes `hostiles.md` (apartado 14) y el plan de etapas sobre el Nether y el End.

## Estructura

| Pieza | Qué es | Licencia |
| --- | --- | --- |
| **Ecotone API** | El motor. Lo necesitan todos los demás. | LGPL-3.0 |
| **Ecotone: Wildlife** | Los animales de las tres dimensiones, incluidos los del Nether. También los que pueden ser agresivos pero son animales (oso polar, lobo, abeja, hoglin…). | GPL-3.0 |
| **Ecotone: Nightfall** | Los enemigos de las tres dimensiones, más los gólems. | GPL-3.0 |
| **Ecotone: Folk** | Los pueblos con sociedad: aldeanos y piglins. Los illagers podrían pasar aquí más adelante. | GPL-3.0 |
| **Ecotone: Bosses** (futuro) | Los jefes: wither, dragón del End, warden y guardián anciano. Se hará después de terminar Wildlife, Nightfall y Folk. | GPL-3.0 |
| **Ecotone Bestiary** | Paquete que trae Wildlife, Nightfall, Folk, Bosses y futuros complementos en un solo archivo. | — |

### Bestiary como paquete

NeoForge permite meter mods dentro de otro mod (jar-in-jar). Bestiary sería un .jar casi vacío que lleva dentro los mods de contenido. Quien quiera todo instala Bestiary y la API; quien quiera solo una parte instala ese mod suelto. Si alguien tiene a la vez Bestiary y un mod suelto, NeoForge carga la versión más nueva y no hay conflicto.

La API se puede meter también dentro de Bestiary para que sea un solo archivo, sin dejar de publicarse aparte para otros mods.

### El End

No tiene fauna propia (solo endermans, endermites y shulkers, que van a Nightfall). Wildlife deja preparado el End para **compatibilidad nativa** con mods grandes que añaden criaturas allí, sin hacer falta un addon aparte. Lo mismo vale para los mods grandes del Nether y del Overworld.

## Ecotone: Folk (humanoides)

Decidido por el autor el 4 de diciembre. Para los pueblos que viven en sociedad: tienen hogar, trabajo, comercio y jerarquía.

- **Aldeanos** y **vendedor ambulante**.
- **Piglins** y **piglins brutos.** El bruto no parece social, pero es el guardián de los bastiones: forma parte de la sociedad piglin.
- **Illagers** (saqueador, vindicador, invocador, ilusionista; y sus vex y devastadores): siguen en Nightfall, pero **pueden pasar a Folk** si se les da una estructura social. Ahora se comportan casi como zombis organizados. Idea de estructura: un clan con jerarquía (el invocador manda, los vindicadores son guardias y los saqueadores, exploradores y cazadores), la mansión como sede, los puestos como bases avanzadas con prisioneros (el gólem enjaulado, los allays) y las patrullas como partidas de caza que vuelven a su base con lo que consiguen.

Nombre elegido por el autor el 4 de diciembre: **Ecotone: Folk** ("gente, pueblo").

## Ecotone: Bosses (futuro)

Decidido por el autor el 4 de diciembre. Los jefes tendrán su propio mod porque serán bastante complejos: wither, dragón del End, warden y guardián anciano. Queda para después de terminar Wildlife, Nightfall y Folk. Hasta entonces siguen con la IA de Minecraft.

## Reparto de mobs

Criterio: **Wildlife**, los animales. **Nightfall**, los enemigos y lo fantástico que no es un pueblo (gólems). **Folk**, los pueblos con sociedad. **Bosses**, los jefes.

**Nightfall**
- Overworld: zombi, husk, ahogado, aldeano zombi, esqueleto, stray, bogged, parched, creeper, araña, araña de cueva, enderman, bruja, slime, phantom, pececillo de plata, guardián, breeze, creaking, caballo zombi, caballo esqueleto, camello husk, nautilo zombi.
- Illagers, por ahora: saqueador, vindicador, invocador, vex, devastador, ilusionista.
- Gólems: de hierro (protector), de nieve y de cobre.
- Nether: piglin zombificado, zoglin, ghast, blaze, esqueleto wither, cubo de magma.
- End: enderman, endermite, shulker.

**Wildlife** (además de los 37 animales que ya tiene)
- Nether: strider y hoglin.

**Folk**
- Aldeano, vendedor ambulante, piglin y piglin bruto.

**Pendiente**
- **Ghast feliz:** es una criatura fantástica y de la familia del ghast, pero no es enemiga (se monta y se cría). Propuesta: **Nightfall**, junto al ghast, ya que Nightfall también lleva lo fantástico que no es un pueblo (como los gólems).

**Bosses** (futuro)
- Wither, dragón del End, warden y guardián anciano. Hasta entonces, con la IA de Minecraft.

Antes de programar cada mob se confirma la lista con el registro de entidades de Minecraft 26.3, por si alguna versión reciente añadió o quitó alguno.
