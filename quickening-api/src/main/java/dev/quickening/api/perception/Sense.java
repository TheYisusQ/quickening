package dev.quickening.api.perception;

/** Sentido por el que una criatura percibe algo. */
public enum Sense {
    /** Vista: necesita linea de vision y depende de la luz. */
    SIGHT,
    /** Oido: atraviesa obstaculos, pero da una posicion menos precisa. */
    HEARING,
    /** Olfato: lento, depende del viento y deja rastro. */
    SMELL,
    /** Contacto directo: un golpe, un empujon. */
    TOUCH
}
