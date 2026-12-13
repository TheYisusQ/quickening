# Rework de los animales (Quickening: Wildlife)

Plan, sin código todavía. Es el paso 2 del orden de trabajo ([hostiles.md](hostiles.md), apartado 13): primero el motor hace las rutas nuevas, los giros progresivos y la visión en dos pasos ([rutas.md](rutas.md), [vision-y-giros.md](vision-y-giros.md)); después se rehacen los animales para aprovecharlo. El reparto de mobs está en [alcance.md](alcance.md).

## 1. De dónde partimos (0.16.0)

- **37 animales** con el cerebro de Quickening (la IA de Minecraft apagada por completo), más el husk, que sale de Wildlife hacia Nightfall después de este rework.
- Las especies se escriben en JSON y se generan con `quickening-wildlife/tools/generar_especies.py` (plantillas: herbívoro, depredador, pez, instinto según la presión de depredadores).
- Comportamientos propios en `behavior/`: pastar, ramonear, forrajear, territorio, llamadas, abejas, posarse, ocio y los gestos de cada especie (`Specials`).
- El movimiento lo sigue haciendo la navegación de Minecraft (A\*, de centro a centro de bloque, giros casi instantáneos). Solo el murciélago y el calamar tienen movimiento propio.
- La vista sabe al instante qué es cada cosa que ve.

El rework **no rehace las decisiones** (necesidades, utilidad, manadas, instintos): eso funciona. Rehace **cómo se mueven y cómo perciben**, y los comportamientos que dependen de ello.

## 2. Animales que entran

| Animal | Notas |
| --- | --- |
| **Strider** | Anda sobre la lava; fuera de ella tiene frío, tirita y va lento, así que vuelve a la lava. Se agrupa en la lava. Le atraen los hongos deformados. Huye poco (casi nadie le caza en la lava). Necesita que las rutas sepan **andar sobre lava** (sección 5). |
| **Hoglin** | Herbívoro grande y agresivo del bosque carmesí. Come hongos carmesí (pasta como la vaca, pero en nylium). Manada con el más fuerte delante. Embiste a quien entra en su sitio (reutiliza la embestida de la cabra). Huye de los hongos deformados, los portales y las anclas de reaparición, como en Minecraft. Los piglins (Folk) le cazan; se coordina con ese hilo. Fuera del Nether se convierte en zoglin, que es de Nightfall. |
| **Lepisma** (pececillo de plata) | Decidido por el autor el 4 de diciembre: es un bicho, no un monstruo. Vive escondida en la piedra (bloques infestados) y sale cuando rompen su escondite. Si atacan a una, suelta la feromona de alarma y las de alrededor salen en enjambre (reutiliza el sistema de las abejas). Sola y sin amenaza, huye y se vuelve a meter en la piedra. Ataca a quien rompe su escondite, no caza por hambre. |

**Reparto de ambiguos** (decidido por el autor el 4 de diciembre): el gato y las llamas (también la del vendedor ambulante) siguen en Wildlife y la lepisma entra. El **allay sale de Wildlife** y va a Nightfall, igual que el husk: se quita de Wildlife en la etapa R5, cuando Nightfall lo tenga, para que no pase un tiempo con la IA de Minecraft.

Antes de programar se confirma la lista completa con el registro de entidades de 26.3, por si hay algún animal nuevo.

## 3. Movimiento por especie

Cada especie recibe su bloque `locomotion` (nombres de [vision-y-giros.md](vision-y-giros.md), se confirman con el hilo del motor). Valores de partida, en grados por segundo:

| Grupo | Ejemplos | Giro andando | Giro al correr | Notas |
| --- | --- | --- | --- | --- |
| Muy ágil | conejo, rana, renacuajo, gallina, loro, lepisma | 600+ | 400 | El conejo y la rana cambian de dirección en el salto. |
| Ágil | zorro, gato, ocelote, lobo, armadillo, ajolote | 360 | 180 | Gatos y zorros giran rápido al saltar sobre la presa. |
| Normal | oveja, cerdo, cabra, panda, abeja | 240 | 120 | |
| Lento | vaca, champiñaca, llama, oso polar, tortuga, hoglin | 160 | 70 | |
| Muy lento | caballo, burro, mula, camello, sniffer, strider | 120 | 45 | El caballo al galope traza curvas amplias. |
| Agua y aire | peces, calamares, delfín, nautilo, murciélago | Según especie | | Pasan al nado y vuelo 3D del motor. |

