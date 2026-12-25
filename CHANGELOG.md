# Cambios de Quickening (antes Ecotone)

## 0.41.0 (en desarrollo)

Versión aún sin publicar: las pruebas salen como 0.41.0-alpha.1, alpha.2... Hacen falta los tres .jar de la misma prueba y GeckoLib 5.5.7 o superior.

**Quickening: Wildlife**
- Un golpe hace huir al momento al caballo, burro, mula, llama y camello que estaba comiendo: ya no se quedan clavados terminando el bocado ni se encabritan un segundo antes de salir corriendo. La forma de comer de Minecraft, que los dejaba quietos hasta 2,5 s, ya no se usa en los que controla Quickening (pastan con la de Wildlife).
- Tumbado, un susto lo levanta de un salto (unas tres veces más rápido que al levantarse tranquilo y sin tropiezos de las crías) en vez de esperar al levantarse lento.
- Tampoco se quedan clavados por un golpe el camello sentado (se pone de pie al momento en vez de tardar 2,5 s sin poder andar, y arranca algo más rápido), el panda sentado, comiendo, panza arriba o rodando, ni el zorro dormido.
- Llamas que escupen como las de verdad. A una persona casi nunca a la primera: el primer golpe la asusta y se aparta con las orejas pegadas atrás; si la vuelven a molestar (otro golpe, o pegados a ella) avisa: se para encarada, sube la nariz, resopla. Si aun así insisten, escupe una vez y después pone "mal sabor de boca" un rato (labio colgando, orejas medio atrás). Las crías no escupen a nadie. Con un lobo o un zorro hace de guardiana: grito de alarma, va hacia él, le escupe y le da coces si se acerca; solo una por rebaño, las demás se apartan. Y de vez en cuando, pastando pegadas, la más dominante echa a otra con un aviso o un escupitajo que no le hace daño ni asusta al rebaño. Nueva opción `llamas.spit_at_people` (desactivada, solo avisan).
- Los animales ya no hacen por su cuenta lo que Minecraft les mandaba fuera de su IA; ahora lo decide su comportamiento de Wildlife:
  - el ajolote golpeado ya no se queda haciéndose el muerto para siempre, y cuando se hace el muerto por su cuenta se le ve tumbado y se levanta al acabar;
  - el zorro dormido ya no se despierta solo con una tormenta (sí si le asustan), no se come al rato lo que lleva en la boca y ya no recoge objetos del suelo;
  - el panda preocupado ya no se sienta solo con tormenta (antes, en pantalla, se le veía sentado mientras andaba), no se pone a comer al azar lo que tiene y ya no recoge objetos; el delfín tampoco;
  - el armadillo ya no se enrolla solo con cada golpe;
  - el gato y el ocelote ya no se ponen de pie mientras acechan;
  - caballos, burros, mulas y camellos no se paran a comer al azar, y caballos, burros y mulas no se encabritan con un golpe;
  - mientras duermen, se esconden, se hacen el muerto o acechan, no hacen sus ruidos.
- El pez globo se vuelve a hinchar de verdad cada vez: a partir de la segunda se deshinchaba al momento.
- La cabra que embiste contra piedra, troncos, minerales o hielo compacto puede perder un cuerno, como en Minecraft (con Quickening ya no los soltaba).
- Cada animal es distinto. Unos corren más, aguantan más carrera, tienen más vida o pegan más fuerte que otros de su especie, y sus crías se les parecen. Un caballo salvaje arranca entre 11 y 15 bloques/s (antes todos a 13). Cruzando siempre a los mejores, las crías pueden pasar de lo natural hasta un límite, y cada mejora cuesta más que la anterior. Se puede apagar o ajustar en la configuración de Quickening API (`individuals`).
- Los caballos, burros, mulas y llamas que ya había en un mundo conservan sus diferencias: el más rápido sigue siendo el más rápido. La variación propia de Minecraft ya no se suma a la de Quickening.
- Razas de vaca: angus, hereford, holstein, jersey y charolais. Cada zona del mundo tiene la suya, según el bioma, y cada una da más o menos leche, tiene más o menos vida o es más grande o más pequeña. Las crías son mitad de cada padre. Las vacas que ya había en un mundo reciben raza y sexo y conservan sus genes.
- Toros y vacas. Los toros son más grandes, tienen más vida y son más valientes. Para criar hacen falta un toro y una vaca.
- Vacas nuevas, hechas desde cero: cuerpo, cabeza y hocico con las proporciones de una vaca de verdad, cuello propio, ojos a los lados y mandíbula que se mueve. Cada una tiene sus propias manchas y sus propios cuernos, que no cambian nunca. El color (negro, marrón, rojo, café claro, crema, gris o rojo claro), el dibujo (manchas, cara blanca o liso) y si tiene cuernos salen de sus genes, así que las crías se parecen a sus padres.
- Los toros se distinguen a simple vista: más pecho, más cuello, morrillo y sin ubre; cuánto, según su raza.
- Los terneros crecen poco a poco, con las mismas manchas que tendrán de mayores, en vez de cambiar de golpe al hacerse adultos.
- Las champiñacas llevan las setas en relieve, distintas en cada una. Sus crías también, más pequeñas.
- Animaciones nuevas para todas ellas: andar, trotar, galopar, pastar, beber, rumiar, tumbarse, dormirse con la cabeza en el costado, despertar y levantarse.
- Cola de vaca de cinco tramos: el animal mueve la base y el resto cae por su peso, choca con las patas, la grupa y el suelo, y al espantar moscas da un latigazo sobre el lomo.
- La vaca y la champiñaca dan un respingo con los golpes y se sacuden al salir del agua, y ya no levantan la cabeza de golpe al dejar de pastar o de beber.
- Los cascos de la vaca y la champiñaca siguen el suelo que tienen debajo aunque el cuerpo se incline, y en llano ya no lo atraviesan ni al trotar ni al frenar. En losas, escaleras y bloques se hunden mucho menos y por menos tiempo, y las rodillas tiemblan bastante menos.
- Dibujar muchas vacas juntas cuesta menos: comparten textura, se ahorran las caras que nadie ve y la física de la cola se calcula en otro hilo. Las animaciones de todos los animales cuestan algo menos.
- La caja de choque de la vaca y la champiñaca está en sus patas delanteras y la grupa las sigue como un remolque: el cuerpo ya no atraviesa las paredes al girar o doblar una esquina. La grupa tiene su propia caja: se la puede golpear, ordeñar o dar de comer, y no deja construir dentro. Los jugadores no pueden atravesar a estos animales.
- En cuestas, losas, escaleras y bloques, la vaca y la champiñaca inclinan el torso y apoyan las patas rectas. Quietas, ya no se balancean.
- A los terneros les cuesta subir. Ante un bloque se paran, se agachan y miden el salto; a veces se quedan cortos y lo vuelven a intentar, y una vez arriba patean con las patas traseras hasta subir la grupa. En medio bloque solo van más despacio, y antes de bajar un bloque dudan. Todo mejora poco a poco hasta que son adultos, y con un susto lo hacen más deprisa.
- La vaca y la champiñaca buscan una postura cómoda. Si se quedan con una pata colgando, a horcajadas de un escalón, en una cuesta fuerte o con el cuello torcido por una pared, se giran o dan unos pasos hasta un sitio mejor. Antes de tumbarse eligen dónde, y al pasear o pastar prefieren los sitios cómodos.
- Un ternero ya no se queda parado a medias de un bloque, con las patas traseras encogidas y la grupa dentro de la piedra: acaba de subirlo o de bajarlo. Para bajar se asoma, tantea el borde con una mano, da un saltito y cae sobre las patas de delante, con animación propia; huyendo salta sin pensárselo. Al subir, las patas ya no asoman por encima del lomo ni se meten en la piedra. Con un bloque justo detrás, aparta el cuerpo y apoya las cuatro patas.
- La oveja, el cerdo, la cabra, el caballo, el burro, la mula, la llama y el camello también dan el respingo con los golpes y se sacuden al salir del agua: antes la animación se cortaba antes de empezar.
- Las vacas ya no dan leche sin parar: tras ordeñar a una hay que esperar medio día de juego, más o menos según su raza y sus genes. Los toros no dan. Nueva opción `cows.infinite_milk` para volver a la leche de Minecraft.
- La carne de una vaca depende de su tamaño: una mediana da una vez y media la de Minecraft, y las grandes más. El cuero no cambia.
- Moverse da hambre: cuanto más rápido va un animal, más energía gasta. Antes un caballo quieto y uno al galope gastaban lo mismo.

