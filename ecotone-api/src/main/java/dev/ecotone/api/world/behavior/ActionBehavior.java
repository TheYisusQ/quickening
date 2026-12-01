package dev.ecotone.api.world.behavior;

import dev.ecotone.api.brain.EcoBrain;
import net.minecraft.world.entity.PathfinderMob;

/**
 * Como se ejecuta una accion en el mundo. La decision ({@link dev.ecotone.api.decision.ActionDefinition})
 * dice <em>cuando</em>; el comportamiento dice <em>como</em>. Se registran con el mismo id.
 *
 * <p>Se llama solo cuando la criatura piensa (ver {@link dev.ecotone.api.schedule.ThinkScheduler}),
 * no en cada tick: la navegacion de Minecraft se encarga del movimiento entre medias.
 */
public interface ActionBehavior {
    /** La accion acaba de empezar. */
    default void start(PathfinderMob mob, EcoBrain brain) {
    }

    /**
     * @param seconds segundos desde la ultima llamada
     * @return si sigue, termino bien o fallo
     */
    Status tick(PathfinderMob mob, EcoBrain brain, long gameTime, float seconds);

    /** La accion termina, por el motivo que sea. Hay que dejar la criatura quieta y limpia. */
    default void stop(PathfinderMob mob, EcoBrain brain) {
        mob.getNavigation().stop();
    }

    enum Status {
        RUNNING,
        SUCCESS,
        FAILURE
    }
}
