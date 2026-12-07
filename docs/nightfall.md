# Plan de Quickening: Nightfall

Nightfall es el mod de los enemigos de las tres dimensiones, más los gólems y el ghast feliz (reparto en [alcance.md](alcance.md)). El diseño de cada mob está en [hostiles.md](hostiles.md). Este documento dice **en qué orden se hace y qué necesita del motor**.

## Estado

**0.16.1:** existe la base del mod (`quickening-nightfall/`): compila, carga y se entrega como un .jar más, pero no cambia ningún mob. El husk sigue en Wildlife.

## De qué depende

El orden de trabajo del autor (hostiles.md, apartado 13) es:

1. Rutas nuevas, giros progresivos y visión en dos pasos para todos los mobs (en la API, otro hilo).
2. Rework de los animales de Wildlife con eso (otro hilo).
3. Mover el husk a Nightfall y rehacerlo.
4. El resto de enemigos, por etapas.

Nightfall no programa comportamiento hasta que el paso 1 esté hecho: si se hiciera antes, habría que rehacerlo encima de las rutas y la visión nuevas.

## Fases

### Fase 0: base del mod (hecha, 0.16.1)
Subproyecto Gradle, `neoforge.mods.toml`, clase principal, licencia GPL-3.0 y entrega con `gradlew entregar`.

### Fase 1: el husk se muda (tras el paso 2)
- Sale de Wildlife: `husk.json`, la parte del husk de `Hostiles.java` y su entrada en la etiqueta `horde`.
- Se rehace en Nightfall con la visión nueva (silueta, oscuridad, ver no es reconocer) y las rutas nuevas.
- Primer **interruptor por especie** en la configuración (hostiles.md, apartado 12): quien quiera puede dejar cualquier enemigo con la IA de Minecraft.
- La versión en que se muda debe pedir que Wildlife sea de la misma versión, para que nunca controlen el husk los dos mods a la vez.

### Fase 2 en adelante: el resto, por etapas
Siguen las etapas de hostiles.md (apartado 8), solo con los mobs cuyo reparto está cerrado:

| Etapa | Mobs | Piezas nuevas de la API que necesita (hostiles.md, apartado 11) |
| --- | --- | --- |
| 2 | Zombi, ahogado, esqueleto, stray, bogged, parched | `seek_shade`, `search`, `quickening:melee`, `quickening:ranged`, nadar (ahogado), entradas de entorno |
| 3 | Creeper, araña, araña de cueva | `looked_at`, `target_visibility`, `charged_ability`, trepar, emboscada, feromona "sangre" |
| 4 | Enderman, bruja, slime, cubo de magma, phantom | teletransportarse, saltar, volar, `charged_ability` (pociones), colección de bloques |
| 5 | (Los illagers pasan a Quickening: Folk; ver folk.md) | |
| 6 | Guardián, breeze, creaking | nadar, volar a saltos, `looked_at` (creaking) |
| 7 | Nether y End: piglin zombificado, zoglin, ghast, blaze, esqueleto wither, endermite, shulker | volar, rencor de grupo |
| 8 (nueva) | Gólems de hierro, de nieve y de cobre; ghast feliz; allay | protección de una zona o de alguien, volar (ghast feliz, allay) |

Monturas de no muertos (caballo zombi, caballo esqueleto, camello husk, nautilo zombi) van con su jinete en la etapa que le toque.

**Reparto cerrado el 4 de diciembre** (ver alcance.md). Salen de Nightfall el aldeano zombi y el vex (a Folk) y el pececillo de plata (a Wildlife). Entra el allay, que hoy está en Wildlife y se mudará aquí en la etapa 8, como el husk en la fase 1.

Antes de cada etapa se comprueba la lista con el registro de entidades de Minecraft 26.3.

## Reglas para todo el mod

- **Nightfall no necesita Wildlife.** Funciona solo con la API. Lo que relaciona a enemigos y animales (presas, miedos) se expresa con etiquetas de entidad y con las relaciones de la API, para que valga igual con los animales de Minecraft, con los de Wildlife o con los de otros mods.
- **Aparición como en Minecraft** por ahora (hostiles.md, apartado 15). Nightfall no toca el spawn hasta la población por zona o persistente.
- **Respeta `mobGriefing` y Pacífico** en todo lo que toque bloques o jugadores.
- **Rendimiento:** con 70 enemigos y 100 animales cerca de un jugador, no más de 6 ms por tick de media. Se mide al final de cada etapa.
- Todo lo que pueda servir a otros mods de monstruos va en la API (LGPL), no en Nightfall.