**Quickening API**
- Nuevo valor `young_climb` en `locomotion`: lo que le cuesta a una cría subir y bajar escalones y bloques.
- `Posture`: cada mod puede decir qué posturas son cómodas para una especie, y el animal las busca cuando se queda en un sitio (`ActionBehavior.settles`).
- Las crías heredan la personalidad de sus padres (valentía, sociabilidad, curiosidad...), con algo de variación. Antes les tocaba una al azar.
- Un animal que se transforma en otro conserva su personalidad.
- Genes por individuo: una especie puede declarar en su JSON qué características varían entre sus animales y cuánto (bloque `stats`, en `docs/json-stats.md`). Cada animal nace con las suyas, se guardan con él y sus crías las heredan. El motor las guarda y las hereda; aplicarlas es cosa de cada mod (`Individuals.factor`). Las especies sin `stats` no cambian.
- Razas: cualquier datapack puede añadir razas a una especie (`docs/json-razas.md`), con su bioma, sus características y sus genes de aspecto. Cada animal guarda sus razas en porcentaje.
- Machos y hembras: una especie puede declarar en su JSON en qué se diferencian (bloque `sexes`). Las que no lo hacen siguen como estaban.
- Los genes admiten leche (`milk`) y una variación distinta hacia abajo (`low`).
- Configuración nueva, `individuals`: activar las diferencias, su intensidad, si criando se puede pasar de lo natural, las razas, los sexos y si hacen falta macho y hembra para criar.
- `/quickening inspect` enseña los genes, las razas y el sexo.
- Apagar lo que Minecraft hace por su cuenta fuera de su IA: una especie puede decir en su JSON (`vanilla_off`, en `docs/json-vanilla-off.md`) que no se ponga a comer al azar, no se encabrite con los golpes, no coja objetos o no haga ruidos, siempre o solo durante ciertas acciones. Otros mods pueden añadir los de sus criaturas (`VanillaSwitches`). Lo que no se declara sigue como en Minecraft.
- Las memorias que Minecraft pone a una criatura por un golpe vuelven a caducar. Antes se quedaban para siempre en las que controla Quickening.
- Los potros ya no calculan a cada momento una ruta hacia su madre que nadie usaba.

## 0.40.0 (23 de diciembre de 2026)

Hacen falta los tres .jar de esta versión y GeckoLib 5.5.7 o superior. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior.

**Quickening: Wildlife**
- Colas con física: cuelgan por su peso, se quedan atrás y ondean al correr, se van de lado en los giros y se mecen al arrancar y al frenar, con límites en cada articulación para que no atraviesen el cuerpo ni las patas. El animal solo controla la base, como uno de verdad: la levanta en alerta o a la carrera, la aprieta con miedo y da el latigazo para espantar moscas. Quieta no tiembla y se para con /tick freeze. Vaca, champiñaca, oveja, cerdo, cabra, caballo, burro, mula, llamas y camello, crías incluidas.
- Patas de dos piezas: sin el cubo de la rodilla. Al doblarse queda una junta pequeña.
- Huida a la carrera mucho más rápida: a pie no se alcanza a un caballo que huye. Caballo unos 13 bloques/s al arrancar y 10 sostenidos; camello 10; llama, mula y burro 8-9; cabra 8; vaca, champiñaca y oveja 7; cerdo algo menos que un jugador corriendo. Las crías, un 15 % menos. La carrera dura de 12 a 40 s según la especie; luego trotan y recuperan el aguante descansando. Andar, pastar y pasear no cambian. Cada animal guarda su aguante.

## 0.39.0 (23 de diciembre de 2026)

Hacen falta los tres .jar de esta versión y GeckoLib 5.5.7 o superior. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior.

**Quickening: Wildlife**
- Boca separada, rediseñada, en caballo, burro, mula, llamas y cabra (crías incluidas): se abre poco (10-15° como mucho) y por dentro es oscura, sin lengua a la vista. Los caballos mueven los labios al arrancar hierba, mastican y entreabren la boca al relinchar. Las llamas rumian de lado y abren la boca al escupir. La cabra solo mueve la mandíbula de lado al rumiar y la entreabre al balar. El camello sigue igual. El bocado dura lo mismo.
- Vaca, champiñaca, oveja y cerdo siguen sin boca separada y mastican con un leve movimiento de cabeza. El cerdo mueve el morro y olfatea al hozar.
- El cuello gira desde la cruz, donde se une a la columna sobre los hombros, y no desde un punto bajo en el pecho: caballo, burro, mula, llamas y camello (crías incluidas). Vaca y cerdo giran la cabeza desde la altura del lomo. En reposo se ven igual; los caballos bajan un poco menos la cabeza al mirar abajo para que no entre en el pecho.

## 0.38.0 (13 de diciembre de 2026)

Hacen falta los tres .jar de esta versión y GeckoLib 5.5.7 o superior. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior.

**Quickening: Nightfall** (etapa 8: gólems, ghast feliz y allay)
- Gólem de hierro: el de una aldea protege a los aldeanos de su zona (32 bloques alrededor de donde apareció); el que construye un jugador protege a quien lo construyó y le acompaña mientras esté cerca. Caza a los monstruos (menos a los creepers), se revuelve contra quien le pega o hace daño a lo que protege durante 30 s y regala amapolas a los aldeanos y a los gólems de cobre. El que construye un jugador sigue sin atacar nunca a los jugadores.
- Gólem de nieve: tira bolas de nieve a los monstruos como siempre, acompaña a quien lo construyó y le defiende. No se revuelve contra quien le pega.
- Gólem de cobre: ordena cofres como en Minecraft y huye de zombis e illagers que se le acercan.
- Ghast feliz: el adulto salvaje flota por su cuenta. La cría, el que lleva arnés, el atado, el montado y el que sigue a quien lleva bolas de nieve funcionan igual que en Minecraft (montarlo, el arnés y criarlo no cambian).
- Allay: pasa de Wildlife a Nightfall. Sin objeto vaga, descansa y duerme; con un objeto en la mano recoge los iguales y se los lleva al jugador o al bloque musical, como en Minecraft.
- Ghast: al perseguir y al perder a la presa se queda alto (al menos 8 bloques por encima de ella y unos 12 sobre el suelo).

**Quickening: Wildlife**
- El allay ya no es de Wildlife (lo controla Nightfall). Si no usas Nightfall, el allay vuelve a la IA de Minecraft.

**Quickening API**
- Proteger una zona o a alguien (`Guard`): un punto y un radio, o una entidad a la que acompaña; quien hace daño allí a lo que protege se gana su rencor. Acciones `quickening:guard_return` y `quickening:patrol` y la entrada `quickening:guard_far` para los JSON.
- Dejar hacer a Minecraft (`VanillaRoutine`): mientras dura la acción manda la IA de Minecraft entera, sin objetivo puesto por Quickening.
- El rencor puede no despertarse al pegarle (`provokable`) y respeta a quien el mob no puede atacar (el gólem construido por un jugador).
- `Combat.Standoff` puede acercarse por encima de la presa (`hover`).
- Interruptores nuevos en la configuración: gólem de hierro, de nieve y de cobre, ghast feliz y allay.

## 0.37.0 (12 de diciembre de 2026)

Hacen falta los tres .jar de esta versión y GeckoLib 5.5.7 o superior. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior.

**Quickening: Nightfall** (etapa 7: Nether y End)
- Piglin zombificado: neutral. Si le pegas, se enfadan contigo todos los de alrededor (32 bloques) durante 40 segundos y te persiguen aunque te escondas; luego vuelven a vagar.
- Zoglin: ataca a todo lo que se mueve (menos a otros zoglins y a los creepers) y lo lanza por los aires. No teme a nada.
- Ghast: flota despacio y, cuando ve a un jugador a tiro (64 bloques), escupe bolas de fuego (aviso y boca abierta, como siempre). Entre disparos guarda la distancia y se aleja si te le acercas mucho.
- Blaze: pelea como en Minecraft (ráfagas de tres bolas de fuego, sube a tu altura), pero decide cuándo, contra quién y cuándo buscarte. Si le pegas, avisa a los blazes cercanos.
- Esqueleto wither: cuerpo a cuerpo con su espada que marchita. Caza jugadores, piglins y gólems; no se quema con el sol y teme a los lobos solo si va solo.
- Endermite: muerde a los jugadores y huye de los endermen, que lo cazan.
- Shulker: se asoma de vez en cuando; con un jugador a tiro abre el caparazón y dispara balas que hacen levitar, y lo cierra al acabar. Si le pegas, avisa a los shulkers cercanos. Teletransportarse herido sigue siendo de Minecraft.
- Enderman: su rencor pasa a ser el de la API (igual que antes).

**Quickening API**
- Rencor (`Grudge`): recordar a quien le provoca durante un tiempo propio de cada especie y, si la especie lo pide, contárselo a los suyos de alrededor. Pegar o lanzar un proyectil cuenta solo; otros mods pueden añadir provocaciones.
- Flotar como el ghast (`Movement.FLOAT`).
- Habilidad con carga guardando la distancia (`Combat.Standoff`): el guardián y el ghast.
- Bolas de fuego del ghast y balas del shulker como habilidades con carga (`Combat.GHAST_FIREBALL`, `Combat.SHULKER_BULLET`).
- `VanillaBrain` también sirve para mobs con órdenes de Minecraft (el blaze), no solo con cerebro.

## 0.36.0 (12 de diciembre de 2026)

Hacen falta los tres .jar de esta versión y GeckoLib 5.5.7 o superior. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior.

**Quickening: Nightfall** (etapa 6: guardián, breeze y creaking)
- Guardián: territorial. Defiende la zona donde apareció (más grande dentro de un monumento) y vuelve a ella si se aleja. Ataca con su rayo de siempre, que se ve cargar 4 segundos y se cancela si la presa se esconde o se aleja; entre rayo y rayo guarda la distancia y, si te acercas mucho, se aparta. Caza calamares y ajolotes como en Minecraft. El guardián anciano no cambia (irá a Quickening: Bosses).
- Breeze: pelea como en Minecraft (saltos largos, cargas de viento, se desliza y devuelve los proyectiles), pero Quickening decide cuándo pelea, contra quién, cuándo busca a quien ha perdido y cuándo vaga o curiosea un ruido.
- Creaking: sus reglas siguen tal cual: se queda quieto mientras un jugador le mira, se despierta si le miran de cerca, no se aleja de su corazón y muere si el corazón deja de protegerle. Quickening solo decide adónde va: vaga despacio cerca del corazón, persigue a quien le ha despertado y le busca si le pierde. Solo golpea si puede moverse.

