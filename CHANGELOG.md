# Cambios de Ecotone

## 0.3.0 (1 de diciembre de 2026)

Hacen falta los dos .jar de esta versión: `ecotone_api` y `ecotone_wildlife`. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior.

**Animales nuevos**
- **Vaca:** como la oveja: rebaño, pasta, bebe, duerme de noche y huye de los lobos.
- **Conejo:** vive en colonia, come plantas sueltas (no deja tierra), es muy asustadizo y huye de lobos, zorros, gatos y jugadores.
- **Zorro:** solitario. Con hambre caza conejos y gallinas, y huye de lobos, osos polares y jugadores. Sigue durmiendo de día como en el juego original.

**Agua**
- Los animales tienen sed. Buscan agua con la vista, la recuerdan unos minutos y van a beber. Si no saben dónde hay, exploran.

**Arreglos**
- Un lobo domesticado recupera toda su IA original (también pasear solo).

## 0.2.0 (1 de diciembre de 2026)

Primera versión para probar en una instancia propia del juego. Hacen falta los dos .jar: `ecotone_api` y `ecotone_wildlife`. Para Minecraft 26.3 con NeoForge 26.3.0.118 o superior.

**Animales**
- **Oveja:** pasta cuando tiene hambre (el césped se vuelve tierra y le vuelve a crecer la lana), pasea de día, descansa, duerme de noche y busca a su rebaño. Huye de los lobos y los monstruos. Si una ve el peligro o la atacan, avisa a las demás.
- **Lobo:** va en manada y sigue al más dominante. Si tiene hambre y no ve presas, recorre el terreno buscándolas. Caza ovejas, conejos y zorros. Avisa a la manada cuando ve una presa, y los que están cerca de la caza también comen. Huye de las llamas. Los lobos domesticados no cambian: siguen como en el juego original.

**Motor**
- Cada especie se define en un archivo JSON dentro de un datapack (`data/<espacio>/ecotone/species/`). Se puede ajustar sin tocar código y recargar con `/reload`.
- Comandos para ver qué piensa un animal: `/ecotone inspect <entidad>` y `/ecotone setneed <entidades> <necesidad> <0-1>`.

**Limitaciones conocidas**
- Los lobos domesticados ya no pasean solos cuando no siguen a su dueño (arreglado en 0.3.0).
- Las animaciones siguen siendo las de siempre.
