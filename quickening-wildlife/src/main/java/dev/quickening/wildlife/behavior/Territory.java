package dev.quickening.wildlife.behavior;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.need.Needs;
import dev.quickening.api.perception.PerceptionMemory;
import dev.quickening.api.perception.Sense;
import dev.quickening.api.perception.Stimulus;
import dev.quickening.api.perception.StimulusKinds;
import dev.quickening.api.pheromone.PheromoneWorld;
import dev.quickening.api.pheromone.Pheromones;
import dev.quickening.api.world.CreatureTicker;
import dev.quickening.api.world.QuickeningSpecies;
import dev.quickening.api.world.QuickeningWorld;
import dev.quickening.api.world.PackLogic;
import dev.quickening.api.world.behavior.ActionBehavior;
import dev.quickening.api.world.behavior.Behaviors;
import dev.quickening.api.world.behavior.Movement;
import dev.quickening.wildlife.QuickeningWildlifeMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Territorio y despensa.
 * <ul>
 *   <li><b>Marcar:</b> lobos y zorros recorren su zona y dejan marcas de olor (feromona de marca con
 *       dueno: la manada o el zorro). Duran media hora.</li>
 *   <li><b>Evitar marcas:</b> quien huele la marca de un rival se da la vuelta.</li>
 *   <li><b>Enterrar comida:</b> si un zorro caza mas de lo que necesita, entierra lo que sobra cerca
 *       y recuerda donde.</li>
 *   <li><b>Desenterrar:</b> con hambre vuelve a su escondite y se lo come.</li>
 * </ul>
 */
public final class Territory {
    private Territory() {}

    public static final EcoId MARK = EcoId.of(QuickeningWildlifeMod.MOD_ID, "mark");
    public static final EcoId AVOID_MARKS = EcoId.of(QuickeningWildlifeMod.MOD_ID, "avoid_marks");
    public static final EcoId BURY = EcoId.of(QuickeningWildlifeMod.MOD_ID, "bury");
    public static final EcoId DIG_CACHE = EcoId.of(QuickeningWildlifeMod.MOD_ID, "dig_cache");
    /** Lo que recuerda un zorro de sus escondites. */
    public static final EcoId CACHE = EcoId.of(QuickeningWildlifeMod.MOD_ID, "cache");
    /** Comida que le sobra y aun tiene que enterrar (0 a 1, en los datos de la entidad). */
    public static final String PENDING = QuickeningWildlifeMod.MOD_ID + ":cache";
    /** Comida que tiene enterrada en total. */
    private static final String STORED = QuickeningWildlifeMod.MOD_ID + ":cache_stored";
    /** Cuanto recuerda un escondite (vida media, en segundos). */
    private static final float CACHE_MEMORY = 2400f;
    private static final long DIG_TICKS = 40;

    public static void registerAll() {
        Behaviors.register(MARK, new Mark());
        Behaviors.register(AVOID_MARKS, new AvoidMarks());
        Behaviors.register(BURY, new Bury());
        Behaviors.register(DIG_CACHE, new DigCache());
    }

    /** Destino y momento en que termina de escarbar, por criatura (no hace falta guardarlo). */
    private record Plan(BlockPos target, long digUntil) {}

    private static final Map<Integer, Plan> PLANS = new HashMap<>();