**Quickening API**
- Necesidades solo para quien las declara (`NeedType.optIn`): la colección (`quickening:collection`) ya no sube en ninguna especie que no la nombre en `need_rates`, así que los mods de animales no tienen que apagarla. Las criaturas guardadas con la de antes la ponen a 0 solas.
- Pelear como en Minecraft dentro del sistema (`VanillaBrain`): mientras dura la acción, el cerebro de Minecraft del mob vuelve a mandar contra el objetivo que elige Quickening.
- Mobs que siguen usando los sentidos de su cerebro de Minecraft para reglas propias (`QuickeningControl.keepSensors`, el creaking).
- El rayo del guardián como habilidad con carga (`Combat.GUARDIAN_BEAM`).

## 0.35.0 (12 de diciembre de 2026)

Hacen falta los tres .jar de esta versión y GeckoLib 5.5.7 o superior. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior.

**Quickening: Wildlife** (correcciones tras probar la 0.33.0)
- Bocas: solo el camello conserva la mandíbula que se abre. En los demás la boca abierta quedaba rara y se quitó: mastican y rumian con un leve cabeceo, y el bocado dura lo mismo.
- El susto se guarda con el animal (quién le pegó y cuánto le queda de huida, nervios y rencor). Ya no lo olvida al salir y volver al mundo ni al descargarse el chunk, y con `/tick freeze` los plazos no corren.
- Apoyo de los animales grandes (vaca, champiñaca, caballo, burro, mula, llamas y camello): si se queda quieto apoyado solo en la esquina de un bloque, se baja en vez de quedarse en el aire, y si tiene las patas de atrás (o de delante) sobre el vacío, avanza (o retrocede) hasta tener suelo. El cuerpo se inclina como mucho 18° para seguir el terreno. Opción `body.support_fix` (activada).

## 0.34.0 (12 de diciembre de 2026)

Hacen falta los tres .jar de esta versión y GeckoLib 5.5.7 o superior. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior.

**Quickening: Nightfall** (etapa 4: enderman, bruja, slime, cubo de magma y phantom)
- Enderman: pacífico mientras no le mires a los ojos ni le hagas daño (también con flechas: las esquiva pero se acuerda de quién las tiró). Entonces te guarda rencor 2 minutos aunque te pierda de vista, se teletransporta a tu lado si estás lejos o no llega andando y, si le miras de cerca, salta a otro sitio. Coge bloques y los lleva lejos por ganas de coleccionar (con `mobGriefing`). Caza endermites. Lo de Minecraft sigue: esquiva proyectiles, el agua le hace daño y de día a cielo abierto se va.
- Bruja: vive cerca de donde apareció y vuelve si se aleja. Lanza pociones desde una distancia cómoda (lentitud de lejos, veneno, daño, debilidad de cerca), se aparta si te acercas, bebe curación, velocidad o resistencia al fuego cuando le hace falta y malherida se retira.
- Slime y cubo de magma: hambre de verdad. Saltan hacia la presa (más a menudo al atacar) y también se comen pollos y conejos (el slime). Los pequeños siguen a los grandes de su especie y huyen de las ranas.
- Phantom: da vueltas muy por encima de la presa y se lanza en picado cada pocos segundos; tras el golpe vuelve a subir. Al lanzarse avisa a los suyos y cazan en grupo. No se atreve a bajar con un gato cerca y huye de él.

**Quickening API**
- Movimientos propios (`Movement.Steer`): saltar como el slime (`Movement.HOP`) y planear como el phantom (`Movement.GLIDE`); otros mods pueden registrar los suyos.
- Teletransporte (`Teleport`): a un punto, cerca de alguien, lejos de algo o al azar, y `Teleport.Blink`, que acorta camino teletransportándose cuando el objetivo está lejos o no hay camino.
- Colección de bloques: necesidad nueva `quickening:collection` y comportamiento `quickening:collect` (coger un bloque y dejarlo lejos; respeta `mobGriefing`).
- Lanzar con el ataque propio del mob (`Combat.Shooter.THROW`, las pociones de la bruja) como habilidad con carga.


## 0.33.0 (12 de diciembre de 2026)

Hacen falta los tres .jar de esta versión y GeckoLib 5.5.7 o superior. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior.

**Quickening: Wildlife** (correcciones tras la tanda 1)
- Rodillas: las patas de todos los animales animados (vaca, champiñaca, oveja, cerdo, cabra, caballo, burro, mula, llamas y camello, crías incluidas) tienen dos tramos. El carpo de delante lleva el pie hacia atrás y el corvejón de atrás apunta hacia atrás. Las usan el paso, el trote, el galope, tumbarse, levantarse, encabritarse y el respingo. En terreno irregular el pie se queda en el suelo y se dobla la rodilla, sin meter la pata en el cuerpo. El camello sentado las pliega debajo.
- Boca: mandíbula con lengua y paladar. Al pastar abre, arranca la hierba de un tirón y la mastica unos segundos antes del siguiente bocado (el bocado dura lo que la animación). Bebe a lengüetazos, rumia de lado tumbado o quieto (vaca, oveja, cabra, llama y camello), el cerdo hoza con la boca y todos la abren al mugir, balar o relinchar. Con la boca cerrada se ven igual que antes.
- Susto tras un golpe: huye mucho más lejos (de 15 a más de 30 bloques según la especie), pasa de 30 a 60 segundos nervioso mirando atrás de vez en cuando, recuerda unos minutos a quien le pegó y vuelve a huir si se le acerca. La manada se contagia. Las presas se asustan más; bueyes, cabras y llamas a veces plantan cara.
- Encarar y recular mirando a la amenaza ya es raro: solo una madre con su cría, un animal acorralado o uno con defensas (cabra, llama, buey) ante algo pequeño y lento. Si no, se da la vuelta y huye, o se aleja andando. Vigilar y mirar atrás, solo a ratos.

## 0.32.0 (12 de diciembre de 2026)

Hacen falta los tres .jar de esta versión y GeckoLib 5.5.7 o superior. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior.

**Quickening: Nightfall** (etapa 3: creeper y arañas)
- Creeper: lo mueve la curiosidad por los jugadores. Se acerca por la espalda y se queda quieto mientras le miras. Solo se hincha cuando está al lado y se desinfla si te alejas o le pierdes de vista. Huye de gatos y ocelotes. Cargado por un rayo es más atrevido: no se para aunque le mires, se hincha desde un poco más lejos y no huye de los gatos.
- Araña: hambre de verdad. Caza pollos, conejos, ranas, loros (y al jugador y al gólem) de noche o a oscuras, y salta sobre la presa. Teje telarañas de noche en rincones oscuros y cerrados (con `mobGriefing`): lo que cae en una la avisa y va a por ello. Las telarañas que nadie usa se deshacen a los 5 minutos. Espera emboscada en sitios oscuros y altos si tiene poca hambre, sigue el rastro de sangre, de día busca sombra y huye de los armadillos. Malherida se retira.
- Araña de cueva: igual, pero muerde, envenena y se aparta.
- Jinete de araña: la araña caza y el esqueleto pelea desde encima.

**Quickening API**
- Entradas nuevas: `looked_at` (un jugador me mira) y `target_visibility` (lo visible que es el objetivo: luz, visión nocturna de la especie, agacharse, moverse, invisibilidad y cabezas).
- La vista de todas las criaturas tiene en cuenta lo visible que es cada cosa (antes solo su silueta y la distancia).
- Feromona `quickening:blood`: quien recibe daño deja sangre, y sigue goteando unos segundos (no los no muertos ni los gólems).
- Comportamientos nuevos: `quickening:stalk` (acercarse por la espalda y pararse si te miran), `quickening:ambush` (esperar escondido en un sitio oscuro y alto y saltar), `quickening:follow_scent` (seguir la sangre) y `quickening:shelter` (sombra de día, para quien no se quema).
- Combate: el ataque cuerpo a cuerpo puede saltar, golpear y apartarse, y saciar el hambre al morder o matar; habilidad con carga (`Combat.Charged`: preparar, cancelar si el objetivo se aleja, descanso).


## 0.31.0 (11 de diciembre de 2026)

Hacen falta los tres .jar de esta versión y GeckoLib 5.5.7 o superior. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior. Wildlife ya no controla el husk: si se usa Nightfall, Wildlife tiene que ser de esta versión o más nueva.

**Quickening: Nightfall** (primeros enemigos)
- Husk: se muda desde Wildlife y se rehace con la visión y las rutas nuevas. Ansia, ruidos, luces, gemido y horda, rompe puertas en Difícil (si `mobGriefing` está activado) y rodea el agua.
- Zombi: como el husk, pero el sol le quema y busca sombra (bajo techo o en el agua). Con casco no le importa. Prefiere a los aldeanos (los convierte en Normal y Difícil), luego a los humanos y por último a los animales. Los bebés son más impulsivos.
- Ahogado: espera en el agua y de noche sale a la orilla; de día vuelve al agua. Con tridente lo lanza desde lejos y guarda la distancia. Oye a los jugadores que nadan o reman encima y va a mirar. Caza ajolotes.
- Esqueleto, stray, bogged y parched: combate a distancia de verdad. Guardan una distancia cómoda, se mueven de lado, buscan un sitio con línea de tiro (mejor si es alto o tiene algo detrás), retroceden si te acercas, no se amontonan y se alejan de los lobos. Sin arco pelean cuerpo a cuerpo. El stray y el bogged siguen tirando sus flechas especiales.
- Todos: si pierden de vista a su presa van al último sitio donde la notaron y buscan alrededor. Huyen del gólem de hierro si van solos y de quien les cura con pociones.

