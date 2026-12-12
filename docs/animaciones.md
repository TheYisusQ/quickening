# Animaciones de Quickening (vaca, oveja y cerdo)

Estado: 2026-12-07. Animadas: la vaca (0.27.0), la oveja y el cerdo (0.29.0), adultos y crías
(`arte/blockbench/vaca/`, `oveja/`, `cerdo/` y sus crías).

## 1. Qué hace Book of Dragons (investigación)

- Book of Dragons y su librería FAUNA Engine son **All Rights Reserved** y sin código
  público. No se descompilan ni se copian: solo sirven de inspiración.
- Sus páginas públicas no explican cómo anima. Ninguna de estas fuentes trae detalles
  técnicos: CurseForge de Book of Dragons y de FAUNA Engine ("librería de uso personal",
  "sin contenido propio"), Modrinth, wikis y reseñas. Tampoco dicen si usa GeckoLib.
  Solo hablan de vuelo 3D e IA "emergente".
- Lo que sí se ve en sus vídeos y GIF es lo que se espera de un buen sistema procedural:
  - la cabeza y el cuello siguen lo que el animal mira;
  - las reacciones encadenan sin cortes;
  - el cuerpo se inclina en los giros;
  - la cola y las alas tienen inercia.

  Eso es lo que copiamos como idea, con técnicas públicas y bien conocidas:
  - capas de animación (clips + modificadores de pose);
  - muelles amortiguados para la inercia;
  - IK de dos huesos o ajuste de pies al suelo;
  - mirar con límites por hueso.

  AzureLib documenta en abierto su IK como "modificador de pose después de los clips",
  que es el mismo esquema que proponemos.

## 2. Arquitectura: tres capas, todo en el cliente

1. **Clips** (GeckoLib, `.animation.json` hechos en Blockbench): poses y ciclos a mano.
2. **Controladores** que eligen y mezclan clips según el estado del animal:
   - **Locomoción:** quieto / paso / trote / galope. La velocidad del clip sigue la
     velocidad real sobre el suelo (`velocidad / zancada`), así las patas no patinan.
   - **Acción:** pastar, beber, tumbarse, dormir, alerta, embestir...
   - **Gestos sueltos encima de lo demás:** espantar moscas con la cola, mover una
     oreja, sacudirse.
3. **Modificadores procedurales**, aplicados sobre la pose que dejan los clips en cada
   fotograma:
   - **Mirar:** la cabeza gira hacia lo que el animal mira, con límites y un muelle (no
     de golpe). Las pupilas se adelantan a la cabeza, y las orejas apuntan a la amenaza o
     al sonido.
   - **Parpadeo:** cada 2-8 s al azar. Parpadea más rápido en alerta y cierra los ojos al
     dormir.
   - **Terreno:** mide la altura del suelo bajo cada pata. El cuerpo cabecea (delante y
     detrás) y se ladea (izquierda y derecha) según la pendiente, y cada pata se estira o
     se encoge dentro de un límite. Si no llega, se queda con la pose del clip.
   - **Inercia y giros:**
     - el cuerpo se inclina hacia dentro al girar (giro × velocidad);
     - cabecea al acelerar y frenar;
     - orejas y cola van con muelle detrás de la cabeza y del cuerpo. Las orejas tienen
       límites duros por eje respecto a su reposo (`ears.max_out` 16°, `ears.max_in` 1,5°
       hacia la cabeza), aplicados a la suma de clip y movimiento: nunca se meten en la cabeza.
       La sacudida de oreja es un empujón a su muelle (`flick_kick`), no un clip aditivo:
       GeckoLib quita la rotación de reposo del hueso mientras suena uno.
   - **Escalones:** la vaca sube un bloque andando (STEP_HEIGHT 1, puesto por Wildlife). El
     servidor la sube de golpe; el dibujo se queda abajo y sube con un muelle durante una
     zancada (`climb`). Las patas de delante miran el suelo algo por delante y ven el escalón
     antes, así el cuerpo se inclina hacia arriba al subir y hacia abajo al bajar.
   - **Respiración:** un vaivén leve del cuerpo, más rápido tras correr. El cliente lo
     calcula a partir de la velocidad de los últimos segundos.
   - **Golpe:** un impulso al recibir daño (encogerse) que el muelle devuelve.

## 3. Del servidor al cliente

El cerebro vive en el servidor. El cliente necesita un resumen pequeño, que se envía solo
cuando cambia:

- la acción actual (un número corto);
- a quién o a dónde mira (id de entidad o posición);
- el nivel de alerta (0-3);
- unos pocos indicadores: tumbado, dormido, comiendo.

