package dev.quickening.api.species;

import java.util.Locale;

/**
 * La forma de una criatura vista de lejos o con poca luz. Dos cosas con la misma silueta no se
 * distinguen hasta verlas de cerca: un zombi y un jugador son los dos {@link #HUMANOID}.
 */
public enum Silhouette {
    /** De pie sobre dos piernas: jugador, zombi, esqueleto, aldeano, illagers, bruja, piglin. */
    HUMANOID,
    /** Cuadrupedo grande: vaca, caballo, camello. */
    LARGE_QUADRUPED,
    /** Cuadrupedo pequeno o mediano: oveja, cerdo, lobo, zorro. */
    SMALL_QUADRUPED,
    /** Bicho pequeno: conejo, gallina, gato. */
    SMALL,
    /** Arana. */
    SPIDER,
    /** Algo que vuela. */
    FLYING,
    /** Un bloque o una masa: shulker, slime. */
    BLOCK,
    /** Cualquier otra cosa. */
    OTHER;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Silhouette parse(String s, Silhouette fallback) {
        if (s == null || s.isEmpty()) return fallback;
        try {
            return valueOf(s.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }

    /** Silueta segun las medidas (anchura y altura en bloques). */
    public static Silhouette ofSize(double width, double height) {
        if (height >= 1.4 && width <= 0.8) return HUMANOID;
        if (width < 0.7 && height < 1.0) return SMALL;
        if (width >= 1.2 || height >= 1.3) return LARGE_QUADRUPED;
        return SMALL_QUADRUPED;
    }
}