**Quickening API**
- Un interruptor por enemigo en la configuración (`hostiles` en `quickening_api-synced.toml` o en el menú Mods), más una lista para los de otros mods. Apagado, ese enemigo vuelve a la IA de Minecraft, también con el juego en marcha.
- Comportamientos nuevos para mods de monstruos: `quickening:melee`, `quickening:ranged` (arco o tridente), `quickening:seek_shade` y `quickening:search`.
- Entradas nuevas: `difficulty`, `moon_phase`, `light_level`, `dimension`, `daylight_burns`, `sun_exposed`, `on_fire`, `in_water`, `holding_ranged`, `target_in_water`, `lost` y `not`.
- La navegación de Minecraft (la que usan los ahogados y otros que no van por las rutas de Quickening) ya no recalcula la ruta en cada pensamiento: espera unos ticks como el ataque de Minecraft, y más si no había camino.
- Arreglado un fallo al cargar las especies que dependía del orden en que se cargaban dos clases.

**Quickening: Wildlife**
- Sale el husk (ahora en Nightfall), con su parte de `Hostiles.java` y la etiqueta `horde`.


## 0.30.0 (11 de diciembre de 2026)

Hacen falta los tres .jar de esta versión y GeckoLib 5.5.7 o superior. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior.

**Quickening: Wildlife**
- Modelos y animaciones nuevos (adultos y crías) para la champiñaca, la cabra, el caballo, el burro, la mula, la llama, la llama ambulante y el camello, con la misma capa procedural que la vaca: mirada, ojos, giros a pasos, terreno, recular, respiración, sobresaltos y crías torpes.
- Colas 3D con inercia en todos los animales animados: espantan moscas y siguen el ánimo. Las vacas, ovejas, cerdos y cabras las estrenan.
- Caballos: pelajes, marcas, silla, armadura teñida, crin con inercia, comer y encabritarse. Burro y mula: silla y cofres.
- Llamas: alfombra, adornos de la ambulante y cofres. Cabras: cuernos que se pierden y embestida. Camellos: silla, sentarse y embestida.
- No se puede montar caballos, burros, mulas, llamas, camellos, cerdos, striders ni nautilos (opción `riding.no_riding`, activada por defecto).
- Pantalla de configuración en el menú Mods.


## 0.29.3 (7 de diciembre de 2026)

Hacen falta los tres .jar de esta versión y GeckoLib 5.5.7 o superior. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior. Solo cambia un enlace del menú Mods.

**Todos los mods**
- El repositorio pasa a llamarse `TheYisusQ/quickening`; el enlace a las incidencias apunta ahí.

## 0.29.2 (7 de diciembre de 2026)

Hacen falta los tres .jar de esta versión y GeckoLib 5.5.7 o superior. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior. Solo cambian datos del menú Mods; el comportamiento es el mismo.

**Todos los mods**
- Autor: TheYisusQ.
- Enlace a las incidencias del repositorio.
- El icono usa `iconFile` (NeoForge avisaba de que `logoFile` está obsoleto).

## 0.29.1 (7 de diciembre de 2026)

Hacen falta los tres .jar de esta versión y GeckoLib 5.5.7 o superior. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior. Preparación para publicar en CurseForge; el comportamiento no cambia.

**Quickening API**
- `/quickening setneed` y `/quickening goto` solo existen en desarrollo (`runClient`/`runServer`, con `-Dquickening.debug.commands=true`). En las versiones publicadas quedan `inspect` y `paths`, para operadores.
- Los mensajes de los comandos y del registro están en inglés.

**Todos los mods**
- Descripción en inglés en el menú Mods del juego, icono propio (provisional) y enlace a su página de CurseForge.
- Wildlife y Nightfall llevan `LICENSE-EXCEPTION.txt`: un permiso adicional de la GPL para combinarlos con Minecraft, NeoForge y otros mods.

## 0.29.0 (7 de diciembre de 2026)

Hacen falta los tres .jar de esta versión y GeckoLib 5.5.7 o superior. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior.

**Quickening: Wildlife**
- **Ovejas y cerdos animados**, adultos y crías, con todo lo que tenía la vaca: orejas, párpados y pupilas propios, mirar sin girar el cuerpo, parpadeo, girar a pasos, terreno y escalones, inclinación, respiración, golpe, tumbarse y dormir, alerta, sobresalto y sacudida al salir del agua. Las crías son torpes como las de la vaca.
- **Oveja:** la lana sigue a la cabeza, al cuerpo y a las patas. Sale del color de la oveja (también con `jeb_`), desaparece al esquilarla y deja ver la subcapa teñida. Al pastar baja la cabeza y arranca la hierba a tirones.
- **Cerdo:** las tres variantes (templada, cálida y fría, con su abrigo) y la montura, que se mueve con el cerdo. En vez de pastar, hoza con el hocico pegado al suelo.
- Las texturas se componen en el juego a partir de las de Minecraft o de tu paquete de recursos, como la de la vaca: el mod no lleva ninguna textura de Mojang.
- **Recular y andar de lado** (vaca, oveja y cerdo, adultos y crías). Antes, al recular, las patas hacían el ciclo de ir hacia delante y con la zancada entera.
  - Ahora, hacia atrás, el ciclo va al revés: el pie en el aire se coloca detrás y el apoyado se queda en su sitio mientras el cuerpo retrocede. Los pasos miden un tercio y se levantan poco.
  - De lado, las patas se abren y se cruzan hacia el lado al que va, con pasos de la mitad.
  - El ritmo se ajusta a la velocidad real para que el pie apoyado no patine.
  - Reculando, el cuerpo se echa un poco atrás y la cabeza baja, mirando lo que tiene delante.
- **Rendimiento:** con 50 animales a menos de 24 bloques, el fotograma tarda unos 0,8 ms más que con los modelos de Minecraft cuando están mezclados (3,4 ms frente a 2,6 ms). Con 50 de una especie, cuesta 0,5 ms la vaca, 0,4 ms el cerdo y 0,7 ms la oveja, que lleva la lana como capa aparte. El servidor no cambia.
- **Quietud:** con 10 ovejas y 10 cerdos sueltos durante 5 minutos, los cerdos estuvieron quietos el 82 % del tiempo y las ovejas el 73 %. En las ovejas, buena parte del rato en movimiento son los pasos cortos que dan al pastar de una mata a otra.

## 0.28.0 (7 de diciembre de 2026)

Hacen falta los tres .jar de esta versión y GeckoLib 5.5.7 o superior. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior. **Quita antes los .jar de Ecotone**: si se juntan con los de Quickening, las criaturas tendrían dos cerebros.

**Todo el proyecto**
- **Ecotone pasa a llamarse Quickening**, porque en CurseForge ya existe otro mod llamado "ECOTONE". Los mods son ahora Quickening API, Quickening: Wildlife y Quickening: Nightfall.
- Cambian los ids de los mods (`quickening_api`, `quickening_wildlife`, `quickening_nightfall`), el espacio de nombres de los datapacks (`quickening:` en vez de `ecotone:`), el comando (`/quickening` en vez de `/ecotone`), las opciones de arranque de desarrollo (`-Dquickening.debug...`) y el archivo de configuración.
- **Mundos de prueba:** los animales pierden lo que tenían guardado de Ecotone (hambre, recuerdos, manada) y empiezan de cero la primera vez que se cargan. La configuración anterior no se lee: hay que volver a ajustarla si se había cambiado.
- Los datapacks o addons propios que usaran `ecotone:` deben pasar a `quickening:`.
- No cambia nada del comportamiento.

## 0.27.3 (7 de diciembre de 2026)

Hacen falta los tres .jar de esta versión y GeckoLib 5.5.7 o superior. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior.

**Ecotone: Wildlife**
- **Arreglado: la vaca se quedaba tiesa tras un golpe.** Seguía corriendo, pero sin ninguna animación. El sobresalto es una animación disparada, y GeckoLib no la soltaba al acabar. Ahora se suelta en cuanto termina. Además, si un muelle de la animación da un valor no válido, vuelve a su sitio, y un error en las animaciones ya no congela a la vaca: pasa a las animaciones sencillas.
- **Arreglado: una oreja se metía dentro de la cabeza**, sobre todo con `/tick freeze`. Había dos causas:
  - La sacudida de oreja era un clip que, mientras sonaba, le quitaba a la oreja su pose de reposo.
  - Los movimientos de oreja eran demasiado amplios.

  Ahora la sacudida es un empujón suave al muelle de la oreja, y el muelle es más rígido y amortiguado. Todos los movimientos de oreja son mucho más pequeños: alerta, apuntar a la amenaza, inercia al girar la cabeza y sacudida. También hay límites duros por eje respecto a la pose de reposo: hasta 16° hacia fuera, atrás o adelante, y solo 1,5° hacia la cabeza.
