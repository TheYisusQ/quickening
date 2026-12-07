package dev.quickening.api.decision;

/**
 * Una entrada de una consideracion: lee algo del contexto y lo devuelve como un numero de 0 a 1.
 * Ver {@link Inputs} para las que trae el motor.
 */
@FunctionalInterface
public interface Input {
    float read(DecisionContext context);
}