Andar hacia atrás, como decidió el autor: los cuadrúpedos reculan unos pocos bloques, despacio (25-35 %), solo para encarar un peligro. Los pequeños no lo necesitan.

## 4. Comportamientos que cambian

**Con las rutas y los giros nuevos**
- **Huir de verdad:** la presa ágil esquiva en zigzag y el depredador lento se pasa de largo. Un conejo puede escapar de un lobo cambiando de dirección; un caballo no puede girar en seco y huye en línea. Esto hace la caza más justa y bonita sin tocar las decisiones.
- **Retroceder encarando** (comportamiento nuevo): la vaca ante un lobo, la cabra antes de embestir, el lobo o el oso acorralados, el hoglin antes de cargar. Reculan mirando la amenaza en vez de darle la espalda.
- **Rebaños:** se apartan un poco unos de otros en vez de amontonarse en un bloque; siguen al líder en fila suelta.
- **Preferencias de ruta:** las presas evitan los claros si hay amenazas cerca; las ovejas y vacas prefieren pasar por hierba; el zorro y el gato acechan por la vegetación; el strider va por lava.
- **Persecución:** el lobo, el zorro y el oso usan el área alrededor del objetivo para recalcular poco.
- **Murciélago y calamar:** se quita su movimiento propio y pasan al vuelo y nado 3D del motor; lo mismo para peces, delfín, tortuga, ajolote, nautilo, abeja y loro.

**Con la visión en dos pasos**
- **Dudar de noche:** una vaca ve una figura humanoide y no sabe si es un zombi o el granjero; se queda alerta, levanta la cabeza y, si se acerca, se aparta. El centinela del rebaño es quien primero decide.
- **Visión nocturna por especie:** buena en gato, ocelote, zorro, lobo y murciélago; mala en los animales de granja. Esconderse de una oveja de noche es fácil; de un zorro, no.
- **Acecho:** el zorro y el gato agachados se ven peor; la presa tarda en reconocerlos. La rana y el ajolote quietos pasan desapercibidos.
- **Otros sentidos ganan peso:** el olfato (feromonas y viento) y el oído compensan la vista mala de noche.

**Con los hostiles (coordinado con Nightfall)**
- Los hostiles ya son amenaza para todos los animales que tienen instinto (el motor trata como amenaza a cualquier monstruo que no esté en la lista de la especie). Los que no tienen instinto (champiñaca, sniffer, oso polar) solo temen lo que les golpea. Revisado en R1: no hace falta añadirlos uno a uno.
- Marca de olor de peligro: los animales evitan las zonas donde les atacaron.

## 5. Qué necesita Wildlife del motor

Para el hilo del motor, en este orden de importancia:

1. Bloque `locomotion` en el JSON (giro andando y corriendo, aceleración, girar parado, velocidad de lado y hacia atrás, máximo de retroceso).
2. Que un comportamiento pueda pedir **mirar hacia un sitio y moverse hacia otro** (para retroceder encarando).
3. **Costes de ruta por especie** desde el JSON: por bloque o etiqueta (hierba, nylium, lava), cielo abierto, cercanía a amenazas conocidas.
4. **Separación entre vecinos** activable por especie.
5. **Saltos** como forma de moverse (conejo, rana) y **andar sobre lava** (strider).
6. **Nado y vuelo 3D** para sustituir el código del murciélago y del calamar.
7. Visión: valor de **visión nocturna** por especie, **silueta** por tipo de entidad, y una entrada para decisiones tipo "lo he visto pero no sé qué es" (para el comportamiento de alerta).

## 6. Lo que se puede hacer ya, sin esperar al motor

- Confirmar la lista de animales con el registro de 26.3.
- **Strider, hoglin y lepisma** con el sistema actual (con la navegación de Minecraft de momento; el strider ya sabe andar por lava con ella).
- Preparar en el generador los valores de `locomotion` y visión nocturna de cada especie, para activarlos en cuanto el motor los lea (los nombres se acuerdan antes con el hilo del motor).
- Revisar el instinto de cada especie con la lista de hostiles de Nightfall.
- Preparar la prueba de rendimiento (unos 110 animales, como en la 0.9.1) para comparar antes y después.

