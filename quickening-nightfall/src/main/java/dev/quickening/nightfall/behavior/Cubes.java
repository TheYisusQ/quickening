package dev.quickening.nightfall.behavior;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.need.Needs;
import dev.quickening.api.perception.StimulusKinds;
import dev.quickening.api.world.QuickeningWorld;
import dev.quickening.api.world.behavior.ActionBehavior;
import dev.quickening.api.world.behavior.Behaviors;
import dev.quickening.api.world.behavior.Combat;
import dev.quickening.api.world.behavior.Movement;
import dev.quickening.nightfall.QuickeningNightfallMod;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * El slime y el cubo de magma: sencillos. Tienen hambre de verdad y saltan hacia la presa (saltan mas
 * a menudo cuando atacan); el daño es el de Minecraft, al tocarla. Los pequeños siguen a los grandes
 * de su especie y huyen de las ranas (que se los comen). El cubo de magma salta mas alto y no le afecta
 * la lava (de Minecraft).
 *
 * <p>Se mueven con el salto de Minecraft ({@code Movement.HOP} de la API). Si es pequeño lo dice la
 * entrada {@code {"type": "data", "key": "quickening_nightfall:tiny"}}.
 */
public final class Cubes {
    private Cubes() {}

    public static final EcoId HUNT = EcoId.of(QuickeningNightfallMod.MOD_ID, "cube_hunt");
    public static final EcoId FOLLOW_BIGGER = EcoId.of(QuickeningNightfallMod.MOD_ID, "follow_bigger");
    public static final String TINY = QuickeningNightfallMod.MOD_ID + ":tiny";

    public static void registerAll() {
        Behaviors.register(HUNT, new Hunt());
        Behaviors.register(FOLLOW_BIGGER, new FollowBigger(16));
    }

    public static void onTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof AbstractCubeMob cube && cube.level() instanceof ServerLevel && cube.tickCount % 40 == 1) {
            cube.getPersistentData().putFloat(TINY, cube.isTiny() ? 1f : 0f);
        }
    }

    /** Morder (tocar) sacia el hambre; matar, mucho mas. */
    public static void onDamage(LivingDamageEvent.Post event) {
        if (event.getSource().getEntity() instanceof AbstractCubeMob cube) {
            QuickeningWorld.brainOf(cube).ifPresent(brain -> brain.needs().satisfy(Needs.HUNGER,
                    event.getEntity().isAlive() ? 0.08f : 0.5f));
        }
    }

    /** Saltar hacia la presa (el daño lo hace Minecraft al tocarla). */
    static final class Hunt implements ActionBehavior {
        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            LivingEntity target = Combat.pickTarget(mob, brain, now, StimulusKinds.PREY, Combat.Preference.NONE, Combat.LOST_SECONDS);
            if (target == null) return Status.FAILURE;
            Combat.markTarget(mob, target);
            mob.setAggressive(true);
            mob.getLookControl().setLookAt(target, 10f, 10f);
            Movement.follow(mob, target, 1.0);
            // Minecraft solo hace daño al tocar jugadores y golems; a los animales les muerde el motor.
            if (!(target instanceof Player) && !(target instanceof IronGolem) && mob instanceof AbstractCubeMob cube
                    && !cube.isTiny() && now >= brain.actionTimer() && mob.isWithinMeleeAttackRange(target)
                    && mob.getSensing().hasLineOfSight(target) && mob.level() instanceof ServerLevel level) {
                if (mob.doHurtTarget(level, target)) {
                    mob.playSound(SoundEvents.SLIME_ATTACK, 1f, (mob.getRandom().nextFloat() - mob.getRandom().nextFloat()) * 0.2f + 1f);
                }
                brain.setActionTimer(now + 20);
            }
            return Status.RUNNING;
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            mob.setAggressive(false);
            Combat.clearTarget(mob);
            Movement.stop(mob);
        }
    }

    /** Ir con el mas grande de los suyos que tenga cerca. */
    record FollowBigger(double radius) implements ActionBehavior {
        static @Nullable AbstractCubeMob bigger(Mob mob, double radius) {
            if (!(mob instanceof AbstractCubeMob self)) return null;
            AbstractCubeMob best = null;
            for (AbstractCubeMob other : mob.level().getEntitiesOfClass(AbstractCubeMob.class, mob.getBoundingBox().inflate(radius),
                    o -> o != self && o.getType() == self.getType() && o.getSize() > self.getSize())) {
                if (best == null || other.getSize() > best.getSize()
                        || (other.getSize() == best.getSize() && other.distanceToSqr(mob) < best.distanceToSqr(mob))) best = other;
            }
            return best;
        }

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            AbstractCubeMob big = bigger(mob, radius);
            if (big == null) return Status.FAILURE;
            double near = 2 + big.getBbWidth();
            if (mob.distanceToSqr(big) < near * near) {
                Movement.stop(mob);
                brain.needs().satisfy(Needs.SOCIAL, seconds / 30f);
                return Status.SUCCESS;
            }
            Movement.follow(mob, big, 1.0);
            return Status.RUNNING;
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            Movement.stop(mob);
        }
    }
}
