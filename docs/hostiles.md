# Plan de comportamiento de los mobs hostiles

Documento de diseño, sin código. Recoge cómo encajan los hostiles en el sistema unificado de Quickening, qué hace cada especie y qué le falta a la API. Parte de lo que ya funciona en la 0.16.0 (el husk) y del orden de trabajo acordado. Las decisiones que siguen abiertas están al final.

## 1. Idea general

Los hostiles usan **el mismo cerebro que los animales**: percepción, necesidades, decisión por utilidad y acciones. No hay un segundo sistema ni excepciones por tipo de IA de Minecraft. Lo que cambia es el JSON de cada especie y unos pocos comportamientos propios en Wildlife.

Tres reglas guían todo el plan:

1. **Cada hostil quiere algo, y por eso actúa.** Un zombi no ataca porque sí: tiene ansia. Una araña tiene hambre de verdad. Un enderman colecciona bloques y defiende su espacio. Si no quiere nada, no hace nada (se aletarga, descansa o deambula).
2. **El instinto depende de su naturaleza.** Igual que con los animales y la presión de depredadores: los no muertos no temen morir (no huyen salvo de lo que los destruye, como el sol o el gólem), los seres vivos (arañas, brujas, illagers) sí tienen instinto de supervivencia y se retiran malheridos.
3. **Siguen siendo Minecraft.** El juego tiene que seguir siendo justo y divertido. Los hostiles serán más listos, pero avisan (sonidos, gestos) y no hacen trampas: solo saben lo que ven, oyen o huelen. Se respetan las reglas del juego: dificultad, `mobGriefing`, Pacífico, botín, aparición (spawn) y asaltos.

## 2. Percepción

Los sentidos ya existen (vista, oído, olfato, ruidos y luces con contraste). Para los hostiles se añaden o amplían:

- **Ver no es reconocer.** Con poca luz o desde lejos el mob solo distingue una silueta (humanoide, cuadrúpedo, araña…) y necesita acercarse, mirar un rato o usar el olfato o el oído para saber qué es. Detalle en [vision-y-giros.md](vision-y-giros.md).
- **Visibilidad del objetivo (sigilo).** Lo fácil que es ver a alguien depende de la luz donde está, de si se mueve o va agachado, de la invisibilidad (la armadura cuenta, como en Minecraft) y de llevar la cabeza de esa especie puesta. Un jugador agachado en la oscuridad puede pasar cerca de un zombi sin que lo note; con una antorcha en la mano, no.
- **Ruidos** (ya está): romper y poner bloques, puertas, cofres, peleas, explosiones y pasos. Lo usan todos los hostiles, cada uno con su alcance.
- **Luces** (ya está): les atraen las que destacan sobre la luz de alrededor. Solo a los que cazan de noche (no muertos, arañas).
- **Olfato:** arañas y zombis huelen sangre (animales o jugadores heridos recientemente) y el rastro de presas. Reutiliza las feromonas de la API con un tipo nuevo, "sangre", de vida corta.
- **"Me están mirando":** que el jugador mire directamente al mob. Lo usan el enderman (se enfada) y el creeper (se queda quieto y espera a que el jugador se gire).
- **Vibraciones:** el warden y el sculk ya funcionan con vibraciones en Minecraft. Se conectan al sentido de ruido para que todo sea un solo sistema.

## 3. Necesidades y motivaciones

| Necesidad | Quién la tiene | Qué hace |
| --- | --- | --- |
| **Ansia** (ya existe) | No muertos: zombi, husk, ahogado, aldeano zombi, esqueleto y variantes, phantom | Ganas de atacar algo vivo. Sube con el tiempo, baja al herir o matar. No debilita. |
| **Hambre** real | Arañas, araña de cueva, pececillo de plata, slime y cubo de magma | Como en los animales: cazan para comer, el hambre debilita y sin comida ahorran energía. |
| **Sueño o descanso** | Arañas (descansan de día), brujas, illagers, phantom (de día no sale) | Marca su horario. |
| **Seguridad** | Seres vivos: arañas, brujas, illagers, enderman | Se retiran malheridos o en clara desventaja. Los no muertos no la tienen. |
| **Colección** (nueva; hecha, 0.34.0: `quickening:collection`; desde la 0.36.0 solo sube en quien la declara) | Enderman | Ganas de coger un bloque y llevarlo a otro sitio. |
| **Territorio** (ya existe en animales) | Guardianes, enderman, hoglins, illagers de la mansión | Defienden su zona. |

