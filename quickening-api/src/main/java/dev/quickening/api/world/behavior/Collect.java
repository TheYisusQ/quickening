package dev.quickening.api.world.behavior;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.need.NeedType;
import dev.quickening.api.need.Needs;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Colección de bloques: coger un bloque y llevarlo a otro sitio (el enderman). Lo mueve la necesidad
 * {@link Needs#COLLECTION}: coger el bloque la calma un poco y dejarlo lejos, el resto.
 *
 * <p>Respeta {@code mobGriefing} (ni coge ni deja nada si esta apagado) y los eventos de NeoForge al
 * poner bloques, como hace Minecraft.
 *
 * @param carrier  como lleva el bloque cada mob
 * @param wanted   que bloques le interesan
 * @param radius   a cuantos bloques busca uno
 * @param carryMin a cuantos bloques como minimo lo lleva antes de dejarlo
 * @param need     la necesidad que calma
 */
public record Collect(Carrier carrier, TagKey<Block> wanted, int radius, int carryMin, NeedType need) implements ActionBehavior {
    /** Coger el bloque calma esto; dejarlo, el resto. */
    public static final float TAKE_SATISFIES = 0.3f;

    /** Como lleva un mob el bloque que ha cogido. */
    public interface Carrier {
        boolean canCarry(Mob mob);

        @Nullable BlockState carried(Mob mob);

        void setCarried(Mob mob, @Nullable BlockState state);
    }

    /** El enderman: lo lleva en las manos (se ve). */
    public static final Carrier ENDERMAN = new Carrier() {
        @Override
        public boolean canCarry(Mob mob) {
            return mob instanceof Enderman;
        }

        @Override
        public @Nullable BlockState carried(Mob mob) {
            return ((Enderman) mob).getCarriedBlock();
        }

        @Override
        public void setCarried(Mob mob, @Nullable BlockState state) {
            ((Enderman) mob).setCarriedBlock(state);
        }
    };

    /** El enderman de Minecraft con los bloques que puede coger. */
    public static final Collect ENDERMAN_DEFAULT = new Collect(ENDERMAN, BlockTags.ENDERMAN_HOLDABLE, 10, 12, Needs.COLLECTION);

    private static final Map<Mob, State> STATES = new WeakHashMap<>();

    private static final class State {
        @Nullable BlockPos block;
        @Nullable Vec3 from;
        @Nullable BlockPos drop;
        long giveUp;
    }

    @Override
    public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
        if (!(mob.level() instanceof ServerLevel level) || !carrier.canCarry(mob) || !EventHooks.canEntityGrief(level, mob)) {
            return Status.FAILURE;
        }
        State st = STATES.computeIfAbsent(mob, m -> new State());
        if (st.giveUp == 0) st.giveUp = now + 600;
        if (now > st.giveUp) return Status.FAILURE;
        BlockState carried = carrier.carried(mob);
        if (carried == null) return take(mob, brain, level, st);
        return carry(mob, brain, level, st, carried);
    }

    private Status take(Mob mob, EcoBrain brain, ServerLevel level, State st) {
        if (st.block == null || !level.getBlockState(st.block).is(wanted)) {
            st.block = findWanted(mob, level);
            if (st.block == null) return Status.FAILURE;
        }
        BlockPos pos = st.block;
        if (mob.distanceToSqr(Vec3.atCenterOf(pos)) > 6.25) {
            if (Movement.isDone(mob) && !Movement.moveTo(mob, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 1.0)) {
                st.block = null;
            }
            return Status.RUNNING;
        }
        Movement.stop(mob);
        mob.getLookControl().setLookAt(Vec3.atCenterOf(pos));
        BlockState state = level.getBlockState(pos);
        if (!state.is(wanted) || !reachable(mob, level, pos)) {
            st.block = null;
            return Status.RUNNING;
        }
        level.removeBlock(pos, false);
        level.gameEvent(GameEvent.BLOCK_DESTROY, pos, GameEvent.Context.of(mob, state));
        carrier.setCarried(mob, state.getBlock().defaultBlockState());
        brain.needs().satisfy(need, TAKE_SATISFIES);
        st.block = null;
        st.from = mob.position();
        return Status.RUNNING;
    }

    private Status carry(Mob mob, EcoBrain brain, ServerLevel level, State st, BlockState carried) {
        if (st.from == null) st.from = mob.position();
        if (mob.position().distanceToSqr(st.from) < (double) carryMin * carryMin) {
            if (Movement.isDone(mob)) {
                Vec3 away = Movement.awayFrom(mob, carryMin + 6, st.from);
                if (away == null) away = Movement.randomTarget(mob, carryMin + 6);
                if (away != null) Movement.moveTo(mob, away.x, away.y, away.z, 1.0);
            }
            return Status.RUNNING;
        }
        Movement.stop(mob);
        BlockPos drop = findDrop(mob, level, carried);
        if (drop == null) {
            // Aqui no cabe: sigue andando un poco.
            Vec3 next = Movement.randomTarget(mob, 6);
            if (next != null) Movement.moveTo(mob, next.x, next.y, next.z, 1.0);
            return Status.RUNNING;
        }
        BlockState placed = Block.updateFromNeighbourShapes(carried, level, drop);
        if (EventHooks.onBlockPlace(mob, BlockSnapshot.create(level.dimension(), level, drop.below()), net.minecraft.core.Direction.UP)) {
            return Status.FAILURE;
        }
        level.setBlockAndUpdate(drop, placed);
        level.gameEvent(GameEvent.BLOCK_PLACE, drop, GameEvent.Context.of(mob, placed));
        carrier.setCarried(mob, null);
        brain.needs().satisfy(need, 1f);
        STATES.remove(mob);
        return Status.SUCCESS;
    }

    /** El bloque deseado mas cercano que vea (sin nada en medio), o null. */
    private @Nullable BlockPos findWanted(Mob mob, ServerLevel level) {
        BlockPos here = mob.blockPosition();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        var random = mob.getRandom();
        for (int i = 0; i < 48; i++) {
            BlockPos p = here.offset(random.nextInt(radius * 2 + 1) - radius, random.nextInt(7) - 3, random.nextInt(radius * 2 + 1) - radius);
            if (!level.getBlockState(p).is(wanted) || !level.getBlockState(p.above()).isAir()) continue;
            double d = p.distSqr(here);
            if (d < bestDist) {
                bestDist = d;
                best = p.immutable();
            }
        }
        return best;
    }

    private static boolean reachable(Mob mob, ServerLevel level, BlockPos pos) {
        Vec3 from = new Vec3(mob.getX(), mob.getEyeY(), mob.getZ());
        var hit = level.clip(new ClipContext(from, Vec3.atCenterOf(pos), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, mob));
        return hit.getBlockPos().equals(pos);
    }

    /** Un sitio junto al mob donde dejar el bloque, como Minecraft: aire sobre un bloque entero. */
    private static @Nullable BlockPos findDrop(Mob mob, ServerLevel level, BlockState carried) {
        BlockPos here = mob.blockPosition();
        for (BlockPos p : BlockPos.betweenClosed(here.offset(-2, -1, -2), here.offset(2, 1, 2))) {
            if (p.closerThan(here, 0.5) || p.equals(here.above())) continue;
            BlockPos below = p.below();
            BlockState belowState = level.getBlockState(below);
            if (level.getBlockState(p).isAir() && !belowState.isAir() && !belowState.is(Blocks.BEDROCK)
                    && !belowState.is(net.neoforged.neoforge.common.Tags.Blocks.ENDERMAN_PLACE_ON_BLACKLIST)
                    && belowState.isCollisionShapeFullBlock(level, below)
                    && carried.canSurvive(level, p)
                    && level.getEntities(mob, new AABB(p)).isEmpty()) {
                return p.immutable();
            }
        }
        return null;
    }

    @Override
    public void stop(Mob mob, EcoBrain brain) {
        STATES.remove(mob);
        Movement.stop(mob);
    }
}