## 7. Estado de R1 (4 de diciembre)

Programado, pendiente de compilar y probar en el PC del autor:
- **Movimiento por especie** (`locomotion`), **visión nocturna** (`vision`) y **preferencias de camino** (`path_costs`) en el JSON de cada animal, generados por `tools/generar_especies.py`.
- **Ante una figura sin reconocer:** las presas se ponen alerta (`quickening_wildlife:wary`: la miran y reculan si se acerca), los cazadores van a mirar (`quickening:investigate`) y los que nada temen la ignoran (champiñaca, sniffer, abeja, allay, lepisma).
- **Strider** (vuelve a la lava si tiene frío), **hoglin** (pasta en el nylium, carga y lanza, teme los hongos deformados) y **lepisma** (se esconde en la piedra, alarma y enjambre).

R1 entregada en la 0.18.0.

## 7 bis. Estado de R2 (4 de diciembre)

Probado en servidor y entregado en la 0.19.0:
- **Huida en zigzag** (`quickening_wildlife:flee_zigzag`): conejo, gallina, rana y lepisma. Lejos del peligro van rectas; a menos de 8 bloques quiebran a un lado y a otro (35-70°) cada medio segundo o un segundo.
- **Recular encarando** (`quickening_wildlife:retreat`): vaca, champiñaca, oveja, cerdo, cabra, llamas, panda, hoglin, lobo, zorro, gato, ocelote, camello, sniffer y tortuga. Con la amenaza a distancia la miran y se apartan despacio; si se acerca a menos de su distancia de pánico (de 4 a 10 bloques según lo valiente que sea), se dan la vuelta y corren. Caballos, burros y mulas siguen huyendo a la carrera.
- **La cabra coge carrerilla:** si quien la molesta está a menos de 4 bloques, recula encarándolo antes de embestir.
- **Rebaños en fila suelta** (`quickening_wildlife:trail_leader`): cada animal sigue al líder en su propio hueco detrás de él.

Ajustes tras probarlo:
- Los quiebros y el recular van en **línea recta** hacia el lado elegido (bloque a bloque, parando ante paredes o agua). Los sitios al azar de Minecraft se desvían hasta 90°: el conejo llegaba a quebrar hacia el lobo y la vaca intentaba recular de lado, cosa que no sabe hacer (`strafe_speed` 0), y no se movía.
- El conejo huye a 2,2: por debajo, el conejo de Minecraft espera medio segundo entre salto y salto y cualquier lobo lo alcanza. Agotado vuelve a los saltos lentos.
- Recular va **por tandas**: unos 3 bloques de espaldas, una pausa de 2,5 s mirándolo y otra vez. Si viene de correr, acaba la carrera antes de volver a encararlo.
- La cabra recula en línea recta antes de embestir.
- Medido: con el zigzag el lobo falla 7 de 24 bocados al conejo (antes 0); con la gallina, apenas cambia (la arena de pruebas la acorrala pronto). Un rebaño de 7 ovejas queda en un óvalo de unos 9 × 4 bloques (sin `trail_leader` se dispersaban por 28 × 20).

## 7 ter. Estado de R3 (5 de diciembre)

Probado en servidor y entregado en la 0.20.0:
- **Acecho:** el zorro, el gato y el ocelote se agachan antes de que la presa pueda oírlos (a su oído más dos bloques, como poco a 12: 20 bloques ante un conejo, 14 ante una gallina) y no se levantan hasta que se aleja tres bloques más. Agachados pisan con cuidado (no se les oye) y la vista del motor los ve peor. Si la presa está alerta y mira hacia ellos, se quedan quietos. Al saltar, morder o dejar de acechar se ponen de pie.
- **Centinelas:** si el que vigila ve una figura que no reconoce, la mira y avisa a su rebaño (una vez por figura, a 24 bloques) para que se pongan alerta sin huir. Si la reconoce como amenaza, da la alarma como antes.
- **Arreglo de R2:** en `retreat`, el "cerca" llega hasta el alcance de vista de la especie: la vaca ya no duda entre recular y pasear hacia los 12 bloques.

