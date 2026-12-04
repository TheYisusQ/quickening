package dev.ecotone.wildlife.behavior;

import dev.ecotone.api.brain.EcoBrain;
import dev.ecotone.api.core.EcoId;
import dev.ecotone.api.need.Needs;
import dev.ecotone.api.perception.PerceptionMemory;
import dev.ecotone.api.perception.StimulusKinds;
import dev.ecotone.api.world.behavior.ActionBehavior;
import dev.ecotone.api.world.behavior.Behaviors;
import dev.ecotone.api.world.behavior.Movement;
import dev.ecotone.wildlife.EcotoneWildlifeMod;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Strider;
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

    public static final EcoId WARM_UP = EcoId.of(EcotoneWildlifeMod.MOD_ID, "warm_up");
    public static final EcoId HOGLIN_CHARGE = EcoId.of(EcotoneWildlifeMod.MOD_ID, "hoglin_charge");
    /** Lugares con lava que recuerda el strider (en su JSON, {@code block_relations}). */
    public static final EcoId LAVA = EcoId.of(EcotoneWildlifeMod.MOD_ID, "lava");
    /** Dato de la entidad para las decisiones: 1 si el strider tiene frio. */
    public static final String COLD_KEY = EcotoneWildlifeMod.MOD_ID + ":cold";

    public static void registerAll() {
        Behaviors.register(WARM_UP, new WarmUp());
        Behaviors.register(HOGLIN_CHARGE, new HoglinCharge());
    }

    /** Apunta en los datos del strider si tiene frio, para que su JSON lo use ({@code "data"}). */
    public static void onTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof Strider strider && !strider.level().isClientSide() && strider.tickCount % 10 == 0) {
            strider.getPersistentData().putFloat(COLD_KEY, strider.isSuffocating() ? 1f : 0f);
        }
    }

    /** Volver a la lava: a la que recuerda o, si no, a la mas cercana que encuentre. */
    public static final class WarmUp implements ActionBehavior {
        private static final int SEARCH_RADIUS = 10;

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            if (isOnLava(mob)) return Status.SUCCESS;
            if (!Movement.isDone(mob)) return Status.RUNNING;
            BlockPos lava = remembered(mob, brain, now);
            if (lava == null) lava = nearest(mob);
            if (lava == null) return Status.FAILURE;
            // Encima de la lava, que es donde anda el strider.
            if (!Movement.moveTo(mob, lava.getX() + 0.5, lava.getY() + 1, lava.getZ() + 0.5, 1.0)) {
                brain.memory().forgetSource(dev.ecotone.api.world.CreatureTicker.blockKey(lava));
                return Status.FAILURE;
            }
            return Status.RUNNING;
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
            return mob.level().getFluidState(pos).is(FluidTags.LAVA) ? pos : null;
        }

        /** La lava con aire encima mas cercana, buscando en espiral por capas. */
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
                        if (!level.getFluidState(c).is(FluidTags.LAVA)) continue;
                        if (!level.getBlockState(c.above()).isAir()) continue;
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
            if (mob.distanceToSqr(target) > GIVE_UP * GIVE_UP) return Status.SUCCESS;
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