## 4. Relación con el jugador

- El jugador es **presa** para casi todos los hostiles, y en creativo o espectador no cuenta (ya está así).
- **Memoria y rencor:** cada hostil recuerda a quien le ha hecho daño. En los seres vivos ese rencor dura más (un enderman o un illager te reconocen); en los no muertos se apaga pronto si te pierden de vista.
- **Perder el rastro:** si el mob deja de verte y oírte, va al último sitio donde te notó, mira alrededor y, si no encuentra nada, vuelve a su rutina. Esto sustituye al "te sigue para siempre" de Minecraft y hace que esconderse funcione.
- **Avisos justos:** antes de un ataque peligroso siempre hay una señal (el siseo del creeper, el arco tensado del esqueleto, el gemido del zombi, el grito del enderman).
- **Más peligrosos que en Minecraft** (decidido el 4 de diciembre): tácticas reales, hordas que crecen con el gemido, emboscadas y búsqueda cuando te pierden. La dificultad del juego cambia cuánto ven, cuánto recuerdan y lo bien que se coordinan. En Fácil son más despistados; en Difícil rodean, cortan el paso y rompen puertas. Los avisos justos se mantienen siempre.

## 5. Relación con la fauna

- **Los no muertos cazan animales** (ya pasa con el husk: jugadores, aldeanos y animales de granja y de campo). Prefieren jugadores y aldeanos cuando los hay.
- **Las arañas cazan animales pequeños de noche** (gallinas, conejos, ratones de otros mods) para comer, como un depredador más.
- **Los animales temen a los hostiles** según su instinto: hay que añadir los hostiles como amenaza en los JSON de los animales (presión alta para las presas que viven donde hay muchos monstruos).
- **Los animales que cazan hostiles** mantienen lo de Minecraft: lobos contra esqueletos, gatos y ocelotes que espantan creepers y phantoms, ajolotes contra ahogados y guardianes, y el gólem de hierro como protector.
- **Límite para el ecosistema:** de noche hay muchos hostiles. Para que no vacíen el mundo de animales, una presa sacia mucho el ansia de un no muerto (tras matar se queda aletargado un rato) y los animales salvajes aprenden a evitar las zonas donde los atacan (marca de olor de peligro). Se acepta que una zona se quede sin una especie, como ya se decidió para los animales.

## 5 bis. Los humanos: jugador, aldeano, bruja e illagers

El autor (4 de diciembre): para un zombi no debería haber diferencia entre un jugador, una bruja o un saqueador, porque todos son humanos. En Minecraft los zombis ignoran a brujas e illagers sin ninguna razón visible. Alternativas:

**A. Todos los humanos son presa, sin preferencias.** Zombis contra jugadores, aldeanos, brujas e illagers por igual. Es lo más coherente, pero cambia mucho el juego: una patrulla de saqueadores se pasaría la noche peleando contra zombis y los asaltos serían un caos.

**B. Justificarlo con magia.** Los illagers hicieron un pacto con la magia oscura (los invocadores invocan vex y colmillos) y la bruja trabaja con pociones: los no muertos los notan "como de los suyos" y no los atacan. Mantiene el juego como está, pero sigue siendo una excepción por especie, que es justo lo que el sistema unificado quiere evitar.

**C. Todos son presa, pero eligen según la oportunidad (elegida por el autor el 4 de diciembre).** No hay lista de quién sí y quién no: el no muerto ataca a cualquier humano que perciba y elige al más fácil y cercano. Lo que cambia el resultado es cómo se defiende cada uno, no una regla:
- **La bruja** tiene la mejor defensa posible: en Minecraft, la poción de curación instantánea **daña a los no muertos**. Una bruja que lanza curación a un zombi lo destroza, así que los zombis aprenden (rencor al revés, miedo) a no acercarse a las brujas. Las brujas solo mueren si están solas ante una horda.
- **Los illagers** van armados y en grupo. Una patrulla mata zombis sin problema, y los no muertos prefieren presas que no devuelvan el golpe (el instinto de oportunidad). Un saqueador solo y de noche sí es presa.
- **El aldeano** huye y se encierra, pero no se defiende: es la presa favorita, como en Minecraft.
- **El jugador** es una presa más. No es especial: lo eligen si es el más fácil o el más cercano.
- El esqueleto funciona igual: dispara a cualquier humano que vea, pero un grupo armado le devuelve el fuego.

