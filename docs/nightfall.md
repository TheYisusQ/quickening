# Plan de Quickening: Nightfall

Nightfall es el mod de los enemigos de las tres dimensiones, más los gólems y el ghast feliz (reparto en [alcance.md](alcance.md)). El diseño de cada mob está en [hostiles.md](hostiles.md). Este documento dice **en qué orden se hace y qué necesita del motor**.

## Estado

**0.34.0:** hechas la fase 1 y las etapas 2, 3 y 4. Nightfall controla el husk (mudado desde Wildlife), el zombi, el ahogado, los cuatro esqueletos (esqueleto, stray, bogged y parched), el creeper, la araña, la araña de cueva, el enderman, la bruja, el slime, el cubo de magma y el phantom. Cada enemigo tiene su interruptor en la configuración de la API. El aldeano zombi sigue con la IA de Minecraft hasta que lo coja Folk. Lo siguiente es la etapa 6 (guardián, breeze y creaking; la 5 son los illagers, que van a Folk).

Medido en la 0.31.0 (servidor de pruebas en mundo plano, de noche, 70 no muertos y 100 animales de Wildlife, todos pensando a ritmo completo como si hubiera un jugador al lado y con otro servidor y un cliente abiertos en el mismo PC): unos 9-11 ms por tick durante el primer minuto, cuando todos cazan a la vez, y 5,5-6 ms después. Con esos mismos enemigos con la IA de Minecraft, 5 ms (pero sin jugador se quedan quietos); el mundo vacío, 2 ms. El primer minuto queda por encima del objetivo: pendiente de optimizar (sobre todo el movimiento y las rutas de muchos mobs a la vez).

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

### Fase 1: el husk se muda (hecha, 0.31.0)
- Sale de Wildlife: `husk.json`, la parte del husk de `Hostiles.java` y su entrada en la etiqueta `horde`.
- Se rehace en Nightfall con la visión nueva (silueta, oscuridad, ver no es reconocer) y las rutas nuevas.
- Primer **interruptor por especie** en la configuración (hostiles.md, apartado 12): quien quiera puede dejar cualquier enemigo con la IA de Minecraft.
- La versión en que se muda debe pedir que Wildlife sea de la misma versión, para que nunca controlen el husk los dos mods a la vez.

### Etapa 2: cómo quedó (0.31.0)
- **Piezas en la API:** `quickening:melee`, `quickening:ranged` (arco o tridente; distancia preferida, moverse de lado, buscar un sitio con línea de tiro, retroceder y no amontonarse), `quickening:seek_shade`, `quickening:search`, las entradas de entorno y las de apoyo (`lost`, `not`, `target_in_water`, `daylight_burns`...). Los comportamientos propios de Nightfall (gemido, aletargamiento, caza de los no muertos, ahogados y esqueletos) están en `dev.quickening.nightfall.behavior`.
- **Especies:** se generan con `quickening-nightfall/tools/generar_especies.py`.
- **Decisiones tomadas** (lo más fiel a hostiles.md): los no muertos no huyen de quien les pega; solo del gólem si van solos y de quien les cura con pociones (`quickening_nightfall:bane`), y los esqueletos de los lobos. "Perder el rastro" es la entrada `lost` (3 s sin notarlo) más `quickening:search`. Buscan sombra cuando el sol les quemaría (`daylight_burns`), no solo cuando ya les da. Ven algo mejor de noche que los animales (`night_vision` 0,75). Los esqueletos también ven a los aldeanos como presa (todos los humanos son presa, apartado 5 bis).
- **Pendiente:** jinetes (jinete de araña, pollo jinete), los ajustes globales de agresividad y de sombra del apartado 12, y que el primer minuto con muchos enemigos baje de 6 ms. Oír a nadadores y barcas solo se ha probado con el código, no con un jugador de verdad.

