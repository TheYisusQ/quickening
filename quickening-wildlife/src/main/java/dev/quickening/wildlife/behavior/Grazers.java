package dev.quickening.wildlife.behavior;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.need.Needs;
import dev.quickening.api.world.behavior.ActionBehavior;
import dev.quickening.api.world.behavior.Behaviors;
import dev.quickening.api.world.behavior.Movement;
import dev.quickening.api.world.behavior.Posture;
import dev.quickening.wildlife.QuickeningWildlifeMod;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * Herbivoros que no malgastan energia (El autor, 7 de diciembre: las vacas no paraban de andar). Un
 * rumiante pasa la mayor parte del dia quieto: de pie rumiando o mirando, pastando en el sitio y
 * tumbado. Solo anda para buscar pasto, beber, seguir al rebano o huir.
 *
 * <ul>
 *   <li>{@code loaf}: quedarse de pie un rato (rumiando o mirando alrededor). El cansancio sube
 *       solo con el tiempo (el motor: de 0 a 1 en 15 minutos): al rato se tumba.</li>
 *   <li>{@code stroll}: un paseo corto, al paso, hasta un sitio cercano; al llegar se acaba (el
 *       {@code wander} del motor encadena paseos sin parar).</li>
 *   <li>{@code bed_down}: tumbarse a rumiar un buen rato (en vez de {@code quickening:rest}, que se
 *       levanta en cuanto se le pasa el cansancio).</li>
 * </ul>
 */
public final class Grazers {
    private Grazers() {}

    public static final EcoId LOAF = EcoId.of(QuickeningWildlifeMod.MOD_ID, "loaf");
    public static final EcoId STROLL = EcoId.of(QuickeningWildlifeMod.MOD_ID, "stroll");
    public static final EcoId BED_DOWN = EcoId.of(QuickeningWildlifeMod.MOD_ID, "bed_down");

    public static void registerAll() {
        Behaviors.register(LOAF, new Loaf());
        Behaviors.register(STROLL, new Stroll());
        Behaviors.register(BED_DOWN, new BedDown());
    }

    /** De pie un rato: de 15 a 45 segundos, mirando a su alrededor de vez en cuando. */
    public static final class Loaf implements ActionBehavior {
        private static final int MIN_TICKS = 300, EXTRA_TICKS = 600;

        @Override
        public Posture.Settle settles(Mob mob, EcoBrain brain) {
            return Posture.Settle.STANDING;
        }

        @Override
        public void start(Mob mob, EcoBrain brain) {
            Movement.stop(mob);
        }

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            Movement.stop(mob);
            if (brain.actionTimer() == 0L) brain.setActionTimer(now + MIN_TICKS + mob.getRandom().nextInt(EXTRA_TICKS));
            RandomSource r = mob.getRandom();
            // Cada pocos segundos gira la cabeza hacia otro lado, despacio.
            if (r.nextInt(80) == 0) {
                // Delante en Minecraft: (-sin(giro), cos(giro)); hasta 100 grados a cada lado.
                double a = Math.toRadians(mob.getYRot() + (r.nextDouble() - 0.5) * 200);
                mob.getLookControl().setLookAt(mob.getX() - Math.sin(a) * 8,
                        mob.getEyeY() + (r.nextDouble() - 0.6) * 2, mob.getZ() + Math.cos(a) * 8, 10f, 10f);
            }
            return now < brain.actionTimer() ? Status.RUNNING : Status.SUCCESS;
        }
    }

    /** Un paseo corto al paso: hasta un sitio a unos 6 bloques. Al llegar se acaba. */
    public static final class Stroll implements ActionBehavior {
        private static final int RADIUS = 6;
        private static final double SPEED = 0.8;
        /** Si no llega en 15 segundos, lo deja. */
        private static final long MAX_TICKS = 300;

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            brain.needs().add(Needs.FATIGUE, seconds / 400f);
            if (brain.actionTimer() == 0L) {
                Vec3 target = Movement.randomTarget(mob, RADIUS);
                if (target == null) return Status.FAILURE;
                Movement.moveTo(mob, target.x, target.y, target.z, SPEED);
                brain.setActionTimer(now + MAX_TICKS);
                return Status.RUNNING;
            }
            if (Movement.isDone(mob)) return Status.SUCCESS;
            return now < brain.actionTimer() ? Status.RUNNING : Status.SUCCESS;
        }
    }

    /**
     * Tumbado rumiando. El cansancio baja despacio (contando lo que sube solo, unos 6 minutos de 1 a
     * 0), asi que se queda echado un buen rato (un minuto o mas); el peso y la inercia de la especie
     * deciden cuando le compensa levantarse.
     */
    public static final class BedDown implements ActionBehavior {
        @Override
        public Posture.Settle settles(Mob mob, EcoBrain brain) {
            return Posture.Settle.LYING;
        }

        @Override
        public void start(Mob mob, EcoBrain brain) {
            Movement.stop(mob);
        }

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            Movement.stop(mob);
            brain.needs().satisfy(Needs.FATIGUE, seconds / 200f);
            return brain.needs().get(Needs.FATIGUE) <= 0.02f ? Status.SUCCESS : Status.RUNNING;
        }
    }
}
