# Quickening: Nightfall

Los enemigos de Minecraft en las tres dimensiones, y los gólems, con el motor Quickening API. Más listos y más peligrosos que en Minecraft.

- **Mod ID:** `quickening_nightfall`
- **Versión:** 0.16.1+26.3
- **Licencia:** GPL-3.0 (texto en `COPYING`), con un permiso adicional para combinarlo con Minecraft, NeoForge y otros mods (`LICENSE-EXCEPTION.txt`)
- **Paquete Java:** `dev.quickening.nightfall`
- **Necesita:** Quickening API de la misma versión

## Estado

Solo la base del mod: carga, pero todavía no cambia ningún mob. El husk sigue en Quickening: Wildlife hasta que se mueva aquí con su propio rework.

El plan está en [`../docs/nightfall.md`](../docs/nightfall.md) y el diseño completo en [`../docs/hostiles.md`](../docs/hostiles.md). Qué mobs lleva: [`../docs/alcance.md`](../docs/alcance.md).

Cuando haya mobs, irán como en Wildlife:

- Especies en JSON: `src/main/resources/data/quickening_nightfall/quickening/species/`.
- Comportamientos propios: `src/main/java/dev/quickening/nightfall/behavior/`.

## Probar

Desde la carpeta `Quickening`:

```
gradlew :quickening-nightfall:runClient
```