Arreglos y ajustes tras probarlo:
- Minecraft volvía a poner de pie a los cazadores en cada tick (el zorro si no tiene objetivo; el gato y el ocelote según un control de movimiento que Quickening no usa) y el motor no piensa en todos los ticks: no se agachaban nunca. Ahora se repite al final de cada tick.
- Se agachaban a 12 bloques, pero el conejo los oye a 18: ya los había oído llegar. De ahí el alcance según el oído de la presa.
- Al morir la presa, el cazador se quedaba parado recordándola; ahora la olvida y sigue con lo suyo.
- Medido (conejo quieto, zorro acercándose): de pie lo detecta a 17 bloques de día y de noche (por el oído); agachado, a 10 de día (lo ve, sin reconocerlo, y se pone alerta) y a 9 de noche (por el olfato). Con el conejo alerta mirándolo, el zorro se para.
- Centinela de noche con el jugador quieto a 11 bloques: lo mira y el resto del rebaño pasa a alerta sin huir (las ovejas a más de 16 bloques siguen pastando). Las ovejas no temen al jugador: al reconocerlo vuelven a pastar. Con un lobo: alerta a 13 bloques; a 5 lo reconocen y todo el rebaño recula.
- La vaca ante un lobo a 12-16 bloques recula los 30 segundos seguidos, sin pasear.
- En campo abierto el acecho rara vez acaba en caza: la presa, en cuanto reconoce al cazador, mantiene la distancia. Es lo esperado.

## 7 quater. Estado de R4 (6 de diciembre)

Con el nado y vuelo en 3D del motor (0.21.0). Probado en servidor y entregado en la 0.22.0:
- **Huida a quiebros en 3D** (`quickening_wildlife:flee_dart`): bacalao, salmón, pez tropical, renacuajo y calamares salen disparados con quiebros a los lados y arriba o abajo, cada 0,5-1 s. Al empezar avisan a su banco a 8 bloques, que huye a la vez.
- **Bancos y bandadas:** bacalao, salmón, pez tropical, calamar, loro y delfín siguen al líder en su hueco (`trail_leader`, ya en 3D).
- **Preferencias de camino en 3D:** los peces pequeños nadan entre algas y hierba marina; el calamar brillante prefiere lo hondo; murciélago y ajolote prefieren ir a cubierto.
- **Pasear a cubierto** (`quickening_wildlife:wander_cover`, nuevo): de seis sitios al azar elige el que más le gusta según sus `path_costs` (el bloque donde acaba y la luz del cielo que le llega, que bajo el agua baja con la profundidad). Lo usan bacalao, salmón, pez tropical, renacuajo, calamar, calamar brillante, ajolote y murciélago.
- El murciélago y el calamar ya no tienen movimiento propio (lo quitó el motor); colgarse, la tinta, el salto del delfín y acompañar barcos siguen y funcionan con el movimiento nuevo.
- Fuera, como en el motor: la tortuga (sigue con la navegación de Minecraft).

