package dev.quickening.api.path;

/**
 * Por donde se puede nadar o volar, visto por un tipo de cuerpo. Es el equivalente en 3D de
 * {@link Terrain}: aqui no hay suelo, cada bloque es libre (agua para los que nadan, aire para los
 * que vuelan) o no lo es.
 */
public interface Volume {
    /** Valor de {@link #cost} cuando no se puede estar ahi. */
    float BLOCKED = -1f;

    /**
     * Coste extra de que una parte del cuerpo ocupe este bloque (0 = normal, mas = se evita), o un
     * valor negativo si no se puede (pared, fuera del agua para un pez, agua para un pajaro...).
     */
    float cost(int x, int y, int z);
}
