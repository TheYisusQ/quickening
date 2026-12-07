package dev.quickening.api.pheromone;

import dev.quickening.api.core.EcoId;
import dev.quickening.api.core.Keyed;

/**
 * Un tipo de feromona: una senal quimica que un animal deja en un sitio y que otros de su especie
 * huelen al pasar. Se va evaporando con el tiempo.
 *
 * @param id              identificador, por ejemplo {@code quickening:trail}
 * @param halfLifeSeconds segundos en que la senal pierde la mitad de su fuerza
 * @param spread          bloques a los que se nota alrededor del punto donde se dejo (0 a 4)
 */
public record PheromoneType(EcoId id, float halfLifeSeconds, int spread) implements Keyed {
    public PheromoneType {
        if (halfLifeSeconds <= 0f) throw new IllegalArgumentException("halfLifeSeconds debe ser mayor que 0");
        if (spread < 0 || spread > 4) throw new IllegalArgumentException("spread debe estar entre 0 y 4");
    }
}
