package dev.quickening.wildlife.behavior;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.need.Needs;
import dev.quickening.api.perception.PerceptionMemory;
import dev.quickening.api.perception.StimulusKinds;
import dev.quickening.api.pheromone.PheromoneWorld;
import dev.quickening.api.pheromone.Pheromones;
import dev.quickening.api.world.behavior.ActionBehavior;
import dev.quickening.api.world.behavior.Behaviors;
import dev.quickening.api.world.behavior.Movement;
import dev.quickening.wildlife.QuickeningWildlifeMod;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.entity.BeehiveBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.Optional;

/**
 * Abejas con feromonas.
 * <ul>
 *   <li><b>Polinizar:</b> va a una flor que recuerda; si no recuerda ninguna, sigue el rastro de
 *       feromona que dejaron otras abejas; si no hay rastro, explora. Al recoger nectar marca la flor.</li>
 *   <li><b>Volver a la colmena:</b> con nectar, de noche o con lluvia. Por el camino de vuelta va
 *       dejando rastro, asi las demas encuentran las flores buenas. Al pasar sobre cultivos les ayuda
 *       a crecer (como en Minecraft).</li>
 *   <li><b>Alarma:</b> una abeja atacada suelta feromona de alarma; las que la huelen pican al atacante.</li>
 * </ul>
 * Las feromonas son del motor (Quickening API) y sirven para cualquier otro insecto.
 */
public final class Bees {
    private Bees() {}

    public static final EcoId POLLINATE = EcoId.of(QuickeningWildlifeMod.MOD_ID, "pollinate");
    public static final EcoId RETURN_HIVE = EcoId.of(QuickeningWildlifeMod.MOD_ID, "return_hive");
    public static final EcoId STING = EcoId.of(QuickeningWildlifeMod.MOD_ID, "sting");

    /** Ticks que pasa sobre una flor recogiendo nectar. */
    private static final long GATHER_TICKS = 60;

    public static void registerAll() {
        Behaviors.register(POLLINATE, new Pollinate());
        Behaviors.register(RETURN_HIVE, new ReturnHive());
        Behaviors.register(STING, new Sting());
    }

