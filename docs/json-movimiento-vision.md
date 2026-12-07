# Movimiento, rutas y vista en el JSON de una especie (0.17.0, 3D en 0.21.0)

Referencia de lo que el motor lee desde la 0.17.0. Es lo que pedía Wildlife en [rework-animales.md](rework-animales.md), apartado 5. Todos los bloques son opcionales: el motor no decide estos valores (decisión del autor, 4 de diciembre): cada mod pone los de sus criaturas. Lo que no se pone queda sin limitar, como en Minecraft. Diseño en [rutas.md](rutas.md) y [vision-y-giros.md](vision-y-giros.md).

## `locomotion`: cómo se mueve el cuerpo

```json
"locomotion": {
  "turn_rate": 270,
  "turn_rate_sprint": 120,
  "acceleration": 1.8,
  "pivot_when_stopped": true,
  "strafe_speed": 0,
  "backward_speed": 0.3,
  "backward_max_distance": 3,
  "separation": 0.4
}
```

| Campo | Qué es |
| --- | --- |
| `turn_rate` | Grados por segundo que gira andando. |
| `turn_rate_sprint` | Grados por segundo que gira a toda velocidad. Entre medias se mezcla según lo rápido que va. |
| `acceleration` | Fracción de su velocidad máxima que gana por segundo (2 = arranca en medio segundo). Frena el doble de rápido. |
| `pivot_when_stopped` | `true`: para un giro de más de 50° se para y gira sobre sí mismo. `false`: gira andando (traza una curva). |
| `strafe_speed` | Velocidad de lado, como fracción de la de frente. 0 = no anda de lado. |
| `backward_speed` | Velocidad de espaldas, como fracción de la de frente. 0 = no recula. |
| `backward_max_distance` | Bloques que puede recular seguidos. 0 = sin límite. |
| `separation` | Cuánto se aparta de los vecinos de su especie al andar. 0 = nada, 0,4 = normal, 1 = mucho. |

Si una especie no pone un campo, ese aspecto queda sin limitar, como en Minecraft: gira hasta 90° por tick, arranca y frena al momento, no gira parado, no anda de lado ni recula y no se aparta de los vecinos. Es decir, el motor no impone ningún valor propio.

## Mirar a un sitio y andar hacia otro (código)

`Movement.face(mob, entidad)` o `Movement.face(mob, punto)`: el cuerpo encara eso mientras se mueve hacia el destino de `moveTo`/`follow`. Anda de lado o de espaldas según `strafe_speed` y `backward_speed` (si la especie no las pone o las pone a 0, gira y va de frente). Dura 2 segundos: el comportamiento lo renueva mientras lo quiera. `Movement.stopFacing(mob)` lo quita.

Ejemplo, retroceder encarando una amenaza: `Movement.moveTo(mob, puntoLejos, 0.8)` y cada vez que piensa `Movement.face(mob, amenaza)`.

## `path_costs`: preferencias de camino

```json
"path_costs": {
  "blocks": {"minecraft:grass_block": 0, "#minecraft:sand": 1.5},
  "default": 0.5,
  "open_sky": 1,
  "threats": 6
}
```

| Campo | Qué es |
| --- | --- |
| `blocks` | Coste por bloque que pisa (el de debajo de los pies), por id o `#etiqueta`. El primero que encaje. |
| `default` | Coste de los bloques que no están en `blocks`. Para que prefiera unos, se les pone 0 y un `default` mayor. |
| `open_sky` | Coste de estar a cielo abierto (las presas prefieren ir a cubierto). |
| `threats` | Coste junto a una amenaza que recuerda: este valor al lado, bajando hasta 0 a 8 bloques. |

Todos son 0 o más y se suman a los de Minecraft (agua 8, fuego, peligro…). Un coste de 1 hace que prefiera dar un rodeo de un bloque antes que pisar ese sitio. Los malus de Minecraft por mob (`setPathfindingMalus`, como el agua del husk) siguen valiendo.

## `vision`: cómo ve y cómo le ven

```json
"vision": {"night_vision": 0.8, "silhouette": "small_quadruped"}
```

| Campo | Qué es |
| --- | --- |
| `night_vision` | Cuánto ve con poca luz, de 0 (solo lo iluminado) a 1 (como de día). Por defecto 0,3. |
| `silhouette` | Su propia forma vista de lejos: `humanoid`, `large_quadruped`, `small_quadruped`, `small`, `spider`, `flying`, `block`, `other`. Por defecto sale de su tamaño. |

Cómo funciona la vista:

- **Detectar** ("hay algo"): el alcance es `sight × (0,25 + 0,75 × luz)`, donde luz es la mayor entre la luz donde está lo que mira y su `night_vision`. Si se mueve, ×1,15; agachado, ×0,75. Llevar una antorcha (o cualquier bloque que dé luz) en la mano, arder o brillar cuenta como luz 1.
- **Reconocer** ("es un jugador"): al momento si está a menos de `detectar × (0,3 + 0,4 × luz)`. Si tiene su misma silueta, esa distancia se reduce (hasta ×0,6 a oscuras). Más lejos, mirándolo se va reconociendo poco a poco. El olfato reconoce a menos de la mitad de `smell`, y a los suyos los reconoce también por el oído (dentro de `hearing`). Lo que ya ha reconocido no lo pierde por alejarse un poco.
- Lo que ve sin reconocer queda en la memoria como **`quickening:unknown`**. Se usa en las decisiones con la entrada de siempre: `{"type": "stimulus", "kind": "quickening:unknown"}`. El comportamiento `quickening:investigate` también va a mirar figuras sin reconocer (despacio y mirándolas).

