# Decisiones de Quickening (antes Ecotone)

Registro de lo que se ha decidido, de lo más nuevo a lo más antiguo.

| Fecha | Decisión |
| --- | --- |
| 2026-12-07 | El proyecto pasa a llamarse **Quickening** (antes Ecotone), porque en CurseForge ya existe un mod "ECOTONE" de simulación de ecosistemas. Se renombran mods (Quickening API, Quickening: Wildlife, Quickening: Nightfall, Quickening: Folk), ids (`quickening_api`...), espacio de nombres de datos (`quickening:`), paquete Java (`dev.quickening`) y carpetas. Las entradas anteriores conservan el nombre de entonces. |
| 2026-12-07 | Publicación solo en CurseForge por ahora; Modrinth queda fuera por preferencia del autor. Plan en `publicacion.md`. |
| 2026-12-04 | Reparto de mobs ambiguos: a Folk, el aldeano zombi y el vex. A Nightfall, enderman, bruja, allay, slime, endermite, guardián, phantom, shulker, zoglin, creaking y breeze. A Wildlife, el gato, las llamas (también las del vendedor) y el pececillo de plata. Ver `alcance.md`. |
| 2026-12-04 | Ecotone: Folk (ver `folk.md`, apartado 13): los illagers pasan a Folk (saqueador, vindicador, invocador, devastador, ilusionista; el vex sigue pendiente). El comercio usa existencias reales, como rework completo del comercio de Minecraft. El carnicero sacrifica animales de granja que sobran, para las existencias y para alimentar al pueblo. Comercio entre aldeas a través del vendedor ambulante. El almacén visible y las costumbres por bioma van más adelante, en un rework completo de las aldeas. |
| 2026-12-04 | El ghast feliz va en Ecotone: Nightfall, junto al ghast. |
| 2026-12-04 | El mod de humanoides se llama Ecotone: Folk. Los jefes (wither, dragón del End, warden y guardián anciano) irán en Ecotone: Bosses, a futuro, cuando estén terminados Wildlife, Nightfall y Folk. |
| 2026-12-04 | Tercer mod de contenido, para humanoides con sociedad: aldeanos, vendedor ambulante, piglins y piglins brutos (nombre pendiente). Illagers en Nightfall por ahora, con opción de pasar a ese mod si se les da estructura social. Piglin zombificado y gólems en Nightfall. Strider y hoglin en Wildlife. Ghast feliz pendiente. La trampilla abierta como hueco se puede activar o desactivar en la configuración. Ver `alcance.md`. |
| 2026-12-04 | Rutas: una trampilla abierta en el suelo es un hueco, no suelo. Al perseguir, solo se recalcula si el objetivo sale de un área pequeña alrededor del destino. Se acepta que las rutas nuevas cuesten más que las de Minecraft, con un techo (el doble como mucho). |
| 2026-12-04 | Aparición de hostiles como en Minecraft por ahora (no se reduce). Más adelante, población por zona o persistente, sin guardar cada mob uno a uno (idea en `hostiles.md`, apartado 15). |
| 2026-12-04 | Mods: Ecotone: Wildlife lleva las criaturas no enemigas de las tres dimensiones (también el Nether pasivo; el End queda abierto para compatibilidad nativa con mods grandes). Ecotone: Nightfall lleva los enemigos de las tres dimensiones. Ecotone Bestiary es el paquete que agrupa Wildlife, Nightfall y futuros complementos. Ver `alcance.md`. Sustituye al "mod aparte, nombre pendiente". |
| 2026-12-04 | Mirar y moverse van separados: los humanoides andan de lado (~70 %) y de espaldas (~50 %); los cuadrúpedos solo reculan unos bloques despacio encarando un peligro; las arañas se mueven en cualquier dirección. Ver `vision-y-giros.md`. |
| 2026-12-04 | Orden de trabajo: primero rutas nuevas, giros progresivos y visión en dos pasos para todos los mobs; después rework de los animales; después un mod nuevo de hostiles (el husk sale de Wildlife y se rehace allí); después el resto de hostiles. |
| 2026-12-04 | Se rehace el pathfinding: rutas en cualquier ángulo (Theta\*) y movimiento continuo, no de centro a centro de bloque. Se reutiliza la clasificación de bloques de Minecraft. Ver `rutas.md`. |
| 2026-12-04 | Los hostiles van en un mod aparte de Wildlife (GPL-3.0). Nombre pendiente. |
| 2026-12-04 | Hostiles más peligrosos que en Minecraft, sin perder los avisos justos. Los no muertos buscan sombra al amanecer (salvo el husk y los que llevan casco). Las arañas cazan animales pequeños y tejen telarañas. |
| 2026-12-04 | Humanos como presa: los no muertos atacan a cualquier humano (jugador, aldeano, bruja, illagers) sin excepciones por especie y eligen por oportunidad (el más fácil y cercano). La diferencia la marcan las defensas: la bruja daña a los no muertos con curación y las patrullas devuelven el golpe, así que suelen evitarlas. Ver `hostiles.md` (5 bis). |
| 2026-12-02 | Sistema unificado: si Ecotone controla un animal, la IA de Minecraft se apaga entera (órdenes, cerebro y vuelo del murciélago, mediante mixins). Lo básico (flotar, criar, tentación, crías, defensa, respirar) y los comportamientos propios de cada especie se hacen en Ecotone y se deciden por utilidad. Sustituye a la decisión de controlar el cerebro a través de su memoria. |
| 2026-12-02 | Los animales con "cerebro" de Minecraft se controlan dejando el destino en su memoria de destino (WALK_TARGET), sin quitarles nada: conservan sus comportamientos propios. Los depredadores pueden cazar animales de granja (decidido dejarlo así). |
| 2026-12-02 | Hambre realista: lo que llena una presa depende del tamaño de presa y cazador; con mucha hambre y sin comida el animal ahorra energía; el hambre resta velocidad y fuerza. Las reservas de comida (ardillas, hibernación) se dejan para un sistema futuro de estaciones o madrigueras, por separado. |
| 2026-12-02 | El instinto de peligro de cada especie depende de su entorno natural y de la presión de depredadores allí (alta, media, baja o ninguna). Una especie sin instinto no reconoce amenazas por sí sola y solo teme lo que la golpea (champiñaca, oso polar). Se aplica a los animales nuevos y se revisa en los hechos. |
| 2026-12-02 | La domesticación se controla desde Ecotone API con un interruptor por animal en una configuración sincronizada (archivo de config y menú Mods). Desactivada = el animal ignora toda interacción (salvo correa y etiqueta de nombre), sin intentos fallidos; incluye el nautilo. El futuro sistema de domesticación vendrá activado por defecto para todos los animales y usará estos mismos interruptores. Sustituye a la etiqueta de la 0.4.0. |
| 2026-12-02 | Domesticación desactivada para todos los animales (etiqueta `ecotone_wildlife:taming_disabled`) hasta un rework completo. Se quita del motor todo lo que trataba aparte a los domesticados. |
| 2026-12-01 | Las especies se definen en JSON (datapacks) y se recargan con `/reload`. Las manadas no se guardan: cada animal sigue al más dominante que recuerda. (Los domesticados conservaban su IA original; quitado el 2026-12-02.) |
| 2026-12-01 | Cada avance se entrega como .jar en `entregas/<versión>/` sin sobrescribir versiones anteriores. Todos los mods comparten versión; la primera entrega es la 0.2.0. |
| 2026-12-01 | Las especies conservan de la IA original solo nadar, criar, seguir al jugador con comida y seguir a los padres, hasta que Ecotone tenga sus versiones. Todos los mods comparten la carpeta de pruebas `Ecotone/run`. |
| 2026-12-01 | Base técnica: NeoForge 26.3.0.118 (estable, ya no beta), Java 25, ModDevGradle 2.0.149, Gradle 9.2.1. Un solo proyecto Gradle en `Ecotone/` con un subproyecto por mod. Paquete Java `dev.ecotone`. |
| 2026-12-01 | El núcleo del motor es Java puro, sin dependencias de Minecraft: se prueba con JUnit y se podría pasar a Rust por partes. Solo la capa de integración toca NeoForge. |
| 2026-12-01 | Las necesidades se guardan como presión de 0 (satisfecha) a 1 (urgente) y solo se actualizan cuando la criatura piensa, con el tiempo real transcurrido. |
| 2026-12-01 | Mod de contenido: Ecotone: Wildlife. Licencias: LGPL-3.0 para Ecotone API y GPL-3.0 para Ecotone: Wildlife. |
| 2026-12-01 | Nombre del proyecto: Ecotone. Motor: Ecotone API. El nombre del mod de contenido sigue pendiente; "Overworld" se descartó porque dejaría fuera al Nether y al End. |
| 2026-12-01 | Dos mods: un motor (API) y un mod que aplica el comportamiento a las criaturas de Minecraft. Compatibilidad opcional con otros mods y código abierto. |
| 2026-12-01 | Alcance inicial: solo animales. Los mobs hostiles se añadirán más adelante. |
| 2026-12-01 | Estilo visual Minecraft: cubos, con más articulaciones. |
| 2026-12-01 | Se intentará simular un ecosistema completo. Si cuesta demasiado en recursos, se buscarán alternativas. Se acepta que una especie desaparezca de una zona y que el ecosistema se adapte. |
| 2026-12-01 | Se empieza en Java. Rust no se descarta para partes concretas donde haga falta. |
| 2026-12-01 | Book of Dragons (All Rights Reserved) sirve solo como inspiración. No se copia código ni assets. |

