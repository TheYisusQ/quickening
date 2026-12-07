package dev.quickening.api.species;

/**
 * Como ve una especie y como la ven los demas: el bloque {@code "vision"} del JSON.
 *
 * <pre>
 * "vision": {"night_vision": 0.8, "silhouette": "small_quadruped"}
 * </pre>
 *
 * @param nightVision cuanto ve con poca luz, de 0 (nada, solo lo iluminado) a 1 (como de dia).
 *                    Negativo = no puesto: {@link #DEFAULT_NIGHT_VISION}
 * @param silhouette  su propia forma vista de lejos (ver {@link Silhouette}); vacio = segun su tamano
 */
public record Vision(float nightVision, String silhouette) {
    public static final Vision UNSET = new Vision(-1f, "");
    public static final float DEFAULT_NIGHT_VISION = 0.3f;

    public float nightVisionOrDefault() {
        return nightVision < 0f ? DEFAULT_NIGHT_VISION : Math.min(1f, nightVision);
    }
}
