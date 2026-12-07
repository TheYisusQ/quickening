package dev.quickening.api.perception;

import dev.quickening.api.core.EcoId;

/**
 * Tipos de estimulo que usa el motor. Son solo ids: otros mods pueden inventar los suyos sin
 * registrarlos en ningun sitio.
 */
public final class StimulusKinds {
    private StimulusKinds() {}

    /** Algo peligroso: un depredador, un jugador hostil, una explosion. */
    public static final EcoId THREAT = EcoId.of("threat");
    /** Comida que la especie puede comer (planta, bloque u objeto). */
    public static final EcoId FOOD = EcoId.of("food");
    /** Una presa que la especie puede cazar. */
    public static final EcoId PREY = EcoId.of("prey");
    /** Agua para beber (normalmente un bloque). */
    public static final EcoId WATER = EcoId.of("water");
    /** Un miembro de la misma especie o de la manada. */
    public static final EcoId KIN = EcoId.of("kin");
    /** Un posible companero de cria. */
    public static final EcoId MATE = EcoId.of("mate");
    /** Un jugador (ni amigo ni enemigo por defecto; la tolerancia decide). */
    public static final EcoId PLAYER = EcoId.of("player");
    /** Un ruido sin identificar. */
    public static final EcoId NOISE = EcoId.of("noise");
    /** Una luz que destaca sobre la oscuridad de alrededor (una antorcha de noche). */
    public static final EcoId LIGHT = EcoId.of("light");
    /**
     * Algo que ha visto pero no sabe que es: una figura a lo lejos o en la oscuridad. Se reconoce
     * al mirarlo de cerca, con mas luz, o al olerlo.
     */
    public static final EcoId UNKNOWN = EcoId.of("unknown");
    /** Un sitio seguro para descansar o dormir. */
    public static final EcoId SHELTER = EcoId.of("shelter");
}
