# Quickening: Folk. Diseño de los pueblos con sociedad

Documento de diseño, sin código. Recoge cómo funcionan las sociedades de humanoides dentro del sistema unificado de Quickening: aldeanos, vendedor ambulante, piglins y piglins brutos. Es el último de los tres mods en el orden de trabajo (Wildlife, Nightfall, Folk), así que aquí se fija la idea antes de que haga falta. Las decisiones que siguen abiertas están al final.

Escrito el 4 de diciembre de 2026. Los illagers pasan también a Folk (apartado 13). Reparto de mobs en [alcance.md](alcance.md).

## 1. Idea general

Los pueblos usan **el mismo cerebro que los animales y los hostiles**: percepción, necesidades, decisión por utilidad y acciones. Si Quickening controla un aldeano o un piglin, el "cerebro" de Minecraft se apaga entero, como ya se hace con los animales. No hay un segundo sistema.

Lo que Folk añade es una capa encima del individuo: la **comunidad**. Un lobo pertenece a una manada que solo existe en su memoria. Un aldeano pertenece a una aldea que existe en el mundo: tiene casas, puestos de trabajo, una campana, un almacén y una reputación compartida. Esa diferencia es la que justifica un mod aparte.

Tres reglas guían el diseño:

1. **Cada uno hace su trabajo porque lo necesita, no porque toque.** En Minecraft el aldeano va a su puesto a una hora fija. Aquí trabaja porque su comunidad necesita lo que él produce (comida, herramientas, libros) y porque él necesita ganarse el sustento. Si la aldea tiene de todo, trabaja menos y socializa más.
2. **Lo que se vende existe.** El comercio sale de lo que la aldea produce y le sobra, no de una lista infinita. Un granjero sin cosecha no tiene trigo que venderte.
3. **Siguen siendo Minecraft.** El comercio, la curación de aldeanos zombi, los asaltos, el trueque con piglins y la profesión por bloque de trabajo siguen funcionando como el jugador espera. Se hacen más vivos, no distintos.

## 2. La comunidad (pieza nueva de la API)

Una comunidad es un registro pequeño guardado en el mundo (no en cada mob) con:

- **Miembros:** quién pertenece. Un aldeano se une al nacer o al reclamar una cama de la aldea; un piglin, al nacer en el bastión o al quedarse en él.
- **Lugares:** casas (camas), puestos de trabajo, la campana o centro, el almacén y los límites del territorio. Minecraft ya guarda los puntos de interés (camas, bloques de trabajo, campanas); se reutilizan en vez de inventar otro sistema.
- **Existencias:** cuánto tiene la comunidad de cada cosa importante (comida, materiales, oro en el caso de los piglins). Son números, no inventarios reales objeto a objeto (ver apartado 4).
- **Reputación:** lo que la comunidad opina de cada jugador y de otras comunidades. Minecraft ya tiene los "rumores" (gossip) de los aldeanos, que se contagian al hablar entre ellos. Se reutilizan y se amplían.
- **Jerarquía:** quién manda o tiene más peso (el más veterano, el bruto en un bastión). Reutiliza la dominancia de las manadas (`PackLogic`), pero apoyada en la comunidad y no solo en la memoria de cada uno.
- **Alerta:** si la comunidad está en peligro (asalto, zombis cerca, un jugador hostil). Se activa con la campana, con gritos (`Signals`) o con el gólem.

La comunidad **no piensa**: no tiene cerebro propio. Es memoria compartida. Cada miembro la consulta cuando piensa y la actualiza con lo que hace. Así el coste no crece con el tamaño de la aldea.

Se diseña genérica, en la API, para que la usen también los illagers si pasan a Folk, y mods de terceros con pueblos propios.

## 3. Aldeanos

### Necesidades

| Necesidad | Qué hace |
| --- | --- |
| **Hambre** (ya existe) | Comen de las existencias de la aldea. Si escasea la comida, se nota: trabajan más los que la producen y dejan de tener hijos. |
| **Sueño** (ya existe) | Duermen de noche en su cama, como ahora. Sin cama, duermen mal y tienen peor humor. |
| **Seguridad** (ya existe) | Huyen y se encierran ante zombis, illagers o un jugador que les ha hecho daño. |
| **Vida social** (ya existe) | Charlan en la plaza, que es cuando se pasan los rumores. Cuenta más que en los animales. |
| **Trabajo** (nueva) | Ganas de hacer su oficio. Sube cuando la aldea necesita lo que él produce y baja al trabajar. Los desempleados no la tienen y buscan puesto. |
| **Juego** (ya existe) | Solo los niños: corren, se persiguen y saltan en las camas, como en Minecraft. |