Así no hay excepción por especie, el mundo es más vivo (de noche se oyen peleas lejanas entre patrullas y zombis) y el jugador puede aprovecharlo (llevar una horda hacia un puesto de saqueadores). Riesgo: los illagers pierden vida antes de llegar a un asalto. Se puede compensar con que las patrullas eviten las hordas (seres vivos con instinto de seguridad) y con que dentro de un asalto activo los illagers no se distraigan.

**D. Igual que C, con la parte mágica como extra.** Si se quiere un toque de fantasía, las brujas podrían llevar un amuleto o un olor (feromona propia) que espanta a los no muertos. Es opcional: C ya funciona sin magia.

Esto se une a la visión realista ([vision-y-giros.md](vision-y-giros.md)): en la oscuridad un zombi no sabe si esa figura es un jugador, un saqueador u otro zombi hasta que se acerca o la huele. Al no haber diferencia entre humanos, solo tiene que distinguir "vivo" de "no muerto", y eso lo hace sobre todo el olfato.

## 6. Grupos

- **Hordas** (ya está): sin líder, se forman por el gemido. Acuden zombis, husks, ahogados y aldeanos zombi.
- **Esqueletos:** no forman grupo, pero si hay varios se reparten para disparar desde ángulos distintos en vez de amontonarse.
- **Patrullas y asaltos de illagers:** grupo con líder (el capitán con estandarte), usando el sistema de manadas con líder que ya tienen los animales. Si el capitán muere, el grupo duda y puede dispersarse. Los asaltos siguen siendo los de Minecraft (oleadas, campana, aldea), pero dentro del asalto cada illager decide con Quickening: el vindicador carga, el saqueador cubre desde lejos, el invocador se queda detrás y la bruja cura a los suyos.
- **Jinetes** (araña con esqueleto, gallina con zombi bebé, caballos zombi y esqueleto, camello con husk): **decide quien va encima** y la montura obedece, salvo para huir de algo que solo afecta a la montura.
- **Entre especies:** los hostiles no se atacan entre sí, salvo los casos que ya existen en Minecraft (por ejemplo, el wither ataca a todo lo que no es no muerto). Solo cooperan por el gemido o en un asalto.

## 7. Día, noche y entorno

- **No muertos y el sol:** al amanecer **buscan sombra** (árboles, cuevas, agua, bajo un bloque) en vez de quedarse quemándose. Si no encuentran sombra cerca, se queman como en Minecraft. No lo hacen los que no se queman (husk) ni los que llevan casco. Los ahogados bajan al agua. (Decidido el 4 de diciembre.)
- **Arañas:** de día descansan en sombra y solo atacan si las provocan (equivale a lo de Minecraft, pero explicado por el sueño y no por una regla aparte). De noche cazan animales pequeños y tejen telarañas (decidido el 4 de diciembre).
- **Enderman:** evita la lluvia y el agua (busca techo o se teletransporta).
- **Phantom:** aparece por el insomnio del jugador como en Minecraft; al amanecer se va a lo alto y arde.
- **Slime:** más activo en luna llena en el pantano, como su aparición en Minecraft.
- **Lluvia y tormenta:** de día con tormenta los no muertos salen como si fuera de noche (el sol no les quema).

## 8. Especies

Antes de la etapa 2 va el nuevo orden de trabajo (apartado 13). Cada una con lo que la diferencia; lo común (percepción, ansia o hambre, perder el rastro) ya está arriba.

### Etapa 1 (hecha): husk
Ansia, ruidos, luces, gemido y horda, rompe puertas en Difícil, rodea el agua, huye del gólem si va solo.

### Etapa 2 (hecha, 0.31.0): zombi, ahogado y esqueleto
- **Zombi:** igual que el husk, pero se quema al sol y busca sombra. Persigue a aldeanos con prioridad y los convierte. Los bebés son más rápidos y más impulsivos (personalidad).
- **Aldeano zombi** (pasa a Folk, ver alcance.md): como el zombi; curarlo sigue igual.
- **Ahogado:** caza desde el agua; de noche o con lluvia sale a la orilla. Con tridente ataca desde lejos y mantiene distancia. Oye a los jugadores que nadan o reman en barca encima.
- **Esqueleto (y stray, bogged y parched si existen en 26.3):** combate a distancia de verdad: mantiene una distancia cómoda, se mueve de lado, busca altura y algo detrás de lo que cubrirse, retrocede si te acercas y se aleja de los lobos. Si no tiene línea de tiro, se recoloca antes de disparar. El stray y el bogged cambian el tipo de flecha.