Se hace con un *attachment* de NeoForge sincronizado, sin tocar `SynchedEntityData` de las
clases de Minecraft.

## 4. Datos por especie

Hay un JSON de cliente por especie, `assets/quickening_wildlife/quickening/animation/<especie>.json`:

- qué hueso es cabeza, cuello, ojos, párpados, orejas, cola y cada pata;
- límites de giro, constantes de los muelles, zancada y nombres de los clips.

Las demás especies reutilizan el mismo código cambiando solo este archivo y el modelo.

## 5. Rendimiento

Todo ocurre en el cliente y no toca el servidor. Por distancia:

| Distancia | Qué se anima |
| --- | --- |
| Hasta 24 bloques | Todo |
| 24 a 48 bloques | Clips + mirar + parpadeo (sin terreno ni muelles) |
| Más de 48 bloques | Solo clips |

Las alturas del suelo se recalculan como mucho cada 2 tics por animal.

## 6. Textura y licencia

La textura de Minecraft no se puede repartir dentro del mod. La solución es componerla en
tiempo de ejecución:

1. Al cargar recursos, el mod lee la textura del animal que tenga el juego (la de Minecraft
   o la de un paquete de recursos).
2. Le aplica nuestros cambios: ojos en blanco, orejas pintadas convertidas en pelo, y
   orejas, párpado y pupila copiados a su sitio nuevo.
3. Registra el resultado como textura dinámica.

Así no repartimos píxeles de Mojang, y además funciona con paquetes de recursos y con las
variantes cálida y fría. `vaca.png` del repo queda como referencia.

## 7. Animaciones de la vaca

| Clip | Tipo | Notas |
| --- | --- | --- |
| idle | bucle | peso que cambia de pata, cola lenta |
| walk | bucle | paso lateral de vaca (patas del mismo lado casi a la vez) |
| trot | bucle | diagonales |
| gallop | bucle | huida |
| graze | bucle | cabeza al suelo, mordiscos, avanza un paso de vez en cuando |
| chew | bucle | rumiar, mandíbula/hocico |
| drink | bucle | cabeza baja, lengüetazos |
| lie_down / lie / get_up | transición, bucle, transición | se levanta por detrás primero, como las vacas reales |
| sleep | bucle | tumbada, cabeza apoyada, ojos cerrados |
| alert | pose | cabeza alta, orejas adelante |
| startle | una vez | respingo y media vuelta |
| ram / kick | una vez | defensa (toro y madre) |
| shake | una vez | al salir del agua |
| tail_swish, blink | gestos | aditivos (la sacudida de oreja es procedural) |

## 8. Etapas

- **A1:** GeckoLib 5.5.7 (NeoForge 26.3) en Wildlife, renderizador GeckoLib de la vaca,
  textura compuesta en tiempo de ejecución, idle/walk/trot/gallop con velocidad real.
- **A2:** sincronía servidor → cliente y clips de acción (graze, drink, lie, sleep,
  alert, startle).
- **A3:** modificadores procedurales (mirar, parpadeo, terreno, inercia, respiración,
  golpe), con LOD.
- **A4:** pasar el código procedural a Quickening API (paquete de cliente) cuando esté
  estable, para que otros mods lo usen.
- **A5:** resto de animales con sus cambios de modelo.

El sistema se empieza en Wildlife y no en la API, porque el hilo del motor trabaja en la
API ahora mismo y así no chocamos. Se mueve a la API en A4.

## 9. Para el futuro (El autor, 2026-12-07)

- **Comer sin prisa y rumiar:** la vaca no se come el césped al instante. Arranca un
  bocado, lo mastica un rato y rumia después, tumbada o quieta. Para eso hay que separar
  el hocico en una mandíbula que se abra. Implica cambiar el modelo y acompasar con la
  animación el tiempo que la IA tarda en comer.
- **Mirar sin girar:** la vaca sigue algo con los ojos o con la cabeza, y el cuerpo solo
  gira si el objetivo se sale de ese rango durante un rato. Esto entra ya en A3.

## 10. Hecho en A1-A3 (0.27.0) y decisiones

**Dónde está cada cosa** (todo en Wildlife):

- Modelo y clips: `geckolib/models/entity/cow.geo.json` y
  `geckolib/animations/entity/cow.animation.json`. Los clips se generan con
  `tools/generar_animaciones.py` (curvas en código, no a mano en Blockbench).
- Perfil de la especie: `quickening/animation/cow.json` (huesos, límites, muelles, LOD, giro).
- Servidor: `anim/AnimTracker` resume el cerebro (acción, a quién mira, alerta) en un
  *attachment* sincronizado que solo se envía cuando cambia.
