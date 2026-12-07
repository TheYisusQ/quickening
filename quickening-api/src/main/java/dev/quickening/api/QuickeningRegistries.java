package dev.quickening.api;

import dev.quickening.api.core.EcoRegistry;
import dev.quickening.api.need.NeedType;
import dev.quickening.api.need.Needs;
import dev.quickening.api.pheromone.PheromoneType;
import dev.quickening.api.pheromone.Pheromones;

/**
 * Registros globales del motor. Otros mods anaden aqui sus entradas durante la carga del juego;
 * Quickening los congela al terminar la carga y desde entonces los indices son fijos.
 */
public final class QuickeningRegistries {
    private QuickeningRegistries() {}

    /** Tipos de necesidad. Trae las de {@link Needs}. */
    public static final EcoRegistry<NeedType> NEEDS = new EcoRegistry<>("needs");

    /** Tipos de feromona. Trae las de {@link Pheromones}. */
    public static final EcoRegistry<PheromoneType> PHEROMONES = new EcoRegistry<>("pheromones");

    static {
        Needs.registerDefaults(NEEDS);
        Pheromones.registerDefaults(PHEROMONES);
    }

    /** Congela todos los registros. Lo llama Quickening al final de la carga. */
    static void freezeAll() {
        NEEDS.freeze();
        PHEROMONES.freeze();
    }
}
