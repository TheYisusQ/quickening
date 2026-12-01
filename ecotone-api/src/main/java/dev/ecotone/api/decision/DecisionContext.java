package dev.ecotone.api.decision;

import dev.ecotone.api.brain.EcoBrain;
import dev.ecotone.api.need.NeedState;
import dev.ecotone.api.perception.PerceptionMemory;
import dev.ecotone.api.personality.Personality;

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