- Cliente: `client/anim/CreatureAnimState` (estado y capa procedural por animal) y
  `CreatureGeoRenderer` (aplica los modificadores sobre la pose de los clips; `CowGeoRenderer`,
  `SheepGeoRenderer` y `PigGeoRenderer` solo ponen lo de cada especie).

**Decisiones:**

- **Las crías tienen su propio modelo** (`cow_baby.geo.json`, el `BabyCowModel` de 26.3 con
  orejas, párpados y pupilas), su textura compuesta (`AnimalTextureEdit.Kind.COW_BABY`), los mismos
  clips con los desplazamientos a la mitad (`cow_baby.animation.json`, lo escribe
  `tools/generar_animaciones.py`) y su perfil (`quickening/animation/cow_baby.json`:
  zancadas a la mitad, patas de 6 px, pupila solo en vertical). `CreatureGeoRenderer` delega las
  crías en un segundo renderizador con su propio `CreatureAnimatable`.
- **Las crías son torpes** (sección `clumsy` del perfil, `CreatureAnimState.clumsy`): la
  torpeza va de `amount` al nacer a `grown` al ir a crecer. El servidor manda la edad en
  `AnimSync.growth` (de 0 a 15, así que solo cambia unas pocas veces). Todo es capa procedural
  sobre los mismos clips y solo en el detalle completo (hasta 24 bloques): patas abiertas, ruido
  en el ritmo, la zancada y la altura de cada pata, tambaleo, tropezones (muelle que hunde el
  cuerpo y dobla una pata), botes y cabriolas al correr, giros parados que se pasan y corrigen,
  muelles de mirada, terreno e inclinación menos amortiguados, tumbarse más rápido con golpe y
  levantarse con un primer intento fallido (estado `RETRY`) y patas temblando. Con `amount` 0
  (la adulta) no se calcula nada.
- **Cada textura se compone la primera vez que se dibuja una vaca de esa variante**
  (templada, cálida, fría o la de un paquete de recursos), y se rehace al recargar los
  recursos. No se reparte ningún píxel de Mojang.
- **La cabeza no se mueve sola en reposo:** se quitó el vaivén de cabeza de `idle`. La
  cabeza solo mira. Mirar usa **fijaciones** de 1-4 s (menos en alerta y al andar), una
  zona muerta de 6°, un filtro de paso bajo y un muelle amortiguado. Si el objetivo salta
  más de 30°, la fijación cambia al momento.
- **Mirar sin girar el cuerpo:** primero se mueven los ojos, luego la cabeza (hasta su
  límite). El cuerpo solo gira si lo mirado sigue fuera de cabeza + ojos durante 1,2 s, o
  si el cuerpo de Minecraft se ha ido más de 100°.
- **El cuerpo que se dibuja tiene su propio giro** (`renderBody`), no el de Minecraft. No
  se ha tocado el giro del cuerpo en el servidor.
  - **En marcha** sigue al de Minecraft con retraso, a `turn_rate` de la especie (más
    lento al galope). La zancada de fuera se alarga y la de dentro se acorta.
  - **Parada** gira **a pasos**: patas en diagonal se levantan y se apoyan de lado. El
    giro solo avanza con los pies apoyados, y el cuerpo se inclina hacia el giro.
- **Ojos:** la pupila (1×1) recorre todo el blanco de 2×2 de forma continua y se adelanta a
  la cabeza. El párpado se abre solo: sube y se encoge cuando la pupila mira arriba, y se
  abre de más en alerta y en sobresalto. El parpadeo baja el párpado desde su borde de
  arriba, que no se mueve, partiendo de lo abierto que esté.
- **Orejas (0.27.1):** en reposo salen hacia los lados (rotación del modelo en
  `vaca.bbmodel`), con el rosa hacia delante. Los clips y la capa procedural se suman encima
  de esa pose: en Z suben o bajan la punta y en Y la llevan hacia delante o atrás.
- **El cuerpo es una sola pieza** y no puede curvarse de verdad al girar: se simula con la
  cabeza, la inclinación y los pasos.
- **La boca y comer despacio se dejan para el futuro** (sección 9). `chew` es solo un
  cabeceo leve.

**Rendimiento:** con 50 vacas a menos de 24 bloques, la media fue de 514 FPS con el
renderizador de Minecraft y 458 FPS con las animaciones. Eso es unos 0,23 ms más por
fotograma, unos 4,6 µs por vaca. El servidor no cambia.

## 11. Oveja y cerdo (0.29.0) y decisiones

