# Ecotone

Un ecotono es la zona donde se mezclan dos ecosistemas. Ecotone reemplaza la IA de las criaturas de Minecraft para que se comporten como animales de verdad. Van en manada o solas, forman cadenas alimenticias, se defienden y toleran a otras criaturas. Comen, beben, descansan, duermen, juegan y luchan. Sus animaciones reaccionan al entorno.

Estado: versión 0.16.1. Ecotone: Wildlife controla los 37 animales del Overworld y el primer hostil (el husk) con un único sistema, cada uno con un instinto de peligro acorde a su entorno: comen, beben, duermen, van en grupo, cazan y huyen. Las abejas usan el sistema de feromonas de la API (rastro, alarma, hogar). La domesticación está desactivada (configurable por animal) hasta su rework.

## Entregas

`gradlew entregar` copia los .jar de la versión actual a `entregas/<versión>/` junto con `CHANGELOG.md`. Nunca sobrescribe: antes de cada entrega hay que subir `mod_version` en `gradle.properties`. Todos los mods llevan la misma versión.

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

## Mods del proyecto

| Carpeta | Mod | Qué hace | Licencia prevista |
| --- | --- | --- | --- |
| `ecotone-api/` | Ecotone API | El motor: percepción, necesidades, decisión, memoria, formato de datapack y API para otros mods | LGPL-3.0 |
| `ecotone-wildlife/` | Ecotone: Wildlife | Aplica el motor a las criaturas de Minecraft | GPL-3.0 |
| `ecotone-nightfall/` | Ecotone: Nightfall | Los enemigos de las tres dimensiones y los gólems (de momento, solo la base; plan en `docs/nightfall.md`) | GPL-3.0 |

Las criaturas de otros mods tendrán compatibilidad opcional, mediante datapacks o addons. La idea es que la comunidad pueda crear sus propios addons y, con el tiempo, incluir soporte nativo para los mods más importantes.

## Otras carpetas

- `docs/`: diseño y decisiones.
- `arte/`: modelos y texturas de Blockbench, en estilo Minecraft.
- `referencias/`: material de inspiración. Nada de código ni assets ajenos.

## Enlaces

- Repositorio (privado): https://github.com/TheYisusQ/ecotone
- Documento de diseño completo: (documento de diseño privado)
- Guía general de proyectos: `../GUIA-GENERAL.md`
