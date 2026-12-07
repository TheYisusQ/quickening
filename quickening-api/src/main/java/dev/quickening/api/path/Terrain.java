package dev.quickening.api.path;

/**
 * Por donde se puede andar, visto por un tipo de cuerpo. Es Java puro: la capa de Minecraft lo
 * implementa leyendo los bloques, y las pruebas con mapas inventados.
 *
 * <p>Las coordenadas son de bloque. "Estar en (x, y, z)" quiere decir tener los pies en ese bloque.
 */
public interface Terrain {
    /** Valor de {@link #standCost} cuando no se puede estar ahi. */
    float BLOCKED = -1f;

    /**
     * Coste extra de estar con los pies en este bloque (0 = normal, mas = se evita), o un valor
     * negativo si no se puede: no hay suelo, no cabe la altura del cuerpo o es peligroso.
     */
    float standCost(int x, int y, int z);

    /** Si el cuerpo puede pasar por este bloque (aire, hierba alta...), para saltar o caer. */
    boolean clear(int x, int y, int z);

    /**
     * Altura exacta del suelo cuando se esta con los pies en este bloque (por ejemplo y - 0,5
     * encima de una losa). Sirve para saber si un escalon se puede subir de un salto.
     */
    default double floor(int x, int y, int z) {
        return y;
    }
}