    /** Una abeja atacada suelta feromona de alarma donde esta. */
    public static void onDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof Bee bee && bee.level() instanceof ServerLevel server) {
            PheromoneWorld.deposit(server, bee.blockPosition(), Pheromones.ALARM, 4f);
        }
    }

    public static final class Pollinate implements ActionBehavior {
        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            if (!(mob instanceof Bee bee) || !(bee.level() instanceof ServerLevel server)) return Status.FAILURE;
            if (bee.hasNectar()) return Status.SUCCESS;
            Optional<PerceptionMemory.Memory> flower = brain.memory().strongest(StimulusKinds.FOOD, now);
            if (flower.isPresent()) {
                PerceptionMemory.Memory f = flower.get();
                BlockPos pos = BlockPos.containing(f.x(), f.y(), f.z());
                if (!server.getBlockState(pos).is(BlockTags.BEE_ATTRACTIVE)) {
                    brain.memory().forgetSource(f.sourceKey());
                    return Status.RUNNING;
                }
                if (bee.position().distanceToSqr(Vec3.atCenterOf(pos)) < 1.6 * 1.6) {
                    Movement.stop(bee);
                    long t = brain.actionTimer();
                    if (t == 0L) {
                        brain.setActionTimer(now + GATHER_TICKS);
                        return Status.RUNNING;
                    }
                    if (now < t) return Status.RUNNING;
                    bee.setHasNectar(true);
                    bee.setSavedFlowerPos(pos);
                    PheromoneWorld.deposit(server, pos, Pheromones.TRAIL, 3f);
                    return Status.SUCCESS;
                }
                Movement.moveTo(bee, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 1.0);
                return Status.RUNNING;
            }
            if (!Movement.isDone(bee)) return Status.RUNNING;
            // Sin flor en la memoria: seguir el rastro de otras abejas o explorar.
            BlockPos up = PheromoneWorld.uphill(server, bee.blockPosition(), Pheromones.TRAIL, 6);
            Vec3 next = up != null ? Vec3.atCenterOf(up) : Movement.randomTarget(bee, 12);
            if (next == null) return Status.FAILURE;
            Movement.moveTo(bee, next.x, next.y, next.z, 1.0);
            return Status.RUNNING;
        }
    }

    public static final class ReturnHive implements ActionBehavior {
        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            if (!(mob instanceof Bee bee) || !(bee.level() instanceof ServerLevel server)) return Status.FAILURE;
            BlockPos hive = bee.getHivePos();
            if (hive == null || !server.getBlockState(hive).is(BlockTags.BEEHIVES)) {
                Optional<PerceptionMemory.Memory> known = brain.memory().strongest(StimulusKinds.SHELTER, now);
                if (known.isEmpty()) return Status.FAILURE;
                hive = BlockPos.containing(known.get().x(), known.get().y(), known.get().z());
                bee.setHivePos(hive);
            }
            if (bee.hasNectar()) {
                // Rastro de vuelta: de la flor a la colmena.
                PheromoneWorld.deposit(server, bee.blockPosition(), Pheromones.TRAIL, 0.8f);
                helpCrops(bee, server);
            }
            if (bee.position().distanceToSqr(Vec3.atCenterOf(hive)) < 2.2 * 2.2) {
                PheromoneWorld.deposit(server, hive, Pheromones.HOME, 2f);
                if (server.getBlockEntity(hive) instanceof BeehiveBlockEntity entity && !entity.isFull()) {
                    if (bee.hasNectar()) brain.needs().satisfy(Needs.HUNGER, 0.8f);
                    brain.needs().satisfy(Needs.SLEEP, 1f);
                    brain.needs().satisfy(Needs.FATIGUE, 1f);
                    entity.addOccupant(bee);
                    return Status.SUCCESS;
                }
                return Status.FAILURE;
            }
            Movement.moveTo(bee, hive.getX() + 0.5, hive.getY() + 0.5, hive.getZ() + 0.5, 1.0);
            return Status.RUNNING;
        }

        /** Al pasar sobre cultivos con polen, a veces les ayuda a crecer (como en Minecraft). */
        private static void helpCrops(Bee bee, ServerLevel server) {
            if (bee.getRandom().nextInt(10) != 0) return;
            for (int i = 1; i <= 2; i++) {
                BlockPos below = bee.blockPosition().below(i);
                BlockState state = server.getBlockState(below);
                if (state.is(BlockTags.BEE_GROWABLES) && state.getBlock() instanceof BonemealableBlock crop
                        && crop.isValidBonemealTarget(server, below, state, BonemealSource.MOB)) {
                    crop.performBonemeal(server, bee.getRandom(), below, state, BonemealSource.MOB);
                    server.levelEvent(2011, below, 15);
                    return;
                }
            }
        }
    }

    /** Picar a quien ataco a la colonia. Una abeja que pica muere poco despues, como en Minecraft. */
    public static final class Sting implements ActionBehavior {
        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            if (!(mob instanceof Bee bee) || bee.hasStung()) return Status.FAILURE;
            LivingEntity foe = Specials.foe(bee, brain, now);
            if (foe == null) return Status.SUCCESS;
            bee.getLookControl().setLookAt(foe, 30f, 30f);
            if (bee.isWithinMeleeAttackRange(foe)) {
                if (now >= brain.actionTimer() && bee.level() instanceof ServerLevel server) {
                    bee.swingForAttack(InteractionHand.MAIN_HAND);
                    bee.doHurtTarget(server, foe);
                    brain.setActionTimer(now + 20);
                }
            } else {
                Movement.follow(bee, foe, 1.4);
            }
            return Status.RUNNING;
        }
    }
}