### Etapa 3 (hecha, 0.32.0): creeper y arañas
- **Creeper:** cazador al acecho. Se acerca por donde no lo ves, se para si lo miras y espera, y solo se hincha cerca. Si te alejas mientras se hincha, se desinfla y vuelve a esconderse. Huye de gatos y ocelotes. Sin ansia ni hambre: lo mueve la "curiosidad" por los jugadores (una necesidad sencilla de ir hacia ellos). Cargado por un rayo, es más atrevido.
- **Araña:** depredadora con hambre real. Teje telarañas en su zona (rincones, techos de cuevas, entre árboles): la presa que cae queda atrapada y la araña acude. Respeta `mobGriefing`, y las telarañas que teje se deshacen con el tiempo si no las usa, para no llenar el mundo. Trepa paredes y techos, acecha desde arriba y salta sobre la presa (reutiliza el salto de zorros y gatos). De día descansa. Huele sangre.
- **Araña de cueva:** igual, más pequeña, en grupo cerca de su generador; envenena y se retira (golpea y se aparta).

### Etapa 4 (hecha, 0.34.0, salvo el pececillo de plata): enderman, bruja, slime, phantom y pececillo de plata
- **Enderman:** pacífico mientras no lo mires a los ojos o le pegues. Recoge y deja bloques por la necesidad de colección (respeta `mobGriefing`). Rencor largo. Se teletransporta para esquivar proyectiles, huir del agua y acercarse.
- **Bruja:** vive cerca de su cabaña. Mantiene distancia, elige pociones según la situación (curarse, velocidad, lanzar daño o lentitud) y se retira malherida. Con un asalto, cura a los illagers.
- **Slime y cubo de magma:** sencillos: saltan hacia la presa, hambre real; los pequeños siguen a los grandes. El cubo de magma salta más alto y no le afecta la lava.
- **Phantom:** caza en picado desde el aire, en grupo pequeño, y huye de los gatos.
- **Pececillo de plata** (pasa a Wildlife, ver alcance.md): se esconde en la piedra; si uno es atacado, avisa con una llamada y salen los de alrededor (`Signals`, ya existe).

### Etapa 5: illagers
Pasan a Quickening: Folk (decidido el 4 de diciembre; ver [folk.md](folk.md)). Lo de aquí queda como referencia para su diseño allí.
Saqueador, vindicador, invocador (con sus vex), devastador e ilusionista. Patrullas con capitán, asaltos, puestos y mansiones (territorio). Seres vivos: se retiran malheridos y se reagrupan.

### Etapa 6 (hecha, 0.36.0): océano y especiales
- **Guardián:** territorial en su monumento; ataca con el rayo y mantiene distancia. El guardián anciano va a Quickening: Bosses.
- **Breeze:** se mueve a saltos y devuelve proyectiles; mantiene su comportamiento de Minecraft dentro del sistema.
- **Creaking:** su regla de no moverse si lo miran y su vínculo con el corazón se conservan tal cual; Quickening solo decide adónde va.

### Etapa 7 (hecha, 0.37.0): Nether y End
Solo los enemigos (reparto en [alcance.md](alcance.md)). Los piglins y piglins brutos van a Quickening: Folk. Aquí: piglin zombificado (rencor de grupo, ya existe en Minecraft), zoglin, ghast, blaze, esqueleto wither, cubo de magma, endermite y shulker. El hoglin y el strider van a Wildlife: el hoglin sigue siendo presa de los piglins y temiendo los hongos distorsionados, solo que lo lleva el otro mod. Necesita su propio repaso de presión de depredadores por bioma del Nether.

### Etapa 8 (hecha, 0.38.0): gólems, ghast feliz y allay
Gólems de hierro (protector de su aldea o de quien lo construyó), de nieve y de cobre, el ghast feliz y el allay (mudado desde Wildlife). Lo que Minecraft hace con el jugador (montar y criar el ghast feliz, el allay llevando objetos, el gólem de cobre ordenando cofres) se deja a Minecraft. Detalles en [nightfall.md](nightfall.md).

### Fuera del plan
Los jefes (wither, dragón del End, warden y guardián anciano) irán en un mod propio, Quickening: Bosses, después de terminar Wildlife, Nightfall y Folk. Hasta entonces siguen con su IA de Minecraft.

## 9. Combate

Comportamientos de ataque genéricos en la API, que cada especie configura en su JSON:

