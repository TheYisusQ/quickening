package dev.quickening.api.genetics;

import dev.quickening.api.personality.Trait;

import java.util.Map;

/**
 * En que se diferencian machos y hembras de una especie.
 *
 * @param maleShare parte de machos entre los que aparecen (las crias, siempre mitad y mitad)
 * @param male      lo propio de los machos
 * @param female    lo propio de las hembras
 */
public record Sexes(float maleShare, Shift male, Shift female) {
    public Sexes {
        if (!(maleShare >= 0f && maleShare <= 1f)) throw new IllegalArgumentException("male_share debe estar entre 0 y 1: " + maleShare);
    }

    public Shift of(Sex sex) {
        return sex == Sex.MALE ? male : female;
    }

    /** Lo que se suma a los genes y a la personalidad de cada uno. Lo que no se nombra no cambia. */
    public record Shift(Map<Gene, Float> genes, Map<Trait, Float> personality) {
        public static final Shift NONE = new Shift(Map.of(), Map.of());

        public Shift {
            genes = Map.copyOf(genes);
            personality = Map.copyOf(personality);
            genes.forEach((g, v) -> check(g.key(), v));
            personality.forEach((t, v) -> check(t.name(), v));
        }

        static void check(String name, float v) {
            if (!(v >= -1f && v <= 1f)) throw new IllegalArgumentException(name + " debe estar entre -1 y 1: " + v);
        }
    }
}