**Código común.** Lo de la vaca pasó a clases de cualquier animal:

- `CreatureGeoRenderer` (toda la capa procedural) con una subclase por especie (`CowGeoRenderer`,
  `SheepGeoRenderer`, `PigGeoRenderer`) que solo dice qué textura, qué modelo y qué capas lleva.
- `CreatureAnimatable.of(nombre)` (uno por modelo: `cow`, `cow_baby`, `sheep`, `sheep_baby`,
  `pig`, `pig_baby`), `CreatureGeoModel` (con un `DataTicket` para cambiar de modelo, el cerdo
  frío) y `CreatureTextures`.
- `AnimalTextureEdit` (antes `CowTextureEdit`) con un `Kind` por textura, los mismos datos que
  `arte/herramientas/textura_animal.py`. Las pruebas comparan las dos para cada variante.
- `PartLayer`: capa que dibuja los cubos de algunos huesos del mismo modelo con otra textura y
  otro color (lana, subcapa de lana, montura). Como son huesos del modelo, la capa sigue a la
  cabeza, al cuerpo y a las patas con todo lo procedural. En la pasada normal esos huesos se
  ocultan (`skipRender`).

**Oveja.**

- Modelos: `sheep.geo.json` (`SheepModel` de 26.3, con la lana de `SheepFurModel` en huesos
  `wool_*` hijos de cada pieza) y `sheep_baby.geo.json`.
- Lana: se tiñe con el color de la oveja (también `jeb_`) y no se dibuja si está esquilada. La
  subcapa (`sheep_wool_undercoat`) va sobre el cuerpo como en Minecraft, también esquilada.
- Orejas nuevas en el lado de la cabeza (las pintadas pasan a lana de la cara); la cría no tiene
  orejas pintadas y le pusimos unas de 1x1x2 de piel de la cara, con el rosa de la nariz dentro.
- Clip `graze`: cabeza abajo unos 38° con tirones cortos (la oveja arranca la hierba).
- La pupila de la adulta se mueve en horizontal (ojo de 2x1); la de la cría solo parpadea.

**Cerdo.**

- Modelos: `pig.geo.json`, `pig_cold.geo.json` (el frío lleva el abrigo como cubo de 0,5) y
  `pig_baby.geo.json`. La variante templada, cálida o fría elige la textura y, la fría, el modelo.
- Montura: es el modelo entero inflado 0,5 en huesos `saddle_*`; la textura sale de los recursos
  de equipamiento (`pig_saddle`), así que respeta paquetes de recursos. Las crías no la llevan.
- Clip `root` en vez de `graze`: hozar, el hocico pegado al suelo empujando adelante y atrás.
- Orejas en el lado de la cabeza (la cálida y la fría las tienen pintadas más grandes: se
  convierten en pelo todas las de cualquier variante).

**Perfiles.** `sheep.json`, `pig.json` y sus crías salen de los de la vaca, con los píxeles
escalados por el largo de la pata, el pivote del terreno a su altura y giros más rápidos
(270°/s la adulta). La torpeza de las crías es la misma, con los botes a su tamaño.

**Recular y paso lateral (las tres especies).** El cliente mira hacia dónde se mueve el animal
respecto al cuerpo dibujado (el vector de la velocidad sobre el suelo en ejes del cuerpo, suavizado
y normalizado: adelante y a la derecha). El vaivén de cada pata que da el clip (su giro en X) se
reparte en esos dos ejes:

- **Hacia atrás** se multiplica por `-reverse.backward_stride` (un tercio): el ciclo va al revés.
  El pie en el aire va hacia atrás y el apoyado se desliza hacia delante respecto al cuerpo, que es
  lo que lo deja quieto en el suelo. La altura del paso baja al 35 % (`backward_lift`).
- **De lado** el vaivén pasa al giro en Z, por `lateral_stride` (la mitad): las patas se abren y
  se cruzan hacia el lado del movimiento, con el pie en el aire yendo hacia ese lado
  (`lateral_lift` para la altura).
- Entre medias se mezcla (en diagonal hay algo de cada uno).

El ritmo del clip sube en la proporción en que se acorta la zancada, así que el pie apoyado no
patina. Comprobado registrando el giro de una pata en cada fotograma, con la vaca empujada a
1 bloque/s: el pie apoyado barre a 1,47 rad/s hacia atrás al ir adelante, a 1,43 rad/s hacia
delante al recular y a 1,50 rad/s hacia el lado contrario al ir de lado (en el aire, al revés).
Reculando, el cuerpo se echa un poco atrás (`backward_lean`, grados) y la cabeza baja un poco
(`backward_head`), mirando lo que tiene delante.