- **Las orejas giran desde su raíz**: el pivote está en la cara pegada a la cabeza, en el borde de atrás y a media altura. Antes giraban alrededor de un punto que hacía que no parecieran parte de la cabeza. Afecta a la adulta y a la cría.
- **Las vacas y los demás herbívoros ya no andan sin parar.** Pasan casi todo el tiempo quietos: de pie rumiando o mirando alrededor, pastando en el sitio y tumbados. Solo andan para buscar pasto, beber, seguir al rebaño o huir. En 10 vacas durante unos minutos:
  - antes estaban quietas un 9 % del tiempo;
  - ahora lo están un 90 %.

  Lo nuevo:
  - Ratos de estar de pie (de 15 a 45 s).
  - Paseos cortos y al paso, que no se repiten enseguida.
  - Ratos largos tumbados rumiando cuando se cansan.
  - Pastan a bocados en el sitio hasta saciarse, dando de vez en cuando un paso a la hierba de al lado. La oveja sigue dejando tierra y el conejo comiéndose plantas, pero no a cada bocado.
  - Siguen al rebaño sin recolocarse cada vez que el líder se gira.
  - Si les ofreces su comida, dejan de estar parados para seguirte.

  Se aplica, con valores propios de cada especie, a vaca, champiñaca, oveja, cabra, cerdo, caballo, burro, mula, llamas, camello, sniffer y hoglin.
- **La vaca sube los escalones de un bloque andando**, sin saltar (adulta y cría). Las patas de delante ven el escalón y suben primero, el cuerpo se inclina hacia arriba al subir y hacia abajo al bajar, y la subida se reparte en una zancada en vez de dar un salto.

## 0.27.2 (7 de diciembre de 2026)

Hacen falta los tres .jar de esta versión y GeckoLib 5.5.7 o superior. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior.

**Ecotone: Wildlife**
- **Las crías de vaca son torpes**, más cuanto más pequeñas: una recién nacida es muy torpe y, al ir creciendo, se mueve casi como la adulta.
  - Andan con las patas abiertas, a pasos irregulares y tambaleándose, y de vez en cuando tropiezan: se les dobla una pata y se hunden un momento.
  - Al correr van dando botes y a veces brincan con una coz.
  - Al girar paradas se pasan del ángulo y corrigen, con pasitos más cortos.
  - La cabeza se pasa un poco al mirar y vuelve, y cambian de sitio la vista más a menudo (son curiosas).
  - Se tumban de golpe. Al levantarse a veces fallan el primer intento, vuelven a caer y lo intentan otra vez; luego les tiemblan un poco las patas.
  - En cuestas se ladean de más y corrigen.
- El servidor envía la edad de cada cría solo unas pocas veces mientras crece.

## 0.27.1 (6 de diciembre de 2026)

Hacen falta los tres .jar de esta versión y GeckoLib 5.5.7 o superior. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior.

**Ecotone: Wildlife**
- **Las orejas de la vaca salen hacia los lados**, como en una vaca de verdad, con el rosa de dentro mirando hacia delante y un poco hacia abajo. Antes iban pegadas a la cabeza y el rosa no se veía. Siguen moviéndose igual: se levantan en alerta, caen al dormir, se sacuden y apuntan hacia lo que la vaca vigila.
- **Las crías de vaca también están animadas**, con su propio modelo (el de Minecraft 26.3, más cabezón) y las mismas animaciones que la adulta: andan, pastan, se tumban, duermen, miran y se sobresaltan, con pasos y movimientos ajustados a su tamaño. Tienen orejas hacia los lados como la adulta, parpadean y mueven los ojos (las pupilas solo suben y bajan, porque el ojo de la cría es una columna de un píxel).
- Las crías templadas, cálidas y frías usan su textura de Minecraft (o la de tu paquete de recursos), compuesta en el juego igual que la de la adulta.

## 0.27.0 (6 de diciembre de 2026)

Hacen falta los tres .jar de esta versión y **GeckoLib 5.5.7** o superior para NeoForge 26.3 (ahora es obligatorio para Wildlife). Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior.

**Ecotone: Wildlife**
- **La vaca adulta tiene animaciones nuevas** (las crías siguen como en Minecraft): parada, al paso, al trote y al galope, con la velocidad de las patas ajustada a lo que avanza para que no patinen. También pasta, bebe, se tumba, duerme, se pone alerta, se sobresalta y se sacude. El servidor solo envía qué hace cada vaca cuando cambia.
- **Mira de verdad:** fija la vista 1-4 s en algo y luego cambia, sin temblores. Primero mueve los ojos, luego la cabeza, y solo gira el cuerpo si lo que mira sigue fuera de su alcance un rato.
- **Gira como una vaca:** en marcha, el cuerpo sigue a la cabeza con retraso y la zancada de fuera es más larga. Parada, gira a pasos, moviendo las patas en diagonal.
- **Ojos vivos:** las pupilas recorren el blanco del ojo y los párpados se abren al mirar arriba o al alarmarse. Parpadea cada pocos segundos (más rápido en alerta) y cierra los ojos al dormir.
- En cuestas, el cuerpo se inclina con el terreno y cada pata se ajusta al suelo. Respira, se inclina al girar y se encoge al recibir un golpe.
- La textura de la vaca se compone en el juego a partir de la de Minecraft o la de tu paquete de recursos, con las variantes cálida y fría.
- **Rendimiento:** de lejos se anima menos (más de 24 bloques sin terreno ni muelles; más de 48, solo los movimientos básicos). Con 50 vacas cerca, unos 4,6 µs por vaca y fotograma (de 514 a 458 FPS en la prueba).

## 0.26.0 (6 de diciembre de 2026)

Hacen falta los tres .jar de esta versión. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior.

**Ecotone: Wildlife**
- **Medido el rendimiento con 110 animales** de 22 especies (tierra, agua, aire y Nether) con muros, vallas, agua y una colina, de día y de noche: Ecotone gasta de media entre 1,1 y 1,5 veces lo que la IA de Minecraft con los mismos animales (3,5-5,3 ms por tick, de 50 disponibles). El tick más lento fue de 24-38 ms (con Minecraft, 16-30 ms): sin tirones.
- **Seguir al líder cuesta menos:** las ovejas, vacas y caballos que siguen al líder ya no recalculan el camino en cada tick cuando ya han llegado o su sitio detrás del líder no se alcanza (de 120 a 50 µs por animal y tick).
- **Revolcarse cuesta menos:** el cerdo ya no pide el camino en cada tick hacia el centro de la charca; si no llega del todo, se revuelca donde se quede cerca. Era lo que más costaba.
- El paseo de los peces, calamares y ajolotes usa ya solo los sitios que da el motor (sin rodeos propios). Siguen igual: los bacalaos pasan el 85-100 % del tiempo entre las algas, los calamares no se quedan quietos y el ajolote no sube a la superficie ni da vueltas en un sitio.

## 0.25.0 (6 de diciembre de 2026)

Hacen falta los tres .jar de esta versión. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior.

**Ecotone: Wildlife**
- **Los lobos ya no corren todo el rato:** pasean, recorren su territorio, marcan y siguen a la manada al paso. Solo corren en el último tramo de una caza (a menos de 12 bloques de la presa), al huir o al defenderse. Si un lobo se queda muy atrás (más de 24 bloques), aprieta el paso para alcanzar a los demás.
- Lo mismo para el zorro, el gato, el ocelote y el oso polar: pasean y recorren al paso. El oso polar caza como el lobo, acercándose andando y corriendo al final.
- Medido con una manada de 5 lobos durante 5 minutos: antes iban al trote o corriendo el 71 % del tiempo que se movían; ahora van al paso el 92 %. Siguen cazando bien (16 presas en 5 minutos, antes 9) y la manada sigue junta.

## 0.24.0 (6 de diciembre de 2026)

Hacen falta los tres .jar de esta versión. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior.

**Ecotone API**
- **Menos saltos al subir bloques:** los animales ya no saltan para subir una losa o una escalera (las suben andando, como en Minecraft) ni al rozar una pared o una esquina. Solo saltan al llegar al borde de un escalón más alto de lo que suben andando, si se puede subir de un salto (una valla no) y si caben encima. En un pasillo con un escalón, 10 animales paseando un minuto pasaron de 50 saltos a 13.
- `/ecotone paths` cuenta también los saltos.

## 0.23.0 (6 de diciembre de 2026)

Hacen falta los tres .jar de esta versión. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior.

**Ecotone API**
- **Paseos bajo el agua para todos los nadadores:** el calamar, el calamar brillante y el ajolote ya encuentran sitios a los que ir bajo el agua al pasear o al huir (antes se quedaban casi quietos o buscaban sitios en tierra). Sirve para cualquier animal que nade con las rutas de Ecotone.
- **Sin vueltas al final del camino:** un nadador o volador rápido que gira despacio ya no da vueltas alrededor del último punto: llega en cuanto está dentro de su radio de giro (hasta 3 bloques).

## 0.22.0 (6 de diciembre de 2026)

Hacen falta los tres .jar de esta versión. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior.

**Ecotone: Wildlife**
- **Huida a quiebros bajo el agua:** el bacalao, el salmón, el pez tropical, el renacuajo y los calamares salen disparados dando quiebros a los lados y hacia arriba o abajo. El que ve el peligro avisa a su banco y huyen todos a la vez.
- **Bancos y bandadas:** los bacalaos, salmones, peces tropicales, calamares, delfines y loros siguen a su líder en fila suelta, también arriba y abajo.
- **Peces entre las algas:** los peces pequeños pasean y se esconden entre las algas y la hierba marina. El calamar brillante se queda en lo hondo, y el murciélago y el ajolote buscan sitios a cubierto.
- **El calamar vuelve a moverse solo:** antes se quedaba quieto hasta que le atacaban. Al atacarlo suelta tinta y sale disparado lejos.
- El ajolote ya no se queda flotando en la superficie ni dando vueltas en un sitio.
- El allay ya no vuelve a recoger al momento lo que te acaba de traer.

## 0.21.0 (5 de diciembre de 2026)

Hacen falta los tres .jar de esta versión. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior.

