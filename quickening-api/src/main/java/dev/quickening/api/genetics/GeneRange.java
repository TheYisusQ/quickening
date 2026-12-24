package dev.quickening.api.genetics;

/**
 * Cuanto cambia una caracteristica en una especie.
 *
 * @param wild variacion natural hacia cada lado (0.15 = de un 15 % menos a un 15 % mas que la media)
 * @param max  mejora maxima criando (0.45 = un 45 % mas que la media); nunca menor que {@code wild}
 * @param low  variacion hacia abajo, si no es la misma que hacia arriba (0.2 = hasta un 20 % menos)
 */
public record GeneRange(float wild, float max, float low) {
    public GeneRange(float wild, float max) {
        this(wild, max, wild);
    }

    public GeneRange {
        if (!(wild >= 0f && wild < 1f)) throw new IllegalArgumentException("wild debe estar entre 0 y 1 (sin llegar a 1): " + wild);
        if (!(max >= wild && max <= 10f)) throw new IllegalArgumentException("max debe estar entre wild y 10: " + max);
        if (!(low >= 0f && low < 1f)) throw new IllegalArgumentException("low debe estar entre 0 y 1 (sin llegar a 1): " + low);
    }

    /** Multiplicador sobre la media de la especie para un gen: 1 = como la media. */
    public float factor(float gene) {
        if (gene < 0f) return 1f + low * Math.max(-Genes.WILD_LIMIT, gene);
        if (gene <= Genes.WILD_LIMIT) return 1f + wild * gene;
        float bred = Math.min(1f, (gene - Genes.WILD_LIMIT) / (Genes.BRED_LIMIT - Genes.WILD_LIMIT));
        return 1f + wild + (max - wild) * bred;
    }
}
