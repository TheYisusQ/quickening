# Qué va en cada mod

Decidido por el autor el 4 de diciembre de 2026. Sustituye a lo que decían antes `hostiles.md` (apartado 14) y el plan de etapas sobre el Nether y el End.

## Estructura

| Pieza | Qué es | Licencia |
| --- | --- | --- |
| **Ecotone API** | El motor. Lo necesitan todos los demás. | LGPL-3.0 |
| **Ecotone: Wildlife** | Las criaturas que no son enemigas, de las tres dimensiones: animales del Overworld y criaturas pasivas o neutrales del Nether. Incluye las que pueden ser agresivas pero son animales (oso polar, lobo, abeja…). | GPL-3.0 |
| **Ecotone: Nightfall** | Los enemigos, de las tres dimensiones. | GPL-3.0 |
| **Ecotone Bestiary** | Paquete que trae Wildlife, Nightfall y futuros complementos en un solo archivo. | — |

### Bestiary como paquete

NeoForge permite meter mods dentro de otro mod (jar-in-jar). Bestiary sería un .jar casi vacío que lleva dentro Wildlife y Nightfall. Quien quiera todo instala Bestiary y la API; quien quiera solo una parte instala ese mod suelto. Si alguien tiene a la vez Bestiary y un mod suelto, NeoForge carga la versión más nueva y no hay conflicto. Es el mismo tipo de idea que los proyectos grandes que agrupan varios módulos bajo un nombre.

La API se puede meter también dentro de Bestiary para que sea un solo archivo, sin dejar de publicarse aparte para otros mods.

### El End

No tiene fauna propia (solo endermans, endermites y shulkers, que son enemigos y van a Nightfall). Wildlife deja preparado el End para **compatibilidad nativa** con mods grandes que añaden criaturas allí, sin hacer falta un addon aparte. Lo mismo vale para los mods grandes del Nether y del Overworld.

## Reparto de mobs

Criterio: va a **Nightfall** lo que es un enemigo por naturaleza (existe para atacar al jugador o a los vivos). Va a **Wildlife** todo lo que es un animal o una criatura de su entorno, aunque pueda ser agresiva si la provocan.

**Nightfall**
- Overworld: zombi, husk, ahogado, aldeano zombi, esqueleto, stray, bogged, parched, creeper, araña, araña de cueva, enderman, bruja, slime, phantom, pececillo de plata, saqueador, vindicador, invocador, vex, devastador, ilusionista, guardián, guardián anciano, breeze, creaking, warden, caballo zombi, caballo esqueleto, camello husk, nautilo zombi.
- Nether: piglin zombificado, zoglin, ghast, blaze, esqueleto wither, cubo de magma.
- End: enderman, endermite, shulker.

**Wildlife** (además de los 37 animales que ya tiene)
- Nether: strider, hoglin y ghast feliz.
- Gólems: gólem de nieve y gólem de cobre (el de hierro también, como protector).

**Dudosos** (propuesta entre paréntesis)
- **Piglin y piglin bruto:** son una sociedad con trueque, más parecidos a los aldeanos que a los monstruos (Wildlife no encaja con "fauna"; propongo **Nightfall**, porque su papel en el juego es de enemigo salvo con oro).
- **Hoglin:** es un animal de caza del Nether, agresivo como un jabalí (**Wildlife**, igual que el oso polar).
- **Jefes** (wither y dragón del End): siguen con la IA de Minecraft, en ningún mod.

Antes de programar cada mob se confirma la lista con el registro de entidades de Minecraft 26.3, por si alguna versión reciente añadió o quitó alguno.