No hay horario fijo. El ritmo día y noche sale del sueño y de la luz, y el trabajo de la necesidad. En la práctica se parecerá al horario de Minecraft, pero un granjero trabaja más en la cosecha y un herrero descansa si nadie necesita herramientas.

### Oficios con trabajo real

El oficio sigue viniendo del bloque de trabajo, como en Minecraft. Lo nuevo es que cada oficio **produce algo** que entra en las existencias de la aldea:

- **Granjero:** siembra, cosecha y lleva comida al almacén (ya lo hace a medias en Minecraft). Es el que más importa para que la aldea crezca.
- **Pescador:** pesca en el agua cercana de verdad, con caña.
- **Pastor:** cuida las ovejas de la aldea (las encierra de noche, las esquila) y produce lana. Las ovejas son de Wildlife: el pastor solo las guía, no cambia su IA (ver apartado 9).
- **Carnicero:** sacrifica animales de granja de la aldea cuando sobran, sin bajar de un mínimo, y produce carne para el comercio y para alimentar al pueblo.
- **Herrero, armero y herramientero:** fabrican con el hierro de la aldea. Si no hay hierro, no producen.
- **Bibliotecario, cartógrafo, clérigo:** producen poco material, pero dan servicios: el bibliotecario escribe libros, el cartógrafo explora los alrededores (y así conoce los mapas que vende), el clérigo cura a los heridos.
- **Albañil, flechero, peletero:** fabrican con lo que la aldea tiene.
- **Desempleado:** busca un bloque de trabajo libre; si no hay, ayuda en lo que pueda (acarrear, cosechar).
- **Tonto (nitwit):** no trabaja nunca, como en Minecraft. Socializa y pasea.

Cada producción es una acción sencilla con su animación, no una simulación detallada: "el herrero trabaja en el yunque un rato y la aldea gana herramientas". Es lo que hace que se note la aldea viva sin disparar el coste.

### Comercio

El jugador comercia igual que ahora (misma pantalla, mismos niveles de oficio, mismas ofertas). Es un rework completo del comercio de Minecraft (decidido el 4 de diciembre). Lo que cambia:

- **Existencias:** un aldeano solo te vende lo que la aldea tiene. Si se agota, la oferta se bloquea hasta que se produzca más (en Minecraft se bloquea por número de usos; aquí por existencias reales).
- **Precios:** suben si escasea y bajan si sobra. Ya existe en Minecraft el ajuste por demanda; se conecta a las existencias.
- **Reputación:** el descuento por buena reputación se mantiene, ahora compartido por toda la aldea a través de los rumores.
- **Reabastecimiento:** en Minecraft el aldeano repone al trabajar en su bloque. Aquí repone cuando la aldea produce, que suele ser lo mismo.

Riesgo: romper las granjas de comercio que muchos jugadores usan. Se compensa con que una aldea grande y bien abastecida produzca bastante.

### Familia y crecimiento

En Minecraft se reproducen si hay camas libres y comida. Se mantiene, explicado por la comunidad: la aldea crece si tiene comida de sobra y casas libres, y deja de crecer si pasa hambre. Los niños siguen a sus padres y juegan.

### Defensa

- **Ante zombis:** huyen a casa y cierran la puerta (ya lo hacen). Con la visión realista, de noche no distinguen a un zombi de otro aldeano hasta que está cerca, así que la alerta la dan los que lo ven primero, gritando (`Signals.alarm`).
- **La campana:** el que detecta el peligro corre a tocarla si está cerca. Todos se refugian.
- **Gólem de hierro:** sigue apareciendo cuando los aldeanos tienen miedo, como en Minecraft. El gólem está en Nightfall; aquí solo se decide cuándo lo invocan.
- **Ante un asalto:** se esconden y los niños se refugian primero.
- No luchan: siguen siendo presa, como se decidió en [hostiles.md](hostiles.md) (apartado 5 bis).

### Aldeanos de otros biomas

Los tipos por bioma (desierto, nieve, pantano, sabana, taiga, jungla) solo cambian el aspecto en Minecraft. Se podría hacer que cambien también costumbres (los del desierto buscan sombra a mediodía, los de nieve se quedan más dentro). Decidido: sí, en el rework completo de las aldeas, más adelante.

## 4. Existencias de la aldea: sin inventarios reales

