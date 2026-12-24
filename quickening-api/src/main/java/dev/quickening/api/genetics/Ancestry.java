package dev.quickening.api.genetics;

import dev.quickening.api.core.EcoId;

import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * De que razas viene un individuo y en que parte (suman 1). Es inmutable. Conserva las razas que no
 * conoce: si se quita un datapack y se vuelve a poner, el animal sigue siendo el mismo.
 */
public final class Ancestry {
    /** A partir de esta parte se considera de esa raza: tres cruces seguidos con ella (7/8). */
    public static final float PUREBRED = 0.875f;
    /** Por debajo de esto, una raza lejana se olvida. */
    private static final float FORGOTTEN = 0.01f;
    public static final Ancestry NONE = new Ancestry(new TreeMap<>());

    private final Map<EcoId, Float> parts;

    private Ancestry(TreeMap<EcoId, Float> parts) {
        this.parts = Collections.unmodifiableMap(parts);
    }

    /** De raza pura. */
    public static Ancestry of(EcoId breed) {
        return of(Map.of(breed, 1f));
    }

    /** De varias razas: descarta lo que no llega al 1 % y ajusta el resto para que sume 1. */
    public static Ancestry of(Map<EcoId, Float> parts) {
        double all = 0, kept = 0;
        for (float v : parts.values()) if (v > 0f && Float.isFinite(v)) all += v;
        TreeMap<EcoId, Float> m = new TreeMap<>();
        for (var e : parts.entrySet()) {
            float v = e.getValue();
            if (!(v > 0f) || !Float.isFinite(v) || v / all < FORGOTTEN) continue;
            m.put(e.getKey(), v);
            kept += v;
        }
        if (m.isEmpty()) return NONE;
        double total = kept;
        m.replaceAll((id, v) -> (float) (v / total));
        return new Ancestry(m);
    }

    /** La de una cria: la mitad de cada padre. Si uno no tiene razas, cuenta solo el otro. */
    public static Ancestry mix(Ancestry a, Ancestry b) {
        if (a.isEmpty()) return b;
        if (b.isEmpty()) return a;
        Map<EcoId, Float> m = new TreeMap<>();
        a.parts.forEach((id, v) -> m.merge(id, v * 0.5f, Float::sum));
        b.parts.forEach((id, v) -> m.merge(id, v * 0.5f, Float::sum));
        return of(m);
    }

    public boolean isEmpty() {
        return parts.isEmpty();
    }

    /** Que parte tiene de una raza (0 a 1). */
    public float share(EcoId breed) {
        return parts.getOrDefault(breed, 0f);
    }

    /** Su raza, si tiene al menos 7/8 de ella; vacio si es cruzado. */
    public Optional<EcoId> main() {
        for (var e : parts.entrySet()) if (e.getValue() >= PUREBRED - 1.0E-4f) return Optional.of(e.getKey());
        return Optional.empty();
    }

    /** Todas sus razas con su parte, en orden de id. No se puede modificar. */
    public Map<EcoId, Float> parts() {
        return parts;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Ancestry a && parts.equals(a.parts);
    }

    @Override
    public int hashCode() {
        return parts.hashCode();
    }

    @Override
    public String toString() {
        return "Ancestry" + parts;
    }
}
