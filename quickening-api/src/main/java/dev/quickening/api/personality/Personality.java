package dev.quickening.api.personality;

import dev.quickening.api.core.EcoMath;

import java.util.Arrays;
import java.util.Locale;
import java.util.random.RandomGenerator;

/**
 * Personalidad de un individuo. Es inmutable: para cambiarla se crea otra.
 * Las crias la heredan de sus padres con algo de variacion (ver {@link #inherit}).
 */
public final class Personality {
    public static final Personality NEUTRAL = uniform(0.5f);

    private final float[] values;

    private Personality(float[] values) {
        this.values = values;
    }

    public static Personality uniform(float value) {
        float[] v = new float[Trait.all().length];
        Arrays.fill(v, EcoMath.clamp01(value));
        return new Personality(v);
    }

    public static Personality of(float[] values) {
        if (values.length != Trait.all().length) {
            throw new IllegalArgumentException("Se esperaban " + Trait.all().length + " rasgos y llegaron " + values.length);
        }
        float[] v = new float[values.length];
        for (int i = 0; i < v.length; i++) v[i] = EcoMath.clamp01(values[i]);
        return new Personality(v);
    }

    /** Personalidad aleatoria alrededor de 0.5, con una dispersion normal de {@code spread}. */
    public static Personality random(RandomGenerator rng, float spread) {
        float[] v = new float[Trait.all().length];
        for (int i = 0; i < v.length; i++) {
            v[i] = EcoMath.clamp01(0.5f + (float) rng.nextGaussian() * spread);
        }
        return new Personality(v);
    }

    /** Herencia: cada rasgo es una mezcla al azar de los dos padres mas una pequena mutacion. */
    public static Personality inherit(Personality mother, Personality father, RandomGenerator rng, float mutation) {
        float[] v = new float[Trait.all().length];
        for (int i = 0; i < v.length; i++) {
            float t = rng.nextFloat();
            float mixed = EcoMath.lerp(mother.values[i], father.values[i], t);
            v[i] = EcoMath.clamp01(mixed + (float) rng.nextGaussian() * mutation);
        }
        return new Personality(v);
    }

    public float get(Trait trait) {
        return values[trait.ordinal()];
    }

    public Personality with(Trait trait, float value) {
        float[] v = values.clone();
        v[trait.ordinal()] = EcoMath.clamp01(value);
        return new Personality(v);
    }

    public float[] toArray() {
        return values.clone();
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Personality p && Arrays.equals(values, p.values);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(values);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder("Personality{");
        for (Trait t : Trait.all()) {
            if (t.ordinal() > 0) sb.append(", ");
            sb.append(t.name().toLowerCase(Locale.ROOT)).append('=')
                    .append(String.format(Locale.ROOT, "%.2f", values[t.ordinal()]));
        }
        return sb.append('}').toString();
    }
}