### Etapa 3: cómo quedó (0.32.0)
- **Piezas en la API:** entradas `looked_at` y `target_visibility`; la vista usa la visibilidad del objetivo (`WorldVision.visibility`); `Combat.Charged` (preparar, cancelar, descanso); opciones del cuerpo a cuerpo (salto, golpear y apartarse, saciar el hambre); `quickening:stalk`, `quickening:ambush`, `quickening:follow_scent` y `quickening:shelter`; la feromona `quickening:blood` (`world.Blood`).
- **Creeper** (`behavior.Creepers`): la "curiosidad" es el ansia del motor (sube despacio). `creeper_stalk` se acerca por detrás de la presa y se para si alguien le mira (cono de 0,9, con línea de vista). `swell` se hincha a 3 bloques y se desinfla a 6 o tras 1 s sin verla; la explosión es la de Minecraft (respeta `mobGriefing`). Cargado (`quickening_nightfall:powered`, también si le cae un rayo) no se para al mirarle, se hincha a 4,5 y no huye de los gatos.
- **Arañas** (`behavior.Spiders`): trepan con la navegación de Minecraft. Cazan de noche o a oscuras; de día `shelter`. `weave` busca el rincón más cerrado y oscuro a 4 bloques; como mucho 3 telarañas en 8 bloques y 400 en total por dimensión, guardadas en el mundo (`quickening_nightfall:spider_webs`). Cada segundo se mira qué ha caído en ellas: avisa a las arañas a 16 bloques. Si en 5 minutos (6000 ticks) no atrapan nada, se quitan. La emboscada se rinde si la presa ya está en una telaraña.
- **Probado en el servidor:** el creeper acecha a la presa, se hincha al lado, se desinfla si la presa se aleja, huye de un gato y cargado no; la araña caza pollos de noche, se pone a la sombra de día, se defiende si le pegan, teje en un rincón, acude a lo que cae y la telaraña desaparece sola; la araña de cueva muerde y se aparta; el jinete de araña caza con los dos. El creeper se probó contra un aldeano (con un paquete de datos de prueba que lo hacía presa). El "se para si le miras" y el no tejer con `mobGriefing` apagado solo se han comprobado en el código (no hay jugador en el servidor de pruebas).
- **Rendimiento** (58 no muertos, 14 arañas, 6 de cueva, 12 creepers y 100 animales; el PC tenía a la vez otros dos servidores de Minecraft): de 6 a 11 ms por tick de media pasado el primer minuto (20 ms el primer medio minuto). Con creepers y arañas devueltos a la IA de Minecraft daba lo mismo (9 a 11 ms): las piezas nuevas no se notan, pero la medida está por encima del objetivo de 6 ms por la carga del PC y no se puede comparar con la de la etapa 2.
- **Medida repetida en la 0.34.0** con el PC sin otros servidores (solo un cliente de Minecraft abierto): 3 a 4 ms por tick con Quickening y 1,5 a 3 ms con los enemigos en la IA de Minecraft. Por debajo del objetivo de 6 ms.
- **Pendiente:** el pollo jinete; que `follow_scent` gane más a menudo (en la prueba la araña llegó a la vaca herida, pero investigando).

