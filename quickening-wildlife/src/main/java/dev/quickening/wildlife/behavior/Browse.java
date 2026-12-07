package dev.quickening.wildlife.behavior;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.need.Needs;
import dev.quickening.api.perception.PerceptionMemory;
import dev.quickening.api.perception.StimulusKinds;
import dev.quickening.api.world.behavior.ActionBehavior;
import dev.quickening.api.world.behavior.Movement;
import dev.quickening.wildlife.QuickeningWildlifeMod;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.EventHooks;

import java.util.Optional;

/**
 * Ramonear: ir a una planta concreta que recuerda (la que su JSON marca como {@code quickening:food}
 * en {@code block_relations}, por ejemplo bambu o algas) y comerse un trozo. De una planta alta,
 * como el bambu, se come el trozo de arriba.
 */
public final class Browse implements ActionBehavior {
    /** Con la cabeza metida en la comida ve y oye menos: por eso los rebanos tienen centinelas. */
    @Override
    public float perceptionFactor() {
        return 0.6f;
    }

    public static final EcoId ID = EcoId.of(QuickeningWildlifeMod.MOD_ID, "browse");

    private static final long EAT_TICKS = 40L;
    private static final float BITE = 0.4f;
    /** Bloques de alto que sube buscando el trozo de arriba de una planta. */
    private static final int MAX_CLIMB = 16;

    @Override
    public Status tick(Mob mob, EcoBrain brain, long gameTime, float seconds) {
        Optional<PerceptionMemory.Memory> food = brain.memory().strongest(StimulusKinds.FOOD, gameTime);
        if (food.isEmpty()) return Status.FAILURE;
        PerceptionMemory.Memory f = food.get();
        Level level = mob.level();
        BlockPos pos = BlockPos.containing(f.x(), f.y(), f.z());
        BlockState state = level.getBlockState(pos);
        if (state.isAir()) {
            brain.memory().forgetSource(f.sourceKey());
            return Status.FAILURE;
        }

        long eatUntil = brain.actionTimer();
        if (eatUntil > 0L) {
            if (gameTime < eatUntil) return Status.RUNNING;
            BlockPos top = pos;
            for (int i = 0; i < MAX_CLIMB && level.getBlockState(top.above()).is(state.getBlock()); i++) top = top.above();
            if (level instanceof ServerLevel server && EventHooks.canEntityGrief(server, mob)) {
                level.destroyBlock(top, false, mob);
            }
            brain.needs().satisfy(Needs.HUNGER, BITE);
            return Status.SUCCESS;
        }

        // Lo que vio puede ser la punta de una planta alta: se va a por su base.
        BlockPos base = pos;
        for (int i = 0; i < MAX_CLIMB && level.getBlockState(base.below()).is(state.getBlock()); i++) base = base.below();
        double dx = mob.getX() - (base.getX() + 0.5), dz = mob.getZ() - (base.getZ() + 0.5);
        double reach = 1.5 + mob.getBbWidth() / 2;
        if (dx * dx + dz * dz < reach * reach && Math.abs(mob.getY() - base.getY()) < 2) {
            Movement.stop(mob);
            mob.getLookControl().setLookAt(base.getX() + 0.5, base.getY() + 1, base.getZ() + 0.5);
            brain.setActionTimer(gameTime + EAT_TICKS);
            return Status.RUNNING;
        }
        if (Movement.isDone(mob)
                && !Movement.moveTo(mob, base.getX() + 0.5, base.getY(), base.getZ() + 0.5, 1.0)) {
            brain.memory().forgetSource(f.sourceKey());
            return Status.FAILURE;
        }
        return Status.RUNNING;
    }
}
