package dev.ecotone.api.world.behavior;

import dev.ecotone.api.brain.EcoBrain;
import dev.ecotone.api.core.EcoId;
import dev.ecotone.api.need.Needs;
import dev.ecotone.api.perception.PerceptionMemory;
import dev.ecotone.api.perception.StimulusKinds;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Registro de comportamientos y los genericos que trae el motor. Los mods de contenido anaden los
 * suyos (comer hierba, cazar...) o sustituyen estos registrando otro con el mismo id.
 */
public final class Behaviors {
    private Behaviors() {}

    private static final Map<EcoId, ActionBehavior> BEHAVIORS = new ConcurrentHashMap<>();

    public static final EcoId IDLE = EcoId.of("idle");
    public static final EcoId WANDER = EcoId.of("wander");
    public static final EcoId FLEE = EcoId.of("flee");
    public static final EcoId REST = EcoId.of("rest");
    public static final EcoId SLEEP = EcoId.of("sleep");
    public static final EcoId SOCIALIZE = EcoId.of("socialize");

    /** Registra (o sustituye) el comportamiento de una accion. */
    public static void register(EcoId action, ActionBehavior behavior) {
        BEHAVIORS.put(action, behavior);
    }

    public static Optional<ActionBehavior> get(EcoId action) {
        return Optional.ofNullable(BEHAVIORS.get(action));
    }

    static {
        register(IDLE, new Stay(Needs.FATIGUE, 1f / 60f));
        register(REST, new Stay(Needs.FATIGUE, 1f / 30f));
        register(SLEEP, new Stay(Needs.SLEEP, 1f / 120f));
        register(WANDER, new Wander());
        register(FLEE, new Flee());
        register(SOCIALIZE, new Socialize());
    }

    /** Quedarse quieta y recuperar una necesidad poco a poco. */
    public record Stay(dev.ecotone.api.need.NeedType recovers, float perSecond) implements ActionBehavior {
        @Override
        public void start(PathfinderMob mob, EcoBrain brain) {
            mob.getNavigation().stop();
        }

        @Override
        public Status tick(PathfinderMob mob, EcoBrain brain, long gameTime, float seconds) {
            brain.needs().satisfy(recovers, perSecond * seconds);
            return brain.needs().get(recovers) <= 0f && recovers != Needs.FATIGUE ? Status.SUCCESS : Status.RUNNING;
        }
    }

    /** Pasear sin rumbo. */
    public static final class Wander implements ActionBehavior {
        @Override
        public Status tick(PathfinderMob mob, EcoBrain brain, long gameTime, float seconds) {
            brain.needs().add(Needs.FATIGUE, seconds / 400f);
            if (mob.getNavigation().isDone()) {
                Vec3 target = LandRandomPos.getPos(mob, 10, 7);
                if (target == null) return Status.FAILURE;
                mob.getNavigation().moveTo(target.x, target.y, target.z, 1.0);
            }
            return Status.RUNNING;
        }
    }

    /** Huir de la amenaza mas fuerte que recuerda. */
    public static final class Flee implements ActionBehavior {
        @Override
        public Status tick(PathfinderMob mob, EcoBrain brain, long gameTime, float seconds) {
            Optional<PerceptionMemory.Memory> threat = brain.memory().strongest(StimulusKinds.THREAT, gameTime);
            if (threat.isEmpty()) return Status.SUCCESS;
            brain.needs().add(Needs.FATIGUE, seconds / 60f);
            PerceptionMemory.Memory t = threat.get();
            Vec3 from = new Vec3(t.x(), t.y(), t.z());
            // Ya esta lo bastante lejos: deja de huir aunque aun recuerde la amenaza.
            double safe = brain.species().perception().sightRange();
            if (mob.distanceToSqr(from) > safe * safe) return Status.SUCCESS;
            if (mob.getNavigation().isDone() || mob.distanceToSqr(from) < 36.0) {
                Vec3 away = LandRandomPos.getPosAway(mob, 16, 7, from);
                if (away != null) mob.getNavigation().moveTo(away.x, away.y, away.z, 1.6);
            }
            return Status.RUNNING;
        }
    }

    /** Acercarse a los suyos. */
    public static final class Socialize implements ActionBehavior {
        @Override
        public Status tick(PathfinderMob mob, EcoBrain brain, long gameTime, float seconds) {
            Optional<PerceptionMemory.Memory> kin = brain.memory().strongest(StimulusKinds.KIN, gameTime);
            if (kin.isEmpty()) return Status.FAILURE;
            PerceptionMemory.Memory k = kin.get();
            double d2 = mob.distanceToSqr(k.x(), k.y(), k.z());
            if (d2 < 16.0) {
                mob.getNavigation().stop();
                brain.needs().satisfy(Needs.SOCIAL, seconds / 20f);
                return brain.needs().get(Needs.SOCIAL) <= 0f ? Status.SUCCESS : Status.RUNNING;
            }
            if (mob.getNavigation().isDone()) mob.getNavigation().moveTo(k.x(), k.y(), k.z(), 1.0);
            return Status.RUNNING;
        }
    }
}
