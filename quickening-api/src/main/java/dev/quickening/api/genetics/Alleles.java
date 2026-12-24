package dev.quickening.api.genetics;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.random.RandomGenerator;

/**
 * Genes de aspecto (color, cuernos...): dos copias de cada uno, una de cada padre. El motor solo los
 * guarda y los hereda; que copia manda y que se ve lo decide cada mod. Es inmutable.
 */
public final class Alleles {
    public static final Alleles NONE = new Alleles(new TreeMap<>());

    private final Map<String, List<String>> copies;

    private Alleles(TreeMap<String, List<String>> copies) {
        this.copies = Collections.unmodifiableMap(copies);
    }

    /** Cada gen con sus dos copias. */
    public static Alleles of(Map<String, List<String>> copies) {
        TreeMap<String, List<String>> m = new TreeMap<>();
        copies.forEach((gene, two) -> {
            if (two.size() != 2) throw new IllegalArgumentException("El gen " + gene + " necesita dos copias y tiene " + two.size());
            m.put(gene, List.copyOf(two));
        });
        return m.isEmpty() ? NONE : new Alleles(m);
    }

    /** Las de un individuo cualquiera de una raza: gen a (variante a frecuencia). */
    public static Alleles random(Map<String, Map<String, Float>> frequencies, RandomGenerator rng) {
        Map<String, List<String>> m = new TreeMap<>();
        for (var e : new TreeMap<>(frequencies).entrySet()) {
            if (!e.getValue().isEmpty()) m.put(e.getKey(), List.of(pick(e.getValue(), rng), pick(e.getValue(), rng)));
        }
        return of(m);
    }

    /** Las de una cria: una copia al azar de cada padre. Si a uno le falta un gen, las dos vienen del otro. */
    public static Alleles cross(Alleles mother, Alleles father, RandomGenerator rng) {
        TreeSet<String> genes = new TreeSet<>(mother.copies.keySet());
        genes.addAll(father.copies.keySet());
        Map<String, List<String>> m = new TreeMap<>();
        for (String gene : genes) {
            List<String> a = mother.copies.getOrDefault(gene, father.copies.get(gene));
            List<String> b = father.copies.getOrDefault(gene, a);
            m.put(gene, List.of(a.get(rng.nextInt(2)), b.get(rng.nextInt(2))));
        }
        return of(m);
    }

    private static String pick(Map<String, Float> frequencies, RandomGenerator rng) {
        TreeMap<String, Float> sorted = new TreeMap<>(frequencies);
        double total = 0;
        for (float f : sorted.values()) total += f;
        double roll = rng.nextDouble() * total;
        for (var e : sorted.entrySet()) {
            roll -= e.getValue();
            if (roll < 0) return e.getKey();
        }
        return sorted.lastKey();
    }

    /** Cuantas copias (0, 1 o 2) tiene de una variante. */
    public int count(String gene, String variant) {
        int n = 0;
        for (String v : copies.getOrDefault(gene, List.of())) if (v.equals(variant)) n++;
        return n;
    }

    public boolean isEmpty() {
        return copies.isEmpty();
    }

    /** Todos los genes con sus dos copias. No se puede modificar. */
    public Map<String, List<String>> copies() {
        return copies;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Alleles a && copies.equals(a.copies);
    }

    @Override
    public int hashCode() {
        return copies.hashCode();
    }

    @Override
    public String toString() {
        return "Alleles" + copies;
    }
}
