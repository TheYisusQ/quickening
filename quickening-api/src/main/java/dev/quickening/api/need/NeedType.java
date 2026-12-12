package dev.quickening.api.need;

import dev.quickening.api.core.EcoId;
import dev.quickening.api.core.Keyed;

/**
 * Un tipo de necesidad, como el hambre o la sed.
 *
 * <p>Cada necesidad se guarda como una <em>presion</em> entre 0 y 1: 0 es "satisfecha del todo" y
 * 1 es "urgente". Con el tiempo la presion sube a {@code ratePerSecond}; las acciones la bajan.
 *
 * @param id            identificador, por ejemplo {@code quickening:hunger}
 * @param ratePerSecond cuanto sube la presion cada segundo de juego (20 ticks) por defecto
 * @param initialValue  presion con la que nace una criatura
 * @param optIn         si solo sube en las especies que la nombran en {@code need_rates} (las demas
 *                      la tienen parada, como con multiplicador 0)
 */
public record NeedType(EcoId id, float ratePerSecond, float initialValue, boolean optIn) implements Keyed {
    public NeedType {
        if (ratePerSecond < 0f) throw new IllegalArgumentException("ratePerSecond no puede ser negativo");
        if (initialValue < 0f || initialValue > 1f) throw new IllegalArgumentException("initialValue debe estar entre 0 y 1");
    }

    /** Una necesidad que tienen todas las especies (salvo las que la pongan a 0). */
    public NeedType(EcoId id, float ratePerSecond, float initialValue) {
        this(id, ratePerSecond, initialValue, false);
    }

    /**
     * Una necesidad que solo tienen las especies que la nombran en {@code need_rates} (la coleccion
     * del enderman): asi los mods de animales no tienen que apagarla.
     */
    public static NeedType optIn(EcoId id, float ratePerSecond, float initialValue) {
        return new NeedType(id, ratePerSecond, initialValue, true);
    }
}
