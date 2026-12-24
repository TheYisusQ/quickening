package dev.quickening.api.genetics;

/**
 * Cuanto cambia una caracteristica en una especie.
 *
 * @param wild variacion natural hacia cada lado (0.15 = de un 15 % menos a un 15 % mas que la media)
 * @param max  mejora maxima criando (0.45 = un 45 % mas que la media); nunca menor que {@code wild}
 */
public record GeneRange(float wild, float max) {
    public GeneRange {
        if (!(wild >= 0f && wild < 1f)) throw new IllegalArgumentException("wild debe estar entre 0 y 1 (sin llegar a 1): " + wild);
        if (!(max >= wild && max <= 10f)) throw new IllegalArgumentException("max debe estar entre wild y 10: " + max);
    }

    /** Multiplicador sobre la media de la especie para un gen: 1 = como la media. */
    public float factor(float gene) {
        if (gene <= Genes.WILD_LIMIT) return 1f + wild * Math.max(-Genes.WILD_LIMIT, gene);
        float bred = Math.min(1f, (gene - Genes.WILD_LIMIT) / (Genes.BRED_LIMIT - Genes.WILD_LIMIT));
        return 1f + wild + (max - wild) * bred;
    }
}
