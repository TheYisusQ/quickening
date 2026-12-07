package dev.quickening.api.decision;

import dev.quickening.api.core.EcoId;

import java.util.List;

/**
 * Elige la accion con mayor utilidad.
 *
 * <p>Puntuacion de una accion = peso x producto de sus consideraciones, con un factor de
 * compensacion para que las acciones con muchas consideraciones no salgan perjudicadas solo por
 * multiplicar mas numeros menores que 1. La accion en curso recibe un bonus de inercia.
 *
 * <p>No guarda estado y no crea objetos salvo el resultado, asi que una sola instancia sirve para
 * todas las criaturas.
 */
public final class UtilityReasoner {
    public static final UtilityReasoner INSTANCE = new UtilityReasoner();

    /** Por debajo de esta puntuacion una accion no se elige nunca. */
    public static final float MIN_SCORE = 0.01f;

    /** Puntuacion de una accion sin bonus de inercia. */
    public float score(ActionDefinition action, DecisionContext context) {
        return score(action, context, 0f);
    }

    /**
     * @param cutoff si la puntuacion ya no puede superar este valor se deja de calcular (devuelve 0)
     */
    private float score(ActionDefinition action, DecisionContext context, float cutoff) {
        List<Consideration> cs = action.considerations();
        int n = cs.size();
        if (n == 0 || action.weight() <= 0f) return action.weight();
        float modification = 1f - 1f / n;
        float result = 1f;
        for (int i = 0; i < n; i++) {
            float s = cs.get(i).score(context);
            // Compensacion: devuelve parte de lo que se pierde al multiplicar.
            float makeUp = (1f - s) * modification;
            s = s + makeUp * s;
            result *= s;
            if (result <= 0f) return 0f;
            if (result * action.weight() * maxInertia(action) < cutoff) return 0f;
        }
        return result * action.weight();
    }

    private static float maxInertia(ActionDefinition action) {
        return 1f + Math.max(0f, action.inertia());
    }

    /**
     * Elige la mejor accion.
     *
     * @param actions acciones posibles (las de la especie)
     * @param context contexto de la criatura
     * @param current accion que esta haciendo ahora, o null
     * @return la decision, o null si ninguna accion supera {@link #MIN_SCORE}
     */
    public Decision choose(List<ActionDefinition> actions, DecisionContext context, EcoId current) {
        ActionDefinition best = null;
        float bestScore = MIN_SCORE;
        for (int i = 0, n = actions.size(); i < n; i++) {
            ActionDefinition a = actions.get(i);
            if (a.weight() * maxInertia(a) <= bestScore) continue; // no puede ganar
            float s = score(a, context, bestScore);
            if (a.id().equals(current)) s *= 1f + Math.max(0f, a.inertia());
            if (s > bestScore) {
                bestScore = s;
                best = a;
            }
        }
        return best == null ? null : new Decision(best, bestScore);
    }

    /** Puntuaciones de todas las acciones, en el mismo orden, para herramientas de depuracion. */
    public float[] scoreAll(List<ActionDefinition> actions, DecisionContext context) {
        float[] out = new float[actions.size()];
        for (int i = 0; i < out.length; i++) out[i] = score(actions.get(i), context);
        return out;
    }

    /** Resultado de una decision. */
    public record Decision(ActionDefinition action, float score) {
        public EcoId id() {
            return action.id();
        }
    }
}
