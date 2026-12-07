package dev.quickening.api.decision;

import dev.quickening.api.core.EcoId;
import dev.quickening.api.need.NeedType;
import dev.quickening.api.personality.Trait;

/** Entradas que trae el motor. */
public final class Inputs {
    private Inputs() {}

    /** Presion de una necesidad (0 satisfecha, 1 urgente). */
    public static Input need(NeedType need) {
        return need(need.id());
    }

    /** Presion de una necesidad por su id (0 si no existe). */
    public static Input need(EcoId id) {
        return ctx -> ctx.needs().get(id);
    }

    /** Valor de un rasgo de personalidad. */
    public static Input trait(Trait trait) {
        return ctx -> ctx.personality().get(trait);
    }

    /** Confianza del recuerdo mas fuerte de un tipo de estimulo (0 si no recuerda ninguno). */
    public static Input stimulus(EcoId kind) {
        return ctx -> ctx.memory().strongestConfidence(kind, ctx.gameTime());
    }

    /** 1 si recuerda algun estimulo de ese tipo; 0 si no. */
    public static Input knows(EcoId kind) {
        return ctx -> ctx.memory().strongestConfidence(kind, ctx.gameTime()) > 0f ? 1f : 0f;
    }

    /**
     * Cercania del recuerdo mas fuerte de un tipo: 1 encima, 0 a {@code range} bloques o mas lejos,
     * o si no recuerda ninguno.
     */
    public static Input proximity(EcoId kind, float range) {
        return ctx -> ctx.memory().strongest(kind, ctx.gameTime())
                .map(m -> 1f - (float) Math.min(1.0, ctx.distanceTo(m.x(), m.y(), m.z()) / range))
                .orElse(0f);
    }

    /** Hora del dia (ver {@link DecisionContext#dayTime()}). */
    public static Input dayTime() {
        return DecisionContext::dayTime;
    }

    /** Cuanto de noche es: 0 a mediodia, 1 a medianoche. */
    public static Input night() {
        return ctx -> {
            float t = ctx.dayTime();
            // Distancia a mediodia (0.25) en un circulo de 1, llevada a [0, 1].
            float d = Math.abs(t - 0.25f);
            if (d > 0.5f) d = 1f - d;
            return d * 2f;
        };
    }

    /** 1 si es la accion que ya esta haciendo. Sirve para dar o quitar puntos por continuar. */
    public static Input isCurrent(EcoId action) {
        return ctx -> action.equals(ctx.brain().currentActionId()) ? 1f : 0f;
    }

    public static Input constant(float value) {
        return ctx -> value;
    }
}
