package dev.quickening.api.personality;

/** Rasgos de personalidad. Cada uno va de 0 a 1; 0.5 es lo normal en la especie. */
public enum Trait {
    /** Valentia: cuanto se arriesga antes de huir. */
    BOLDNESS,
    /** Sociabilidad: cuanto busca a los suyos. */
    SOCIABILITY,
    /** Curiosidad: interes por lo nuevo (jugadores, objetos, sonidos). */
    CURIOSITY,
    /** Ganas de jugar. */
    PLAYFULNESS,
    /** Agresividad: facilidad para pelear o defender. */
    AGGRESSION,
    /** Actividad: cuanto se mueve frente a cuanto descansa. */
    ACTIVITY;

    private static final Trait[] VALUES = values();

    /** Todos los rasgos, sin crear un array nuevo en cada llamada. No modificar. */
    public static Trait[] all() {
        return VALUES;
    }
}
