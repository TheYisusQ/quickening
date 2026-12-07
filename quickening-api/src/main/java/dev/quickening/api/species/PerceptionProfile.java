package dev.quickening.api.species;

/**
 * Sentidos de una especie.
 *
 * @param sightRange            alcance de la vista en bloques
 * @param fieldOfViewDegrees    angulo de vision total (presas ~300, depredadores ~180)
 * @param hearingRange          alcance del oido en bloques
 * @param smellRange            alcance del olfato en bloques
 * @param memoryCapacity        cuantas cosas recuerda a la vez
 * @param memoryHalfLifeSeconds segundos en que un recuerdo pierde la mitad de su fuerza
 * @param threatHalfLifeSeconds lo mismo, solo para las amenazas: lo marca el instinto de la especie
 *                              (una presa de campo abierto recuerda el peligro mas que una confiada)
 */
public record PerceptionProfile(float sightRange, float fieldOfViewDegrees, float hearingRange, float smellRange,
                                int memoryCapacity, float memoryHalfLifeSeconds, float threatHalfLifeSeconds) {

    public static final PerceptionProfile DEFAULT = new PerceptionProfile(16f, 240f, 12f, 8f, 12, 20f, 20f);

    public PerceptionProfile {
        if (sightRange < 0f || hearingRange < 0f || smellRange < 0f) {
            throw new IllegalArgumentException("Los alcances no pueden ser negativos");
        }
        if (memoryCapacity <= 0) throw new IllegalArgumentException("memoryCapacity debe ser mayor que 0");
    }

    /** El mayor alcance de todos los sentidos: el radio de busqueda en la cuadricula espacial. */
    public float maxRange() {
        return Math.max(sightRange, Math.max(hearingRange, smellRange));
    }
}
