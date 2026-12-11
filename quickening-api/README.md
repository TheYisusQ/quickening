# Quickening API

El motor de IA de Quickening. Por sí solo no cambia el juego: lo usan otros mods, como Quickening: Wildlife, para dar comportamiento a las criaturas.

- **Mod ID:** `quickening_api`
- **Versión:** 0.31.0+26.3 (Minecraft 26.3, NeoForge 26.3.0.118, Java 25)
- **Licencia:** LGPL-3.0 (textos en `COPYING` y `COPYING.LESSER`)
- **Paquete Java:** `dev.quickening.api`

## Estado

Núcleo del motor terminado y probado (18 pruebas) y conectado al juego: cada criatura de una especie registrada tiene su cerebro guardado en el mundo, percibe lo que la rodea, decide y actúa. Probado en servidor con la oveja de Quickening: Wildlife.

## Cómo está organizado

El núcleo es Java puro, sin nada de Minecraft. Así se prueba con pruebas normales y, si alguna parte resulta lenta, se puede pasar a Rust sin tocar el resto.

| Paquete | Qué hace |
| --- | --- |
| `core` | Identificadores (`EcoId`), registros con índices rápidos y utilidades numéricas |
| `need` | Necesidades: hambre, sed, cansancio, sueño, seguridad, vida social y juego. Cada una es una presión de 0 (satisfecha) a 1 (urgente) |
| `personality` | Rasgos individuales (valentía, sociabilidad, curiosidad, juego, agresividad, actividad) y su herencia |
| `perception` | Estímulos (vista, oído, olfato, contacto) y memoria a corto plazo que se olvida con el tiempo |
| `spatial` | Cuadrícula espacial para encontrar rápido qué hay cerca |
| `decision` | Decisión por utilidad: cada acción tiene motivos, cada motivo una curva, y gana la de más puntuación |
| `brain` | `EcoBrain`: une todo lo anterior para una criatura concreta |
| `schedule` | Nivel de detalle: las criaturas lejanas piensan menos y cada una en un tick distinto |
| `species` | Perfil de especie: vida social, sentidos, ritmos de necesidades y acciones |

La conexión con Minecraft está en `world`:

| Clase | Qué hace |
| --- | --- |
| `QuickeningSpecies` / `SpeciesBinding` | Qué tipos de entidad controla Quickening, con qué perfil, cómo clasifican a los demás y qué IA original conservan |
| `CreatureState` | Lo que se guarda en cada criatura (necesidades, personalidad) |
| `CreatureTicker` | Cada tick: decide quién piensa, percepción por vista, oído y olfato, decisión y comportamiento. Un golpe hace pensar al momento |
| `behavior.Behaviors` | Comportamientos genéricos: quieta, pasear, explorar, huir, descansar, dormir, buscar a los suyos, seguir al líder, cazar y beber |
| `behavior.Movement` | Mueve al animal: elige destinos según si va por tierra, nadando o volando, y habla con su sistema de movimiento (navegación directa o el "cerebro" de Minecraft, a través de su memoria de destino) |
| `BlockClassifier` | Qué bloques le interesan a una especie (agua...). Se buscan con unas pocas miradas al azar en cada pensamiento y se recuerdan como lugares |
| `PackLogic` | Vida en grupo: líder de la manada (el más dominante) y avisos de amenazas y presas entre los suyos |
| `behavior.Combat`, `SeekShade`, `Search` | Para mods de monstruos: cuerpo a cuerpo, a distancia (arco o tridente, con distancia, movimiento lateral y búsqueda de sitio con línea de tiro), buscar sombra y buscar a quien se ha perdido de vista |
| `WorldEnvironment` | Entorno para las decisiones: dificultad, fase de la luna, luz, si el sol le quema |
| `taming.TamingRules` + `QuickeningConfig` | Domesticación por animal: un interruptor en la configuración (`config/quickening_api-synced.toml` o menú Mods). Un animal desactivado ignora por completo cualquier interacción mientras no esté domesticado. Base del futuro sistema de domesticación. En la misma configuración, `hostiles`: un interruptor por enemigo para devolverlo a la IA de Minecraft |
| `QuickeningControl` + `mixin/` | El interruptor único: si Quickening controla un animal, apaga sus órdenes, su cerebro y el vuelo del murciélago |
| `Reflexes` | Lo que el cuerpo hace solo cada tick: flotar y el aleteo del murciélago |
| `behavior.BasicBehaviors` | Criar, seguir a quien lleva comida, crías tras los adultos, defenderse y salir a respirar |
| `QuickeningCommands` | `/quickening inspect` y `/quickening setneed` para depurar |

## Especies en JSON

Cada especie es un archivo `data/<espacio>/quickening/species/<nombre>.json` en un datapack o en el jar de un mod. Se recarga con `/reload` y sustituye a la registrada en código para la misma entidad. Formato en `data/SpeciesFile.java` y `data/InputSpec.java`; ejemplos completos en Quickening: Wildlife.

## Próximo paso

1. Refugio de la lluvia y de la noche.
2. Tolerancia: recordar a cada jugador y a otros individuos.
3. Medir el rendimiento con spark con cientos de criaturas.

## Compilar

Desde la carpeta `Quickening`:

```
gradlew :quickening-api:build
```

El JAR queda en `quickening-api/build/libs/`.
