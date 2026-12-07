package dev.quickening.wildlife.behavior;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.perception.PerceptionMemory;
import dev.quickening.api.perception.StimulusKinds;
import dev.quickening.api.world.Signals;
import dev.quickening.api.world.behavior.ActionBehavior;
import dev.quickening.api.world.behavior.Behaviors;
import dev.quickening.api.world.behavior.Movement;
import dev.quickening.wildlife.QuickeningWildlifeMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathType;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Mobs hostiles. El husk es la base: un no muerto movido por el ansia, que oye ruidos, le atraen las
 * luces que destacan, gime para llamar a la horda, persigue, rompe puertas en dificil y se aletarga
 * cuando no pasa nada.
 */
public final class Hostiles {
    private Hostiles() {}

    public static final EcoId GROAN = EcoId.of(QuickeningWildlifeMod.MOD_ID, "groan");
    public static final EcoId LETHARGY = EcoId.of(QuickeningWildlifeMod.MOD_ID, "lethargy");
    public static final EcoId UNDEAD_HUNT = EcoId.of(QuickeningWildlifeMod.MOD_ID, "undead_hunt");
    /** Los que acuden al gemido de los suyos: zombis, husks, ahogados y aldeanos zombi. */
    public static final TagKey<EntityType<?>> HORDE = TagKey.create(Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(QuickeningWildlifeMod.MOD_ID, "horde"));

    public static void registerAll() {
        Behaviors.register(GROAN, new Groan());
        Behaviors.register(LETHARGY, new Lethargy());
        Behaviors.register(UNDEAD_HUNT, new UndeadHunt());
    }

    /**
     * El husk rodea el agua: si se ahoga se convierte en zombi. Para su navegacion el agua no se
     * puede cruzar.
     */
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof Husk husk) {
            husk.setPathfindingMalus(PathType.WATER, -1f);
            husk.setPathfindingMalus(PathType.WATER_BORDER, 8f);
        }
    }

    /**
     * Gemir: al ver una presa suelta un gemido. Los de la horda que lo oyen (32 bloques) se enteran
     * de donde esta la presa y van a por ella. Asi se juntan las hordas, sin lider.
     */
    public static final class Groan implements ActionBehavior {
        private static final double RANGE = 32;

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            Optional<PerceptionMemory.Memory> prey = brain.memory().strongest(StimulusKinds.PREY, now);
            if (prey.isEmpty()) return Status.FAILURE;
            Entity target = mob.level().getEntity((int) prey.get().sourceKey());
            if (target == null) return Status.FAILURE;
            mob.getLookControl().setLookAt(target, 30f, 30f);
            // Mas fuerte y grave que su gemido normal: se oye lejos.
            if (mob instanceof Husk) mob.playSound(net.minecraft.sounds.SoundEvents.HUSK_AMBIENT, 2.5f, 0.8f);
            else mob.playAmbientSound();
            Signals.share(mob, StimulusKinds.PREY, target, RANGE, m -> m.getType().builtInRegistryHolder().is(HORDE));
            return Status.SUCCESS;
        }
    }

    /** Letargo: saciado y sin nada que oir ni ver, se queda quieto. Percibe algo menos. */
    public static final class Lethargy implements ActionBehavior {
        @Override
        public float perceptionFactor() {
            return 0.7f;
        }

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            Movement.stop(mob);
            if (brain.actionTimer() == 0L) brain.setActionTimer(now + 200 + mob.getRandom().nextInt(200));
            return now < brain.actionTimer() ? Status.RUNNING : Status.SUCCESS;
        }
    }

    /**
     * Perseguir y atacar como cualquier cazador del motor, pero un zombi que puede romper puertas
     * (en dificil, como en Minecraft) se pone a golpear la puerta de madera que le corta el paso.
     */
    public static final class UndeadHunt implements ActionBehavior {
        /** Ticks que tarda en romper una puerta (como en Minecraft). */
        private static final int BREAK_TICKS = 240;

        private record Breaking(BlockPos door, long start) {}

        private static final Map<Integer, Breaking> BREAKING = new HashMap<>();

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            if (mob instanceof Zombie zombie && zombie.canBreakDoors() && mob.level().getDifficulty() == Difficulty.HARD) {
                Breaking b = BREAKING.get(mob.getId());
                BlockPos door = b != null ? b.door() : doorAhead(mob);
                if (door != null && isClosedWoodenDoor(mob.level(), door)) {
                    if (b == null) {
                        b = new Breaking(door, now);
                        BREAKING.put(mob.getId(), b);
                    }
                    breakDoor(mob, b, now);
                    return Status.RUNNING;
                }
                clear(mob);
            }
            return Behaviors.get(Behaviors.HUNT).map(h -> h.tick(mob, brain, now, seconds)).orElse(Status.FAILURE);
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            clear(mob);
            Movement.stop(mob);
        }

        private static void clear(Mob mob) {
            Breaking b = BREAKING.remove(mob.getId());
            if (b != null) mob.level().destroyBlockProgress(mob.getId(), b.door(), -1);
        }

        private static void breakDoor(Mob mob, Breaking b, long now) {
            Level level = mob.level();
            Movement.stop(mob);
            mob.getLookControl().setLookAt(b.door().getX() + 0.5, b.door().getY() + 0.5, b.door().getZ() + 0.5);
            if (mob.getRandom().nextInt(4) == 0) {
                level.levelEvent(1019, b.door(), 0);
                mob.swingForAttack(mob.getUsedItemHand());
            }
            long elapsed = now - b.start();
            level.destroyBlockProgress(mob.getId(), b.door(), (int) (elapsed * 10 / BREAK_TICKS));
            if (elapsed >= BREAK_TICKS) {
                BlockState state = level.getBlockState(b.door());
                level.removeBlock(b.door(), false);
                level.levelEvent(1021, b.door(), 0);
                level.levelEvent(2001, b.door(), Block.getId(state));
                BREAKING.remove(mob.getId());
            }
        }

        /** Una puerta de madera cerrada en los proximos pasos de su camino, o justo delante. */
        private static BlockPos doorAhead(Mob mob) {
            if (!mob.horizontalCollision) return null;
            Path path = mob.getNavigation().getPath();
            if (path != null && !path.isDone()) {
                for (int i = 0; i < Math.min(path.getNextNodeIndex() + 2, path.getNodeCount()); i++) {
                    Node node = path.getNode(i);
                    BlockPos pos = new BlockPos(node.x, node.y + 1, node.z);
                    if (mob.distanceToSqr(pos.getX(), mob.getY(), pos.getZ()) <= 2.25 && isClosedWoodenDoor(mob.level(), pos)) {
                        return pos;
                    }
                }
            }
            BlockPos ahead = mob.blockPosition().relative(mob.getDirection()).above();
            if (isClosedWoodenDoor(mob.level(), ahead)) return ahead;
            ahead = mob.blockPosition().relative(mob.getDirection());
            return isClosedWoodenDoor(mob.level(), ahead) ? ahead : null;
        }

        private static boolean isClosedWoodenDoor(Level level, BlockPos pos) {
            BlockState state = level.getBlockState(pos);
            return DoorBlock.isWoodenDoor(state) && !state.getValue(DoorBlock.OPEN);
        }
    }
}
