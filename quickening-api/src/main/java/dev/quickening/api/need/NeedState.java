package dev.quickening.api.need;

import dev.quickening.api.core.EcoId;
import dev.quickening.api.core.EcoMath;
import dev.quickening.api.core.EcoRegistry;

import java.util.Arrays;

/**
 * Las necesidades de una criatura concreta. Guarda las presiones en un array indexado por el
 * registro, sin mapas ni objetos por necesidad, para que miles de criaturas cuesten poco.
 */
public final class NeedState {
    private final EcoRegistry<NeedType> registry;
    private final float[] values;
    private final float[] rateMultipliers;

    public NeedState(EcoRegistry<NeedType> registry) {
        this.registry = registry;
        int n = registry.size();
        this.values = new float[n];
        this.rateMultipliers = new float[n];
        for (int i = 0; i < n; i++) rateMultipliers[i] = registry.byIndex(i).optIn() ? 0f : 1f;
        for (int i = 0; i < n; i++) {
            values[i] = registry.byIndex(i).initialValue();
        }
    }

    /** Hace avanzar el tiempo: cada presion sube segun su ritmo y el multiplicador de la especie. */
    public void tick(float seconds) {
        for (int i = 0; i < values.length; i++) {
            float rate = registry.byIndex(i).ratePerSecond() * rateMultipliers[i];
            if (rate != 0f) {
                values[i] = EcoMath.clamp01(values[i] + rate * seconds);
            } else if (rateMultipliers[i] == 0f && registry.byIndex(i).optIn()) {
                // Una necesidad que esta especie no tiene (las guardadas antes de 0.36.0 traian 0.2).
                values[i] = 0f;
            }
        }
    }

    public float get(int index) {
        return values[index];
    }

    public float get(NeedType type) {
        return get(type.id());
    }

    public float get(EcoId id) {
        int i = registry.indexOf(id);
        return i < 0 ? 0f : values[i];
    }

    public void set(NeedType type, float value) {
        int i = registry.indexOf(type);
        if (i >= 0) values[i] = EcoMath.clamp01(value);
    }

    /** Suma (o resta, si es negativo) a la presion de una necesidad. */
    public void add(NeedType type, float delta) {
        int i = registry.indexOf(type);
        if (i >= 0) values[i] = EcoMath.clamp01(values[i] + delta);
    }

    /** Satisface una necesidad: baja su presion en {@code amount}. */
    public void satisfy(NeedType type, float amount) {
        add(type, -amount);
    }

    /** Multiplicador del ritmo de una necesidad para esta criatura (por especie, edad, clima...). */
    public void setRateMultiplier(EcoId id, float multiplier) {
        int i = registry.indexOf(id);
        if (i >= 0) rateMultipliers[i] = Math.max(0f, multiplier);
    }

    public float rateMultiplier(EcoId id) {
        int i = registry.indexOf(id);
        return i < 0 ? 1f : rateMultipliers[i];
    }

    /** Indice de la necesidad mas urgente ahora mismo, o -1 si no hay ninguna. */
    public int mostUrgentIndex() {
        int best = -1;
        float bestValue = -1f;
        for (int i = 0; i < values.length; i++) {
            if (values[i] > bestValue) {
                bestValue = values[i];
                best = i;
            }
        }
        return best;
    }

    public int size() {
        return values.length;
    }

    public EcoRegistry<NeedType> registry() {
        return registry;
    }

    /** Copia de los valores, para guardar en disco. */
    public float[] snapshot() {
        return values.clone();
    }

    /** Restaura valores guardados. Ignora los que sobren si el registro ha cambiado. */
    public void restore(float[] saved) {
        System.arraycopy(saved, 0, values, 0, Math.min(saved.length, values.length));
        for (int i = 0; i < values.length; i++) values[i] = EcoMath.clamp01(values[i]);
    }
}
