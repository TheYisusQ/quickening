package dev.quickening.api.genetics;

import java.util.Locale;

/** Sexo de un individuo, en las especies que lo declaran (bloque {@code sexes} de su JSON). */
public enum Sex {
    FEMALE,
    MALE;

    /** Nombre en los JSON y en el guardado. */
    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
