package dev.quickening.api.genetics;

import java.util.Locale;

/** Caracteristicas del cuerpo que varian entre individuos y se heredan. */
public enum Gene {
    /** Velocidad al correr. */
    SPEED,
    /** Aguante: cuanto dura la carrera. */
    STAMINA,
    /** Vida maxima. */
    HEALTH,
    /** Fuerza de sus golpes. */
    STRENGTH,
    /** Tamano del cuerpo. */
    SIZE,
    /** Alcance de vista, oido y olfato. */
    SENSES,
    /** Altura de salto. */
    JUMP,
    /** Produccion de leche. */
    MILK;

    private static final Gene[] VALUES = values();

    /** Todos los genes, sin crear un array nuevo en cada llamada. No modificar. */
    public static Gene[] all() {
        return VALUES;
    }

    /** Nombre en los JSON y en el guardado. */
    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