Arreglos y ajustes tras probarlo:
- Las preferencias de camino solo cambiaban **por dónde** iban, no **adónde**: el paseo del motor elige sitios sin mirarlas y los bacalaos pasaban solo un 11 % del tiempo entre las algas (que eran el 41 % del tanque). Con `wander_cover`, un 95 % (todo el tiempo una vez llegan).
- **El calamar no paseaba:** el paseo del motor no le encuentra sitio (Minecraft no le da destinos de nadador) y se quedaba quieto hasta que le atacaban. `wander_cover` busca, si hace falta, un sitio cualquiera del agua.
- **Ajolote:** Minecraft solo le da sitios en la superficie y se quedaba arriba; ahora la mitad de los sitios que mira son de cualquier parte del agua. Además, nadando rápido podía quedarse dando vueltas alrededor de un punto muy cercano sin tocarlo (decenas de segundos): ya no elige sitios a menos de 3 bloques y, si en 10 s no ha llegado, cambia de destino.
- **Quiebros contra el fondo o la superficie:** si el quiebro le metía en el suelo o le sacaba del agua, se quedaba pegado; ahora lo hace al revés en vertical (o recto), y si no hay salida lo vuelve a intentar al momento.
- **Tinta:** buscaba otro sitio en cada pensamiento (tirones) y, como Minecraft no le encuentra sitio al calamar, a veces no se movía; ahora suelta un solo chorro recto lejos del atacante: 7 bloques en 1 s.
- **Allay:** volvía a recoger al instante el objeto que acababa de soltar al jugador; ahora el objeto tarda 2 s en poderse recoger.
- Medido: un banco de 8 bacalaos ante el jugador acercándose: 4 empiezan a huir en el mismo medio segundo y el resto en 2 s; se reparten por arriba y abajo sin quedarse en el fondo, y a los 40 s están otra vez juntos (en 7 × 9 bloques). Los peces tropicales que están a más de 10 bloques del peligro no huyen aunque el banco se avise (es el alcance de "cerca"). Calamar brillante: de media a 1,4 bloques del fondo (el calamar normal, a media agua). Delfines: acompañan la barca a los dos lados, 7 saltos en 16 s, y con poco aire salen a respirar. Murciélagos: colgados del techo de día, volando de noche, y al amanecer se vuelven a colgar. Loros: la bandada se queda en unos 10 × 10 bloques. Abeja: poliniza, entra en la colmena y deja miel. Allay: recoge diamantes (no la piedra) y se los lleva al jugador. Ajolote: caza 3 peces en unos 35 s, sale del agua y vuelve. Rutas: como mucho 1,9 ms por segundo en total, sin atascos.
- Arreglado en el motor en la 0.23.0: `Movement.randomTarget` ya da sitios bajo el agua al calamar y al ajolote, y el radio de llegada al final de la ruta depende del radio de giro (los nadadores rápidos ya no orbitan el punto).

## 7 quinquies. Depredadores al paso (6 de diciembre)

El autor probó el juego y vio que los lobos corrían todo el rato. Ahora los depredadores (lobo, zorro, gato, ocelote y oso polar) ahorran energía: pasean al paso (`prowl`, 0,6), recorren el territorio al trote suave (`roam`, 0,75), siguen al líder andando y solo aprietan si se quedan a más de 24 bloques (`pack_follow`), y marcan o entierran comida sin prisa. El lobo y el oso cazan acercándose al paso y solo corren en los últimos 12 bloques (`chase`). Huir y defenderse siguen a la carrera.

## 7 sexies. Estado de R5 (6 de diciembre, probada en la 0.26.0)

- Quitados los rodeos de `wander_cover` (sitios en cualquier parte del agua, distancia mínima y rendirse a los 10 s): el motor 0.23.0 ya da sitios bajo el agua y ajusta la llegada al radio de giro.
- Probado sin los rodeos (0.26.0): los bacalaos pasan el 85 % del tiempo entre las algas (100 % en la segunda mitad, cuando ya han llegado; antes 95 %); calamar y calamar brillante nunca se quedan quietos (0 de 105 tomas de 5 s, 4,3 bloques por toma de media; el brillante sigue en lo hondo); el ajolote no sube a la superficie (0 %) ni da vueltas a un punto (0 de 24 ventanas de 8 s).

### Medición de rendimiento (R5, 0.26.0)

**Prueba:** 110 animales en un cercado de 64 × 40 bloques con muros, vallas, una charca, un muro bajo y una colina de tres alturas, más un tanque de agua con algas, otro para los ajolotes y un corral del Nether con lava. Especies: 12 ovejas, 10 vacas, 10 cerdos, 12 gallinas, 8 conejos, 5 caballos, 5 cabras; 4 lobos y 4 zorros en su propio cercado (ven a las presas pero no llegan a ellas, para que no cambie el número de animales); 10 bacalaos, 4 calamares, 2 delfines, 4 ajolotes; 6 abejas con colmena y flores, 4 loros, 5 murciélagos; 3 striders y 2 hoglins. Un jugador falso en medio (los animales piensan según la distancia a él, como en el juego). 3 minutos de día y 3 de noche tras 30 s de arranque. Comparado con los mismos animales y la IA de Minecraft (las especies de Quickening vaciadas en el mismo servidor). Se midió el tiempo de cada tick del servidor entero y el de cada animal.

