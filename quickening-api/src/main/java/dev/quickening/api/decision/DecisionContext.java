package dev.quickening.api.decision;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.need.NeedState;
import dev.quickening.api.perception.PerceptionMemory;
import dev.quickening.api.personality.Personality;

/**
 * Lo que una criatura sabe en el momento de decidir. La capa de Minecraft lo implementa con datos
 * del mundo; las pruebas, con datos inventados. Un mod puede ampliarlo con su propia interfaz y
 * leerlo desde sus {@link Input} haciendo un cast.
 */
public interface DecisionContext {
    EcoBrain brain();

    /** Tick actual del juego. */
    long gameTime();

    /** Hora del dia de 0 a 1: 0 amanecer, 0.25 mediodia, 0.5 atardecer, 0.75 medianoche. */
    float dayTime();

    /**
     * Distancia de la criatura a un punto, en bloques. Por defecto 0 (contextos sin posicion,
     * como las pruebas); la capa del mundo la calcula de verdad.
     */
    default double distanceTo(double x, double y, double z) {
        return 0.0;
    }

    default NeedState needs() {
        return brain().needs();
    }

    default PerceptionMemory memory() {
        return brain().memory();
    }

    default Personality personality() {
        return brain().personality();
    }
}