### Etapa 4: cómo quedó (0.34.0)
- **Piezas en la API:** `Movement.Steer` para los mobs con movimiento propio de Minecraft, con `HOP` (slime y cubo de magma: el motor les dice hacia dónde mirar y su control salta) y `GLIDE` (phantom: el motor le cambia el punto hacia el que planea); `Teleport` (a un punto, cerca, lejos, al azar) y `Teleport.Blink`; la necesidad `quickening:collection` y `quickening:collect` (`Collect`, con el enderman de serie); `Combat.Shooter.THROW` para lanzar con el ataque propio del mob. La API abre con su `accesstransformer.cfg` el control de salto del cubo y el punto de vuelo del phantom.
- **Enderman** (`behavior.Endermen`): el rencor no es una relación del JSON. Cada 5 ticks mira si algún jugador le mira a los ojos (mismas reglas que Minecraft, calabaza incluida); si le miran, le pegan o le tiran algo, guarda al culpable 2 minutos (`quickening_nightfall:grudge_until`) y le recuerda como presa mientras dure. `enderman_hunt` es el cuerpo a cuerpo con `Teleport.Blink` (salta si está a más de 16 bloques, sin camino o sin verlo). Mirado de cerca se va a otro sitio. Colecciona con `quickening:collect`.
- **Bruja** (`behavior.Witches`): su casa es donde apareció (`quickening_nightfall:home`); la entrada `quickening_nightfall:far_from_home` la hace volver. Pociones con `Combat.Ranged` y `THROW` (a 4–12 bloques, 1 s de preparación y 3 s de descanso); qué poción y beber son de Minecraft. Malherida, `witch_retreat`.
- **Slime y cubo de magma** (`behavior.Cubes`): `cube_hunt` salta hacia la presa; a jugadores y gólems les hace daño Minecraft al tocarlos, y a los animales el motor. `follow_bigger` lleva a los pequeños con el mayor de su especie; los diminutos (`quickening_nightfall:tiny`) huyen de las ranas.
- **Phantom** (`behavior.Phantoms`): `phantom_circle` da vueltas sobre su punto; `phantom_swoop` da vueltas 16–32 bloques por encima de la presa y se lanza cada 3–7 s; el golpe se mira cada tick. Al lanzarse avisa a los phantoms a 32 bloques. Con un gato a menos de 16 bloques no baja (el gato bufa) y huye.
- **Probado en el servidor:** el slime y el cubo de magma persiguen y se comen un pollo o atacan al gólem; los pequeños van hacia el grande; el enderman coge un bloque y lo deja a más de 12 bloques, y al pegarle desde lejos se teletransporta junto al culpable y le ataca; la bruja lanza lentitud y veneno, se retira y bebe curación malherida, y vuelve a casa; el phantom da vueltas, se lanza, golpea y sube, y con un gato cerca no baja y huye. La bruja y el phantom se probaron contra un aldeano (con un paquete de datos de prueba que lo hacía presa). Que el enderman se enfade al mirarle, que esquive al mirarle de cerca y las flechas solo se han comprobado en el código (no hay jugador en el servidor de pruebas).
- **Rendimiento** (unos 150 mobs: los de la medida de la etapa 3 más 8 endermen, 4 brujas, 8 slimes, 4 cubos de magma y 6 phantoms; los enemigos ya se habían comido parte de los animales; un cliente de Minecraft abierto en el PC): 2 a 3 ms por tick con Quickening, 1,6 a 1,8 ms con los cinco nuevos en la IA de Minecraft y 1,3 a 2,2 ms con todos los enemigos en la IA de Minecraft.
- **Pendiente:** las brujas de un asalto (curar a los illagers) siguen sin hacer nada especial, hasta que Folk tenga los illagers; el phantom no distingue a quien lleva días sin dormir (ataca a cualquier jugador, como el de Minecraft una vez aparecido).

### Fase 2 en adelante: el resto, por etapas
Siguen las etapas de hostiles.md (apartado 8), solo con los mobs cuyo reparto está cerrado:

| Etapa | Mobs | Piezas nuevas de la API que necesita (hostiles.md, apartado 11) |
| --- | --- | --- |
| 2 (hecha, 0.31.0) | Zombi, ahogado, esqueleto, stray, bogged, parched | `seek_shade`, `search`, `quickening:melee`, `quickening:ranged`, nadar (ahogado), entradas de entorno |
| 3 (hecha, 0.32.0) | Creeper, araña, araña de cueva | `looked_at`, `target_visibility`, `charged_ability`, trepar, emboscada, feromona "sangre" |
| 4 (hecha, 0.34.0) | Enderman, bruja, slime, cubo de magma, phantom | teletransportarse, saltar, volar, `charged_ability` (pociones), colección de bloques |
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
