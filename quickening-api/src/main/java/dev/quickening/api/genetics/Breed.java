package dev.quickening.api.genetics;

import dev.quickening.api.core.EcoId;
import dev.quickening.api.personality.Trait;

import java.util.HashMap;
import java.util.Map;

/**
 * Una raza de una especie.
 *
 * @param entity      tipo de entidad ({@code minecraft:cow})
 * @param weight      lo comun que es donde ningun bioma de {@code biomes} coincide
 * @param biomes      lo comun que es en cada bioma o {@code #etiqueta}; si coinciden varios, el mayor
 * @param genes       media de la raza en cada gen, respecto a la especie
 * @param spread      cuanto varian los genes entre los suyos
 * @param personality lo que se suma a cada rasgo
 * @param alleles     gen de aspecto a (variante a frecuencia)
 * @param shape       numeros libres para otros mods; el motor no los interpreta
 */
public record Breed(EcoId id, EcoId entity, float weight, Map<String, Float> biomes, Map<Gene, Float> genes,
                    float spread, Map<Trait, Float> personality, Map<String, Map<String, Float>> alleles,
                    Map<EcoId, Float> shape) {
    public static final float DEFAULT_SPREAD = 0.2f;

    public Breed {
        positive("weight", weight);
        biomes = Map.copyOf(biomes);
        biomes.forEach(Breed::positive);
        genes = Map.copyOf(genes);
        genes.forEach((g, v) -> Sexes.Shift.check(g.key(), v));
        if (!(spread >= 0f && spread <= 1f)) throw new IllegalArgumentException("spread debe estar entre 0 y 1: " + spread);
        personality = Map.copyOf(personality);
        personality.forEach((t, v) -> Sexes.Shift.check(t.name(), v));
        Map<String, Map<String, Float>> m = new HashMap<>();
        alleles.forEach((gene, variants) -> {
            float total = 0;
            for (var e : variants.entrySet()) {
                positive(gene + "/" + e.getKey(), e.getValue());
                total += e.getValue();
            }
            if (!(total > 0f)) throw new IllegalArgumentException("El gen " + gene + " no tiene ninguna variante con frecuencia");
            m.put(gene, Map.copyOf(variants));
        });
        alleles = Map.copyOf(m);
        shape = Map.copyOf(shape);
    }

    private static void positive(String name, float v) {
        if (!(v >= 0f && Float.isFinite(v))) throw new IllegalArgumentException(name + " no puede ser negativo: " + v);
    }
}
