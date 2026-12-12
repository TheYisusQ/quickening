package dev.quickening.api.pheromone;

import dev.quickening.api.core.EcoId;
import dev.quickening.api.core.EcoRegistry;

/**
 * Feromonas que trae el motor. Otros mods pueden registrar las suyas en
 * {@link dev.quickening.api.QuickeningRegistries#PHEROMONES} antes de que se congele el registro.
 */
public final class Pheromones {
    private Pheromones() {}

    /** Rastro hacia comida: lo dejan las obreras al volver de una buena fuente. Dura unos minutos. */
    public static final PheromoneType TRAIL = new PheromoneType(EcoId.of("trail"), 120f, 1);
    /** Alarma: se suelta al ser atacado y llama a defender. Se evapora en segundos. */
    public static final PheromoneType ALARM = new PheromoneType(EcoId.of("alarm"), 10f, 3);
    /** Hogar: marca el entorno del nido o la colmena. Dura mucho. */
    public static final PheromoneType HOME = new PheromoneType(EcoId.of("home"), 900f, 2);
    /** Territorio: marca de un individuo o grupo sobre su zona. */
    public static final PheromoneType MARK = new PheromoneType(EcoId.of("mark"), 1800f, 2);
    /**
     * Sangre: la deja quien recibe una herida (y, un rato despues, por donde pasa mientras sangra).
     * La huelen los cazadores (arañas, zombis). Vida corta.
     */
    public static final PheromoneType BLOOD = new PheromoneType(EcoId.of("blood"), 30f, 2);

    public static void registerDefaults(EcoRegistry<PheromoneType> registry) {
        registry.register(TRAIL);
        registry.register(ALARM);
        registry.register(HOME);
        registry.register(MARK);
        registry.register(BLOOD);
    }
}
