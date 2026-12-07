package dev.quickening.api.perception;

import dev.quickening.api.core.EcoId;

/**
 * Algo que una criatura acaba de percibir.
 *
 * @param kind      que es (ver {@link StimulusKinds})
 * @param sourceKey identifica el origen para no duplicarlo en memoria: el id de la entidad, o la
 *                  posicion empaquetada de un bloque
 * @param sense     por que sentido llego
 * @param x         posicion del origen
 * @param y         posicion del origen
 * @param z         posicion del origen
 * @param intensity fuerza de 0 a 1 (cercania, tamano, ruido...)
 * @param gameTime  tick del juego en que se percibio
 */
public record Stimulus(EcoId kind, long sourceKey, Sense sense, double x, double y, double z,
                       float intensity, long gameTime) {
}
