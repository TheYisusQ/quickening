Archivos fuente de Blockbench (.bbmodel), texturas y bocetos, en estilo Minecraft.

## Vaca (base para Wildlife con GeckoLib)

`blockbench/vaca/vaca.bbmodel` es el modelo de la vaca templada de Minecraft 26.3
(`CowModel.createBaseCowModel()`) pasado a un proyecto de Blockbench en formato
**GeckoLib Animated Model** (`geckolib_model`, tipo *Entity*), sin animaciones.
Huesos con los nombres de Minecraft: `head` (con hocico y cuernos), `body` (girado
-90° en X en Blockbench, que equivale al `xRot = 90°` de Java), `right_hind_leg`,
`left_hind_leg`, `right_front_leg`, `left_front_leg`. `vista_previa.png` es una
imagen de comprobación.

**Licencia:** la textura `vaca.png` (y el modelo de partida) son de Mojang/Minecraft
(`textures/entity/cow/cow_temperate.png`). Sirven como referencia en este repo privado,
pero **no se pueden distribuir dentro del mod tal cual**: antes de publicar hay que hacer
una textura propia o pedir la del juego en tiempo de ejecución.
