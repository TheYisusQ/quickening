# Rutas nuevas: movimiento continuo en vez de bloque a bloque

**Estado:** implementado en la 0.17.0 para los animales de tierra (pasos 1 a 3). Cómo se usa: [json-movimiento-vision.md](json-movimiento-vision.md). Nadar, volar y trepar quedan para después.

Diseño. El autor pidió (4 de diciembre de 2026) rehacer el pathfinding de Minecraft además de los giros ([vision-y-giros.md](vision-y-giros.md)). Este documento explica qué falla en el de Minecraft y cómo sería el de Quickening.

## 1. Cómo lo hace Minecraft

1. **Busca la ruta con A\* sobre los bloques.** Cada bloque es una casilla. Desde una casilla se puede ir a sus 8 vecinas en horizontal (las diagonales solo si las dos esquinas están libres) y subir o bajar un escalón. El coste de cada paso es la distancia (1 en recto, unos 1,41 en diagonal, no 1,5) más una penalización según el tipo de bloque (agua, fuego, peligro, puertas…).
2. **Sigue la ruta de centro a centro.** El mob camina hacia el centro de la siguiente casilla, y cuando llega cerca pasa a la siguiente. Puede saltarse alguna si van en la misma dirección.

### Por qué sale el "recto, diagonal, recto"

En una cuadrícula con 8 direcciones hay muchísimos caminos con **exactamente el mismo coste**. Para ir a (6, 1), "recto, recto, recto, diagonal, recto, recto" cuesta lo mismo que poner la diagonal al principio o al final. A\* coge uno de ellos casi al azar, y ninguno es la línea recta real (una diagonal suave de unos 9,5°), que sería más corta y más natural. Además, como el mob va de centro a centro, siempre acaba centrado en un bloque y se nota la cuadrícula. Tu observación es correcta.

## 2. Qué queremos

- Rutas **en cualquier ángulo**: si hay línea recta, ir en línea recta, aunque no sea a 0°, 45° o 90°.
- Movimiento **continuo**: los puntos de paso no son centros de bloque, y el destino puede ser cualquier punto.
- **Curvas** según cómo gira cada especie, en vez de esquinas.
- **Preferencias por especie**: la presa evita los claros, el no muerto busca la sombra de día, la oveja prefiere la hierba, la manada sigue al líder.

## 3. Diseño en tres capas

### Capa 1: el mapa de por dónde se puede andar

El mundo de Minecraft es de bloques, así que **saber si se puede pisar** sigue siendo por bloque. Para no reinventar lo que ya funciona, se reutiliza la clasificación de bloques de Minecraft (sabe qué es una valla, una losa, escaleras, nieve en capas, nieve polvo, andamios, miel, puertas, lava…). Lo que cambia es todo lo de encima.

- Se guarda en una **caché por sección de chunk** (16×16×16) que se actualiza cuando cambia un bloque. Así las búsquedas no vuelven a preguntar al mundo cada vez.
- Cada especie añade sus costes encima: tamaño, altura de salto, si nada, si trepa y sus preferencias.

#### Correcciones a la clasificación de Minecraft

- **Trampillas abiertas** (El autor): Minecraft las trata como suelo firme, y por eso los mobs caminan encima de una trampilla abierta y caen. En Quickening una trampilla abierta en el suelo es un **hueco**: el mob la rodea o, si quiere bajar, la usa como bajada. Una trampilla abierta contra una pared no estorba el paso. **Se puede activar o desactivar en la configuración** (activado por defecto); desactivado, se comporta como en Minecraft y las granjas de siempre funcionan.
- Se irán añadiendo otros casos en que Minecraft se equivoque, con una prueba para cada uno.

### Capa 2: buscar la ruta (Theta\*)

Se usa **Theta\***, una variante de A\* pensada para esto. Al avanzar, en vez de unir cada casilla solo con su vecina, comprueba si hay **línea libre** desde la casilla anterior a la anterior. Si la hay, se la salta. El resultado son tramos rectos en cualquier ángulo. El ejemplo de (6, 1) sale como **una sola línea**.

La "línea libre" se comprueba recorriendo las casillas que pisaría el cuerpo del mob (según su anchura): que todas se puedan pisar, sin caídas mayores de las que aguanta y sin peligros.

Después se hace un **suavizado**: las esquinas que quedan se convierten en curvas cuyo radio depende de cómo gira la especie y de la velocidad. Las esquinas se apartan un poco de las paredes según el ancho del cuerpo, para no rozar.

