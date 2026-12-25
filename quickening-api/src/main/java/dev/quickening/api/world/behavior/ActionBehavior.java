package dev.quickening.api.world.behavior;

import dev.quickening.api.brain.EcoBrain;
import net.minecraft.world.entity.Mob;

/**
 * Como se ejecuta una accion en el mundo. La decision ({@link dev.quickening.api.decision.ActionDefinition})
 * dice <em>cuando</em>; el comportamiento dice <em>como</em>. Se registran con el mismo id.
 *
 * <p>Se llama solo cuando la criatura piensa (ver {@link dev.quickening.api.schedule.ThinkScheduler}),
 * no en cada tick: la navegacion de Minecraft se encarga del movimiento entre medias.
 */
public interface ActionBehavior {
    /** La accion acaba de empezar. */
    default void start(Mob mob, EcoBrain brain) {
    }

    /**
     * @param seconds segundos desde la ultima llamada
     * @return si sigue, termino bien o fallo
     */
    Status tick(Mob mob, EcoBrain brain, long gameTime, float seconds);

    /** La accion termina, por el motivo que sea. Hay que dejar la criatura quieta y limpia. */
    default void stop(Mob mob, EcoBrain brain) {
        Movement.stop(mob);
    }

    /**
     * Cuanto ve, oye y huele la criatura mientras hace esta accion, comparado con lo normal: con la
     * cabeza metida en la hierba percibe menos (por ejemplo 0,6) y vigilando, mas (1,5).
     */
    default float perceptionFactor() {
        return 1f;
    }

    /**
     * Si ahora se queda en un sitio, y como. Un animal que se queda busca una postura comoda antes de
     * seguir (ver {@link Posture}); mientras, no se llama a {@link #tick}.
     */
    default Posture.Settle settles(Mob mob, EcoBrain brain) {
        return Posture.Settle.NO;
    }

    enum Status {
        RUNNING,
        SUCCESS,
        FAILURE
    }
}
