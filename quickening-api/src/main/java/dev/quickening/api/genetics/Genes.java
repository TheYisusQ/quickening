package dev.quickening.api.genetics;

import dev.quickening.api.core.EcoMath;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.random.RandomGenerator;

/**
 * Los genes de un individuo: un numero por {@link Gene}. 0 es la media de su especie, de -1 a 1 es
 * lo que se da en la naturaleza y de 1 a {@link #BRED_LIMIT} solo se alcanza criando. Cuanto vale eso
 * en cada especie lo dice su {@link GeneRange}; por eso se pueden cruzar especies distintas.
 * Es inmutable.
 */
public final class Genes {
    /** Tope en la naturaleza (y, en negativo, el minimo siempre). */
    public static final float WILD_LIMIT = 1f;
    /** Tope criando. */
    public static final float BRED_LIMIT = 3f;
    /** Dispersion de los salvajes: uno de cada diez pasa de 0,5. */
    public static final float WILD_SPREAD = 0.4f;
    /** Variacion al azar de cada cria respecto a la media de sus padres. */
    static final float MUTATION = 0.2f;
    /** Cuanto tiran hacia la media de la especie las crias sin intervencion de un jugador. */
    static final float WILD_PULL = 0.3f;

    public static final Genes NEUTRAL = new Genes(new float[Gene.all().length]);

    private final float[] values;

    private Genes(float[] values) {
        this.values = values;
    }

    /** Un salvaje cualquiera. */
    public static Genes random(RandomGenerator rng) {
        return random(rng, WILD_SPREAD);
    }

    /** Un salvaje cualquiera, con otra dispersion (la de su raza). */
    public static Genes random(RandomGenerator rng, float spread) {
        float[] v = new float[Gene.all().length];
        for (int i = 0; i < v.length; i++) {
            v[i] = EcoMath.clamp((float) rng.nextGaussian() * spread, -WILD_LIMIT, WILD_LIMIT);
        }
        return new Genes(v);
    }

    /**
     * Cria de un cruce buscado por un jugador: la media de los padres mas una variacion. Por encima
     * de lo natural, las variaciones a mejor se encogen hasta ser cero en {@code limit}, asi que cada
     * mejora cuesta mas que la anterior.
     */
    public static Genes breed(Genes mother, Genes father, RandomGenerator rng, float limit) {
        return breed(mother, father, rng, limit, new float[mother.values.length]);
    }

    /**
     * Igual, para una cria con algo de fabrica (su raza y su sexo).
     *
     * @param shift lo que se le suma a cada gen, por {@link Gene#ordinal}: el freno y el limite se
     *              miran sobre el total, pero lo que devuelve son sus genes propios, sin sumarlo
     */
    public static Genes breed(Genes mother, Genes father, RandomGenerator rng, float limit, float[] shift) {
        float natural = EcoMath.clamp(limit, WILD_LIMIT, BRED_LIMIT);
        float[] v = new float[mother.values.length];
        for (int i = 0; i < v.length; i++) {
            // Lo que ya da la raza no cuenta como pasarse del limite
            float top = Math.max(natural, Math.min(BRED_LIMIT, shift[i]));
            float mid = (mother.values[i] + father.values[i]) * 0.5f + shift[i];
            float change = (float) rng.nextGaussian() * MUTATION;
            if (change > 0f && mid > WILD_LIMIT) {
                change *= top <= WILD_LIMIT ? 0f : Math.max(0f, (top - mid) / (top - WILD_LIMIT));
            }
            v[i] = limit(Math.min(mid + change, top) - shift[i]);
        }
        return new Genes(v);
    }

    /**
     * Cria nacida sin intervencion de un jugador: tira un poco hacia la media y no sale de lo natural,
     * para que una poblacion no se dispare con los anos.
     */
    public static Genes breedWild(Genes mother, Genes father, RandomGenerator rng) {
        float[] v = new float[mother.values.length];
        for (int i = 0; i < v.length; i++) {
            float mid = (mother.values[i] + father.values[i]) * 0.5f * (1f - WILD_PULL);
            v[i] = EcoMath.clamp(mid + (float) rng.nextGaussian() * MUTATION, -WILD_LIMIT, WILD_LIMIT);
        }
        return new Genes(v);
    }

    /** Desde el guardado: lo que falta vale 0 y lo que no se conoce se ignora. */
    public static Genes of(Map<String, Float> saved) {
        float[] v = new float[Gene.all().length];
        for (Gene g : Gene.all()) v[g.ordinal()] = limit(saved.getOrDefault(g.key(), 0f));
        return new Genes(v);
    }

    /** Para guardar. */
    public Map<String, Float> toMap() {
        Map<String, Float> out = new LinkedHashMap<>();
        for (Gene g : Gene.all()) out.put(g.key(), get(g));
        return out;
    }

    public float get(Gene gene) {
        return values[gene.ordinal()];
    }

    /** Los genes con algo sumado a cada uno, por {@link Gene#ordinal}, sin salir de los limites. */
    public Genes plus(float[] shift) {
        float[] v = values.clone();
        for (int i = 0; i < v.length; i++) v[i] = limit(v[i] + shift[i]);
        return new Genes(v);
    }

    public Genes with(Gene gene, float value) {
        float[] v = values.clone();
        v[gene.ordinal()] = limit(value);
        return new Genes(v);
    }

    private static float limit(float value) {
        return Float.isNaN(value) ? 0f : EcoMath.clamp(value, -WILD_LIMIT, BRED_LIMIT);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Genes g && Arrays.equals(values, g.values);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(values);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder("Genes{");
        for (Gene g : Gene.all()) {
            if (g.ordinal() > 0) sb.append(", ");
            sb.append(g.key()).append('=').append(String.format(Locale.ROOT, "%+.2f", get(g)));
        }
        return sb.append('}').toString();
    }
}
