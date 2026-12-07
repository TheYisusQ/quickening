package dev.quickening.wildlife.behavior;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.need.Needs;
import dev.quickening.api.perception.PerceptionMemory;
import dev.quickening.api.perception.StimulusKinds;
import dev.quickening.api.world.PackLogic;
import dev.quickening.api.world.behavior.ActionBehavior;
import dev.quickening.api.world.behavior.Behaviors;
import dev.quickening.api.world.behavior.Movement;
import dev.quickening.wildlife.QuickeningWildlifeMod;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;

import java.util.Optional;

/**
 * Moverse al paso para ahorrar energia (depredadores). Un lobo de verdad no corre sin motivo: pasea
 * y recorre su territorio al trote suave, sigue a la manada andando y solo corre al final de una
 * caza o al huir.
 *
 * <ul>
 *   <li>{@code prowl}: pasear al paso (en vez de {@code quickening:wander}).</li>
 *   <li>{@code roam}: recorrer el territorio buscando presas o agua, al trote suave (en vez de
 *       {@code quickening:explore}).</li>
 *   <li>{@code pack_follow}: seguir al lider andando; solo aprieta el paso si se ha quedado muy
 *       atras (en vez de {@code quickening:follow_leader}).</li>
 *   <li>{@code chase}: cazar acercandose al paso mientras la presa esta lejos y corriendo solo en el
 *       ultimo tramo (envuelve la caza del motor).</li>
 * </ul>
 */
public final class Pace {
    private Pace() {}

    public static final EcoId PROWL = EcoId.of(QuickeningWildlifeMod.MOD_ID, "prowl");
    public static final EcoId ROAM = EcoId.of(QuickeningWildlifeMod.MOD_ID, "roam");
    public static final EcoId PACK_FOLLOW = EcoId.of(QuickeningWildlifeMod.MOD_ID, "pack_follow");
    public static final EcoId CHASE = EcoId.of(QuickeningWildlifeMod.MOD_ID, "chase");

    public static void registerAll() {
        Behaviors.register(PROWL, new Behaviors.Wander(10, 0.6));
        Behaviors.register(ROAM, new Behaviors.Wander(28, 0.75));
        Behaviors.register(PACK_FOLLOW, new PackFollow());
        Behaviors.register(CHASE, new Chase());
    }

    /** Seguir al lider andando; deprisa solo si esta muy lejos. */
    public static final class PackFollow implements ActionBehavior {
        private static final long REPATH_TICKS = 30;

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            Entity leader = PackLogic.findLeader(mob, brain, now);
            if (leader == null) return Status.FAILURE;
            double d2 = mob.distanceToSqr(leader);
            if (d2 < 6.0 * 6.0) {
                Movement.stop(mob);
                brain.needs().satisfy(Needs.SOCIAL, seconds / 30f);
                return Status.SUCCESS;
            }
            if (Movement.isDone(mob) || now >= brain.actionTimer()) {
                Movement.follow(mob, leader, d2 > 24.0 * 24.0 ? 1.0 : 0.65);
                brain.setActionTimer(now + REPATH_TICKS);
            }
            return Status.RUNNING;
        }
    }

    /**
     * Cazar sin malgastar fuerzas: lejos de la presa se acerca al paso (y algo agachado de cabeza,
     * mirandola); a menos de {@link #RUSH} bloques usa la caza del motor, que corre y muerde.
     */
    public static final class Chase implements ActionBehavior {
        private static final double RUSH = 12.0;

        /** La caza del motor (se busca cada vez por si otro mod la sustituye). */
        private static ActionBehavior hunt() {
            return Behaviors.get(Behaviors.HUNT).orElseThrow();
        }

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            Optional<PerceptionMemory.Memory> prey = brain.memory().strongest(StimulusKinds.PREY, now);
            if (prey.isEmpty()) return Status.FAILURE;
            Entity target = mob.level().getEntity((int) prey.get().sourceKey());
            if (target == null || !target.isAlive()) return hunt().tick(mob, brain, now, seconds);
            if (mob.distanceToSqr(target) > RUSH * RUSH) {
                mob.getLookControl().setLookAt(target, 30f, 30f);
                if (Movement.isDone(mob) || now % 20 == 0) Movement.follow(mob, target, 0.75);
                brain.needs().add(Needs.FATIGUE, seconds / 300f);
                return Status.RUNNING;
            }
            return hunt().tick(mob, brain, now, seconds);
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            hunt().stop(mob, brain);
        }
    }
}
