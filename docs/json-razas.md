# Razas, machos y hembras en los datapacks

## Razas

Cada raza es un archivo en `data/<espacio>/quickening/breed/<ruta>.json`. Su id es `<espacio>:<ruta>`: `data/mimod/quickening/breed/cow/retinta.json` es `mimod:cow/retinta`. Se recargan con `/reload`. Si un archivo está mal, se avisa en el registro y se ignora solo ese. Un archivo con el mismo id que otro lo sustituye.

```json
{
  "entity": "minecraft:cow",
  "weight": 1,
  "biomes": { "minecraft:plains": 5, "#minecraft:is_savanna": 8 },
  "genes": { "milk": -0.5, "size": 0.2 },
  "spread": 0.2,
  "personality": { "curiosity": 0.1 },
  "alleles": { "horns": { "horned": 0.9, "polled": 0.1 } },
  "shape": { "quickening_wildlife:build": 1.2 }
}
```

| Campo | Qué es |
| --- | --- |
| `entity` | Tipo de criatura. Es el único obligatorio. Tiene que ser una especie que controle Quickening. |
| `weight` | Lo común que es donde no coincide ningún bioma de la lista. 1 si no se pone; con 0 solo sale en sus biomas. |
| `biomes` | Lo común que es en cada bioma o `#etiqueta` de biomas. Si coinciden varios, vale el mayor. |
| `genes` | Media de la raza en cada característica, de -1 a 1 (ver [json-stats.md](json-stats.md)). Se suma a los genes de cada animal. |
| `spread` | Cuánto varían entre sí los de la raza. 0,2 si no se pone (sin raza es 0,4). |
| `personality` | Lo que se suma a cada rasgo, de -1 a 1: `boldness`, `sociability`, `curiosity`, `playfulness`, `aggression`, `activity`. |
| `alleles` | Genes de aspecto: para cada uno, sus variantes y con qué frecuencia salen. Los nombres los pone el mod que dibuja la especie. |
| `shape` | Números libres para otros mods. El motor no los interpreta; los envía al cliente. |

El mundo se reparte en zonas de 8×8 chunks. En cada una domina una raza, elegida entre las del bioma según su peso: el 85 % de los animales que aparecen son de ella y el resto, de otra.

Las crías son mitad de cada padre. Un animal es de una raza a partir de 7/8 (87,5 %): cruzando siempre con la misma raza, a la tercera generación. Una raza que baja del 1 % se olvida. De cada gen de aspecto, la cría recibe al azar una de las dos copias de cada padre.

### Genes de aspecto de la vaca

| Gen | Variantes, de la que más manda a la que menos |
| --- | --- |
| `extension` | `black` (negro), `wild` (marrón), `red` (rojo) |
| `dilution` | `charolais` aclara con una copia y deja crema con dos; `none` no hace nada |
| `fawn` | `none`, `fawn` (café claro; hacen falta dos copias y ser marrón) |
| `pattern` | `hereford` (cara blanca), `solid` (liso), `piebald` (manchas) |
| `horns` | `polled` (sin cuernos), `horned` (con cuernos) |

## Machos y hembras

Bloque opcional `sexes` en el JSON de la especie. Sin él, la especie no los distingue.

```json
"sexes": {
  "male_share": 0.3,
  "male": { "genes": { "size": 0.4 }, "personality": { "boldness": 0.15 } },
  "female": { "genes": { "size": -0.35 } }
}
```

`male_share` es la parte de machos entre los que aparecen (0,5 si no se pone); las crías salen mitad y mitad. Lo de `male` y `female` se suma a los genes y a la personalidad de cada uno y no se hereda. En estas especies, para criar hacen falta un macho y una hembra (se puede apagar en la configuración).

## Cómo se suman

Lo que se nota de cada característica es: genes propios + media de sus razas en proporción + lo de su sexo, entre -1 y 3. Los genes propios se guardan aparte: cambiar el JSON de una raza cambia a sus animales.

## Desde Java

Todo en `Individuals`. Estos funcionan también en el cliente:

- `breedOf(entidad)`: su raza, o vacío si es cruzado. `ancestryOf(entidad)`: todas sus razas y en qué parte.
- `sexOf(entidad)`: su sexo, o vacío si su especie no los distingue.
- `lineageOf(entidad)`: todo lo anterior, sus genes de aspecto y un número propio (`seed`) para dibujos al azar. No mira la configuración.
- `shape(entidad, id, porDefecto)`: un valor de `shape`, en proporción a sus razas.

Solo en el servidor: `genesOf` (propios) y `totalGenesOf` (los que se notan). `factor` ya usa los segundos.
