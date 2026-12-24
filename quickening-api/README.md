# Quickening API

El motor de IA de Quickening. Por sí solo no cambia el juego: lo usan otros mods, como Quickening: Wildlife, para dar comportamiento a las criaturas.

- **Mod ID:** `quickening_api`
- **Versión:** 0.40.0+26.3 (Minecraft 26.3, NeoForge 26.3.0.118, Java 25)
- **Licencia:** LGPL-3.0 (textos en `COPYING` y `COPYING.LESSER`)
- **Paquete Java:** `dev.quickening.api`

## Cómo está organizado

El núcleo es Java puro, sin nada de Minecraft. Así se prueba con pruebas normales y, si alguna parte resulta lenta, se puede pasar a Rust sin tocar el resto.

| Paquete | Qué hace |
| --- | --- |
| `core` | Identificadores (`EcoId`), registros con índices rápidos y utilidades numéricas |
| `need` | Necesidades: hambre, sed, cansancio, sueño, seguridad, vida social y juego. Cada una es una presión de 0 (satisfecha) a 1 (urgente) |
| `personality` | Rasgos individuales (valentía, sociabilidad, curiosidad, juego, agresividad, actividad) y su herencia |
| `genetics` | Genes de cada individuo (velocidad, aguante, vida, fuerza, tamaño, sentidos, salto), cuánto valen en cada especie y su herencia |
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
| `Individuals` | Los genes de cada criatura (`genesOf`), por cuánto multiplicar cada característica (`factor`) y lo que heredan las crías. El motor no los aplica: lo hace cada mod |
| `CreatureTicker` | Cada tick: decide quién piensa, percepción por vista, oído y olfato, decisión y comportamiento. Un golpe hace pensar al momento |
| `behavior.Behaviors` | Comportamientos genéricos: quieta, pasear, explorar, huir, descansar, dormir, buscar a los suyos, seguir al líder, cazar y beber |
| `behavior.Movement` | Mueve al animal: elige destinos según si va por tierra, nadando o volando, y habla con su sistema de movimiento (navegación directa o el "cerebro" de Minecraft, a través de su memoria de destino) |
| `BlockClassifier` | Qué bloques le interesan a una especie (agua...). Se buscan con unas pocas miradas al azar en cada pensamiento y se recuerdan como lugares |
| `PackLogic` | Vida en grupo: líder de la manada (el más dominante) y avisos de amenazas y presas entre los suyos |
| `behavior.Combat`, `SeekShade`, `Search` | Para mods de monstruos: cuerpo a cuerpo, a distancia (arco o tridente, con distancia, movimiento lateral y búsqueda de sitio con línea de tiro), buscar sombra y buscar a quien se ha perdido de vista |
| `WorldEnvironment` | Entorno para las decisiones: dificultad, fase de la luna, luz, si el sol le quema |
| `taming.TamingRules` + `QuickeningConfig` | Domesticación por animal: un interruptor en la configuración (`config/quickening_api-synced.toml` o menú Mods). Un animal desactivado ignora por completo cualquier interacción mientras no esté domesticado. En la misma configuración, `hostiles`: un interruptor por enemigo para devolverlo a la IA de Minecraft |
| `QuickeningControl` + `mixin/` | El interruptor único: si Quickening controla un animal, apaga sus órdenes, su cerebro y el vuelo del murciélago |
| `VanillaSwitches` | Lo que las clases de Minecraft deciden fuera de su IA (comer al azar, encabritarse, coger objetos, sonidos): cada especie apaga lo que quiera con `vanilla_off` en su JSON, y otros mods pueden añadir los suyos |
| `Reflexes` | Lo que el cuerpo hace solo cada tick: flotar y el aleteo del murciélago |
| `behavior.BasicBehaviors` | Criar, seguir a quien lleva comida, crías tras los adultos, defenderse y salir a respirar |
| `QuickeningCommands` | `/quickening inspect` y `/quickening paths`, para operadores. `setneed` y `goto` solo existen en desarrollo |

## Especies en JSON

Cada especie es un archivo `data/<espacio>/quickening/species/<nombre>.json`, en un datapack o en el jar de un mod. Se recarga con `/reload` y sustituye a la registrada en código para la misma entidad. Lo mínimo:

```json
{
  "entity": "minecraft:sheep",
  "social": "herd",
  "actions": [
    {"id": "quickening:idle", "weight": 0.15}
  ]
}
```

| Campo | Qué es |
| --- | --- |
| `entity` | La entidad que controla. Obligatorio |
| `actions` | Lo que puede hacer, con el peso y los motivos de cada acción. Obligatorio |
| `social` | Vida social. Por defecto, solitaria |
| `perception` | Alcance de la vista, el oído y el olfato, y cuánto dura la memoria |
| `need_rates` | A qué ritmo sube cada necesidad |
| `personality_spread` | Cuánto varía la personalidad de un individuo a otro |
| `relations`, `default_relations` | Qué son para ella las demás criaturas: amenaza, presa... |
| `block_relations` | Qué bloques le interesan |
| `senses` | Sentidos extra: `noise` (ruidos) y `light` (luces) |
| `locomotion`, `path_costs`, `vision` | Movimiento, rutas y vista. Ver [`docs/json-movimiento-vision.md`](../docs/json-movimiento-vision.md) |

El formato exacto está en `data/SpeciesFile.java`, `data/EcoCodecs.java` y `data/InputSpec.java`. Hay ejemplos completos en [Wildlife](../quickening-wildlife/src/main/resources/data/quickening_wildlife/quickening/species/) y [Nightfall](../quickening-nightfall/src/main/resources/data/quickening_nightfall/quickening/species/).

## Desde Java

- `Behaviors.register(id, comportamiento)`: añade el comportamiento de una acción o sustituye uno de los que trae el motor.
- `QuickeningSpecies.register(especie)`: registra una especie en código. Si un datapack define la misma entidad, gana el datapack.
- `QuickeningRegistries.NEEDS` y `QuickeningRegistries.PHEROMONES`: necesidades y feromonas propias. Se registran durante la carga del juego; después quedan cerrados.

## Compilar

Desde la raíz del repositorio:

```
gradlew :quickening-api:build
```

El JAR queda en `quickening-api/build/libs/`.