**Rendimiento (0.29.0):** 50 animales mezclados a menos de 24 bloques: 3,4 ms por fotograma con
las animaciones y 2,6 ms con los renderizadores de Minecraft (unos 16 µs por animal). Con 50 de una
especie: vaca +0,5 ms, cerdo +0,4 ms y oveja +0,7 ms. La capa de lana se dibuja hueso a hueso
(`PartLayer`) y es lo que más cuesta; si hiciera falta, se puede juntar en una sola pasada.

## 12. Tanda 1: champiñaca, cabra, caballos, llamas y camello (0.30.0) y decisiones

**Herramientas.** Los modelos de las especies nuevas ya no se dibujan a mano en Blockbench:

- `arte/herramientas/VolcarModelos.java` vuelca cada capa de modelo de Minecraft 26.3 (cubos,
  pivotes, giros, inflado) a un JSON local. Ese volcado sale de Minecraft y no va al repositorio.
- `tools/geo_vanilla.py` lo convierte en `*.geo.json` con los arreglos de cada especie (orejas
  sacadas a su hueso con el pivote en la raíz, párpados y pupilas, colas nuevas o en tramos, capas
  de equipo como huesos con prefijo). Los modelos sí van en el mod.
- `tools/perfiles.py` saca los perfiles (`quickening/animation/*.json`) de los de la vaca,
  escalando por el largo de la pata, y les suma lo propio de cada especie.
- `tools/colas.py` pone las colas de vaca, oveja y cerdo.
- `tools/generar_animaciones.py` genera los clips de todas.

**Comunes nuevos.**

- `CreatureGeoRenderer` tiene tres ganchos para las especies:
  - `beforeUpdate`: estado de Minecraft que manda en la animación, como sentarse, comer,
    encabritarse o embestir.
  - `speciesBones`: ocultar huesos, como un cuerno perdido o los cofres.
  - `extractSpecies`.
- El perfil puede llevar `scale`, la escala del modelo de Minecraft (caballo 1,1, burro 0,87 y
  mula 0,92).
- `rear_angle` gira todo el modelo sobre las patas de atrás al encabritarse.
- `mane`: crin en tramos con muelle. Se queda atrás al girar y bota con la marcha.
- `look.pupil_axis: "z"`: pupilas en ojos laterales.
- `CreatureTextures` compone una segunda textura encima de la original antes de editarla. Así salen
  las marcas del caballo: una textura por combinación de pelaje y marcas, en caché.

**Colas 3D en todas.** Cada cola tiene su propio hueso, con el pivote en la raíz, inercia (muelle) y
límites duros:

- Espanta moscas a ratos.
- Se levanta en alerta, en el miedo y a la carrera.
- Se queda atrás al girar.

| Especie | Cola |
|---|---|
| Vaca | Dos tramos con borla oscura. |
| Oveja | Corta, con lana. |
| Cerdo | Rizada en dos tramos. |
| Cabra | Corta y levantada. |
| Caballos | La de Minecraft partida en tres tramos. |
| Llama | Nueva, corta y lanuda. |
| Camello | La de Minecraft (un plano) en dos tramos. |

El caballo además sacude la cola cuando Minecraft lo pide (`tailCounter`).

**Por especie.**

- **Champiñaca:**
  - Modelo de la vaca.
  - Las setas, roja o marrón, son huesos que siguen a la cabeza y al lomo, como en Minecraft.
- **Cabra:**
  - Orejas en su hueso.
  - Párpados sobre el ojo de un píxel; sin pupila, porque no cabe.
  - Cada cuerno se oculta si la cabra lo ha perdido.
  - La embestida de Minecraft baja la cabeza.
- **Caballo, burro y mula** (adultos y crías):
  - El hueso `head` es el cuello y la cabeza es `skull`.
  - Ojos laterales con párpado; pupila en el adulto y en el potro, solo párpado en las crías de
    burro y mula (ojo de un píxel).
  - Crin en dos tramos (las crías no tienen).
  - Pelajes y marcas.
  - Silla de cada uno y armadura del caballo con su tinte. Son huesos `saddle_*` y `armor_*`, con
    la textura del equipo, así que respetan los paquetes de recursos.
  - Los cofres del burro y la mula solo se ven si los lleva.
  - Comer usa el clip de pastar.
  - Encabritarse: el modelo gira 40° sobre las patas de atrás y las de delante patalean.