**Ecotone API**
- **Nadar y volar con rutas propias, en 3D:** peces, delfines, calamares, ajolotes, abejas, loros, murciélagos y el allay ya no usan la navegación de Minecraft cuando los controla Ecotone. Van en línea recta por el agua o el aire siempre que pueden, y si algo estorba lo rodean o pasan por encima. Giran e inclinan el cuerpo según su especie, aceleran y frenan como en tierra, y pueden encarar algo mientras se mueven.
- El murciélago y el calamar dejan de usar su movimiento propio: siguen las rutas con su aleteo y sus impulsos de siempre.
- Comando de prueba `/ecotone goto <entidades> <x y z>`.
- Para quien haga mods: los mismos campos del JSON (`locomotion`, `path_costs`, `vision`) valen en 3D. Detalles en `docs/json-movimiento-vision.md`.

## 0.20.0 (5 de diciembre de 2026)

Hacen falta los tres .jar de esta versión. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior.

**Ecotone: Wildlife**
- **Acecho agachado:** el zorro, el gato y el ocelote se agachan antes de que su presa pueda oírlos y se acercan despacio. Agachados no se les oye y se les ve peor: un conejo ve a un zorro de pie a unos 17 bloques y a uno agachado a unos 10. Si la presa los mira alerta, se quedan quietos. Al saltar o al dejar de cazar se ponen de pie.
- **Centinelas que avisan:** de noche, si la oveja o la vaca que vigila ve una figura que no reconoce, la mira y avisa a las demás, que se ponen alerta sin huir. Si se acerca y la reconocen como peligro (un lobo, por ejemplo), reculan todas.
- **La vaca ya no duda:** ante un lobo a 12-16 bloques recula sin ponerse a pasear a ratos.
- Si la presa muere o desaparece, el cazador deja de buscarla en vez de quedarse parado.

## 0.19.0 (4 de diciembre de 2026)

Hacen falta los tres .jar de esta versión. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior.

**Ecotone: Wildlife**
- **Huida en zigzag:** el conejo, la gallina, la rana y la lepisma huyen rectos mientras el peligro está lejos; a menos de 8 bloques quiebran a un lado y a otro. El lobo se pasa de largo y falla bocados. El conejo, mientras no esté agotado, huye saltando seguido, como en Minecraft cuando escapa.
- **Recular encarando:** la vaca, la oveja, el cerdo, la cabra, las llamas, el hoglin, el lobo, el zorro, el gato y otros no le dan la espalda a una amenaza lejana: retroceden despacio unos pasos de espaldas mirándola, se paran a mirar y vuelven a retroceder. Si se acerca demasiado (de 4 a 10 bloques, según lo valiente que sea cada uno), se dan la vuelta y corren. Caballos, burros y mulas siguen huyendo a la carrera.
- **La cabra coge carrerilla:** si quien la molesta está a menos de 4 bloques, recula encarándolo, baja la cabeza y embiste.
- **Rebaños en fila suelta:** las ovejas, vacas y demás animales de rebaño siguen al líder cada uno en su hueco detrás de él, en vez de dispersarse o amontonarse en un punto.

## 0.18.0 (4 de diciembre de 2026)

Hacen falta los tres .jar de esta versión. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior.

**Ecotone: Wildlife**
- **Cada animal se mueve a su manera:** todas las especies traen sus valores de giro y aceleración (`locomotion`). El conejo, la gallina y la lepisma cambian de dirección al momento; zorros, gatos y lobos son ágiles y reculan unos pasos encarando un peligro; vacas, caballos, camellos y el sniffer giran despacio y se paran a girar.
- **Ven según la especie:** gatos, ocelotes y zorros ven bien de noche; gallinas, loros y abejas casi nada.
- **Prefieren sus caminos:** las ovejas, vacas y caballos van por la hierba, el cerdo por el barro, el camello por la arena y la champiñaca por el micelio; los conejos y gallinas van a cubierto y lejos de lo que temen.
- **Alerta ante una figura que no reconocen:** de noche o de lejos, una vaca u oveja que ve "algo" pero no sabe qué es deja lo que hace, levanta la cabeza y lo mira; si se le acerca, recula encarándolo. Si lo reconoce como peligro, huye; si no pasa nada, vuelve a lo suyo. Los lobos, zorros y gatos, en cambio, se acercan despacio a mirar.
- **Strider (nuevo):** fuera de la lava tiene frío, va lento y vuelve a ella, adentrándose (no se queda en la orilla).
- **Hoglin (nuevo):** pasta en el nylium, va en manada y carga contra quien se le acerca (a unos 7 bloques) o le ataca. Le dan miedo los hongos deformados, los portales y las anclas de reaparición: con uno cerca no carga y huye. Si el jugador se aleja mucho, lo deja estar.
- **Lepisma (nueva):** tranquila y sola, se mete en la piedra de al lado. Si la golpean, da la alarma: salen las escondidas en la piedra de alrededor y van en enjambre a por el atacante. Sola y sin alarma, huye.

## 0.17.2 (4 de diciembre de 2026)

Hacen falta los tres .jar de esta versión. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior.

**Motor (Ecotone API)**
- El motor ya no decide cómo gira ni acelera cada criatura: esos valores los pone cada mod en el bloque `locomotion` del JSON. Lo que una especie no pone queda sin limitar, como en Minecraft (gira al momento, arranca y frena en seco, no anda de lado ni recula). Hasta que Wildlife ponga los suyos, sus animales se mueven así por las rutas nuevas.

## 0.17.1 (4 de diciembre de 2026)

- Valores de giro comunes para todas las especies (sustituido en la 0.17.2).

## 0.17.0 (4 de diciembre de 2026)

Hacen falta los tres .jar de esta versión. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior.

**Rutas nuevas (Ecotone API)**
- Los animales de tierra van **en línea recta en cualquier ángulo** en vez del "recto, diagonal, recto" de Minecraft, y toman las esquinas en curva.
- **Giran a su ritmo:** cada especie tiene su velocidad de giro, andando y corriendo. Un caballo al galope traza una curva amplia; una vaca se para y gira sobre sí misma; un conejo cambia de dirección al momento.
- **Aceleran y frenan** poco a poco, y frenan antes de una curva cerrada.
- Los de un rebaño **se apartan un poco** unos de otros en vez de amontonarse.
- Un comportamiento puede pedir **mirar a un sitio mientras anda hacia otro**: los humanoides andan de lado y de espaldas (más despacio) y los cuadrúpedos reculan unos pasos encarando el peligro.
- Al perseguir, **solo recalculan la ruta si el objetivo se aleja** de donde iban; de cerca y con camino libre van directos.
- Si se atascan, recalculan y, como último recurso, usan unos segundos la ruta de Minecraft.
- **Trampillas abiertas:** una trampilla abierta en el suelo es un hueco y la rodean. Se puede desactivar en la configuración (`open_trapdoors_are_holes`) para que las granjas de siempre funcionen. **Aviso:** con la opción activada, las granjas que se basan en que los mobs pisen trampillas abiertas dejan de funcionar.
- Las rutas nuevas se pueden apagar (`ecotone_paths`) y vuelve todo a como en Minecraft.
- Rendimiento con 110 animales: 3,3 ms por tick, frente a 2,7 ms con las rutas de Minecraft.
- De momento siguen con las de Minecraft el conejo, la araña, el strider y los que nadan o vuelan.

**Vista realista (Ecotone API)**
- **Ver algo no es saber qué es:** de lejos o con poca luz, un animal ve una figura pero no sabe si es un zombi o el granjero. La reconoce de cerca, con luz, mirándola un rato o al olerla.
- Llevar una antorcha en la mano te delata desde lejos; ir agachado y quieto te esconde.
- Cada especie tiene su **visión nocturna** y su **silueta** (humanoide, cuadrúpedo, pequeño…). Dos cosas con la misma silueta cuestan más de distinguir.
- El comportamiento "ir a mirar" también se acerca despacio a las figuras que no reconoce.

**Para las especies (JSON)**
- Bloques nuevos `locomotion`, `path_costs` y `vision`. Referencia en `docs/json-movimiento-vision.md`.
- Comandos: `/ecotone paths` (coste de las rutas) y la ruta de cada animal en `/ecotone inspect`.

## 0.16.1 (4 de diciembre de 2026)

Hacen falta los tres .jar de esta versión. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior.

**Nuevo mod: Ecotone: Nightfall**
- Primera versión del mod de los enemigos (Overworld, Nether y End) y los gólems. Solo es la base: carga, pero todavía no cambia ningún mob.
- Wildlife y la API no cambian: el husk sigue en Wildlife hasta que se mude a Nightfall.

## 0.16.0 (3 de diciembre de 2026)

Hacen falta los dos .jar de esta versión. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior.

**Primer hostil: el husk (Wildlife)**
- Lo mueve el **ansia** (ganas de atacar algo vivo): sube con el tiempo y baja al herir o matar. Con poca ansia y nada alrededor se aletarga; con mucha vaga y busca.
- **Oye ruidos:** romper o poner bloques, puertas, cofres, peleas, explosiones, flechas y los pasos de un jugador (más al correr; agachado no se oye). Va a mirar al sitio aunque no sepa quién fue.
- **Le atraen las luces que destacan:** una antorcha a medianoche lo atrae; a pleno día, no. Cuenta el contraste con la luz de alrededor y solo lo que ve sin paredes en medio.
- **Gime al ver una presa** y los husks, zombis, ahogados y aldeanos zombi cercanos acuden: así se forman hordas sin líder.
- Persigue y ataca a jugadores, aldeanos y animales de granja. En difícil rompe puertas de madera, como en Minecraft.
- Rodea el agua (si se ahoga se vuelve zombi) y solo huye del gólem de hierro si va solo.
- Los jugadores en creativo o espectador no cuentan como presa ni como amenaza para nadie.

