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
 * animal deja lo que hace, levanta la cabeza y la mira un momento, de 2 a 4 s (mas el miedoso). Si en
 * ese rato se le acerca mas de lo que aguanta, se da la vuelta y se aleja andando; si no, vuelve a lo
 * suyo. Si la reconoce como amenaza, la huida gana sola (0.31.0: ya no se queda mirandola ni recula
 * encarandola; ver {@link Escape.Retreat}).
 *
 * <p>Lo que aguanta depende de lo valiente que sea: de unos 10 bloques el mas miedoso a 5 el mas
 * valiente.
 */
public final class Wary implements ActionBehavior {
    public static final EcoId ID = EcoId.of(QuickeningWildlifeMod.MOD_ID, "wary");

    /** Marca en el temporizador: se esta alejando. */
    private static final long LEAVING = Long.MAX_VALUE;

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
        Medir.anotar("vigila", mob);
        Movement.stop(mob);
    }

    @Override
    public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
        if (brain.actionTimer() == LEAVING) return Movement.isDone(mob) ? Status.SUCCESS : Status.RUNNING;
        Optional<PerceptionMemory.Memory> figure = brain.memory().strongest(StimulusKinds.UNKNOWN, now);
        if (figure.isEmpty()) return Status.SUCCESS;
        float boldness = brain.personality().get(Trait.BOLDNESS);
        if (brain.actionTimer() == 0L) brain.setActionTimer(now + 40 + Math.round(40 * (1 - boldness)));

        PerceptionMemory.Memory f = figure.get();
        Vec3 at = new Vec3(f.x(), f.y() + 1.0, f.z());
        double comfort = 10.0 - 5.0 * boldness;
        if (mob.position().distanceToSqr(at) < comfort * comfort) {
            // Demasiado cerca: media vuelta y se aleja andando, sin mirar atras.
            Movement.stopFacing(mob);
            Vec3 away = Movement.awayFrom(mob, 10, at);
            if (away == null || !Movement.moveTo(mob, away.x, away.y, away.z, 1.0)) return Status.SUCCESS;
            brain.setActionTimer(LEAVING);
            return Status.RUNNING;
        }
        Movement.face(mob, at);
        return now >= brain.actionTimer() ? Status.SUCCESS : Status.RUNNING;
    }

    @Override
    public void stop(Mob mob, EcoBrain brain) {
        Movement.stopFacing(mob);
        Movement.stop(mob);
    }
}
