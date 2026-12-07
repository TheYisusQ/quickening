package dev.quickening.wildlife.behavior;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.need.Needs;
import dev.quickening.api.perception.PerceptionMemory;
import dev.quickening.api.perception.StimulusKinds;
import dev.quickening.api.world.QuickeningWorld;
import dev.quickening.api.world.behavior.ActionBehavior;
import dev.quickening.api.world.behavior.Behaviors;
import dev.quickening.api.world.behavior.Movement;
import dev.quickening.wildlife.QuickeningWildlifeMod;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Strider;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/**
 * Los animales del Nether: el strider y el hoglin.
 *
 * <ul>
 *   <li><b>Strider:</b> fuera de la lava tiene frio (tirita y va lento) y vuelve a ella
 *       ({@code warm_up}). En la lava pasea con la navegacion de Minecraft, que sabe andar por
 *       encima.</li>
 *   <li><b>Hoglin:</b> pasta en el nylium ({@code forage}) y carga contra quien le ataca o se mete en
 *       su sitio ({@code hoglin_charge}). Su golpe lanza por los aires, como en Minecraft. Los
 *       hongos deformados, los portales y las anclas de reaparicion le dan miedo (en su JSON, como
 *       amenaza).</li>
 * </ul>
 */
public final class Nether {
    private Nether() {}

    public static final EcoId WARM_UP = EcoId.of(QuickeningWildlifeMod.MOD_ID, "warm_up");
    public static final EcoId HOGLIN_CHARGE = EcoId.of(QuickeningWildlifeMod.MOD_ID, "hoglin_charge");
    /** Lugares con lava que recuerda el strider (en su JSON, {@code block_relations}). */
    public static final EcoId LAVA = EcoId.of(QuickeningWildlifeMod.MOD_ID, "lava");
    /** Dato de la entidad para las decisiones: 1 si el strider tiene frio. */
    public static final String COLD_KEY = QuickeningWildlifeMod.MOD_ID + ":cold";
    /** Dato de la entidad para las decisiones: 1 si el hoglin tiene cerca algo que le da miedo (hongo deformado...). */
    public static final String REPELLED_KEY = QuickeningWildlifeMod.MOD_ID + ":repelled";
    private static final double REPELLENT_RANGE = 8.0;

    public static void registerAll() {
        Behaviors.register(WARM_UP, new WarmUp());
        Behaviors.register(HOGLIN_CHARGE, new HoglinCharge());
    }

    /**
     * Apunta en los datos del strider si tiene frio y en los del hoglin si recuerda cerca un bloque que
     * le da miedo, para que sus JSON lo usen ({@code "data"}): con miedo, el hoglin no carga y huye.
     */
    public static void onTick(EntityTickEvent.Post event) {
        if (event.getEntity().level().isClientSide() || event.getEntity().tickCount % 10 != 0) return;
        if (event.getEntity() instanceof Strider strider) {
            strider.getPersistentData().putFloat(COLD_KEY, strider.isSuffocating() ? 1f : 0f);
        } else if (event.getEntity() instanceof Hoglin hoglin) {
            hoglin.getPersistentData().putFloat(REPELLED_KEY, nearRepellent(hoglin) ? 1f : 0f);
        }
    }

    private static boolean nearRepellent(Mob mob) {
        EcoBrain brain = QuickeningWorld.brainOf(mob).orElse(null);
        if (brain == null) return false;
        long now = mob.level().getGameTime();
        boolean[] found = {false};
        brain.memory().forEach(now, m -> {
            if (found[0] || !m.kind().equals(StimulusKinds.THREAT)) return;
            if (mob.position().distanceToSqr(m.x(), m.y(), m.z()) > REPELLENT_RANGE * REPELLENT_RANGE) return;
            if (mob.level().getBlockState(BlockPos.containing(m.x(), m.y(), m.z())).is(BlockTags.HOGLIN_REPELLENTS)) found[0] = true;
        });
        return found[0];
    }

    /** Volver a la lava: a la que recuerda o, si no, a la mas cercana que encuentre. */
    public static final class WarmUp implements ActionBehavior {
        private static final int SEARCH_RADIUS = 10;

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            if (isWarm(mob)) return Status.SUCCESS;
            if (!Movement.isDone(mob)) return Status.RUNNING;
            BlockPos lava = remembered(mob, brain, now);
            if (lava == null) lava = nearest(mob);
            if (lava == null) return Status.FAILURE;
            // Encima de la lava, que es donde anda el strider.
            if (!Movement.moveTo(mob, lava.getX() + 0.5, lava.getY() + 1, lava.getZ() + 0.5, 1.0)) {
                brain.memory().forgetSource(dev.quickening.api.world.CreatureTicker.blockKey(lava));
                return Status.FAILURE;
            }
            return Status.RUNNING;
        }

