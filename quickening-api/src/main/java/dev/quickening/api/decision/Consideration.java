package dev.quickening.api.decision;

/**
 * Un motivo para hacer (o no hacer) una accion: una entrada pasada por una curva.
 * Por ejemplo, "comer" tiene la consideracion "hambre" con una curva cuadratica.
 *
 * @param name  nombre para depurar (aparece en las herramientas de diagnostico)
 * @param input que mira
 * @param curve como lo convierte en puntuacion
 */
public record Consideration(String name, Input input, ResponseCurve curve) {
    public float score(DecisionContext context) {
        return curve.apply(input.read(context));
    }

    public static Consideration of(String name, Input input, ResponseCurve curve) {
        return new Consideration(name, input, curve);
    }
}
