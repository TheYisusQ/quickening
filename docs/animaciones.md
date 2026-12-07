# Animaciones de Ecotone (vaca primero)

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
     - orejas y cola van con muelle detrás de la cabeza y del cuerpo.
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

Hay un JSON de cliente por especie, `assets/ecotone_wildlife/ecotone/animation/<especie>.json`:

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
| tail_swish, ear_flick, blink | gestos | aditivos |

## 8. Etapas

- **A1:** GeckoLib 5.5.6 (NeoForge 26.3) en Wildlife, renderizador GeckoLib de la vaca,
  textura compuesta en tiempo de ejecución, idle/walk/trot/gallop con velocidad real.
- **A2:** sincronía servidor → cliente y clips de acción (graze, drink, lie, sleep,
  alert, startle).
- **A3:** modificadores procedurales (mirar, parpadeo, terreno, inercia, respiración,
  golpe), con LOD.
- **A4:** pasar el código procedural a Ecotone API (paquete de cliente) cuando esté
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