Guardar cada objeto que produce un aldeano sería caro y llenaría cofres. En su lugar, la comunidad guarda **unos pocos números por categoría** (comida, lana, hierro, herramientas, libros, papel, esmeraldas…). Producir suma, comerciar y comer resta. El tiempo pasa sin calcular: al cargar la aldea se calcula de golpe lo que se habría producido mientras nadie miraba, como ya se hace con las necesidades.

Opcional: un **almacén visible** (un cofre o un barril de la aldea) donde se ven parte de las existencias. Si el jugador lo saquea, la aldea lo nota (baja la reputación y hay menos que vender). Decidido: sí, en el rework completo de las aldeas, más adelante.

## 5. Vendedor ambulante

- **Vive de viajar:** va de aldea en aldea por caminos (o en línea recta si no hay), compra lo que a una le sobra y lo vende en otra. Con esto las aldeas se conectan entre sí sin simular nada pesado.
- **Lleva su mercancía de verdad:** vende lo que ha comprado por el camino además de su lista de Minecraft (plantas, bloques raros de otros biomas).
- **Seguridad:** de noche bebe la poción de invisibilidad como ahora, pero solo si percibe peligro. Busca la aldea más cercana para pasar la noche.
- **Reputación propia:** recuerda a los jugadores con los que comerció y a los que le atacaron. No usa los rumores de una aldea concreta, pero puede contar lo que ha visto (lleva rumores de una aldea a otra).
- **Sus llamas:** son de Wildlife; el vendedor las guía como caravana sin tocar su IA.

Su aparición sigue siendo la de Minecraft.

## 6. Piglins

Los piglins tienen ya mucho comportamiento social en Minecraft: admiran el oro, hacen trueque, cazan hoglins, se enfadan en grupo si tocas su oro, temen el fuego de almas y a los piglins zombificados, y se convierten en zombificados en el Overworld. Folk lo mantiene y le da forma de sociedad.

### Sociedad del bastión

- **El bastión es su comunidad**, con su tesoro de oro como existencias principales y los cofres como almacén real (en el bastión sí hay cofres reales, generados por el mundo).
- **Jerarquía:** los brutos mandan y guardan; los adultos cazan, recolectan y comercian; los pequeños juegan y siguen a los mayores.
- **Los piglins de fuera del bastión** (los que aparecen en el bosque carmesí y en los páramos) forman grupos de caza pequeños, con un líder por dominancia, sin comunidad fija. Se pueden unir a un bastión cercano.

### Necesidades

| Necesidad | Qué hace |
| --- | --- |
| **Hambre** | Cazan hoglins (que van en Wildlife) en grupo, y cerdos si los encuentran. Bailan al cazar uno, como en Minecraft. |
| **Codicia** (nueva) | Ganas de tener oro. Lo que hace que admiren, recojan y defiendan el oro. Sube con el tiempo y baja al conseguirlo. |
| **Seguridad** | Huyen del fuego de almas, de los zombificados y de los zoglins. Se retiran malheridos (seres vivos con instinto de supervivencia). |
| **Vida social** | Se juntan en el bastión. |

### Comercio y trueque

El trueque sigue igual: les das un lingote, lo admiran unos segundos y te dan algo al azar de su tabla. Lo nuevo:

- **El humor importa:** un piglin con la codicia satisfecha admira menos tiempo; uno muy codicioso puede pelearse con otros por el oro que tiras.
- **La reputación es por bastión:** si saqueas sus cofres o matas a uno, todo el bastión lo sabe y te ataca, aunque lleves oro (en Minecraft solo se enfadan los que lo ven).
- **Llevar oro puesto** sigue evitando que te ataquen, pero los brutos no se dejan engañar, como en Minecraft.

### En el Overworld

Se convierten en piglins zombificados como en Minecraft. Mientras tanto, temen el sitio desconocido y buscan volver al portal. Se respeta la regla de Minecraft (no se convierten si van montados en un strider o en otras circunstancias que el juego ya contempla).

## 7. Piglin bruto

- **Guardián del bastión:** patrulla y vigila las entradas y el tesoro. No sale lejos del bastión.
- **No comercia ni se deja distraer por el oro**, como en Minecraft.
- **Manda:** cuando un bruto da la alerta (gruñido, `Signals.alarm`), los piglins cercanos acuden. Si mueren todos los brutos de un bastión, los piglins se vuelven más prudentes.
- **No reaparece:** en Minecraft solo se generan con el bastión. Se respeta.

## 7 bis. Illagers (clan)

Pasan a Folk desde Nightfall (decidido el 4 de diciembre). Son una sociedad enemiga del jugador y de los aldeanos, no una horda: tienen casa, jerarquía y objetivos.