- **Llama y llama ambulante:**
  - Orejas en su hueso.
  - Párpados sobre el ojo de 2×2. La pupila pintada se queda: una 3D no cabe.
  - Alfombra (solo adultas) y adornos de la ambulante en huesos `decor_*`, como en Minecraft.
  - Cofres si los lleva.
- **Camello:**
  - El ojo es una raya que dobla la esquina de la cabeza, y el párpado lleva las dos caras.
  - En reposo tiene el párpado medio caído, como un camello.
  - Silla, bridas y riendas en huesos `saddle_*`.
  - **Sentarse** es el de Minecraft: la pose, los tiempos y la caja de choque no cambian. Solo se
    dibuja con el tumbarse común (patas dobladas, cuerpo al suelo) y con el cuello alto.
  - La embestida corre con el galope más rápido.

**Decisiones.**

- **No se puede montar** (`WildlifeConfig`, sincronizada con el servidor y activada por defecto)
  en ninguna de estas especies:
  - caballo, burro, mula, caballos esqueleto y zombi;
  - llama, llama ambulante, camello y camello momificado (camel husk);
  - cerdo, strider y los nautilos.

  Se puede cambiar en la configuración del mod. Cofres, alfombras, sillas y comida siguen
  funcionando. Llegará un sistema de monta común.
- Sin pupila 3D donde el ojo mide 1 píxel de ancho o de alto: cabra, camello y crías de burro y
  mula. Tampoco en la llama: su ojo de 2×2 ya trae la pupila pintada.
- Los caballos esqueleto y zombi, y el camello momificado, siguen con el renderizador de Minecraft:
  no están en esta tanda.

**Rendimiento (0.30.0).** 50 animales de esta tanda mezclados (caballos, burros, mulas, llamas,
cabras, camellos y champiñacas, la cuarta parte crías) andando libres a menos de 20 bloques:

| Renderizador | Media por fotograma |
|---|---|
| Animaciones | 5,0 ms |
| Minecraft | 4,2 ms |

Son unos 16 µs por animal, lo mismo que en 0.29.0. El servidor no cambia.

## 13. Correcciones tras la tanda 1: rodillas, boca, susto y encarar (0.33.0) y decisiones

Lo pidió el autor después de probar la 0.30.0: patas que se doblen, animales que huyan de verdad
al recibir un golpe, menos "mantener la distancia mirando atrás" y una boca para pastar y beber.

**Rodillas.** `tools/rodillas.py` (después de `geo_vanilla.py`, `colas.py` y `bbmodel_a_geo.py`)
parte cada pata en dos huesos: el de arriba conserva el nombre y el pivote (cadera u hombro) y el de
abajo es `<pata>_lower`, con el pivote en la rodilla. Las capas que van en la pata (lana, montura,
armadura, adornos) se parten igual.

- Corte a la mitad, en una fila entera de la textura: con box UV el tramo de abajo toma las filas
  que le tocan y con la pata recta el corte no se ve.
- Rótula: un cubo de un píxel encima del corte, algo más fino (inflado −0,05) para quedar dentro
  del tramo de arriba con la pata recta; tapa el hueco al doblarse.
- Patas de menos de 4 píxeles no se parten (la cría de cerdo).

Sentidos (convenio de Bedrock, x positiva lleva el pie hacia atrás): el carpo de delante se dobla
en positivo y el corvejón de atrás en negativo. Los clips (paso, trote, galope, tumbarse,
levantarse, encabritarse, respingo) doblan la rodilla en el vuelo del pie: casi todo el levantar lo
hace la rodilla y la cadera solo sube un poco el pie.

**IK de dos huesos.** En `CreatureGeoRenderer.knee`: lo que la capa de terreno pide subir el pie se
resuelve doblando la rodilla (ley del coseno con los dos tramos), con el pie bajo la cadera, en vez
de subir la pata entera dentro del cuerpo. Bajar el pie (suelo más hondo) sigue estirando hacia
abajo. Después, límites duros: `kneeMaxFlex` (155 grados) y `kneeMaxOver` (5 grados de pasarse de
recta). Es genérico: cualquier modelo con `<pata>_lower` lo usa; sin él, la pata sigue de una pieza.

Tumbados: delante de rodillas sobre los carpos, detrás el muslo hacia atrás y la caña doblada hacia
delante. El camello tiene las patas muy largas y las pliega del todo debajo.

**Boca.** `tools/bocas.py` (después de `rodillas.py`) separa la parte de abajo del hocico en el hueso
`jaw`, con el pivote en la bisagra (arriba y atrás de la mandíbula). Cada cubo del hocico se parte
en tres (arriba, abajo-atrás y la mandíbula) y pasa de box UV a UV por cara recortando cada cara:

