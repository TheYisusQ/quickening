# Diferencias entre individuos en el JSON de una especie

El bloque `stats` dice qué características varían entre los animales de una especie y cuánto. Es opcional: lo que no se nombra es igual en todos.

```json
"stats": {
  "speed":  { "wild": 0.15, "max": 0.45 },
  "health": { "wild": 0.20 }
}
```

| Campo | Qué es |
| --- | --- |
| `wild` | Variación natural hacia cada lado. 0,15 = de un 15 % menos a un 15 % más que la media de la especie. Entre 0 y 1. |
| `max` | Mejora máxima criando. 0,45 = un 45 % más que la media. Sin él, las crías no pasan de `wild`. |
| `low` | Variación hacia abajo, si no es la misma que hacia arriba. 0,2 = hasta un 20 % menos. Sin él, vale lo mismo que `wild`. |

Características: `speed`, `stamina`, `health`, `strength`, `size`, `senses`, `jump` y `milk` (leche).

## Cómo funcionan los genes

Cada animal guarda un número por característica: 0 es la media de su especie, de -1 a 1 es lo que se da en la naturaleza y de 1 a 3 solo se alcanza criando. Las crías reciben la media de sus padres más una pequeña variación. Por encima de 1, cada mejora cuesta más que la anterior. Si ningún jugador buscó el cruce, tiran hacia la media y no salen de lo natural.

A los genes propios se les suma lo de su raza y su sexo, en las especies que los tienen (ver [json-razas.md](json-razas.md)). El límite de 3 cuenta el total.

## Desde Java

El motor guarda y hereda los genes, pero no los aplica a nada: lo hace cada mod.

- `Individuals.factor(entidad, Gene.SPEED)`: por cuánto multiplicar esa característica (1 = como la media). Ya tiene en cuenta la configuración.
- `Individuals.genesOf(entidad)` y `Individuals.setGenes(entidad, genes)`: leerlos y cambiarlos (los propios, sin lo de su raza y su sexo).
- `Individuals.inherit(madre, padre, cría, porJugador)`: para criaturas con otra forma de criar. Las crías normales ya heredan solas.

Solo en el servidor: los genes no se envían al cliente.