**Motor (Ecotone API)**
- Sentidos extra por especie (`"senses": ["noise", "light"]`): ruidos del mundo y luces con contraste.
- Necesidad nueva `ecotone:craving` (ansia) y comportamiento genérico `ecotone:investigate` (ir a mirar un ruido o una luz).
- `Signals.share`: contar a otros (aunque sean de otra especie) dónde hay algo, como el gemido de la horda.
- Entrada nueva `in_sunlight` (le da el sol), para los zombis de la siguiente etapa.

## 0.15.0 (3 de diciembre de 2026)

Hacen falta los dos .jar de esta versión. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior.

**Comportamientos nuevos, que no están en Minecraft (Wildlife)**
- **Lobos que aúllan:** de noche, o cuando la manada está lejos, un lobo aúlla; los lobos a 64 bloques lo oyen, van hacia él y a veces le contestan en coro.
- **Centinelas en los rebaños:** ovejas, vacas, caballos, burros, mulas, llamas, cabras y camellos se turnan para vigilar con la cabeza alta mientras los demás comen (comiendo ven y oyen menos). Si el centinela ve peligro avisa a todo el rebaño.
- **Conejos que golpean el suelo:** al ver un depredador dan dos golpes con las patas y todos los conejos cercanos se enteran antes de huir.
- **Zorros que entierran comida:** si cazan más de lo que necesitan, entierran lo que sobra cerca, recuerdan dónde y vuelven a por ello cuando tienen hambre.
- **Marcas de territorio:** lobos (por manada) y zorros dejan marcas de olor al recorrer su zona; quien huele la marca de un rival se da la vuelta. Una marca más fuerte tapa la del otro.
- **Cerdos en el barro:** con calor y de día van a revolcarse al barro (o al agua) un rato.
- **Gallinas que duermen en alto:** de noche se suben a un bloque o tronco cercano para dormir.
- **Crías que juegan:** las crías de cualquier animal se persiguen dando saltitos.
- **Delfines que acompañan barcos:** nadan al costado, un poco por delante, y saltan de vez en cuando.
- Sonidos nuevos: aullido de lobo y golpe de conejo (hechos con sonidos de Minecraft cambiados de tono).

**Motor (Ecotone API)**
- Llamadas entre animales de la misma especie (`Signals`): aviso de peligro y llamada para reunirse, que oye cualquiera a su alcance.
- Las feromonas pueden tener dueño (individuo o manada); nueva entrada `{"type": "pheromone", ..., "foreign": true}` para oler solo las de otros.
- Nuevas entradas para las especies: `cooldown` (descanso tras una acción), `kin_doing` (alguno de los suyos está haciendo algo), `entity_near` (tipo o etiqueta de entidad cerca), `data` (un número guardado en la entidad) y `temperature` (calor del bioma).
- Cada comportamiento puede cambiar cuánto percibe el animal mientras lo hace.
- Aplazado: loros que duermen en ramas (los árboles de Minecraft no tienen ramas).

## 0.14.0 (2 de diciembre de 2026)

Hacen falta los dos .jar de esta versión. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior.

**Feromonas (Ecotone API)**
- Nuevo sistema de feromonas del motor: rastros invisibles que se dejan en el mundo y se evaporan solos (cada tipo con su vida media). Trae cuatro: rastro (2 min), alarma (10 s), hogar (15 min) y marca (30 min). Otros mods pueden registrar las suyas.
- Las especies pueden usar el olor en sus decisiones (`{"type": "pheromone", ...}`) y los comportamientos pueden seguir un rastro hacia donde huele más fuerte.

**Abejas realistas (Wildlife)**
- Van a las flores que conocen, recogen néctar y marcan la flor; si no conocen ninguna, siguen el rastro de otras abejas o exploran.
- Vuelven a la colmena con néctar, de noche o con lluvia, dejando rastro por el camino. La colmena se llena de miel como en Minecraft y al pasar sobre cultivos a veces les ayudan a crecer.
- Una abeja atacada suelta alarma: las que la huelen acuden a picar al atacante.
- Ya son 37 de 37 animales del mundo normal.

## 0.13.0 (2 de diciembre de 2026)

Hacen falta los dos .jar de esta versión. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior.

**Comportamientos propios, ahora de Ecotone** (se eligen por utilidad, como todo lo demás)
- **Cabra:** embiste a quien le ataca o, si es agresiva, a quien se mete en su sitio: baja la cabeza, carga y empuja. Embestir cansa.
- **Armadillo:** con el peligro muy cerca se enrolla en su caparazón; algo más lejos, huye.
- **Ajolote:** malherido, se hace el muerto y se recupera.
- **Rana:** caza con la lengua.
- **Llama:** escupe a los lobos y a quien la ataca, desde lejos.
- **Pez globo:** se hincha si algo se acerca.
- **Calamar:** suelta tinta al ser atacado y sale disparado.
- **Zorro, gato y ocelote:** acechan agachados y saltan sobre la presa.
- **Zorro:** duerme de día hecho un ovillo.
- **Camello:** se echa a descansar.
- **Panda:** juega rodando por el suelo; las crías a veces estornudan.
- **Oso polar:** se levanta sobre las patas al defenderse.
- **Tortuga:** tras criar queda preñada, vuelve a su playa y pone huevos en la arena.
- **Sniffer:** olfatea, escarba y saca semillas antiguas.
- **Allay:** recoge los objetos iguales al que lleva y se los trae al jugador.
- **Delfín:** salta fuera del agua cuando tiene ganas de jugar.
- Las llamas ahora reconocen a los lobos como amenaza (para escupirles).

## 0.12.0 (2 de diciembre de 2026)

Hacen falta los dos .jar de esta versión. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior.

**Un solo sistema para todos los animales**
- Si Ecotone controla un animal, la IA de Minecraft se apaga entera: sus órdenes, su "cerebro" y el vuelo propio del murciélago. No hay excepciones por tipo de IA; todos funcionan igual.
- Lo básico que antes hacía Minecraft lo hace ahora Ecotone, decidido como todo lo demás: **flotar** en el agua, **criar** (ir hacia la pareja enamorada y tener una cría), **seguir a quien lleva su comida**, que las **crías sigan a los adultos**, **defenderse** si les atacan (lobo, oso polar, delfín, panda, zorro, ajolote, cabra, llamas, gatos, ocelote y cerdo) y **salir a respirar** (delfín).
- **Murciélago:** ahora lo controla Ecotone del todo: vuela, se cuelga de un techo a dormir de día y huye si algo se le acerca.
- La rana y el ajolote cazan con Ecotone.
- Se quita la opción `vanilla_ai` de los JSON de especies: ya no hace falta.

**Se pierden en esta versión** al apagar la IA de Minecraft: embestir de la cabra, enrollarse del armadillo, hacerse el muerto del ajolote, lengua de la rana, escarbar del sniffer, escupir de la llama, dormir y saltar del zorro, gestos del panda, tinta del calamar, hincharse del pez globo, huevos de la tortuga y lo propio del delfín, el allay y el loro.

## 0.11.0 (2 de diciembre de 2026)

Hacen falta los dos .jar de esta versión. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior.

**Animales nuevos (36 de 37)**
- **Calamar y calamar brillante:** el motor ya sabe moverlos (no usan rutas: se empujan solos). Nadan, el calamar va en grupo, y siguen soltando tinta y huyendo si les hieren. Los cazan los delfines y los ajolotes.
- **Murciélago:** de día busca un techo y duerme colgado; al anochecer se descuelga y sale a volar. Ecotone no lo mueve, solo le marca el horario.
- **Abeja:** se queda con su IA de Minecraft por ahora. Ya come (poliniza), tiene refugio (la colmena) y se defiende; cambiarla sin romper la colmena necesita un trabajo aparte.

**Cambios**
- Los delfines y los ajolotes también cazan calamares.

## 0.10.0 (2 de diciembre de 2026)

Hacen falta los dos .jar de esta versión. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior.

**Animales con IA de "cerebro" (9 nuevos, 33 en total)**
- El motor ya sabe mover a los animales que usan el "cerebro" de Minecraft: les deja el destino en la memoria de su cerebro y el propio cerebro los lleva. Así conservan lo propio de cada uno.
- **Cabra:** rebaño de montaña; busca comida entre la hierba, huye de los lobos y sigue embistiendo como siempre.
- **Camello:** aguanta mucho sin comer ni beber; mordisquea la hierba seca del desierto.
- **Armadillo:** busca bichos en el suelo; ante el peligro se sigue enrollando.
- **Sniffer:** enorme y tranquilo, sin instinto de peligro; sigue escarbando semillas.
- **Rana:** sigue cazando con la lengua, y ahora eso le quita el hambre.
- **Renacuajo:** nada en grupo y huye de los ajolotes.
- **Ajolote:** caza peces y renacuajos y se sigue haciendo el muerto; al comer se le quita el hambre.
- **Nautilo:** recorre el océano despacio y huye de delfines y jugadores.
- **Allay:** pasea y descansa; sigue recogiendo objetos como siempre.

## 0.9.1 (2 de diciembre de 2026)

Revisión de los 24 animales antes de seguir con los nuevos. Hacen falta los dos .jar de esta versión.