- **La comunidad es el clan.** Sede en la mansión; los puestos de saqueadores son bases avanzadas. Existencias: botín, comida y prisioneros (el gólem enjaulado y los allays, que son de Nightfall).
- **Jerarquía:** el invocador manda; los vindicadores son guardias; los saqueadores exploran y cazan; el ilusionista apoya; el vex lo invoca el invocador; el devastador es la bestia de guerra del clan.
- **Patrullas:** partidas de caza con capitán (el del estandarte) que salen de un puesto, roban o cazan y vuelven con lo que consiguen. Si muere el capitán, el grupo duda y puede dispersarse.
- **Asaltos:** siguen siendo los de Minecraft (oleadas, campana, Héroe de la aldea), pero cada illager decide con Quickening dentro del asalto, como se describe en [hostiles.md](hostiles.md) (apartados 6 y 8).
- **Seres vivos:** se retiran malheridos y se reagrupan; contra no muertos se defienden en grupo (hostiles.md, apartado 5 bis).
- **Rencor colectivo:** el clan recuerda a quien ataca sus puestos.
- Sin Folk instalado, illagers y asaltos usan la IA de Minecraft.

## 8. Relación con el jugador

- **Reputación por comunidad y por individuo.** Cada aldeano te recuerda a ti y los rumores lo reparten por la aldea. Mismo sistema para piglins dentro de su bastión. El vendedor tiene la suya propia.
- **Lo que sube la reputación:** comerciar, curar aldeanos zombi, defender la aldea (matar zombis e illagers cerca), dejar comida o hierro en el almacén (si se hace el almacén visible), ganar un asalto (Héroe de la aldea).
- **Lo que la baja:** pegar, matar, robar del almacén, romper camas o puestos de trabajo, matar al gólem.
- **Con mala reputación:** los aldeanos se esconden de ti y no te comercian (ya pasa con el gólem en Minecraft; aquí también cierran sus puertas). Los piglins te atacan aunque lleves oro.
- **Con muy buena reputación:** descuentos, los aldeanos te saludan y te regalan cosas (como el Héroe de la aldea, pero más gradual).
- **Ver no es reconocer:** con la visión realista, de noche un aldeano no sabe si eres tú o un zombi hasta que te acercas. Encaja con que se encierren al anochecer.

## 9. Relación con Wildlife y Nightfall

**Con Wildlife:**
- Los animales de granja de una aldea (ovejas, vacas, cerdos, gallinas) son de Wildlife y siguen su IA. El pastor o el granjero solo actúan sobre ellos desde fuera: guían, encierran, esquilan, recogen huevos. No hace falta tocar su cerebro.
- Los depredadores de Wildlife (lobos, zorros) atacan el ganado de la aldea, como ya está decidido. Los aldeanos lo notan y bajan las existencias de comida.
- Los hoglins son presa de los piglins: ellos cazan, el hoglin huye o se defiende con su propia IA de Wildlife.
- Si Wildlife no está instalado, los animales usan la IA de Minecraft y los aldeanos hacen lo mismo con ellos.

**Con Nightfall:**
- Zombis, illagers y piglins zombificados son las amenazas principales. Ya están decididos como presa y depredador en [hostiles.md](hostiles.md).
- El gólem de hierro es de Nightfall, pero los aldeanos lo invocan (Folk) y él protege la aldea (Nightfall). Hace falta que la comunidad de la aldea sea visible para Nightfall: el gólem defiende "su" comunidad.
- Los asaltos siguen siendo los de Minecraft, con los illagers de Nightfall. Folk decide qué hacen los aldeanos durante el asalto.

**Cada mod funciona sin los otros.** Solo la API es obligatoria. Lo que conecta mods (el gólem que protege la comunidad, el pastor que guía ovejas) se hace con piezas de la API, para que funcione con cualquier combinación.

## 10. Lo que necesita la API

Piezas nuevas en Quickening API (LGPL, reutilizables por otros mods de pueblos):