- **Cuerpo a cuerpo** (ya existe la caza): acercarse, golpear, retroceder un poco entre golpes si la especie es cauta.
- **A distancia:** distancia preferida, moverse de lado, buscar línea de tiro y cubrirse, retirarse si el objetivo se acerca demasiado. El proyectil lo pone cada especie (flecha, tridente, poción, bola de fuego).
- **Habilidad con carga:** un ataque que se prepara, se puede cancelar y tiene descanso después. Sirve para el siseo del creeper, los hechizos del invocador, el rugido del devastador, el rayo del guardián y las pociones de la bruja.
- **Emboscada:** esperar quieto escondido y lanzarse cuando la presa está cerca (araña, creeper, pececillo).

## 10. Rendimiento

Los hostiles son muchos (hasta 70 por jugador en Minecraft) y aparecen y desaparecen sin parar. Para que el coste no se dispare:

- **Aletargamiento barato:** un hostil sin estímulos piensa muy poco (como el husk aletargado ahora).
- **Nivel de detalle** (ya existe): los lejanos piensan menos.
- **Ruidos y luces por cuadrícula espacial:** un ruido solo se comprueba con los mobs cercanos, no con todos.
- **Nada pesado en memoria** para mobs que pueden desaparecer: su recuerdo se borra al desaparecer.
- **Objetivo:** con 70 hostiles y 100 animales cerca de un jugador, no pasar de 6 ms por tick de media. Se mide en cada etapa, como en la 0.9.1.

## 11. Lo que necesita la API

Piezas nuevas en Quickening API (LGPL, reutilizables por otros mods de monstruos):

1. **Entrada `target_visibility`** (hecha, 0.32.0): lo visible que es un objetivo (luz, agacharse, movimiento, invisibilidad, cabeza puesta).
2. **Entrada `looked_at`** (hecha, 0.32.0): el jugador me está mirando.
3. **Entradas de entorno** (hechas, 0.31.0): `difficulty`, `moon_phase`, `light_level` y `dimension`.
4. **Entrada `spawn_reason`:** si vino de un generador, una cámara de pruebas, un asalto o una patrulla (los de la cámara de pruebas no se aletargan).
5. **Comportamiento `quickening:seek_shade`** (hecho, 0.31.0): buscar sombra o refugio (sol, lluvia).
6. **Comportamiento `quickening:search`** (hecho, 0.31.0): ir al último sitio conocido del objetivo y buscar alrededor.
7. **Combate genérico:** `quickening:melee` y `quickening:ranged` (con proyectil configurable; hechos en la 0.31.0) y `quickening:charged_ability` (preparar, cancelar, descanso; hecha en la 0.32.0 como `Combat.Charged`, que cada mod registra con su habilidad; las pociones de la bruja, en la 0.34.0, con `Combat.Shooter.THROW`).
8. **Modos de movimiento:** trepar (arañas; con la navegación de Minecraft, 0.32.0), teletransportarse (enderman; `Teleport`, 0.34.0), volar (phantom con `Movement.GLIDE`, 0.34.0; ghast con `Movement.FLOAT`, 0.37.0; vex; el blaze pelea con `VanillaBrain`, 0.37.0; el breeze usa su cerebro de Minecraft al pelear con `VanillaBrain`, 0.36.0), saltar (slime y cubo de magma con `Movement.HOP`, 0.34.0) y nadar (ahogado; guardián, 0.36.0, con la navegación de Minecraft). El murciélago y el calamar ya abrieron este camino.
9. **Monturas:** el jinete decide y la montura obedece.
10. **Rencor** (hecho, 0.37.0: `Grudge`): recuerdo de un individuo concreto con duración propia por especie y reparto al grupo.
11. **Feromona "sangre"** (hecha, 0.32.0: `quickening:blood`, con `quickening:follow_scent`) para el olfato de los cazadores. También emboscada (`quickening:ambush`) y acecho (`quickening:stalk`).
12. **Respeto de reglas del juego:** `mobGriefing` para todo lo que toca bloques, y Pacífico.
13. **Proteger una zona o a alguien** (hecho, 0.38.0: `Guard`), para los gólems.

## 12. Configuración

- Un interruptor por especie hostil, como el de la domesticación, para quien quiera dejar algún hostil con la IA de Minecraft (hecho, 0.31.0).
- Ajustes globales sencillos: agresividad (más o menos ansia) y si buscan sombra o no.

## 13. Orden de trabajo (decidido el 4 de diciembre)

