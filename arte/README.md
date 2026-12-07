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
`right_ear`/`left_ear` (pivote en la raíz: en la cara pegada a la cabeza, en el borde de atrás y a media altura;
en reposo salen hacia los lados: rotación [-38.5, ∓66.7, ±20.9], es decir, unos 72° hacia
fuera, 20° de caída y 15° de giro para que el rosa mire hacia delante y un poco abajo),
`right_eyelid`/`left_eyelid` (pivote en el borde de arriba: escalar en Y cierra el ojo)
y `right_pupil`/`left_pupil` (pivote en el centro). `herramientas/orejas_dentro.py` mide cuánto
de cada oreja queda dentro de la cabeza al girarla en cada eje (de ahí los límites de las orejas
en el juego). En la textura, las orejas pintadas
de la cabeza son ahora pelo, la zona de los ojos es blanca, las orejas usan box UV en
(0,40) y (8,40), con el rosa en la cara interior y pelo en la exterior, y el párpado y la pupila usan UV por cara en (16,40) y (18,40).
`herramientas/vaca_ojos_orejas.py` hace estos cambios y `herramientas/VistaPrevia.java`
dibuja una vista de comprobación (solo necesita el JDK:
`java arte/herramientas/VistaPrevia.java <modelo.bbmodel> <salida.png> 35 20`).

**Licencia:** la textura `vaca.png` (y el modelo de partida) son de Mojang/Minecraft
(`textures/entity/cow/cow_temperate.png`). Sirven como referencia en este repo privado,
pero **no se pueden distribuir dentro del mod tal cual**: antes de publicar hay que hacer
una textura propia o pedir la del juego en tiempo de ejecución.

## Cría de vaca

`blockbench/vaca_cria/vaca_cria.bbmodel` es el modelo de la cría de vaca de Minecraft 26.3
(`BabyCowModel.createBodyLayer()`: en 26.3 la cría tiene su propio modelo, no es la adulta
escalada) en el mismo formato que la adulta: **GeckoLib Animated Model** (`geckolib_model`,
tipo *Entity*, formato 5.0, box UV, modid `quickening_wildlife`), con el paso de Java a
Blockbench X → −X, Y → 24 − Y y los huesos con los nombres de Minecraft: `head` (con
cuernos y hocico), `body`, `right_front_leg`, `left_front_leg`, `right_hind_leg`,
`left_hind_leg`. Sin animaciones. La textura `vaca_cria.png` es la de la cría templada
(`textures/entity/cow/cow_temperate_baby.png`) con los mismos cambios que la adulta, y va
también dentro del .bbmodel. `herramientas/vaca_cria_bbmodel.py` genera el .bbmodel desde la
textura, y `vista_previa.png` es una imagen de comprobación hecha con `VistaPrevia.java`.

Piezas nuevas, como en la adulta, en huesos hijos de `head`: `right_ear`/`left_ear` (caja
1x2x2 sobre la oreja pintada, con la misma rotación de reposo que la adulta),
`right_eyelid`/`left_eyelid` (el ojo de la cría dobla la esquina de la cabeza, así que el
párpado es un cubo en la esquina, con pivote en el borde de arriba) y
`right_pupil`/`left_pupil` (1x1, pivote en el centro). Cambios de textura: ojos en blanco
(columna de delante y píxel de arriba del lado), orejas pintadas convertidas en pelo, orejas
en box UV en (0,40) y (8,40) con el dibujo en la cara interior, párpado en (16,40)-(17,40) y
pupila en (18,40).

`herramientas/textura_animal.py` (antes `textura_vaca.py`) hace los cambios de textura de
todos los animales animados (solo con la biblioteca estándar de Python, sin Pillow) y es lo que
usan `vaca_ojos_orejas.py`, `vaca_cria_bbmodel.py` y `animal_bbmodel.py`. Son los mismos que hace
el mod en el juego (`AnimalTextureEdit.java`); si se cambia uno hay que cambiar el otro (las
pruebas lo comprueban).

**Licencia:** `vaca_cria.png` y el modelo de partida son de Mojang/Minecraft. Están aquí como
referencia en este repo privado y **no se reparten** dentro del mod.

## Oveja y cría de oveja

`blockbench/oveja/oveja.bbmodel` es `SheepModel` de 26.3 con la lana de `SheepFurModel` en
huesos hijos (`wool_head`, `wool_body`, `wool_*_leg`) y una segunda textura para ella
(`oveja_sublana.png` es la subcapa de lana editada, de referencia). `blockbench/oveja_cria/`
es la cría (`BabySheepModel`). Como la vaca: orejas, párpados y pupilas en huesos hijos de
`head`, orejas pintadas convertidas en lana de la cara, ojos en blanco y orejas, párpado y
pupila en (0,40), (8,40), (16,40) y (18,40). La cría no tiene orejas pintadas: las suyas
(1x1x2) son de piel de la cara con el rosa de la nariz dentro.

## Cerdo y cría de cerdo

`blockbench/cerdo/cerdo.bbmodel` es `PigModel` de 26.3 con la montura (el modelo inflado 0,5)
en huesos `saddle_*`; `cerdo_frio.bbmodel` añade el abrigo del cerdo frío. `cerdo.png`,
`cerdo_calido.png` y `cerdo_frio.png` son las tres variantes editadas. `blockbench/cerdo_cria/`
es la cría (`BabyPigModel`, textura de 32x32 ampliada a 64x64 con la zona nueva abajo). Los
cambios son los de la vaca; las orejas pintadas cambian de tamaño según la variante, así que se
convierte en pelo la zona de todas.

`herramientas/animal_bbmodel.py <tipo> <textura.png> <salida.bbmodel> <salida.png> [<capa.png>]`
genera estos .bbmodel (tipos `oveja`, `oveja_cria`, `cerdo`, `cerdo_frio`, `cerdo_cria`) a partir
de la geometría de Java y la textura de Minecraft, y `VistaPrevia.java` ya lee varias texturas
e `inflate`.

**Licencia:** las texturas y los modelos de partida de la oveja y el cerdo son de Mojang/Minecraft.
Están aquí como referencia en este repo privado y **no se reparten** dentro del mod: el mod los
compone en tiempo de ejecución.