### Capa 3: seguir la ruta

El mob no va de punto en punto: **persigue un punto que se adelanta sobre la ruta**, más lejos cuanto más rápido va. Así traza curvas solo. Usa el control de giro de [vision-y-giros.md](vision-y-giros.md): velocidad de giro, aceleración y frenado. Antes de una curva cerrada frena.

Extra, que sale casi gratis: **separación entre mobs cercanos**. Los animales de un rebaño se apartan un poco unos de otros en vez de amontonarse en el mismo bloque.

## 4. Altura, agua y aire

- **Escalones y saltos:** la línea libre acepta subir un escalón si la especie puede. Un salto de bloque completo es un punto fijo de la ruta (ahí sí hay que pasar por un sitio concreto).
- **Puertas, escaleras de mano y trampillas:** también son puntos fijos.
- **Nadar y volar:** misma idea en 3D, con líneas rectas libres en cualquier dirección. Sustituye al vuelo propio del murciélago y al empuje del calamar.
- **Trepar** (arañas): las paredes se tratan como suelo. Necesita esta caché propia; con el sistema de Minecraft no se puede hacer bien.

## 5. Rendimiento

La búsqueda de rutas es lo más caro de la IA, y Theta\* hace más comprobaciones de línea que A\*. Cómo se compensa:

- **La caché de pisables** hace muy barata cada comprobación (son bits en memoria, no consultas al mundo).
- **Presupuesto por tick:** una búsqueda larga se reparte entre varios ticks, como ya se hace con las decisiones.
- **Área alrededor del objetivo** (idea del autor): al perseguir algo que se mueve, la ruta va a un punto junto al objetivo, y solo se recalcula cuando el objetivo sale de un área pequeña alrededor de ese punto. El área es más grande cuanto más lejos está el perseguidor (a 30 bloques da igual un par de bloques de error) y se encoge al acercarse. En el último tramo, si hay línea libre, el mob va directo hacia el objetivo sin buscar ruta. Así casi nunca se recalcula y aun así llega a su lado.
- **Rutas largas por regiones** (más adelante): primero se busca entre secciones de chunk y luego en detalle solo en el tramo cercano.
- **Fuera del hilo principal** (más adelante): con la caché como copia, la búsqueda podría hacerse en otro hilo. Es **el mejor candidato del proyecto para Rust**: es cálculo puro, sin Minecraft de por medio.
- Objetivo: se acepta que cueste más que el de Minecraft, porque hace más cosas (decidido por el autor), pero con un techo: como mucho el doble que el de Minecraft en la prueba de unos 110 animales de la 0.9.1, y sin picos que se noten. Si se pasa, se optimiza antes de seguir.

## 6. Dónde va

En **Quickening API**, en el núcleo puro de Java sin Minecraft (como el resto del motor), con pruebas JUnit sobre mapas inventados: rutas rectas, esquinas, pasillos de un bloque, escalones y caídas. La parte que toca Minecraft solo lee los bloques y mueve al mob. Otros mods pueden usarla para sus criaturas.

Los mobs que no controla Quickening siguen con el pathfinding de Minecraft.

## 7. Riesgos

- **Es un trabajo grande**: es la pieza más delicada del motor, porque si falla los mobs se quedan atascados.
- **Casos raros de bloques** (vallas, losas, escaleras, alfombras, nieve en capas, cristal, hojas, andamios). Por eso se usa la clasificación de Minecraft en vez de una propia, corrigiendo solo los casos en que se equivoca (ver "Correcciones" en el apartado 3).
- **Granjas de mobs:** muchas granjas de jugadores se basan en errores de Minecraft, como las trampillas abiertas. Con Quickening esas granjas dejarán de funcionar igual. Es coherente con mobs más listos, pero hay que avisarlo en las notas de la versión.
- **Mobs atascados:** detector de atasco que, si no avanza, prueba a girar más rápido, recalcular o, como último recurso, la ruta de bloque a bloque.

## 8. Pasos

1. Caché de pisables y Theta\* en el núcleo, con pruebas.
2. Seguimiento con giros, aceleración y separación.
3. Sustituir el movimiento de los mobs de tierra.
4. Nadar y volar. **Hecho en 0.21.0** (`ThetaStar3D` y `Volume` en el núcleo, `WorldVolume` en Minecraft; ver `json-movimiento-vision.md`).
5. Trepar (al llegar a las arañas).