## Pendiente

- Reservas de comida e hibernación: junto a un sistema de estaciones o de madrigueras, por separado.
- Tras el sistema de doma: perros o lobos que hagan guardia o lleven el rebaño.
- Sobrepastoreo: que el césped se degrade poco a poco si se pasta demasiado, quizá con un bloque nuevo y no solo tierra.

## Feromonas en la API (0.14.0)

Las feromonas viven en el motor y no en Wildlife para que cualquier mod de insectos (hormigas, termitas, avispas) las reutilice. Son un campo disperso por dimensión: solo se guardan las celdas con olor, cada una se evapora sola según la vida media de su tipo (se calcula al leerla, sin recorrer el mundo cada tick) y un barrido cada 30 s borra lo que ya no huele. No se guardan en disco: un rastro dura minutos, no tiene sentido persistirlo.

## Comportamientos fuera de vanilla (0.15.0)

El autor pidió los diez propuestos. Entraron nueve. Los loros que duermen en ramas quedan aplazados: los árboles de Minecraft no tienen ramas y un loro sobre un bloque de hojas no se ve bien; se retoma si llega un sistema de árboles o perchas. Criterio para lo que se aplace en el futuro: si el mundo actual no tiene lo que el comportamiento necesita (ramas, nidos, madrigueras), se anota aquí en vez de hacerlo a medias.

Las llamadas (`Signals`) son distintas de lo que comparten los grupos (`PackLogic`): una llamada la oye cualquiera de su especie al alcance del sonido, aunque no lo conozca; el reparto de grupo solo llega a los que se recuerdan. Las marcas de territorio usan la feromona MARK con dueño (manada o individuo) y alcance 2, para que se noten al cruzar el borde.

## Hostiles (0.16.0)

El autor aprobó la propuesta del husk como base y añadió que les atraigan las luces según el contraste con la luz ambiente. Se implementa así: la luz de bloque de un sitio menos la luz del cielo que llega allí y donde está el mob (`WorldSenses`), con un mínimo de 6 niveles y solo con línea de visión. Las hordas no son un modo social nuevo: salen del gemido (`Signals.share` a la etiqueta `ecotone_wildlife:horde`). El ansia es una necesidad aparte del hambre porque el hambre debilita (los no muertos con ansia no deben ir más lentos). Orden acordado: husk; zombi, ahogado y esqueleto; creeper y arañas; enderman, bruja, slime, phantom y pececillo de plata.
