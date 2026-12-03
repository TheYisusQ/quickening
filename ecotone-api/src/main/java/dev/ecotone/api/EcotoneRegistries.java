package dev.ecotone.api;

import dev.ecotone.api.core.EcoRegistry;
import dev.ecotone.api.need.NeedType;
import dev.ecotone.api.need.Needs;
import dev.ecotone.api.pheromone.PheromoneType;
import dev.ecotone.api.pheromone.Pheromones;

/**
 * Registros globales del motor. Otros mods anaden aqui sus entradas durante la carga del juego;
 * Ecotone los congela al terminar la carga y desde entonces los indices son fijos.
 */
public final class EcotoneRegistries {
    private EcotoneRegistries() {}

    /** Tipos de necesidad. Trae las de {@link Needs}. */
    public static final EcoRegistry<NeedType> NEEDS = new EcoRegistry<>("needs");

    /** Tipos de feromona. Trae las de {@link Pheromones}. */
    public static final EcoRegistry<PheromoneType> PHEROMONES = new EcoRegistry<>("pheromones");

    static {
        Needs.registerDefaults(NEEDS);
        Pheromones.registerDefaults(PHEROMONES);
    }

    /** Congela todos los registros. Lo llama Ecotone al final de la carga. */
    static void freezeAll() {
        NEEDS.freeze();
        PHEROMONES.freeze();
    }
}