1. **Comunidades:** registro guardado en el mundo con miembros, lugares, existencias, reputación, jerarquía y alerta (apartado 2). Con eventos para que otros mods se enteren (alguien se une, se pierde un lugar, sube o baja la reputación).
2. **Lugares de la comunidad:** reutilizar los puntos de interés de Minecraft (camas, bloques de trabajo, campana) y permitir que una comunidad reclame otros (los cofres del bastión).
3. **Existencias:** números por categoría, con producción y consumo, y puesta al día con el tiempo transcurrido.
4. **Reputación compartida:** opinión por individuo y por comunidad, con rumores que se contagian al socializar. Basada en los rumores de Minecraft para no romper lo que ya existe (descuentos, gólem).
5. **Oficios y roles:** un rol por miembro (granjero, bruto…), definido en JSON: qué produce, qué necesita, qué lugar usa y qué acciones tiene.
6. **Necesidades nuevas:** trabajo (aldeanos) y codicia (piglins). La de colección del enderman (de [hostiles.md](hostiles.md)) es parecida; se puede hacer una sola necesidad genérica de "conseguir X".
7. **Comercio:** un puente entre las existencias y la pantalla de comercio de Minecraft (bloquear ofertas sin existencias, ajustar precios).
8. **Acciones sobre otros mobs:** guiar, encerrar, esquilar o recoger de un animal sin tocar su IA. Sirve para el pastor y, más adelante, para los perros pastores que ya se apuntaron como idea.
9. **Puertas y casas:** abrir y cerrar puertas, refugiarse en casa (ya hay parte en las rutas nuevas: puertas y trampillas).
10. **Rencor colectivo:** el rencor de [hostiles.md](hostiles.md) (pieza 10) extendido a toda una comunidad.

La mayoría de estas piezas sirven también a los illagers si pasan a Folk.

## 11. Rendimiento

- **La comunidad no piensa,** solo guarda datos. Coste casi cero por aldea.
- **Existencias como números,** sin inventarios ni objetos en el suelo.
- **Producción con el tiempo transcurrido,** sin simular aldeas lejanas.
- **Nivel de detalle** (ya existe): los aldeanos que nadie mira piensan menos.
- **Rumores:** solo se pasan al socializar, no cada tick.
- **Objetivo:** una aldea grande (30 aldeanos) cerca del jugador no debería costar más que en Minecraft, que ya tiene un cerebro caro para los aldeanos. Se mide como en la 0.9.1.

## 12. Mobs relacionados de otros mods

Reparto decidido por el autor el 4 de diciembre:

- **Aldeano zombi: Folk.** Es un aldeano convertido. Folk lleva su IA entera (como no muerto: ansia, horda, sombra al amanecer, igual que el zombi de Nightfall) y su curación. Recuerda vagamente su aldea y su oficio: al curarlo vuelve a su comunidad con descuento, como en Minecraft.
- **Vex: Folk,** con los illagers. Lo invoca el invocador y obedece al clan.
- **Bruja y allay: Nightfall.** El allay sigue pudiendo ser prisionero en los puestos del clan; Folk solo lo trata como "prisionero", sin tocar su IA.
- **Gato y llamas: Wildlife.** Folk solo se relaciona con ellos desde fuera: el gato vive en la aldea y el vendedor guía sus llamas, como el pastor con las ovejas (apartado 10, pieza 8).

## 13. Decisiones

Tomadas por el autor el 4 de diciembre:

1. **Los illagers pasan a Folk** (saqueador, vindicador, invocador, devastador e ilusionista). Se les da el clan descrito en [alcance.md](alcance.md): el invocador manda, los vindicadores son guardias, los saqueadores exploran y cazan, la mansión es la sede, los puestos son bases con prisioneros y las patrullas vuelven a casa con lo que consiguen. Usan la misma comunidad que aldeanos y piglins. Si Folk no está instalado, los illagers y los asaltos siguen con la IA de Minecraft.
2. **Existencias reales en el comercio.** Es un rework completo del comercio de Minecraft, no un ajuste encima.
3. **Almacén visible:** sí, más adelante, dentro de un rework completo de las aldeas.
4. **El carnicero sacrifica animales de granja que sobran,** para las existencias del comercio y para alimentar al pueblo.
5. **Costumbres por bioma:** sí, también en el rework completo de las aldeas.
6. **Comercio entre aldeas** a través del vendedor ambulante: sí.

Y también:

7. **Reparto de los mobs del apartado 12:** decidido (ver apartado 12).

## 14. Orden de trabajo propuesto

Cuando lleguen Wildlife y Nightfall a su punto:

1. **API:** comunidades, lugares, existencias, reputación y roles.
2. **Aldeanos:** necesidades, oficios con producción, defensa y familia. Sin cambiar todavía el comercio.
3. **Comercio** con existencias reales.
4. **Vendedor ambulante.**
5. **Piglins y piglins brutos.**
6. **Illagers:** clan, mansión, puestos, patrullas y asaltos.

Antes de programar se confirma con el registro de entidades y los oficios de Minecraft 26.3, por si alguna versión reciente añadió o quitó algo.
