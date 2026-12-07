package dev.quickening.wildlife.behavior;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.need.Needs;
import dev.quickening.api.perception.PerceptionMemory;
import dev.quickening.api.perception.StimulusKinds;
import dev.quickening.api.world.behavior.ActionBehavior;
import dev.quickening.api.world.behavior.Behaviors;
import dev.quickening.api.world.behavior.Movement;
import dev.quickening.wildlife.QuickeningWildlifeMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Ratos libres: cerdos que se revuelcan en el barro con calor, gallinas que duermen en alto, crias
 * que juegan a perseguirse y delfines que acompanan a los barcos.
 */
public final class Leisure {
    private Leisure() {}

    public static final EcoId WALLOW = EcoId.of(QuickeningWildlifeMod.MOD_ID, "wallow");
    public static final EcoId ROOST_HIGH = EcoId.of(QuickeningWildlifeMod.MOD_ID, "roost_high");
    public static final EcoId BABY_PLAY = EcoId.of(QuickeningWildlifeMod.MOD_ID, "baby_play");
    public static final EcoId ESCORT_BOAT = EcoId.of(QuickeningWildlifeMod.MOD_ID, "escort_boat");
    /** Lo que recuerda un cerdo de los charcos de barro. */
    public static final EcoId MUD = EcoId.of(QuickeningWildlifeMod.MOD_ID, "wallow");

    public static void registerAll() {
        Behaviors.register(WALLOW, new Wallow());
        Behaviors.register(ROOST_HIGH, new RoostHigh());
        Behaviors.register(BABY_PLAY, new BabyPlay());
        Behaviors.register(ESCORT_BOAT, new EscortBoat());
    }

    private static final Map<Integer, BlockPos> TARGETS = new HashMap<>();
    /** Cerdos que ya estan dentro del barro (desde ahi empieza a contar el rato). */
    private static final java.util.Set<Integer> SETTLED = new java.util.HashSet<>();
    private static final java.util.Set<Integer> WALKING = new java.util.HashSet<>();

