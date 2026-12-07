Archivos fuente de Blockbench (.bbmodel), texturas y bocetos, en estilo Minecraft.

## Vaca (base para Wildlife con GeckoLib)

`blockbench/vaca/vaca.bbmodel` es el modelo de la vaca templada de Minecraft 26.3
(`CowModel.createBaseCowModel()`) pasado a un proyecto de Blockbench en formato
**GeckoLib Animated Model** (`geckolib_model`, tipo *Entity*), sin animaciones.
Huesos con los nombres de Minecraft: `head` (con hocico y cuernos), `body` (girado
-90° en X en Blockbench, que equivale al `xRot = 90°` de Java), `right_hind_leg`,
`left_hind_leg`, `right_front_leg`, `left_front_leg`. `vista_previa.png` es una
imagen de comprobación.

Piezas nuevas del autor (2026-12-07), cada una en su propio hueso hijo de `head`:
`right_ear`/`left_ear` (pivote en la raíz, cara interior arriba y atrás),
`right_eyelid`/`left_eyelid` (pivote en el borde de arriba: escalar en Y cierra el ojo)
y `right_pupil`/`left_pupil` (pivote en el centro). En la textura, las orejas pintadas
de la cabeza son ahora pelo, la zona de los ojos es blanca, las orejas usan box UV en
(0,40) y (8,40), con el rosa en la cara interior y pelo en la exterior, y el párpado y la pupila usan UV por cara en (16,40) y (18,40).
`herramientas/vaca_ojos_orejas.py` hace estos cambios y `herramientas/vista_previa.py`
dibuja una vista de comprobación.

**Licencia:** la textura `vaca.png` (y el modelo de partida) son de Mojang/Minecraft
(`textures/entity/cow/cow_temperate.png`). Sirven como referencia en este repo privado,
pero **no se pueden distribuir dentro del mod tal cual**: antes de publicar hay que hacer
una textura propia o pedir la del juego en tiempo de ejecución.
