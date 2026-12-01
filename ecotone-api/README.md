# Ecotone API

El motor de IA de Ecotone. Por sí solo no cambia el juego: lo usan otros mods, como Ecotone: Wildlife, para dar comportamiento a las criaturas.

- **Mod ID:** `ecotone_api`
- **Versión:** 0.1.0+26.3 (Minecraft 26.3, NeoForge 26.3.0.118, Java 25)
- **Licencia:** LGPL-3.0 (textos en `COPYING` y `COPYING.LESSER`)
- **Paquete Java:** `dev.ecotone.api`

## Estado

Núcleo del motor terminado y probado (15 pruebas). Aún no está conectado a las criaturas del juego.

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

`EcotoneApiMod` es la única clase que toca NeoForge por ahora: congela los registros al terminar la carga.

## Próximo paso

1. Adjuntar un `EcoBrain` a cada criatura (data attachments de NeoForge) y guardarlo en el mundo.
2. Percepción real en el mundo usando la cuadrícula espacial.
3. Comportamientos que ejecutan cada acción (moverse, comer, huir, dormir).
4. Cargar perfiles de especie desde JSON en datapacks.
5. Herramienta de depuración para ver en el juego qué piensa cada criatura.

## Compilar

Desde la carpeta `Ecotone`:

```
gradlew :ecotone-api:build
```

El JAR queda en `ecotone-api/build/libs/`.