- Las caras de fuera conservan los píxeles de Minecraft: con la boca cerrada el modelo se ve igual.
- Las caras nuevas de dentro (paladar, lengua y fondo) toman dos muestras de color que pinta
  `AnimalTextureEdit` (`Recipe.mouth`) en una zona libre de la textura: lengua en (x, y) y fondo
  oscuro en (x + 2, y), de 2×2. La zona se buscó transparente en todas las variantes de cada
  textura (los caballos adultos y la cabra no tienen libre la esquina de abajo y usan (56, 0)).
- La correspondencia de caras sale de `GeometryQuadUvs.ofBoxUv` de GeckoLib.

Clips: pastar (abre antes de llegar a la hierba, cierra de golpe al arrancarla y mastica con algo de
vaivén), beber (se abre a cada lengüetazo), rumiar (`chew`, de lado a lado; el cerdo y los caballos
no rumian y su clip no mueve nada) y hozar (el cerdo abre al empujar y cierra al levantar la
tierra). El bocado de la IA dura ahora 80 ticks, lo que dura el clip (antes 40, y el animal se iba
sin acabar de masticar); cada bocado quita el doble de hambre para que coma lo mismo por minuto.

Sonido: `Vocal` escucha en el cliente los sonidos de ambiente que manda el servidor y abre la boca
del animal que está en esa posición (0,8 s). El cliente también tira su propio dado de sonido dentro
del tick de cada entidad, que no suena; esos se descartan.

Límites duros en el renderizador: la mandíbula no se cierra más allá de su sitio, abre como mucho
`jawMaxOpen` (28 grados) y se mueve de lado como mucho `jawMaxSide` (8).

**Susto tras un golpe.** Causas de que huyeran poco:

- La API (`Behaviors.Flee`) deja de huir al pasar `sight` (unos 16 bloques) desde la posición
  recordada de la amenaza, y el jugador no cuenta como amenaza vista: el recuerdo se quedaba en el
  sitio del golpe.
- El `Retreat` de Wildlife solo corría dentro de la distancia de pánico (de 4 a 10 bloques) y
  después se daba la vuelta y reculaba de 3 en 3 bloques mirando a la amenaza.

La API no se ha tocado. `Fright` (Wildlife) lleva el estado del susto de cada animal:

- Carrera: mientras dura refresca el recuerdo de la amenaza hacia el agresor (como mucho a 8
  bloques), así la utilidad de huir no cae al pasar la vista. Acaba al alejarse `run` bloques del
  sitio del golpe y 0,8·`run` del agresor, o a los 25 s.
- Nervios: de `nervous_min` a `nervous_max` segundos; mira atrás 30 de cada 140 ticks.
- Rencor: `grudge` segundos. Si el agresor se acerca a menos de max(7, 0,4·`run`), vuelve a
  correr.
- Manada: los de la misma especie a 16 bloques se asustan con `herd_run` de fuerza.
- La valentía del animal acorta o alarga la carrera (de ×1,2 a ×0,8).

Los valores por especie están en `susto.json`, que escribe `tools/generar_especies.py`:

| Especie | Carrera | Nervios (s) | Rencor (s) | Plantar cara |
|---|---|---|---|---|
| Vaca | 20 | 30–50 | 180 | 0,3 |
| Champiñaca | 16 | 25–40 | 120 | 0,3 |
| Oveja | 24 | 40–60 | 240 | — |
| Cerdo | 18 | 30–45 | 180 | — |
| Cabra | 18 | 30–45 | 240 | 0,5 |
| Llamas | 16 | 30–45 | 240 | 0,5 |
| Camello | 20 | 30–45 | 180 | — |
| Caballo | 32 | 40–60 | 300 | — |
| Burro | 22 | 30–50 | 240 | 0,3 |
| Mula | 24 | 30–50 | 240 | 0,2 |

La cabra se suma a los que defienden (`quickening:defend`); la llama ya escupe.

**Encarar solo cuando toca.** `Retreat` encara y recula mirando a la amenaza solo si:

- es una madre con su cría a menos de 10 bloques;
- está acorralada: no puede huir ni recto ni torcido hasta 70 grados;
- planta cara (`stand_ground`): adulta, valiente, la amenaza no es quien le pegó, mide menos de la
  mitad que ella y va despacio.

Si no, dentro de la distancia de pánico huye; más lejos se aleja andando sin mirar. `Wary` mira un
momento y, si la figura está cerca, se aleja andando (ya no recula). La mirada a la amenaza o a lo
desconocido es a ratos (30 de cada 140 ticks), salvo en alerta o defendiendo. Las esperas entre
vigilar y observar suben de 15 a 45 y de 60 a 120 segundos.

