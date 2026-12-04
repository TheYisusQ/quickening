# Visión realista y giros progresivos

Evaluación de dos ideas del autor (4 de diciembre de 2026) que afectan a **todos** los mobs, no solo a los hostiles.

**Estado:** implementado en la 0.17.0 (vista en dos pasos, visión nocturna, siluetas, giros, aceleración, andar de lado y de espaldas). Campos del JSON y números: [json-movimiento-vision.md](json-movimiento-vision.md). Pendiente: que la cabeza de mob puesta cambie la silueta, y las animaciones de paso lateral y hacia atrás.

## 1. Visión realista: ver algo no es saber qué es

### Cómo funciona hoy

Si un mob tiene línea de visión con una entidad dentro de su alcance y su campo de visión, la percibe y **sabe exactamente qué es**. Un zombi a 15 bloques en plena oscuridad sabe que esa figura es un jugador y no otro zombi. Eso es lo que no encaja.

### La idea

Separar la vista en dos pasos, sin cámara ni análisis de modelos:

1. **Detectar:** "hay algo ahí". Depende de la distancia, la luz donde está, si se mueve y su tamaño.
2. **Reconocer:** "es un jugador". Hace falta mirar un rato con buena luz y de cerca, o tener otra pista.

En vez de analizar el modelo, cada tipo de entidad tiene una **silueta**: una categoría de forma sencilla. Por ejemplo: *humanoide* (jugador, zombi, esqueleto, aldeano, illagers, bruja, piglin), *cuadrúpedo grande* (vaca, caballo), *cuadrúpedo pequeño* (oveja, cerdo, lobo), *bicho pequeño* (conejo, gallina), *araña*, *volador*, *bloque* (shulker, slime quieto). Se saca del tamaño de la caja de colisión y se puede corregir con etiquetas.

Con poca luz o desde lejos, el mob solo sabe la silueta. Si dos cosas comparten silueta, no puede distinguirlas por la vista. Para reconocer necesita:

- **Más luz o menos distancia.** El reconocimiento se va llenando mientras mira (como la barra de alerta de un juego de sigilo) y se vacía si deja de mirar.
- **Detalles que destacan:** una antorcha en la mano, armadura brillante o un objeto encantado se ven desde lejos y delatan.
- **Otros sentidos:** el olor (los vivos huelen a vivo, los no muertos no), el sonido (un zombi gime, un jugador hace ruido al romper bloques) o el comportamiento (algo que corre hacia ti o te dispara).

### Visión nocturna por especie

Cada especie tiene un valor de visión con poca luz. Arañas, gatos, ocelotes, zorros, lobos, búhos de otros mods y el phantom ven bien de noche. Los humanos, aldeanos y animales de granja, mal. Los no muertos, regular, y compensan con el olfato. Así es más fácil esconderse de un aldeano que de una araña.

### Qué cambia en el juego

- Un jugador quieto y sin antorcha en una cueva oscura puede quedar a pocos bloques de un zombi y que este no lo distinga de otro zombi, salvo que lo huela (el viento y las feromonas cuentan) o lo oiga.
- Si el mob duda, no ataca ni huye: **se acerca a mirar** o se queda alerta. Es más natural que el "te veo, te ataco" de ahora.
- Los animales también dudan: de noche, una vaca ve una figura humanoide y no sabe si es un zombi o el granjero; se queda alerta en vez de huir al instante.
- La cabeza de un mob puesta ya engaña en Minecraft; aquí encaja de forma natural (cambia tu silueta reconocida a corta distancia).

### Coste

Bajo. Solo se calcula para lo que el mob **ya percibe** (pocos objetivos), con datos que ya se leen: luz, distancia y línea de visión. La silueta se calcula una vez por tipo de entidad. El reconocimiento es un número por recuerdo que sube o baja cuando el mob piensa. No hace falta trazar rayos de más.

### Riesgos

- **Demasiado fácil para el jugador** si todo depende de la vista. Por eso el olfato y el oído importan: un zombi te huele a 4 o 5 bloques aunque no te vea bien.
- **Confusión del jugador** si un mob "no le ve" sin explicación. Hace falta que se note que duda: se para, gira la cabeza y se acerca despacio. Así el jugador entiende lo que pasa.
- **Ajuste fino** de los números por especie. Se haría primero con los hostiles de la etapa 2 y luego con los animales.

### Veredicto

Encaja con el sistema actual, cuesta poco y hace la noche y las cuevas mucho más interesantes. Aprobada: va en el primer paso del orden de trabajo, dentro de la API y para todos los mobs.

## 2. Giros progresivos

### Cómo funciona hoy

Ecotone decide **adónde** ir, pero el movimiento lo hace la navegación de Minecraft: busca la ruta (A\*) y su control de movimiento orienta al mob casi al instante (hasta 90° por tick, es decir, 180° en una décima de segundo). Por eso un caballo al galope se da la vuelta de golpe. Solo el murciélago y el calamar se mueven con código propio.

### La idea

Que cada mob tenga **inercia al girar**:

- **Velocidad de giro por especie** (grados por segundo). Conejo muy rápido, gallina y zorro rápidos, lobo y oveja normal, vaca lenta, caballo y camello lentos, sniffer muy lento.
- **Cuanto más rápido va, más le cuesta girar.** Al esprintar, el giro se reduce mucho: el caballo traza una curva amplia en vez de pivotar.
- **Parado, girar lleva su tiempo.** Una vaca que quiere ir hacia atrás se gira primero sobre sí misma, a su ritmo, y después arranca.
- **En movimiento, el cambio es progresivo:** traza una curva. Si el giro es muy cerrado, frena antes, gira y vuelve a acelerar, como un animal de verdad.
- **Aceleración y frenado:** tampoco arranca ni se para en seco (los pesados menos aún).
- **Excepciones naturales:** el conejo da saltos y puede cambiar de dirección casi en el aire; los gatos y zorros al saltar sobre la presa también giran rápido. Los mobs en el agua o volando giran según su propio valor.

