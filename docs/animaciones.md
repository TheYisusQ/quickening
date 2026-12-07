# Animaciones de Quickening (vaca primero)

Estado: diseño, 2026-12-07. Primera especie: la vaca (`arte/blockbench/vaca/`).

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

1. Al cargar recursos, el mod lee la textura de vaca que tenga el juego (la de Minecraft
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
  `tools/generar_animaciones_vaca.py` (curvas en código, no a mano en Blockbench).
- Perfil de la especie: `quickening/animation/cow.json` (huesos, límites, muelles, LOD, giro).
- Servidor: `anim/AnimTracker` resume el cerebro (acción, a quién mira, alerta) en un
  *attachment* sincronizado que solo se envía cuando cambia.
- Cliente: `client/anim/CreatureAnimState` (estado y capa procedural por animal) y
  `CowGeoRenderer` (aplica los modificadores sobre la pose de los clips).

**Decisiones:**

- **Las crías tienen su propio modelo** (`cow_baby.geo.json`, el `BabyCowModel` de 26.3 con
  orejas, párpados y pupilas), su textura compuesta (`CowTextureEdit.applyBaby`), los mismos
  clips con los desplazamientos a la mitad (`cow_baby.animation.json`, lo escribe
  `tools/generar_animaciones_vaca.py`) y su perfil (`quickening/animation/cow_baby.json`:
  zancadas a la mitad, patas de 6 px, pupila solo en vertical). `CowGeoRenderer` delega las
  crías en un segundo renderizador con `CowAnimatable.BABY`.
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
