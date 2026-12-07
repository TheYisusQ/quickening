# Diseño de Quickening (resumen)

Resumen del diseño. Los detalles de cada parte están en los demás documentos de esta carpeta.

## Cerebro de cada criatura (Quickening API)

1. **Percepción:** vista, oído y olfato, con memoria a corto plazo.
2. **Necesidades:** hambre, sed, energía, sueño, seguridad, vida social y juego.
3. **Decisión por utilidad:** cada acción recibe una puntuación según las necesidades, lo que percibe y la personalidad. Gana la de mayor puntuación.
4. **Acciones:** moverse, comer, beber, dormir, huir, cazar, jugar, luchar.

Cada especie se define en JSON mediante datapacks: dieta, vida social, horario, reacción ante amenazas y territorio.

## Ideas clave

- Manadas con líder, animales solitarios y personalidad individual que se hereda.
- Los depredadores cazan cuando tienen hambre. Las presas evalúan el riesgo.
- Tolerancia: cada criatura recuerda a otros individuos y al jugador.
- Animaciones base hechas en Blockbench, más ajustes procedurales en el cliente: la cabeza sigue lo que mira, el cuerpo se adapta al terreno y hay reacciones a la lluvia, el frío y el calor.

## Rendimiento

- La IA tiene nivel de detalle: las criaturas lejanas piensan menos a menudo.
- Las decisiones se reparten entre varios ticks.
- La percepción usa una cuadrícula espacial.
- La animación se calcula solo en el cliente.

## Fases

1. Motor.
2. Cinco animales: lobo, oveja, conejo, vaca y zorro.
3. Animación de esos cinco.
4. Resto de animales.
5. Mobs hostiles y compatibilidad con otros mods. Plan de los hostiles: [hostiles.md](hostiles.md). Visión y giros para todos los mobs: [vision-y-giros.md](vision-y-giros.md). Rework de los animales: [rework-animales.md](rework-animales.md). Rutas nuevas: [rutas.md](rutas.md). Qué va en cada mod: [alcance.md](alcance.md). Pueblos con sociedad: [folk.md](folk.md).