**Arreglos**
- **El instinto ya solo afecta al miedo.** Antes acortaba todos los recuerdos: un oso polar olvidaba a sus presas en 8 segundos y casi no podía cazar. Ahora cada especie recuerda presas, agua y a los suyos como siempre, y el instinto solo marca cuánto dura el miedo (nuevo campo `threat_half_life` en el JSON).
- **Ya no se quedan "huyendo" de algo lejano.** Un animal elegía huir de una amenaza que ya estaba fuera de su alcance, terminaba al instante y volvía a elegirlo, así que se quedaba parado. Ahora la ganas de huir valen 0 fuera de su alcance.
- **Solo la oveja deja el césped en tierra**, como en Minecraft. Vaca, caballo, burro, mula y llamas pastan sin estropearlo (`ecotone_wildlife:graze_gentle`).
- **Los peces descansan:** antes se iban cansando sin poder recuperarse y huían cada vez más despacio.
- **Ahorrar energía pesa algo menos:** un animal con mucha hambre pero asustado seguía prefiriendo quedarse quieto antes que comer.

**Rendimiento**
- Prueba con unos 110 animales a la vez en un espacio pequeño: entre 2,4 y 3,8 ms por tick de media, de los 50 ms disponibles.

## 0.9.0 (2 de diciembre de 2026)

Hacen falta los dos .jar de esta versión. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior.

**Hambre más realista**
- **Lo que llena una presa depende de su tamaño** comparado con el del cazador: una oveja llena a un lobo, un conejo apenas es un bocado para un oso polar. Solo se reparte con la manada una presa más grande que el cazador.
- **Ritmo de hambre de los depredadores ajustado a la vida real:** el oso polar aguanta mucho sin comer (tiene grasa de reserva); zorro, gato y ocelote necesitan dos o tres presas pequeñas por comida; el delfín come varios peces cada vez.
- **Ahorrar energía:** con mucha hambre y sin comida a la vista, el animal se queda quieto en vez de vagar o recorrer el terreno.
- **Debilidad:** a partir de un 60 % de hambre, el animal va perdiendo velocidad y fuerza, hasta un 30 % más lento y un 40 % más débil con el hambre al máximo.
- **Caza:** los depredadores acechan a ritmo normal y esprintan en los últimos 6 bloques.

## 0.8.0 (2 de diciembre de 2026)

Hacen falta los dos .jar de esta versión. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior.

**6 animales nuevos (24 en total)**
- **Bacalao, salmón y pez tropical:** nadan en banco (siguen al guía con su IA original) y huyen de delfines, osos polares y jugadores. Instinto alto.
- **Pez globo:** solitario; se sigue hinchando para defenderse. Instinto bajo.
- **Delfín:** caza bacalaos y salmones en grupo; conserva su IA para respirar, saltar, jugar y seguir barcos. Instinto bajo.
- **Loro:** vuela en bandada y huye de gatos y ocelotes. Instinto alto.

**Cambios**
- Pasear, explorar y huir funcionan también nadando y volando, no solo por tierra.
- **Oso polar:** ya no tiene la acción de huir. Si le atacan, se defiende con su IA de Minecraft (lo comprobé: mató al zombi que le golpeó).
- Los animales que viven en el agua no tienen sed ni van a beber.

## 0.7.0 (2 de diciembre de 2026)

Hacen falta los dos .jar de esta versión. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior.

**Instinto de peligro según el entorno**
- Cada especie tiene un nivel de instinto según la presión de depredadores donde vive: alta, media, baja o ninguna. Cuanto más alto, con más fuerza huye y más tiempo recuerda el peligro.
- **Champiñaca, ninguna:** en las islas de setas no hay monstruos ni depredadores, así que ve y oye poco, no reconoce amenazas por sí sola, solo teme lo que la golpea, huye con poca fuerza y lo olvida enseguida.
- **Oso polar, ninguna:** está en la cima de la cadena y no huye de nada.
- **Alta:** caballo, gallina, conejo y ocelote. **Baja:** llamas, panda, tortuga y lobo. **Media:** el resto.
- Nueva opción en el JSON de especies: `"default_relations": false`, para que una especie no reconozca amenazas por instinto.

**2 animales nuevos (18 en total)**
- **Panda:** come bambú (se come el trozo de arriba de la caña), es perezoso y conserva sus gestos (rodar, estornudar, sentarse).
- **Tortuga:** come hierba marina y conserva su IA para volver a su playa y poner huevos.

**Otros**
- Comportamiento nuevo «ramonear» (`ecotone_wildlife:browse`): comer de una planta concreta que el animal recuerda.
- Los animales encuentran antes lo que tienen cerca: la mitad de sus miradas en busca de agua o comida son a menos de 6 bloques.

## 0.6.0 (2 de diciembre de 2026)

Hacen falta los dos .jar de esta versión. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior.

**11 animales nuevos (16 en total)**
- **Cerdo:** va en pareja y hoza el suelo buscando comida. Huye de los lobos.
- **Gallina:** va en bandada y picotea el suelo. Huye de zorros, gatos, ocelotes y lobos, y avisa a las demás.
- **Champiñaca:** como la vaca, pero busca comida en el micelio sin estropearlo.
- **Caballo, burro y mula:** manada; pastan, beben y huyen de los lobos.
- **Llama y llama de comerciante:** manada; pastan y beben. No huyen de los lobos: les siguen escupiendo como siempre, y la del comerciante sigue a su dueño.
- **Gato y ocelote:** solitarios; con hambre cazan gallinas y conejos. Huyen de lobos y jugadores.
- **Oso polar:** solitario; caza peces, conejos y zorros, y no huye de casi nada.

**Cambios**
- El lobo también caza gallinas y huye de los osos polares.
- Comportamiento nuevo «picotear/hozar» (`ecotone_wildlife:forage`): come del suelo natural sin cambiar ningún bloque.

## 0.5.0 (2 de diciembre de 2026)

Hacen falta los dos .jar de esta versión. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior.

**Domesticación desactivada por completo**
- Un animal que no se puede domesticar ignora del todo lo que hagas con él: no come de tu mano, no se deja montar, no salen partículas ni se gasta el objeto. Solo funcionan la correa y la etiqueta de nombre.
- Ahora incluye también el nautilo y el nautilo zombi.
- Lo controla Ecotone API, con un interruptor por animal en la configuración. Se puede cambiar en `config/ecotone_api-synced.toml` o desde el menú Mods del juego (botón Configurar). Para animales de otros mods hay una lista aparte. Por ahora todos vienen desactivados.
- Los animales que ya estaban domesticados siguen funcionando como siempre.
- Se quita la etiqueta `ecotone_wildlife:taming_disabled` de la 0.4.0: ahora todo se hace desde la configuración.

## 0.4.0 (2 de diciembre de 2026)

Hacen falta los dos .jar de esta versión. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior.

**Domesticación desactivada** (temporal, hasta rehacerla)
- Ya no se puede domesticar ningún animal: lobo, gato, ocelote, loro, caballo, burro, mula y llamas. El intento falla siempre, como si hubiera salido mal.
- La lista está en la etiqueta `ecotone_wildlife:taming_disabled`. Un datapack puede quitar animales de ella (por ejemplo, el caballo para poder montarlo).
- Los lobos que ya estaban domesticados en un mundo pasan a comportarse como lobos de Ecotone, aunque siguen sentándose y siguiendo a su dueño.
- El nautilus no está incluido, porque Minecraft no avisa cuando se domestica.

## 0.3.0 (1 de diciembre de 2026)

Hacen falta los dos .jar de esta versión: `ecotone_api` y `ecotone_wildlife`. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior.

**Animales nuevos**
- **Vaca:** como la oveja: rebaño, pasta, bebe, duerme de noche y huye de los lobos.
- **Conejo:** vive en colonia, come plantas sueltas (no deja tierra), es muy asustadizo y huye de lobos, zorros, gatos y jugadores.
- **Zorro:** solitario. Con hambre caza conejos y gallinas, y huye de lobos, osos polares y jugadores. Sigue durmiendo de día como en el juego original.

**Agua**
- Los animales tienen sed. Buscan agua con la vista, la recuerdan unos minutos y van a beber. Si no saben dónde hay, exploran.

**Arreglos**
- Un lobo domesticado recupera toda su IA original (también pasear solo).

## 0.2.0 (1 de diciembre de 2026)

Primera versión para probar en una instancia propia del juego. Hacen falta los dos .jar: `ecotone_api` y `ecotone_wildlife`. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior.

**Animales**
- **Oveja:** pasta cuando tiene hambre (el césped se vuelve tierra y le vuelve a crecer la lana), pasea de día, descansa, duerme de noche y busca a su rebaño. Huye de los lobos y los monstruos. Si una ve el peligro o la atacan, avisa a las demás.
- **Lobo:** va en manada y sigue al más dominante. Si tiene hambre y no ve presas, recorre el terreno buscándolas. Caza ovejas, conejos y zorros. Avisa a la manada cuando ve una presa, y los que están cerca de la caza también comen. Huye de las llamas. Los lobos domesticados no cambian: siguen como en el juego original.

**Motor**
- Cada especie se define en un archivo JSON dentro de un datapack (`data/<espacio>/ecotone/species/`). Se puede ajustar sin tocar código y recargar con `/reload`.
- Comandos para ver qué piensa un animal: `/ecotone inspect <entidad>` y `/ecotone setneed <entidades> <necesidad> <0-1>`.

**Limitaciones conocidas**
- Los lobos domesticados ya no pasean solos cuando no siguen a su dueño (arreglado en 0.3.0).
- Las animaciones siguen siendo las de siempre.