### ¿Hay que rehacer el pathfinding?

**Actualización (4 de diciembre):** El autor decidió rehacerlo también, para tener rutas en cualquier ángulo y movimiento continuo. Ver [rutas.md](rutas.md). Lo que sigue explica la parte de los giros.

**No entero.** El pathfinding tiene dos partes:

1. **Buscar la ruta** (qué bloques recorrer): la de Minecraft sirve. Ya sabe de puertas, agua, vallas y saltos, y está muy optimizada.
2. **Seguir la ruta** (cómo mover el cuerpo de un punto al siguiente): **esta es la que hay que rehacer**. Se sustituye el control de movimiento de Minecraft por uno de Ecotone con giro limitado, aceleración y frenado.

Problemas que hay que resolver al seguir la ruta con giros lentos, y cómo:

- **Esquinas cerradas en pasillos estrechos:** con un radio de giro grande se pasaría de largo. Solución: mirar unos puntos por delante en la ruta, frenar antes de una curva cerrada y, en espacios estrechos, girar casi parado.
- **Atascos:** si un mob no avanza durante un rato, se le permite girar más rápido o recalcular la ruta.
- **Combate:** atacar no puede verse torpe. Al golpear o morder, el mob gira hacia el objetivo más rápido, pero con un límite. Esto hace el juego más justo: esquivar a un lado a un zombi que carga funciona de verdad.
- **Cabeza y cuerpo:** la cabeza puede girar rápido (mirar) aunque el cuerpo gire lento. Eso ya ayuda a que se vea natural.

Más adelante quizá haga falta un buscador de rutas propio para cosas que el de Minecraft no sabe hacer (trepar paredes las arañas, rutas en manada, preferir caminos por sombra), pero no para los giros.

### Andar de lado y hacia atrás

El autor (4 de diciembre): el cuerpo no siempre tiene que mirar hacia donde va. Los humanoides deben poder andar de lado y de espaldas, más despacio que de frente. Así queda separado **hacia dónde mira el cuerpo** de **hacia dónde se mueve**:

- **Humanoides** (zombis, esqueletos, aldeanos, illagers, piglins, brujas): de lado a un 70 % de su velocidad y de espaldas a un 50 %, aproximadamente. Sin esprintar en esas direcciones. Ejemplos: el esqueleto se mueve de lado mientras apunta, el aldeano retrocede sin dar la espalda a un zombi, el vindicador rodea al jugador encarándolo, un zombi esquiva hacia un lado.
- **Cuadrúpedos:** en la realidad apenas andan de lado y retroceden poco y despacio (un caballo da unos pasos atrás, un gato o un lobo reculan encarando a una amenaza). Se permite **retroceder unos pocos bloques, lento** (un 25-35 %), para encarar un peligro sin darle la espalda (vaca ante un lobo, cabra antes de embestir, lobo acorralado). Para todo lo demás giran y van de frente.
- **Arañas:** al tener ocho patas se mueven bien en cualquier dirección (de lado casi a velocidad completa). Encaja con su estilo de emboscada.
- **Pequeños** (conejo, gallina): no lo necesitan: giran tan rápido que da igual.
- **Voladores y nadadores:** según la especie (el phantom no, el ghast y el blaze sí flotan en cualquier dirección).

Quién decide usarlo: el comportamiento. "Huir" da la espalda y corre; "retroceder encarando" mira a la amenaza y recula; "disparar" mira al objetivo y se mueve de lado. El seguimiento de ruta ([rutas.md](rutas.md)) acepta una dirección para mirar distinta de la de avance y ajusta la velocidad según el ángulo entre las dos.

En el JSON de la especie:

```json
"locomotion": {
  "strafe_speed": 0.7,
  "backward_speed": 0.5,
  "backward_max_distance": 0
}
```

`backward_max_distance` limita cuánto puede recular seguido (0 = sin límite; en cuadrúpedos, unos pocos bloques). Si una especie no los pone, se usan unos valores comunes (0: ni de lado ni de espaldas). Los pone cada mod (decidido por el autor el 4 de diciembre).

Animación: las piernas tienen que acompañar (paso lateral y paso atrás), así que hace falta añadirlo a las animaciones de Blockbench de cada forma de cuerpo.

### Coste

Pequeño. El cálculo del giro es una suma por tick para cada mob que se mueve, igual que el control de Minecraft. La búsqueda de rutas, que es lo caro, no cambia.

### Datos en el JSON de cada especie

```json
"locomotion": {
  "turn_rate": 180,
  "turn_rate_sprint": 60,
  "acceleration": 0.5,
  "pivot_when_stopped": true
}
```

Valores en grados por segundo y fracción de la velocidad máxima ganada por segundo. Si una especie no los pone, se usan unos valores comunes para todas; el motor no distingue especies ni formas (decidido por el autor el 4 de diciembre).

### Veredicto

Recomendado, para **todos** los mobs (animales y hostiles). Es un cambio de la API (un control de movimiento nuevo) que no toca las decisiones. Se hace junto con las rutas nuevas, en el primer paso del orden de trabajo ([hostiles.md](hostiles.md), apartado 13).