        /**
         * Ya esta caliente: el strider cuando Minecraft deja de darle frio (no basta con llegar a la
         * orilla, tiene que meterse); otro mob, encima de la lava.
         */
        private static boolean isWarm(Mob mob) {
            return mob instanceof Strider strider ? !strider.isSuffocating() : isOnLava(mob);
        }

        private static boolean isOnLava(Mob mob) {
            Level level = mob.level();
            BlockPos feet = mob.blockPosition();
            return mob.isInLava() || level.getFluidState(feet).is(FluidTags.LAVA) || level.getFluidState(feet.below()).is(FluidTags.LAVA);
        }

        private static @Nullable BlockPos remembered(Mob mob, EcoBrain brain, long now) {
            Optional<PerceptionMemory.Memory> m = brain.memory().strongest(LAVA, now);
            if (m.isEmpty()) return null;
            BlockPos pos = BlockPos.containing(m.get().x(), m.get().y(), m.get().z());
            return isInterior(mob.level(), pos) ? pos : null;
        }

        /**
         * Lava con aire encima y lava a los cuatro lados: un sitio donde meterse de verdad (si va a la
         * orilla, se queda con las patas en tierra y sigue con frio).
         */
        private static boolean isInterior(Level level, BlockPos pos) {
            if (!level.getFluidState(pos).is(FluidTags.LAVA) || !level.getBlockState(pos.above()).isAir()) return false;
            for (var dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                if (!level.getFluidState(pos.relative(dir)).is(FluidTags.LAVA)) return false;
            }
            return true;
        }

        /** La lava (de dentro, no la orilla) con aire encima mas cercana. */
        private static @Nullable BlockPos nearest(Mob mob) {
            Level level = mob.level();
            BlockPos origin = mob.blockPosition();
            BlockPos best = null;
            double bestD = Double.MAX_VALUE;
            BlockPos.MutableBlockPos c = new BlockPos.MutableBlockPos();
            for (int dy = -4; dy <= 2; dy++) {
                for (int dx = -SEARCH_RADIUS; dx <= SEARCH_RADIUS; dx++) {
                    for (int dz = -SEARCH_RADIUS; dz <= SEARCH_RADIUS; dz++) {
                        c.set(origin.getX() + dx, origin.getY() + dy, origin.getZ() + dz);
                        if (!isInterior(level, c)) continue;
                        double d = c.distSqr(origin);
                        if (d < bestD) {
                            bestD = d;
                            best = c.immutable();
                        }
                    }
                }
            }
            return best;
        }
    }

    /**
     * Cargar (hoglin): va a por quien le ataco o, si no, a por el jugador o la amenaza mas cercana, y
     * golpea con los colmillos cada dos segundos. El golpe del hoglin lanza hacia arriba (lo hace su
     * propio ataque de Minecraft). Cansa: si se cansa o el objetivo se aleja mucho, lo deja.
     */
    public static final class HoglinCharge implements ActionBehavior {
        private static final long ATTACK_COOLDOWN = 40L;
        private static final double GIVE_UP = 20.0;

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            LivingEntity target = Specials.foe(mob, brain, now);
            if (target == null) target = Specials.strongest(mob, brain, StimulusKinds.PLAYER, now);
            if (target == null) return Status.FAILURE;
            if (mob.distanceToSqr(target) > GIVE_UP * GIVE_UP) {
                // Se fue lejos: lo da por perdido (si no, el recuerdo de donde estaba le haria volver a cargar).
                brain.memory().forgetSource(target.getId());
                return Status.SUCCESS;
            }
            brain.needs().add(Needs.FATIGUE, seconds / 60f);
            if (brain.needs().get(Needs.FATIGUE) > 0.9f) return Status.SUCCESS;
            Movement.face(mob, target);
            if (mob.isWithinMeleeAttackRange(target)) {
                if (now >= brain.actionTimer() && mob.level() instanceof ServerLevel server) {
                    mob.swingForAttack(InteractionHand.MAIN_HAND);
                    mob.doHurtTarget(server, target);
                    brain.setActionTimer(now + ATTACK_COOLDOWN);
                }
            } else {
                Movement.follow(mob, target, 1.3);
            }
            return Status.RUNNING;
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            Movement.stopFacing(mob);
            Movement.stop(mob);
        }
    }
}
