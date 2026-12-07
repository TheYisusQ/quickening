package dev.quickening.api.species;

/** Como vive una especie respecto a los suyos. */
public enum SocialMode {
    /** Va sola salvo para criar (zorro). */
    SOLITARY,
    /** En pareja o grupo familiar pequeno. */
    PAIR,
    /** Rebano sin lider fuerte: se mantienen juntos y huyen juntos (oveja, vaca). */
    HERD,
    /** Manada con lider y jerarquia: cazan y se defienden en grupo (lobo). */
    PACK,
    /** Colonia: muchos individuos en un mismo sitio, con poco orden (conejo). */
    COLONY
}
