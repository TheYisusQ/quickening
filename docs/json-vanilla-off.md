# Apagar lo que Minecraft decide por su cuenta

Quickening apaga la IA de Minecraft de las criaturas que controla: sus órdenes y su cerebro. Pero algunas clases de Minecraft deciden cosas fuera de ahí: el caballo que se pone a comer al azar, el que se encabrita con un golpe... El bloque `vanilla_off` del JSON de una especie dice cuáles se apagan y cuándo.

```json
"vanilla_off": {
  "horse_graze": "always",
  "rear_on_hit": "always",
  "ambient_sound": ["quickening:sleep", "quickening_wildlife:stalk"]
}
```

- `"always"`: apagado siempre.
- Una lista de acciones: apagado solo mientras hace una de ellas.
- Lo que no se nombra sigue como en Minecraft.

Con jinete, o mientras una acción le devuelve el control a Minecraft (`VanillaBrain`, `VanillaRoutine`), no se apaga nada.

| Id | Qué es |
| --- | --- |
| `horse_graze` | Caballos, burros, mulas y camellos: ponerse a comer al azar sobre la hierba, quietos 2,5 s. |
| `rear_on_hit` | Caballos, burros y mulas: encabritarse al recibir un golpe, quietos 1 s. |
| `pick_up_loot` | Coger objetos del suelo. |
| `ambient_sound` | Los sonidos que hace cada cierto tiempo. |

Un id mal escrito, o de un mod que no está instalado, sale como aviso en el registro al cargar.

## Añadir los de tus criaturas

1. Da de alta el id al arrancar: `VanillaSwitches.register(EcoId.of("mimod", "fox_wake"))`.
2. En un mixin de tu mod sobre la clase de Minecraft, deja pasar la llamada solo si `VanillaSwitches.allows(mob, id)`.
3. Apágalo en el JSON de la especie, con su espacio de nombres: `"mimod:fox_wake": "always"`.