Medido en 5 minutos con 10 animales (4 vacas, 3 ovejas, 3 cerdos), con el jugador dando vueltas a
9–14 bloques y un golpe a una vaca a mitad:

| | Antes | Después |
|---|---|---|
| Muestras mirando al jugador | 1.926 | 727 (−62 %) |
| Veces que encara y recula | 2 | 0 |
| Veces que vigila | 1–6 | 9 |
| Distancia de la vaca golpeada a los 8 s | 11 bloques, y luego reculando | 27 bloques |
| Distancia de la compañera a los 30 s | 12,7 bloques | 21,1 bloques |

## 14. Correcciones tras probar la 0.33.0: bocas, susto guardado y apoyo (0.35.0) y decisiones

**Bocas.** El autor vio de cerca el camello, la vaca y el cerdo: solo la del camello se veía bien (hocico largo y estrecho con la mandíbula por debajo); en las demás la boca abierta daba hasta miedo. Se quitó en todas menos el camello (adulto y cría): `tools/bocas.py` solo parte el modelo del camello, `AnimalTextureEdit` solo pinta el interior de su boca y `generar_animaciones.py` (`CON_BOCA`) quita las pistas `jaw` del resto. Donde no hay boca, masticar y rumiar es un cabeceo de un grado del hocico, sin abrir nada (el balanceo lateral de la cabeza parecía un temblor). La IA no cambia: el bocado sigue durando 80 ticks. Las medidas de las mandíbulas quitadas quedan anotadas en `bocas.py` por si se rehacen con otro diseño.

**Susto guardado.** El susto vivía solo en memoria (un mapa débil por animal), así que se perdía al salir del mundo o descargarse el chunk; no tenía que ver con `/tick freeze`. Ahora es un attachment serializable (`quickening_wildlife:fright`): UUID de quien le pegó, sitio del golpe, distancia de huida, si está corriendo y los plazos de carrera, nervios y rencor en tiempo de juego absoluto. Al cargarse el animal (`EntityJoinLevelEvent`) vuelve al mapa y sigue; a quien le pegó se le busca por UUID entre las entidades y los jugadores. Con el juego congelado no se procesa (y el tiempo de juego, del que cuelgan los plazos, tampoco avanza). Se borra cuando acaban nervios y rencor.

Pruebas: golpe a una vaca, huida de 27 bloques; `/tick freeze`; servidor reiniciado. La vaca seguía con el susto (mismos plazos) y, al acercarse quien le pegó, volvió a huir 18 bloques en 6 s. Con descarga del chunk (jugador a 3500 bloques y vuelta): igual, el rencor la hizo huir otros 16 bloques.

**Apoyo de los animales grandes.** La caja de Minecraft de estos animales es un cuadrado más ancho que el cuerpo: con una esquina sobre un bloque, el animal se queda en el aire. Se estudió hacer la caja pequeña (del ancho de un jugador, bajo las patas de delante) y se descartó: con una caja pequeña el cuerpo se mete en paredes y vallas, y habría que rehacer la colisión del cuerpo con cajas sonda, la zona de golpe y correa del cliente (no hay evento de NeoForge para ampliar el `pick`, haría falta un mixin) y la visibilidad. En su lugar, `behavior/Support` corrige la postura en la que se queda, con la caja de siempre:

- Cada medio segundo, si está quieto en el suelo, mira si hay suelo a no más de medio bloque bajo cada pata (posiciones de las patas del modelo, giradas como el cuerpo y a escala de cría).
- Ninguna pata con suelo (sobre una esquina): se baja, empujado lejos del bloque que le sostiene.
- Las de atrás sin suelo: avanza un poco. Las de delante sin suelo: retrocede un poco. Se repite hasta que tiene suelo.
- Lo que queda entre medias (un escalón de un bloque bajo las patas de atrás) lo resuelve la capa de terreno del cliente, con el cabeceo del cuerpo limitado ahora a 18° (antes 22°).
- Opción `body.support_fix` en la configuración sincronizada.

Pruebas (capturas `capturas-anim/hojas/apoyo_antes_despues.png`): un camello sobre la esquina de un bloque se bajaba en menos de un segundo; un caballo con las patas de atrás fuera de un escalón avanzó 0,26 bloques hasta apoyarlas; una vaca con las de delante sobre un desnivel de 2 retrocedió 0,26 bloques. Sin la opción, los tres se quedaban como estaban. Un camello en un pasillo de 2 de ancho entre vallas no hizo nada (tenía suelo).

