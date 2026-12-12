package dev.quickening.api.world.behavior;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.pheromone.PheromoneType;
import dev.quickening.api.pheromone.PheromoneWorld;
import dev.quickening.api.world.WorldEnvironment;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Formas de cazar sin ir de frente, para mods de monstruos: acechar sin ser visto ({@link Stalk}),
 * esperar escondido a que la presa se acerque ({@link Ambush}) y seguir un rastro de olor
 * ({@link FollowScent}, por ejemplo el de sangre).
 */
public final class Stalking {
    private Stalking() {}

    /** Si ese jugador le esta mirando (cerca del centro de su vista y sin nada en medio). */
    public static boolean watchedBy(Mob mob, LivingEntity target, double cone) {
        return target instanceof Player p && !p.isSpectator()
                && WorldEnvironment.lookFactor(p.getViewVector(1f), p.getEyePosition(), mob.getEyePosition(), mob.getBbHeight()) >= cone
                && p.hasLineOfSight(mob);
    }

    /**
     * Acechar: acercarse a la presa por donde no mira (rodeandola por detras cuando aun esta lejos) y
     * quedarse quieto mientras le mira. Termina bien al llegar a {@code closeEnough} bloques: ahi
     * empieza el ataque (otra accion). Es el creeper.
     *
     * @param speed       velocidad al acercarse
     * @param closeEnough a que distancia deja de acechar
     * @param freezeCone  lo centrado que tiene que estar en la vista de la presa para quedarse quieto
     *                    (coseno; mas de 1 = nunca se para)
     */
    public record Stalk(EcoId kind, double speed, float closeEnough, double freezeCone,
                        Combat.Preference preference) implements ActionBehavior {
        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            LivingEntity target = Combat.pickTarget(mob, brain, now, kind, preference, Combat.LOST_SECONDS);
            if (target == null) return Status.FAILURE;
            Combat.markTarget(mob, target);
            double dist = mob.distanceTo(target);
            if (dist <= closeEnough) return Status.SUCCESS;
            if (watchedBy(mob, target, freezeCone)) {
                // Le estan mirando: quieto, como una estatua, hasta que se gire.
                Movement.stop(mob);
                return Status.RUNNING;
            }
            Vec3 goal = target.position();
            if (dist > closeEnough + 4) {
                // Lejos: va hacia la espalda de la presa, fuera de su vista.
                Vec3 view = target.getViewVector(1f).multiply(1, 0, 1);
                if (view.lengthSqr() > 1.0E-4) {
                    Vec3 behind = goal.subtract(view.normalize().scale(Math.min(4.0, dist * 0.4)));
                    Vec3 g = Combat.Vantage.ground(mob.level(), behind.x, behind.y, behind.z, mob);
                    if (g != null) goal = g;
                }
            }
            if (!Movement.moveTo(mob, goal.x, goal.y, goal.z, speed)) Movement.follow(mob, target, speed);
            return Status.RUNNING;
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            Combat.clearTarget(mob);
            Movement.stop(mob);
        }
    }

    /**
     * Emboscada: ir a un sitio escondido cerca (oscuro, alto o pegado a una pared; las arañas suben a
     * los arboles y los salientes) y esperar quieto a que la presa pase a menos de
     * {@code triggerRange}. Entonces salta sobre ella y termina bien (sigue el ataque). Si espera mas
     * de {@code maxWaitSeconds}, desiste.
     */
    public record Ambush(EcoId kind, float triggerRange, float maxWaitSeconds, int hideRadius,
                         Combat.Preference preference) implements ActionBehavior {
        private static final Map<Mob, Object[]> STATES = new WeakHashMap<>();
        private static final int SAMPLES = 16;
        /** La presa puede no verse un rato desde el escondite: se la sigue recordando. */
        private static final float PATIENCE_SECONDS = 15f;

        @Override
        public void start(Mob mob, EcoBrain brain) {
            STATES.put(mob, new Object[]{null, mob.level().getGameTime()});
        }

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            Object[] st = STATES.computeIfAbsent(mob, m -> new Object[]{null, now});
            LivingEntity target = Combat.pickTarget(mob, brain, now, kind, preference, PATIENCE_SECONDS);
            if (target == null) return Status.FAILURE;
            if ((now - (long) st[1]) / 20f > maxWaitSeconds) return Status.FAILURE;
            // Si la presa ya esta atrapada (en una telaraña), no hay nada que esperar: a por ella.
            if (mob.level().getBlockState(target.blockPosition()).is(net.minecraft.world.level.block.Blocks.COBWEB)) return Status.FAILURE;
            double dist = mob.distanceTo(target);
            if (dist <= triggerRange) {
                if (mob.onGround() || mob.onClimbable()) Combat.leap(mob, target, 0.45);
                return Status.SUCCESS;
            }
            Vec3 spot = (Vec3) st[0];
            if (spot == null) {
                spot = find(mob, target);
                if (spot == null) spot = mob.position();
                st[0] = spot;
                Movement.moveTo(mob, spot.x, spot.y, spot.z, 1.0);
            }
            if (mob.position().distanceToSqr(spot) < 2.0 || Movement.isDone(mob)) {
                Movement.stop(mob);
                mob.getLookControl().setLookAt(target, 10f, 10f);
            }
            return Status.RUNNING;
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            STATES.remove(mob);
            Movement.stop(mob);
        }

        /** El mejor escondite cerca: oscuro, mas alto que la presa y con una pared o techo al lado. */
        public @Nullable Vec3 find(Mob mob, LivingEntity target) {
            Level level = mob.level();
            var random = mob.getRandom();
            Vec3 best = null;
            float bestScore = 0f;
            for (int i = 0; i < SAMPLES; i++) {
                double x = mob.getX() + random.nextInt(hideRadius * 2 + 1) - hideRadius;
                double z = mob.getZ() + random.nextInt(hideRadius * 2 + 1) - hideRadius;
                Vec3 g = Combat.Vantage.ground(level, x, mob.getY() + 3, z, mob);
                if (g == null) continue;
                float s = hideScore(level, BlockPos.containing(g), g.y - target.getY());
                if (s > bestScore) {
                    bestScore = s;
                    best = g;
                }
            }
            return best;
        }

        /** Lo bueno que es un escondite: oscuridad, altura sobre la presa y cobertura alrededor. */
        public static float hideScore(Level level, BlockPos pos, double heightOverTarget) {
            float dark = 1f - level.getMaxLocalRawBrightness(pos) / 15f;
            int cover = 0;
            for (var dir : net.minecraft.core.Direction.values()) {
                if (dir == net.minecraft.core.Direction.DOWN) continue;
                if (!level.getBlockState(pos.relative(dir)).getCollisionShape(level, pos.relative(dir)).isEmpty()) cover++;
            }
            return hideScore(dark, heightOverTarget, cover);
        }

        /** Pura: oscuridad (0-1), altura sobre la presa (bloques) y bloques solidos alrededor (0-5). */
        public static float hideScore(float dark, double heightOverTarget, int cover) {
            float height = (float) Math.max(0.0, Math.min(4.0, heightOverTarget)) / 4f;
            return 0.2f + 0.4f * dark + 0.25f * height + 0.15f * Math.min(3, cover) / 3f;
        }
    }

    /**
     * Seguir un rastro de olor cuesta arriba (hacia donde huele mas) hasta su origen, por ejemplo la
     * sangre de una presa herida. Termina bien al llegar a donde mas huele; falla si ya no huele nada.
     */
    public record FollowScent(PheromoneType pheromone, int radius, double speed) implements ActionBehavior {
        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            if (!(mob.level() instanceof ServerLevel server)) return Status.FAILURE;
            BlockPos here = mob.blockPosition();
            if (PheromoneWorld.smell(server, here, pheromone) <= 0.01f) return Status.FAILURE;
            BlockPos up = PheromoneWorld.uphill(server, here, pheromone, radius);
            if (up == null || up.distSqr(here) <= 2) return Status.SUCCESS;
            if (!Movement.moveTo(mob, up.getX() + 0.5, up.getY(), up.getZ() + 0.5, speed)) return Status.FAILURE;
            return Status.RUNNING;
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            Movement.stop(mob);
        }
    }
}
