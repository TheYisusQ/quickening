package dev.ecotone.api.path;

/**
 * Como se mueve el cuerpo de una especie: lo rapido que gira, lo que tarda en arrancar y si puede
 * andar de lado o de espaldas. Es el bloque {@code "locomotion"} del JSON de la especie.
 *
 * <p>Cualquier valor negativo quiere decir "no puesto": se usa el de su forma de cuerpo
 * ({@link #forShape}).
 *
 * @param turnRate            grados por segundo que gira andando
 * @param turnRateSprint      grados por segundo que gira corriendo a toda velocidad
 * @param acceleration        fraccion de su velocidad maxima que gana por segundo (2 = arranca en
 *                            medio segundo); frena el doble de rapido
 * @param pivotWhenStopped    si para girar mucho se para primero y gira sobre si mismo
 * @param strafeSpeed         velocidad de lado, como fraccion de la de frente (0 = no anda de lado)
 * @param backwardSpeed       velocidad de espaldas, como fraccion de la de frente (0 = no recula)
 * @param backwardMaxDistance cuantos bloques puede recular seguidos (0 = sin limite)
 * @param separation          cuanto se aparta de los vecinos de su especie al andar (0 = nada,
 *                            0,4 = normal, 1 = mucho)
 */
public record Locomotion(float turnRate, float turnRateSprint, float acceleration, int pivotWhenStopped,
                         float strafeSpeed, float backwardSpeed, float backwardMaxDistance, float separation) {

    /** Sin nada puesto: todo sale de la forma del cuerpo. */
    public static final Locomotion UNSET = new Locomotion(-1, -1, -1, -1, -1, -1, -1, -1);

    /** Formas de cuerpo, para los valores por defecto. */
    public enum Shape { SMALL, HUMANOID, QUADRUPED, LARGE, SPIDER }

    public static Locomotion forShape(Shape shape) {
        return switch (shape) {
            case SMALL -> new Locomotion(720, 480, 4f, 0, 0f, 0f, 0f, 0.4f);
            case HUMANOID -> new Locomotion(360, 200, 2.5f, 0, 0.7f, 0.5f, 0f, 0.4f);
            case QUADRUPED -> new Locomotion(270, 120, 1.8f, 1, 0f, 0.3f, 3f, 0.4f);
            case LARGE -> new Locomotion(160, 60, 1f, 1, 0f, 0.25f, 2f, 0.4f);
            case SPIDER -> new Locomotion(400, 240, 3f, 0, 0.9f, 0.8f, 0f, 0.4f);
        };
    }

    /** Forma segun las medidas de la entidad (anchura y altura en bloques). */
    public static Shape shapeOf(double width, double height) {
        if (width < 0.7 && height < 1.0) return Shape.SMALL;
        if (height >= 1.4 && width <= 0.8) return Shape.HUMANOID;
        if (width >= 1.2) return Shape.LARGE;
        return Shape.QUADRUPED;
    }

    /** Estos valores, con los que falten sacados de {@code base}. */
    public Locomotion orElse(Locomotion base) {
        return new Locomotion(
                turnRate >= 0 ? turnRate : base.turnRate,
                turnRateSprint >= 0 ? turnRateSprint : base.turnRateSprint,
                acceleration >= 0 ? acceleration : base.acceleration,
                pivotWhenStopped >= 0 ? pivotWhenStopped : base.pivotWhenStopped,
                strafeSpeed >= 0 ? strafeSpeed : base.strafeSpeed,
                backwardSpeed >= 0 ? backwardSpeed : base.backwardSpeed,
                backwardMaxDistance >= 0 ? backwardMaxDistance : base.backwardMaxDistance,
                separation >= 0 ? separation : base.separation);
    }

    public boolean pivots() {
        return pivotWhenStopped > 0;
    }

    /**
     * Fraccion de la velocidad segun el angulo entre hacia donde mira y hacia donde va (en
     * radianes): 1 de frente, {@link #strafeSpeed} de lado y {@link #backwardSpeed} de espaldas,
     * con paso suave entre medias.
     */
    public float directionFactor(double angle) {
        double c = Math.cos(angle), s = Math.sin(angle);
        double front = c >= 0 ? 1.0 : backwardSpeed;
        return (float) (c * c * front + s * s * strafeSpeed);
    }
}