**Ojo, Wildlife:** hasta que las especies tengan una acción para `quickening:unknown` (quedarse alerta, mirar, alejarse un poco), de noche un animal no huirá de una amenaza que no ha reconocido: la ve como figura y sigue a lo suyo. Los valores de `night_vision` por especie también son cosa de Wildlife.

## Rutas: qué hace el motor

- Los animales de tierra que controla Quickening usan las rutas nuevas: Theta\* (tramos rectos en cualquier ángulo), seguidas con el giro, la aceleración y la separación de su especie, y frenando antes de las curvas cerradas.
- Al perseguir, solo se recalcula la ruta si el objetivo sale de un área alrededor del destino (más grande cuanto más lejos); a menos de 10 bloques y con camino recto libre va directo.
- Saltos (0.24.0): solo salta al llegar al borde de un escalón más alto de lo que sube andando (`step_height` de Minecraft), si se puede subir de un salto (hasta 1,2 bloques: una valla no) y si cabe encima. Se mira la altura real del suelo, así que losas y escaleras se suben andando. Rozar una pared no hace saltar.
- Si se atasca, recalcula; si sigue atascado, usa la ruta de Minecraft unos segundos y luego vuelve a la suya.
- Una trampilla abierta en el suelo es un hueco (opción `open_trapdoors_are_holes`, activada por defecto). Las rutas nuevas se pueden apagar con `quickening_paths` en `config/quickening_api-synced.toml`.
- Quedan con la navegación de Minecraft, de momento: los que se mueven a saltos (conejo, slimes), la araña (trepa), el strider (lava), la tortuga y el creaking. Saltos, lava y trepar son los pasos siguientes.
- `/quickening paths` muestra lo que cuestan las rutas (y `/quickening paths reset` pone los contadores a cero). `/quickening inspect` enseña la ruta de un animal.

Rendimiento medido (110 animales de 8 especies, con muros, vallas, agua y una trampilla): 3,3 ms por tick con las rutas de Quickening frente a 2,7 ms con las de Minecraft. Las rutas cuestan unos 0,37 ms cada una y 0,7 ms por tick en total. Está dentro del límite (el doble como mucho).

## Nadar y volar en 3D (0.21.0)

Los que nadan y los que vuelan también usan rutas de Quickening, en 3D: tramos rectos en cualquier dirección del espacio, rodeando o pasando por encima de lo que estorbe. Se usan los mismos campos del JSON que en tierra; no hay campos nuevos.

| Cómo se mueve | Quién | Qué hace el motor |
|---|---|---|
| Vuelo (control de vuelo de Minecraft) | abeja, loro, allay y cualquier mob con ese control | rutas por el aire; sube y baja hacia el siguiente punto |
| Murciélago | murciélago | rutas por el aire con su aleteo nervioso de siempre (sustituye a su vuelo propio) |
| Peces | bacalao, salmón, pez tropical, pez globo, renacuajo | rutas por el agua, con el empuje de nado de Minecraft |
| Nado suave | delfín, ajolote, nautilo, rana en el agua... | rutas por el agua; el cuerpo se inclina hacia donde va |
| Calamar | calamar, calamar brillante | rutas por el agua a impulsos (sustituye a su empuje propio) |

- **`locomotion`:** el giro (`turn_rate`, `turn_rate_sprint`) vale para el giro horizontal y para inclinarse hacia arriba o abajo. La aceleración, ir de lado o de espaldas encarando algo (`Movement.face`) y la separación funcionan igual que en tierra.
- **`path_costs`:** funcionan en 3D. `blocks` mira el bloque por el que pasa el cuerpo: por ejemplo `"minecraft:seagrass": 2` para un pez que evite las algas. `open_sky` y `threats` igual que en tierra. Los sitios peligrosos de Minecraft (fuego, cactus, bayas...) cuestan lo que diga el mob, como en Minecraft.
- **`vision`:** igual que en tierra.
- Un nadador solo va por bloques con agua por los que se pueda pasar (agua, algas, hierba marina); un volador solo por bloques sin líquido ni colisión. Si el destino no es libre (una flor, el fondo), el motor busca el sitio libre más cercano (hasta 2 bloques); si no lo hay, `moveTo` devuelve `false`.
- Un ajolote o una rana que sale del agua pasa a moverse como en tierra (si lo permite su control) o con la navegación de Minecraft; al volver al agua retoma el 3D.
- Quedan fuera, de momento: la tortuga, el phantom, el ghast y el blaze (tienen su propio control de movimiento) y los que van montados.
- `Movement.randomTarget` y `Movement.awayFrom` dan, a quien nada dentro del agua, sitios bajo el agua donde cabe su cuerpo (hasta 4 bloques arriba o abajo) (0.23.0).
- Al final de la ruta se da por llegado dentro del radio de giro del animal (lo que avanza entre lo que gira; mínimo 0,5 y máximo 3 bloques), para que los rápidos que giran despacio no orbiten el punto (0.23.0).
- Para probar: `/quickening goto <entidades> <x y z>` manda ir a un punto y `/quickening inspect` enseña la ruta.

Rendimiento medido (23 animales nadando y volando en un tanque con una pared de lado a lado y junto a un muro): 1,8 ms por tick en total; las rutas cuestan unos 0,3 ms cada una y 3 ms por segundo en total. En agua o aire abiertos se comprueba antes si hay línea recta libre y no se busca nada. Cruzar una pared que corta todo el tanque es el caso caro (hasta unos 8 ms una sola búsqueda).
