package dev.quickening.api.decision;

import dev.quickening.api.core.EcoMath;

/**
 * Curva de respuesta: convierte una entrada de 0 a 1 (por ejemplo, el hambre) en una puntuacion
 * de 0 a 1. Cambiando la curva se cambia la "actitud" de la criatura sin tocar codigo: con una
 * curva cuadratica el hambre apenas cuenta hasta que es alta; con una logistica hay un umbral.
 *
 * <p>Es un record de datos para poder escribirlo en JSON desde un datapack.
 *
 * @param type  forma de la curva
 * @param slope pendiente (m)
 * @param exponent exponente (k) en las polinomicas, o altura en la logistica
 * @param xShift desplazamiento horizontal (c)
 * @param yShift desplazamiento vertical (b)
 */
public record ResponseCurve(Type type, float slope, float exponent, float xShift, float yShift) {

    public enum Type {
        /** y = m * (x - c) + b */
        LINEAR,
        /** y = m * (x - c)^k + b */
        POLYNOMIAL,
        /** y = k / (1 + e^(-m * (x - c))) + b. Una "S": poco antes del umbral c, mucho despues. */
        LOGISTIC,
        /** y = k si x >= c; si no, b. Un interruptor. */
        STEP
    }

    /** La entrada tal cual. */
    public static final ResponseCurve IDENTITY = linear(1f, 0f);
    /** La entrada al reves: 1 - x. */
    public static final ResponseCurve INVERSE = new ResponseCurve(Type.LINEAR, -1f, 1f, 0f, 1f);

    public static ResponseCurve linear(float slope, float intercept) {
        return new ResponseCurve(Type.LINEAR, slope, 1f, 0f, intercept);
    }

    /** x^k: con k mayor que 1 la respuesta empieza lenta y se dispara al final. */
    public static ResponseCurve power(float exponent) {
        return new ResponseCurve(Type.POLYNOMIAL, 1f, exponent, 0f, 0f);
    }

    /**
     * Curva en "S" alrededor de {@code midpoint}. Con {@code steepness} alto (10-20) actua casi como
     * un umbral suave; con valores negativos se invierte.
     */
    public static ResponseCurve logistic(float steepness, float midpoint) {
        return new ResponseCurve(Type.LOGISTIC, steepness, 1f, midpoint, 0f);
    }

    public static ResponseCurve step(float threshold) {
        return new ResponseCurve(Type.STEP, 0f, 1f, threshold, 0f);
    }

    /** Aplica la curva. La entrada y la salida se recortan a [0, 1]. */
    public float apply(float input) {
        float x = EcoMath.clamp01(input);
        float y = switch (type) {
            case LINEAR -> slope * (x - xShift) + yShift;
            case POLYNOMIAL -> slope * (float) Math.pow(Math.max(0f, x - xShift), exponent) + yShift;
            case LOGISTIC -> exponent / (1f + (float) Math.exp(-slope * (x - xShift))) + yShift;
            case STEP -> x >= xShift ? exponent : yShift;
        };
        return EcoMath.clamp01(y);
    }
}