1. **Movimiento y visión, para todos los mobs:** rutas nuevas ([rutas.md](rutas.md)), giros progresivos y visión en dos pasos ([vision-y-giros.md](vision-y-giros.md)).
2. **Rework de los animales** con eso en mente.
3. **Mod nuevo para los hostiles:** el husk sale de Quickening: Wildlife y se rehace en el nuevo mod.
4. **Resto de hostiles**, por las etapas del apartado 8.

## 14. El mod de los hostiles: Quickening: Nightfall

Nombre elegido por el autor el 4 de diciembre. Lleva los enemigos de las tres dimensiones; Wildlife lleva todo lo demás, incluido el Nether pasivo. "Bestiary" queda como nombre del paquete que agrupa Wildlife, Nightfall y futuros complementos. Detalle y reparto de mobs en [alcance.md](alcance.md); orden de trabajo del mod en [nightfall.md](nightfall.md).

## 15. Aparición (spawn): alternativas

Quickening de momento solo cambia el comportamiento, no cuántos hostiles aparecen ni dónde. Alternativas:

**A. Como en Minecraft.** Sin cambios. Lo más seguro y compatible con otros mods. Pero con hostiles más peligrosos, el mismo número puede ser demasiado.

**B. Como en Minecraft, con densidad ajustable (recomendada para empezar).** Mismas reglas, con un multiplicador en la configuración ("menos pero más listos"). Por defecto, algo menos que en Minecraft para compensar que son más peligrosos. Poco trabajo y fácil de ajustar al probar.

**C. Población por zona.** Cada zona del mundo recuerda cuántos hostiles hay y cuántos han muerto allí. Si limpias una zona, tarda en repoblarse; las zonas oscuras que nadie visita acumulan más. Encaja con el ecosistema (como el agotamiento de especies en los animales). Trabajo medio y algo de coste de guardado.

**D. Población persistente.** Los hostiles no desaparecen al alejarte: de día se refugian en cuevas y sombras y de noche salen a cazar. Es lo más realista, pero cuesta más rendimiento y cambia mucho el juego (y su compatibilidad).

**E. Origen con sentido.** Cada hostil aparece donde tiene lógica: no muertos donde murió algo, arañas cerca de sus nidos, creepers en zonas de vegetación… Muy interesante, pero necesita estructuras y reglas nuevas.

**Decidido (4 de diciembre): A por ahora**, como en Minecraft. Al autor siempre le han parecido pocos enemigos en vanilla, así que no se reduce. Más adelante, C o D.

### Población persistente sin guardar cada mob

Idea para D (o C+D), para que se sienta como si los hostiles vivieran siempre en el mundo sin guardarlos uno a uno:

- **Población por región, no por mob.** Cada región (por ejemplo, 4×4 chunks) guarda solo unos números: cuántos hay de cada especie, cuántos han muerto hace poco y dónde se refugian (cuevas, sombras conocidas). Son unos pocos bytes por región.
- **Materializar al acercarse.** Cuando un jugador llega a una región, se crean los mobs que le tocan, en sitios coherentes con la hora: de día en cuevas y sombras, de noche fuera. Cuando se va, los mobs vuelven a ser números. Al jugador le parece que siempre estuvieron ahí.
- **Solo se guardan uno a uno los que importan:** los que llevan objetos que han cogido, los que tienen nombre, los que recuerdan al jugador (rencor) o los que están heridos tras una pelea con él.
- **El tiempo pasa sin calcular nada.** Al volver a cargar una región, se calcula de golpe lo que habría pasado con el tiempo transcurrido: repoblación lenta, migración hacia regiones vecinas oscuras y bajas por el sol. Igual que las necesidades ahora, que se ponen al día cuando la criatura piensa.
- **Compatible con la aparición de Minecraft:** se puede empezar dejando la aparición normal y usando las regiones solo para limitarla o reforzarla, y pasar poco a poco a que las regiones manden.

Riesgos: que las granjas de mobs dejen de funcionar como el jugador espera, y la compatibilidad con mods que cambian la aparición. Se diseña en detalle cuando llegue su momento.

## 16. Decisiones

Tomadas el 4 de diciembre: más peligrosos que en Minecraft; sombra al amanecer (salvo husk y con casco); las arañas cazan y tejen telarañas; los hostiles van en un mod aparte; los no muertos cazan a cualquier humano por oportunidad; orden de trabajo del apartado 13; rehacer el pathfinding ([rutas.md](rutas.md)).

Tomadas también: el mod se llama Quickening: Nightfall y Bestiary será el paquete (apartado 14); aparición como en Minecraft por ahora, con C o D más adelante (apartado 15).

El ghast feliz va en Nightfall. No queda nada abierto en este plan.
