# Quickening

*Quickening* es, en inglés, el momento en que algo cobra vida.

Quickening reemplaza la IA de las criaturas de Minecraft para que se comporten como animales de verdad. Van en manada o solas, forman cadenas alimenticias, se defienden y, en general, buscan "sobrevivir". Comen, beben, descansan, duermen, juegan y luchan.

Está en beta, para Minecraft 26.3 con NeoForge. Los cambios de cada versión están en [`CHANGELOG.md`](CHANGELOG.md).

## Los mods

| Carpeta | Mod | Qué hace | Licencia |
| --- | --- | --- | --- |
| [`quickening-api/`](quickening-api/) | Quickening API | El motor: percepción, necesidades, decisión, memoria, movimiento y formato de datapack. Por sí solo no cambia el juego | LGPL-3.0 |
| [`quickening-wildlife/`](quickening-wildlife/) | Quickening: Wildlife | Los animales del Overworld y el Nether | GPL-3.0 |
| [`quickening-nightfall/`](quickening-nightfall/) | Quickening: Nightfall | Los enemigos de las tres dimensiones, los gólems, el ghast feliz y el allay | GPL-3.0 |

Wildlife y Nightfall necesitan Quickening API de su misma versión, y Wildlife también GeckoLib. Se pueden usar juntos o por separado.

## Para modders

- **Con un datapack:** cada especie es un archivo JSON. Puedes cambiar las que ya existen o añadir criaturas de otros mods sin escribir código.
- **Con Java:** puedes registrar comportamientos, necesidades y feromonas propios desde tu mod.

Empieza por el [README de Quickening API](quickening-api/README.md). Los campos de movimiento, rutas y vista están en [`docs/json-movimiento-vision.md`](docs/json-movimiento-vision.md), y los de diferencias entre individuos en [`docs/json-stats.md`](docs/json-stats.md). Para apagar lo que Minecraft hace por su cuenta, [`docs/json-vanilla-off.md`](docs/json-vanilla-off.md).

## Compilar

Es un solo proyecto Gradle con un subproyecto por mod. Desde esta carpeta:

```
gradlew build
```

Hace falta Java 21 o superior para arrancar Gradle (`JAVA_HOME`). Gradle descarga solo el Java 25 que pide Minecraft 26.3.

Si un antivirus intercepta las conexiones HTTPS en Windows, Java no se fía de su certificado y Gradle no puede descargar nada. Solución: añadir esta línea a `C:\Users\<usuario>\.gradle\gradle.properties` (o pasarla con `-D` al ejecutar Gradle):

```
org.gradle.jvmargs=-Xmx2G -Djavax.net.ssl.trustStoreType=Windows-ROOT
```

Los `.jar` quedan en la carpeta `build/libs/` de cada mod.

## Enlaces

- Quickening API en CurseForge: https://www.curseforge.com/minecraft/mc-mods/quickening-api
- Quickening: Wildlife en CurseForge: https://www.curseforge.com/minecraft/mc-mods/quickening-wildlife
- Errores y comentarios: https://github.com/TheYisusQ/quickening/issues
