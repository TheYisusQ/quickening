# Plan de Quickening: Nightfall

Nightfall es el mod de los enemigos de las tres dimensiones, más los gólems y el ghast feliz (reparto en [alcance.md](alcance.md)). El diseño de cada mob está en [hostiles.md](hostiles.md). Este documento dice **en qué orden se hace y qué necesita del motor**.

## Estado

**0.37.0:** hechas la fase 1 y las etapas 2, 3, 4, 6 y 7. Nightfall controla el husk (mudado desde Wildlife), el zombi, el ahogado, los cuatro esqueletos (esqueleto, stray, bogged y parched), el creeper, la araña, la araña de cueva, el enderman, la bruja, el slime, el cubo de magma, el phantom, el guardián, el breeze, el creaking, el piglin zombificado, el zoglin, el ghast, el blaze, el esqueleto wither, el endermite y el shulker. Cada enemigo tiene su interruptor en la configuración de la API. El aldeano zombi sigue con la IA de Minecraft hasta que lo coja Folk, y el guardián anciano hasta Quickening: Bosses. Lo siguiente es la etapa 8 (gólems, ghast feliz y allay; la 5 son los illagers, que van a Folk).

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

### Etapa 6: cómo quedó (0.36.0)
- **Piezas en la API:** `NeedType.optIn` (una necesidad que solo sube en las especies que la nombran en `need_rates`; las demás la tienen a 0). La colección pasa a ser así, con ritmo base 1/300 y valor inicial 0: el enderman la declara y nadie más tiene que apagarla. `VanillaBrain`: la acción devuelve el cerebro de Minecraft del mob (`QuickeningControl.delegate`) y le pone como objetivo el que elige Quickening; al terminar se lo quita y borra objetivo, ruta y pose. `QuickeningControl.keepSensors`: el cerebro de Minecraft sigue apagado pero sus sentidos siguen llenando la memoria. `Combat.GUARDIAN_BEAM` (el rayo como `Combat.Charged`; la API abre `Guardian.setActiveAttackTarget`).
- **Guardián** (`behavior.Guardians`): su casa es donde apareció (`Homes`, compartido con la bruja); si es dentro de un monumento (`quickening_nightfall:in_monument`) su territorio es de 32 bloques, si no de 16, más 8 de margen. `guardian_beam` solo va a por presas dentro del territorio: carga 4 s (80 ticks, como Minecraft), se cancela si la presa pasa de 18 bloques o deja de verla 1 s, y descansa 2 s entre rayos sin acabar la acción. Entre rayos se queda a unos 8 bloques y se aparta si la presa está a menos de 4. `guardian_home` le devuelve a casa. Presas: jugador, calamares y ajolote. El guardián anciano no tiene especie.
- **Breeze** (`behavior.Breezes`): `breeze_fight` es un `VanillaBrain`: durante la pelea mandan sus saltos, cargas de viento y deslizarse de Minecraft. Fuera de ella, Quickening (vagar, investigar ruidos, buscar). Presas: jugador y gólem de hierro. Devolver proyectiles es de Minecraft y no depende de quién mande.
- **Creaking** (`behavior.Creakings`): sus sentidos de Minecraft siguen activos para que su `checkCanMove` vea a los jugadores. Su navegación y su control de movimiento son los de Minecraft (no pasan de 32 bloques del corazón y no se mueven si está quieto), así que Quickening solo pone el destino. `creaking_wander` (velocidad 0,3, como Minecraft) y `creaking_hunt` van envueltos para no hacer nada mientras le miran; la caza solo si está despierto (`quickening_nightfall:active`).
- **Probado en el servidor:** dos guardianes en una piscina matan a los calamares con el rayo (se ve la carga; dos rayos de 7 de daño), se quedan a 6–10 bloques de la presa y vuelven a casa; los guardianes y los demás enemigos tienen la colección a 0. Dos breezes pelean contra un gólem de hierro con sus cargas de viento y saltos (el gólem baja de 100 a 88 de vida en 30 s) y, al quitar el gólem, buscan y vuelven a vagar. El creaking vaga despacio y uno ligado a un corazón que no existe muere al momento, como en Minecraft. Que se quede quieto al mirarle, que se despierte y persiga, y devolver proyectiles solo se han comprobado en el código (no hay jugador en el servidor de pruebas).
- **Rendimiento** (unos 290 mobs: los de las medidas de las etapas 3 y 4 más 6 guardianes, 4 calamares, 4 breezes y 4 creakings; sin otros servidores de Minecraft; abiertos en el PC: Discord, Opera, un editor de código y las apps de Claude): 3,6 a 4,4 ms por tick con Quickening, 3,1 a 3,6 ms con los tres nuevos en la IA de Minecraft y 2,2 a 2,4 ms con todos los enemigos en la IA de Minecraft.
- **Pendiente:** el guardián no distingue un monumento ya saqueado; el breeze no huye malherido (en Minecraft tampoco).