    /**
     * Antes de que el motor le de de comer, el zorro mira cuanto le sobra de la presa: lo que no le
     * hace falta lo entierra despues.
     */
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getSource().getEntity() instanceof Fox fox) || fox.level().isClientSide()) return;
        EcoBrain brain = QuickeningWorld.brainOf(fox).orElse(null);
        var binding = QuickeningSpecies.get(fox.getType()).orElse(null);
        if (brain == null || binding == null) return;
        if (!StimulusKinds.PREY.equals(binding.classifier().classify(fox, event.getEntity()))) return;
        float surplus = mealSize(fox, event.getEntity()) - brain.needs().get(Needs.HUNGER);
        if (surplus >= 0.1f) {
            var data = fox.getPersistentData();
            data.putFloat(PENDING, Math.min(1f, data.getFloatOr(PENDING, 0f) + surplus));
        }
    }

    private static float mealSize(Entity hunter, Entity prey) {
        double ratio = volume(prey) / Math.max(0.01, volume(hunter));
        return (float) Math.max(0.15, Math.min(1.0, 0.15 + 0.75 * ratio));
    }

    private static double volume(Entity e) {
        return e.getBbWidth() * e.getBbWidth() * e.getBbHeight();
    }

    private static void digEffect(Mob mob, BlockPos pos) {
        if (!(mob.level() instanceof ServerLevel server)) return;
        BlockState ground = server.getBlockState(pos.below());
        if (ground.isAir()) return;
        server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground),
                pos.getX() + 0.5, pos.getY() + 0.1, pos.getZ() + 0.5, 8, 0.2, 0.05, 0.2, 0.05);
        mob.playSound(ground.getSoundType().getHitSound(), 0.6f, 0.8f);
    }

    /** Recorre su zona y deja una marca de olor al final del paseo. */
    public static final class Mark implements ActionBehavior {
        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            if (!(mob.level() instanceof ServerLevel server)) return Status.FAILURE;
            if (brain.actionTimer() == 0L) {
                Vec3 to = Movement.randomTarget(mob, 16);
                if (to == null) return Status.FAILURE;
                // Al paso: marcar la zona es una ronda tranquila, no una carrera.
                Movement.moveTo(mob, to.x, to.y, to.z, 0.6);
                brain.setActionTimer(now + 400);
                return Status.RUNNING;
            }
            if (!Movement.isDone(mob) && now < brain.actionTimer()) return Status.RUNNING;
            Movement.stop(mob);
            long owner = PackLogic.groupKey(mob, brain, now);
            PheromoneWorld.deposit(server, mob.blockPosition(), Pheromones.MARK, 4f, owner);
            if (mob instanceof Fox fox) fox.setIsCrouching(false);
            return Status.SUCCESS;
        }
    }

    /** Huele la marca de un rival y se aleja de ella. */
    public static final class AvoidMarks implements ActionBehavior {
        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            if (!(mob.level() instanceof ServerLevel server)) return Status.FAILURE;
            if (brain.actionTimer() != 0L) {
                return Movement.isDone(mob) || now >= brain.actionTimer() ? Status.SUCCESS : Status.RUNNING;
            }
            long self = PackLogic.groupKey(mob, brain, now);
            BlockPos source = PheromoneWorld.uphillForeign(server, mob.blockPosition(), Pheromones.MARK, 6, self);
            Vec3 from = Vec3.atCenterOf(source != null ? source : mob.blockPosition());
            if (source == null) {
                // Ya esta encima de lo mas fuerte: se aleja en la direccion por la que vino.
                from = mob.position().add(mob.getLookAngle().scale(2));
            }
            Vec3 away = Movement.awayFrom(mob, 16, from);
            if (away == null) return Status.FAILURE;
            Movement.moveTo(mob, away.x, away.y, away.z, 0.75);
            brain.setActionTimer(now + 300);
            return Status.RUNNING;
        }
    }

    /** Lleva lo que le sobra a un sitio cercano, escarba, lo entierra y recuerda donde. */
    public static final class Bury implements ActionBehavior {
        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            var data = mob.getPersistentData();
            float pending = data.getFloatOr(PENDING, 0f);
            if (pending <= 0f) return Status.FAILURE;
            Plan plan = PLANS.get(mob.getId());
            if (plan == null) {
                Vec3 to = Movement.randomTarget(mob, 8);
                if (to == null) return Status.FAILURE;
                PLANS.put(mob.getId(), new Plan(BlockPos.containing(to), 0L));
                Movement.moveTo(mob, to.x, to.y, to.z, 0.7);
                brain.setActionTimer(now + 300);
                return Status.RUNNING;
            }
            if (plan.digUntil() == 0L) {
                if (!Movement.isDone(mob) && now < brain.actionTimer()) return Status.RUNNING;
                Movement.stop(mob);
                PLANS.put(mob.getId(), new Plan(mob.blockPosition(), now + DIG_TICKS));
                if (mob instanceof Fox fox) fox.setIsCrouching(true);
                return Status.RUNNING;
            }
            digEffect(mob, plan.target());
            if (now < plan.digUntil()) return Status.RUNNING;
            BlockPos at = plan.target();
            brain.memory().rememberPlace(new Stimulus(CACHE, CreatureTicker.blockKey(at), Sense.SIGHT,
                    at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 1f, now), 2f, CACHE_MEMORY);
            data.putFloat(STORED, Math.min(2f, data.getFloatOr(STORED, 0f) + pending));
            data.remove(PENDING);
            return Status.SUCCESS;
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            PLANS.remove(mob.getId());
            if (mob instanceof Fox fox) fox.setIsCrouching(false);
            Movement.stop(mob);
        }
    }

    /** Vuelve a un escondite que recuerda, escarba y se come lo que enterro. */
    public static final class DigCache implements ActionBehavior {
        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            Optional<PerceptionMemory.Memory> cache = brain.memory().strongest(CACHE, now);
            if (cache.isEmpty()) return Status.FAILURE;
            BlockPos at = BlockPos.containing(cache.get().x(), cache.get().y(), cache.get().z());
            Plan plan = PLANS.get(mob.getId());
            if (plan == null || plan.digUntil() == 0L) {
                if (mob.position().distanceToSqr(Vec3.atBottomCenterOf(at)) > 1.5 * 1.5) {
                    Movement.moveTo(mob, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 1.0);
                    PLANS.put(mob.getId(), new Plan(at, 0L));
                    return Status.RUNNING;
                }
                Movement.stop(mob);
                PLANS.put(mob.getId(), new Plan(at, now + DIG_TICKS));
                if (mob instanceof Fox fox) fox.setIsCrouching(true);
                return Status.RUNNING;
            }
            digEffect(mob, at);
            if (now < plan.digUntil()) return Status.RUNNING;
            var data = mob.getPersistentData();
            float stored = data.getFloatOr(STORED, 0f);
            float eat = Math.min(0.5f, Math.max(0.2f, stored));
            brain.needs().satisfy(Needs.HUNGER, eat);
            data.putFloat(STORED, Math.max(0f, stored - eat));
            brain.memory().forgetSource(cache.get().sourceKey());
            mob.playSound(net.minecraft.sounds.SoundEvents.FOX_EAT, 1f, 1f);
            return Status.SUCCESS;
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            PLANS.remove(mob.getId());
            if (mob instanceof Fox fox) fox.setIsCrouching(false);
            Movement.stop(mob);
        }
    }
}
