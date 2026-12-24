package dev.quickening.api.path;

/**
 * Como se mueve el cuerpo de una especie: lo rapido que gira, lo que tarda en arrancar y si puede
 * andar de lado o de espaldas. Es el bloque {@code "locomotion"} del JSON de la especie.
 *
 * <p>Cualquier valor negativo quiere decir "no puesto": ese aspecto queda sin limitar
 * ({@link #UNLIMITED}), como en Minecraft. Los valores los decide cada mod para sus especies.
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
 * @param youngClimb          lo que le cuesta a una cria recien nacida subir y bajar escalones y bloques, de 0
 *                            (nada) a 1; baja hasta 0 al hacerse adulta (ver {@link ClimbEffort})
 */
public record Locomotion(float turnRate, float turnRateSprint, float acceleration, int pivotWhenStopped,
                         float strafeSpeed, float backwardSpeed, float backwardMaxDistance, float separation, float youngClimb) {

    /** Sin nada puesto: todo sin limitar ({@link #UNLIMITED}). */
    public static final Locomotion UNSET = new Locomotion(-1, -1, -1, -1, -1, -1, -1, -1, -1);

    /**
     * Lo que se usa para lo que una especie no pone: sin ningun limite, como en Minecraft (gira
     * hasta 90 grados por tick, arranca y frena al momento, no anda de lado ni recula y no se aparta
     * de nadie). El motor no decide estos valores: los pone cada mod para sus criaturas.
     */
    public static final Locomotion UNLIMITED = new Locomotion(1800, 1800, 20f, 0, 0f, 0f, 0f, 0f, 0f);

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
                separation >= 0 ? separation : base.separation,
                youngClimb >= 0 ? youngClimb : base.youngClimb);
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