### Etapa 7: cómo quedó (0.37.0)
- **Piezas en la API:** `Grudge` (rencor): cada mod lo activa por tipo con `Grudge.enable(tipo, Rule(ticks, shareRadius, reach))`. Pegar o lanzar un proyectil que le da provoca solo; otras provocaciones con `Grudge.provoke` (la mirada del enderman). Se guarda en el mob (`quickening:grudge_until` y `quickening:grudge_target`); mientras dura, cada segundo recuerda al culpable como presa si está a menos de `reach`; con `shareRadius` se lo cuenta a los de su tipo que no estén ya enfadados con él; a los `NeutralMob` de Minecraft también les pone su enfado. El rencor del enderman pasa a ser este. `Movement.FLOAT` (el control de vuelo del ghast; al parar se le da su propio sitio para que no siga empujando). `Combat.Standoff` (habilidad con carga guardando la distancia; el guardián lo usa ahora en vez de su código propio). `Combat.GHAST_FIREBALL`, `Combat.SHULKER_BULLET` y `Combat.shulkerPeek`. `VanillaBrain` también devuelve las órdenes de Minecraft (no solo el cerebro) y al terminar para las que quedaron a medias. La API abre con su `accesstransformer.cfg` `Mob.goalSelector`, `Mob.targetSelector` y el caparazón del shulker.
- **Piglin zombificado:** sin presas por relación; caza solo a quien le provoca (rencor de 40 s, compartido a 32 bloques, sabe dónde está hasta 48). Usa `undead_hunt`.
- **Zoglin:** casi todo es presa (humanos, animales, gólems, piglins, hoglins, strider, zorros, lobos y algunos no muertos); `quickening:melee` con el golpe de Minecraft que lanza.
- **Esqueleto wither:** como los esqueletos pero cuerpo a cuerpo (`quickening:melee`), sin sombra, con piglins como presa.
- **Ghast** (`behavior.Nether`): `ghast_float` (`Wander` de 16 bloques con `FLOAT`) y `ghast_fireball` (`Standoff` con `GHAST_FIREBALL`: 1 s de carga, 2 s de descanso, a unos 20 bloques, se aleja a menos de 10). Mira hacia donde va o a su objetivo, como su orden de Minecraft.
- **Blaze:** `blaze_fight` es un `VanillaBrain`; rencor compartido a 16 bloques.
- **Endermite:** `quickening:melee` y huye de los endermen (`flee`).
- **Shulker:** `shulker_fight` (`Charged` con `SHULKER_BULLET`, 1 s apuntando y 2,5 s de descanso, a 20 bloques; cierra al terminar) y `shulker_peek` (se asoma 1–3 s); rencor compartido a 16 bloques.
- El cubo de magma ya se hizo en la etapa 4. El hoglin y el strider son de Wildlife y los piglins de Folk.
- **Probado en el servidor** (con un paquete de datos de prueba que hacía presa al aldeano para el ghast, el blaze y el shulker): al dañar un piglin zombificado por un aldeano, los tres de alrededor lo matan y el que estaba a 56 bloques no se entera; el zoglin se come vacas; el esqueleto wither ataca a un piglin y le pone el efecto de marchitar; el ghast se queda a 20–35 bloques y mata al aldeano a bolas de fuego; el blaze le quita vida con sus ráfagas y, sin presa, vuelve a vagar; el shulker abre el caparazón, dispara (el aldeano levita) y lo cierra al acabar; el endermite huye del enderman. Con jugadores no se ha probado (no hay jugador en el servidor de pruebas).
- **Rendimiento** (unos 310–330 mobs: los de las medidas de las etapas 3, 4 y 6 más 8 piglins zombificados, 3 zoglins, 3 ghasts, 4 blazes, 4 esqueletos wither, 4 endermites y 4 shulkers; sin otros servidores ni clientes de Minecraft; abiertos en el PC: Discord y Opera): 5,6 a 7,3 ms por tick con Quickening el primer minuto (con peleas y explosiones de ghast) y 4,1 a 4,6 ms una vez calmado; 4,7 a 6,9 ms con los siete nuevos en la IA de Minecraft, y 4,1 a 4,2 ms con todos los enemigos en la IA de Minecraft. Por debajo del objetivo de 6 ms salvo en el primer minuto de peleas, que también pasa con la IA de Minecraft.
- **Pendiente:** el piglin zombificado no se enfada con quien mata a un piglin cercano (en Minecraft tampoco, salvo el golpe); el ghast sigue a la presa a su altura cuando la pierde de vista (podría quedarse más alto).

### Fase 2 en adelante: el resto, por etapas
Siguen las etapas de hostiles.md (apartado 8), solo con los mobs cuyo reparto está cerrado:

| Etapa | Mobs | Piezas nuevas de la API que necesita (hostiles.md, apartado 11) |
| --- | --- | --- |
| 2 (hecha, 0.31.0) | Zombi, ahogado, esqueleto, stray, bogged, parched | `seek_shade`, `search`, `quickening:melee`, `quickening:ranged`, nadar (ahogado), entradas de entorno |
| 3 (hecha, 0.32.0) | Creeper, araña, araña de cueva | `looked_at`, `target_visibility`, `charged_ability`, trepar, emboscada, feromona "sangre" |
| 4 (hecha, 0.34.0) | Enderman, bruja, slime, cubo de magma, phantom | teletransportarse, saltar, volar, `charged_ability` (pociones), colección de bloques |
| 5 | (Los illagers pasan a Quickening: Folk; ver folk.md) | |
| 6 (hecha, 0.36.0) | Guardián, breeze, creaking | nadar, cerebro de Minecraft dentro del sistema (breeze), sentidos de Minecraft (creaking), necesidades solo para quien las declara |
| 7 (hecha, 0.37.0) | Nether y End: piglin zombificado, zoglin, ghast, blaze, esqueleto wither, endermite, shulker | flotar (`FLOAT`), rencor de grupo (`Grudge`), distancia (`Standoff`) |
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
