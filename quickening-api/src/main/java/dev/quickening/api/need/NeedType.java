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
 */
public record NeedType(EcoId id, float ratePerSecond, float initialValue) implements Keyed {
    public NeedType {
        if (ratePerSecond < 0f) throw new IllegalArgumentException("ratePerSecond no puede ser negativo");
        if (initialValue < 0f || initialValue > 1f) throw new IllegalArgumentException("initialValue debe estar entre 0 y 1");
    }
}