    /**
     * Revolcarse: va al barro que conoce (o, si no, al agua), se mete y se queda un rato
     * refrescandose. Descansa un poco.
     */
    public static final class Wallow implements ActionBehavior {
        private static final long STAY = 300;

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            if (!(mob.level() instanceof ServerLevel server)) return Status.FAILURE;
            BlockPos target = TARGETS.get(mob.getId());
            if (target == null) {
                Optional<PerceptionMemory.Memory> spot = brain.memory().strongest(MUD, now);
                if (spot.isEmpty()) spot = brain.memory().strongest(StimulusKinds.WATER, now);
                if (spot.isEmpty()) return Status.FAILURE;
                BlockPos p = BlockPos.containing(spot.get().x(), spot.get().y(), spot.get().z());
                // Sobre el barro se pisa encima; en el agua se mete dentro.
                target = server.getBlockState(p).is(BlockTags.MUD) ? p.above() : p;
                TARGETS.put(mob.getId(), target);
            }
            boolean there = mob.position().distanceToSqr(Vec3.atBottomCenterOf(target)) < 1.4 * 1.4
                    || mob.isInWater() || server.getBlockState(mob.blockPosition().below()).is(BlockTags.MUD);
            if (!there) {
                if (brain.actionTimer() == 0L) brain.setActionTimer(now + 400);
                if (now > brain.actionTimer()) return Status.FAILURE;
                // La ruta se pide una vez; si se acaba sin llegar (el sitio no se alcanza del todo,
                // como el centro de una charca), vale con estar cerca o se deja. Antes se pedia en
                // cada tick y con muchos cerdos era lo que mas costaba.
                if (WALKING.add(mob.getId())) {
                    Movement.moveTo(mob, target.getX() + 0.5, target.getY(), target.getZ() + 0.5, 1.0);
                    return Status.RUNNING;
                }
                if (!Movement.isDone(mob)) return Status.RUNNING;
                if (mob.position().distanceToSqr(Vec3.atBottomCenterOf(target)) > 3.0 * 3.0) return Status.FAILURE;
            }
            if (SETTLED.add(mob.getId())) {
                Movement.stop(mob);
                brain.setActionTimer(now + STAY);
            }
            BlockState below = server.getBlockState(mob.blockPosition().below());
            if (mob.getRandom().nextInt(3) == 0) {
                if (mob.isInWater()) {
                    server.sendParticles(ParticleTypes.SPLASH, mob.getX(), mob.getY() + 0.5, mob.getZ(), 6, 0.3, 0.1, 0.3, 0.1);
                } else if (!below.isAir()) {
                    server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, below),
                            mob.getX(), mob.getY() + 0.2, mob.getZ(), 8, 0.3, 0.1, 0.3, 0.05);
                    mob.playSound(below.getSoundType().getStepSound(), 0.5f, 0.7f);
                }
            }
            brain.needs().satisfy(Needs.FATIGUE, 0.01f);
            return now < brain.actionTimer() ? Status.RUNNING : Status.SUCCESS;
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            TARGETS.remove(mob.getId());
            SETTLED.remove(mob.getId());
            WALKING.remove(mob.getId());
            Movement.stop(mob);
        }
    }

    /**
     * Dormir en alto: busca cerca un sitio un poco elevado donde subirse (un tronco, un bloque, una
     * losa) y duerme alli, como en un gallinero. Si no hay ninguno duerme donde esta.
     */
    public static final class RoostHigh implements ActionBehavior {
        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            BlockPos perch = TARGETS.get(mob.getId());
            if (perch == null) {
                perch = findPerch(mob.level(), mob.blockPosition(), 8);
                TARGETS.put(mob.getId(), perch != null ? perch : mob.blockPosition());
                if (perch != null) {
                    Movement.moveTo(mob, perch.getX() + 0.5, perch.getY(), perch.getZ() + 0.5, 1.0);
                    brain.setActionTimer(now + 300);
                }
                return Status.RUNNING;
            }
            boolean onPerch = mob.blockPosition().equals(perch) || mob.blockPosition().getY() >= perch.getY()
                    && mob.position().distanceToSqr(Vec3.atBottomCenterOf(perch)) < 1.0;
            if (!onPerch && now < brain.actionTimer() && !Movement.isDone(mob)) return Status.RUNNING;
            if (!onPerch && now < brain.actionTimer()) {
                Movement.moveTo(mob, perch.getX() + 0.5, perch.getY(), perch.getZ() + 0.5, 1.0);
                return Status.RUNNING;
            }
            // Ya esta (o no lo consigue): duerme ahi.
            return Behaviors.get(Behaviors.SLEEP).map(b -> b.tick(mob, brain, now, seconds)).orElse(Status.FAILURE);
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            TARGETS.remove(mob.getId());
            Movement.stop(mob);
        }

        /** El sitio mas alto cerca (1 o 2 bloques por encima del suelo) con suelo firme y hueco libre. */
        static BlockPos findPerch(Level level, BlockPos from, int radius) {
            BlockPos best = null;
            int bestHeight = 0;
            BlockPos.MutableBlockPos c = new BlockPos.MutableBlockPos();
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    for (int dy = 1; dy <= 2; dy++) {
                        c.set(from.getX() + dx, from.getY() + dy, from.getZ() + dz);
                        if (!level.isEmptyBlock(c) || !level.isEmptyBlock(c.above())) continue;
                        BlockPos under = c.below();
                        if (!level.getBlockState(under).isFaceSturdy(level, under, Direction.UP)) continue;
                        if (dy > bestHeight || (dy == bestHeight && best != null
                                && from.distSqr(c) < from.distSqr(best))) {
                            bestHeight = dy;
                            best = c.immutable();
                        }
                    }
                }
            }
            return best;
        }
    }

    /**
     * Jugar: una cria persigue a otra de su especie dando saltitos. Al alcanzarla se le pasan las
     * ganas de jugar un rato (y la otra suele devolverle la persecucion).
     */
    public static final class BabyPlay implements ActionBehavior {
        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            if (!mob.isBaby()) return Status.FAILURE;
            List<Mob> others = mob.level().getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(10),
                    m -> m != mob && m.isBaby() && m.isAlive() && m.getType() == mob.getType());
            Mob mate = others.stream().min(Comparator.comparingDouble(m -> m.distanceToSqr(mob))).orElse(null);
            if (mate == null) return Status.FAILURE;
            if (brain.actionTimer() == 0L) brain.setActionTimer(now + 200);
            if (mob.distanceToSqr(mate) < 1.3 * 1.3) {
                brain.needs().satisfy(Needs.PLAY, 0.4f);
                return Status.SUCCESS;
            }
            Movement.follow(mob, mate, 1.3);
            if (mob.onGround() && mob.getRandom().nextInt(4) == 0) mob.getJumpControl().jump();
            brain.needs().satisfy(Needs.PLAY, 0.02f);
            return now < brain.actionTimer() ? Status.RUNNING : Status.SUCCESS;
        }
    }

    /**
     * Acompanar barcos: el delfin nada al costado de un barco con gente, un poco por delante, y de vez
     * en cuando salta. Le divierte (baja las ganas de jugar).
     */
    public static final class EscortBoat implements ActionBehavior {
        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            if (!mob.isInWater()) return Status.FAILURE;
            Entity boat = mob.level().getEntities(mob, mob.getBoundingBox().inflate(32),
                            e -> e.getType().builtInRegistryHolder().is(EntityTypeTags.BOAT) && e.isInWater())
                    .stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(mob))).orElse(null);
            if (boat == null) return Status.SUCCESS;
            Vec3 v = boat.getDeltaMovement().multiply(1, 0, 1);
            Vec3 forward = v.lengthSqr() > 1.0E-3 ? v.normalize() : boat.getLookAngle().multiply(1, 0, 1).normalize();
            // A un costado (el mismo siempre para cada delfin) y algo por delante.
            Vec3 side = new Vec3(-forward.z, 0, forward.x).scale((mob.getId() & 1) == 0 ? 3 : -3);
            Vec3 to = boat.position().add(side).add(forward.scale(2)).add(0, -1, 0);
            Movement.moveTo(mob, to.x, to.y, to.z, 1.6);
            if (v.lengthSqr() > 0.01 && mob.distanceToSqr(to) < 9 && mob.getRandom().nextInt(6) == 0
                    && mob.level().isEmptyBlock(mob.blockPosition().above(2))) {
                Vec3 look = mob.getLookAngle();
                mob.setDeltaMovement(look.x * 0.6, 0.7, look.z * 0.6);
                mob.playSound(SoundEvents.DOLPHIN_JUMP, 1f, 1f);
            }
            brain.needs().satisfy(Needs.PLAY, 0.03f);
            return Status.RUNNING;
        }
    }
}
