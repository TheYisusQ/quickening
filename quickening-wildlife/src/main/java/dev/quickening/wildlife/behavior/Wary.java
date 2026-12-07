package dev.quickening.wildlife.behavior;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.perception.PerceptionMemory;
import dev.quickening.api.perception.StimulusKinds;
import dev.quickening.api.personality.Trait;
import dev.quickening.api.world.behavior.ActionBehavior;
import dev.quickening.api.world.behavior.Behaviors;
import dev.quickening.api.world.behavior.Movement;
import dev.quickening.wildlife.QuickeningWildlifeMod;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/**
 * Ponerse alerta ante una figura que ve pero no reconoce (de noche, de lejos o con poca luz): el
 * animal deja lo que hace, levanta la cabeza y la mira. Si la figura se le acerca mas de lo que
 * aguanta, recula encarandola (o se aparta si su especie no sabe recular). Si en un rato no pasa
 * nada, se le pasa y vuelve a lo suyo; si la reconoce como amenaza, la huida gana sola.
 *
 * <p>Lo que aguanta depende de lo valiente que sea: de unos 12 bloques el mas miedoso a 6 el mas
 * valiente.
 */
public final class Wary implements ActionBehavior {
    public static final EcoId ID = EcoId.of(QuickeningWildlifeMod.MOD_ID, "wary");

    /** Cuanto dura como mucho la alerta antes de volver a lo suyo. */
    private static final long MAX_TICKS = 200;

    public static void registerAll() {
        Behaviors.register(ID, new Wary());
    }

    /** Alerta, ve y oye un poco mejor. */
    @Override
    public float perceptionFactor() {
        return 1.2f;
    }

    @Override
    public void start(Mob mob, EcoBrain brain) {
        Movement.stop(mob);
    }

    @Override
    public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
        Optional<PerceptionMemory.Memory> figure = brain.memory().strongest(StimulusKinds.UNKNOWN, now);
        if (figure.isEmpty()) return Status.SUCCESS;
        if (brain.actionTimer() == 0L) brain.setActionTimer(now + MAX_TICKS);
        if (now >= brain.actionTimer()) return Status.SUCCESS;

        PerceptionMemory.Memory f = figure.get();
        Vec3 at = new Vec3(f.x(), f.y() + 1.0, f.z());
        Movement.face(mob, at);

        float boldness = brain.personality().get(Trait.BOLDNESS);
        double comfort = 12.0 - 6.0 * boldness;
        if (mob.position().distanceToSqr(at) < comfort * comfort) {
            if (Movement.isDone(mob)) {
                Vec3 away = Movement.awayFrom(mob, 6, at);
                if (away != null) Movement.moveTo(mob, away.x, away.y, away.z, 0.8);
            }
        } else if (!Movement.isDone(mob)) {
            Movement.stop(mob);
        }
        return Status.RUNNING;
    }

    @Override
    public void stop(Mob mob, EcoBrain brain) {
        Movement.stopFacing(mob);
        Movement.stop(mob);
    }
}