| Tanda | Quickening media / p99 / máx. | Minecraft media / p99 / máx. | Media |
| --- | --- | --- | --- |
| 1, día | 3,55 / 9,2 / 28,0 ms | 3,27 / 7,9 / 25,9 ms | ×1,09 |
| 1, noche | 3,67 / 9,7 / 37,7 ms | 2,83 / 5,5 / 15,6 ms | ×1,30 |
| 2, día | 5,11 / 15,3 / 24,1 ms | 3,88 / 6,9 / 25,3 ms | ×1,32 |
| 2, noche | 5,25 / 16,0 / 26,2 ms | 3,46 / 6,1 / 29,5 ms | ×1,52 |

(La tanda 2 se hizo con el PC más cargado: todo subió, también Minecraft. Con la IA de Minecraft los zorros y lobos saltan las vallas y se comen unas 20 gallinas y conejos en el primer minuto, así que Minecraft trabajó con menos animales; la comparación favorece a Minecraft.)

- **Media:** entre 1,1 y 1,5 veces Minecraft. Dentro del objetivo (el doble como mucho).
- **Picos:** el máximo es parecido al de Minecraft (24-38 ms frente a 16-30 ms), siempre por debajo de los 50 ms de un tick, así que no se notan tirones. El percentil 99 es de 1,2 a 2,6 veces el de Minecraft: vienen de las rutas del motor, sobre todo de noche (rutas más largas: 316-335 bloques explorados y 1,2-1,8 ms cada una, frente a 124-126 bloques y 0,6-0,8 ms de día).
- **Rutas:** de día unas 36 por segundo (21-29 ms por segundo en total, 1,1-1,5 ms por tick); de noche 21-23 por segundo (25-40 ms por segundo).
- **Lo que más cuesta:** por especie, las más numerosas (ovejas, vacas, caballos, gallinas y cerdos, 0,3-0,45 ms por tick cada grupo). Por animal, el caballo (55-70 µs por tick) y, de noche, el ajolote (120 µs). Por acción: beber (`quickening:drink`, 45-70 µs: muchas vacas en una charca pequeña) y cazar del ajolote (`quickening:hunt`, 200 µs: ve presas en el tanque de al lado y no puede llegar). Las dos son del motor; avisado: rehacen la ruta muchas veces cuando el destino no se alcanza.
- **Arreglado en Wildlife:** `trail_leader` (seguir al líder) rehacía la ruta en cada tick cuando ya había llegado o el hueco detrás del líder no se alcanza (dentro de una valla o del agua): de 115-125 µs a 43-53 µs por tick. `wallow` (revolcarse del cerdo) pedía la ruta en cada tick hacia el centro de la charca, que no se alcanza: era la acción más cara (178 µs por tick) y ya no aparece entre las que más cuestan.
- **Husk y allay:** no se quitan de Wildlife hasta que Nightfall los tenga, para que nunca pasen una temporada con la IA de Minecraft. El husk se muda en la fase 1 de Nightfall (docs/nightfall.md), que quitará `husk.json`, la parte del husk de `Hostiles.java` y su entrada en la etiqueta `horde` en la misma versión en que lo añada. El allay se mudó en la etapa 8 de Nightfall (0.38.0), de la misma forma: se quitaron `allay.json` y `Specials.Fetch` de Wildlife.

## 8. Etapas

| Etapa | Qué | Depende de |
| --- | --- | --- |
| R1 | Strider, hoglin, lepisma, datos de movimiento y visión en el JSON, hostiles como amenaza | Nada (los datos se activan después) |
| R2 | Animales de tierra con rutas y giros nuevos: huidas, retroceder encarando, rebaños, preferencias | Rutas y giros del motor |
| R3 | Visión en dos pasos: dudas de noche, acecho, centinelas (probada, 0.20.0) | Visión del motor |
| R4 | Nadadores y voladores (probada, 0.22.0) | Nado y vuelo 3D del motor |
| R5 | Medir rendimiento, ajustar y entregar (probada, 0.26.0); después, el husk y el allay pasan a Nightfall | Todo lo anterior |

Cada etapa se prueba en servidor antes de darla por buena.
