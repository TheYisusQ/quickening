package dev.quickening.api.genetics;

import java.util.Map;

/**
 * Que caracteristicas varian en una especie y cuanto (bloque {@code stats} de su JSON). Las que no
 * se nombran son iguales en todos sus individuos.
 */
public record StatRanges(Map<Gene, GeneRange> ranges) {
    public static final StatRanges NONE = new StatRanges(Map.of());

    public StatRanges {
        ranges = Map.copyOf(ranges);
    }

    public boolean isEmpty() {
        return ranges.isEmpty();
    }

    /** Multiplicador de una caracteristica para un individuo; 1 si en su especie no varia. */
    public float factor(Gene gene, Genes genes) {
        GeneRange r = ranges.get(gene);
        return r == null ? 1f : r.factor(genes.get(gene));
    }
}
