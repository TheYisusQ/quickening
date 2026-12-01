package dev.ecotone.wildlife.behavior;

import dev.ecotone.api.brain.EcoBrain;
import dev.ecotone.api.core.EcoId;
import dev.ecotone.api.need.Needs;
import dev.ecotone.api.world.behavior.ActionBehavior;
import dev.ecotone.wildlife.EcotoneWildlifeMod;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.EventHooks;

/**
 * Pastar: buscar hierba cerca, ir hasta ella y comerla. Igual que la oveja original, la hierba
 * alta desaparece y el bloque de cesped se vuelve tierra (si las reglas del mundo lo permiten).
 *
 * <p>Con {@code eatsGrassBlocks = false} ({@code nibble}) solo come plantas sueltas, como un conejo,
 * y no deja tierra.
 */
public final class Graze implements ActionBehavior {
    public static final EcoId ID = EcoId.of(EcotoneWildlifeMod.MOD_ID, "graze");
    public static final EcoId NIBBLE_ID = EcoId.of(EcotoneWildlifeMod.MOD_ID, "nibble");

    private final boolean eatsGrassBlocks;

    public Graze(boolean eatsGrassBlocks) {
        this.eatsGrassBlocks = eatsGrassBlocks;
    }

    /** Ticks que dura la animacion de comer (como en Minecraft). */
    private static final int EAT_TICKS = 40;
    /** Evento que hace bajar la cabeza a la oveja en el cliente. */
    private static final byte EAT_EVENT = 10;
    private static final int SEARCH_RADIUS = 8;
    private static final int SEARCH_TRIES = 12;
    /** Cuanta hambre quita cada bocado. */
    private static final float BITE = 0.35f;

    @Override
    public Status tick(PathfinderMob mob, EcoBrain brain, long gameTime, float seconds) {
        Level level = mob.level();
        long eatUntil = brain.actionTimer();

        if (eatUntil > 0L) {
            if (gameTime < eatUntil) return Status.RUNNING;
            return eat(mob, brain) ? Status.SUCCESS : Status.FAILURE;
        }

        if (isEdibleHere(level, mob.blockPosition())) {
            mob.getNavigation().stop();
            // El evento 10 solo significa "comer" para la oveja; en otras entidades es otra cosa.
            if (mob instanceof Sheep) level.broadcastEntityEvent(mob, EAT_EVENT);
            brain.setActionTimer(gameTime + EAT_TICKS);
            return Status.RUNNING;
        }

        if (!mob.getNavigation().isDone()) return Status.RUNNING;
        BlockPos target = findGrass(mob);
        if (target == null) return Status.FAILURE;
        mob.getNavigation().moveTo(target.getX() + 0.5, target.getY(), target.getZ() + 0.5, 1.0);
        return Status.RUNNING;
    }

    private boolean isEdibleHere(Level level, BlockPos feet) {
        return level.getBlockState(feet).is(BlockTags.EDIBLE_FOR_SHEEP)
                || (eatsGrassBlocks && level.getBlockState(feet.below()).is(Blocks.GRASS_BLOCK));
    }

    private boolean eat(PathfinderMob mob, EcoBrain brain) {
        Level level = mob.level();
        BlockPos feet = mob.blockPosition();
        boolean grief = level instanceof ServerLevel server && EventHooks.canEntityGrief(server, mob);
        if (level.getBlockState(feet).is(BlockTags.EDIBLE_FOR_SHEEP)) {
            if (grief) level.destroyBlock(feet, false);
        } else if (eatsGrassBlocks && level.getBlockState(feet.below()).is(Blocks.GRASS_BLOCK)) {
            if (grief) {
                level.levelEvent(2001, feet.below(), Block.getId(Blocks.GRASS_BLOCK.defaultBlockState()));
                level.setBlock(feet.below(), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        } else {
            return false; // la empujaron fuera de la hierba
        }
        mob.ate();
        brain.needs().satisfy(Needs.HUNGER, BITE);
        return true;
    }

    /** Busca al azar un sitio con hierba donde ponerse. Devuelve la posicion de los pies. */
    private BlockPos findGrass(PathfinderMob mob) {
        Level level = mob.level();
        BlockPos origin = mob.blockPosition();
        var random = mob.getRandom();
        for (int i = 0; i < SEARCH_TRIES; i++) {
            BlockPos feet = origin.offset(random.nextInt(SEARCH_RADIUS * 2 + 1) - SEARCH_RADIUS,
                    random.nextInt(5) - 2, random.nextInt(SEARCH_RADIUS * 2 + 1) - SEARCH_RADIUS);
            if (isEdibleHere(level, feet) && level.getBlockState(feet.above()).isAir()) return feet;
        }
        return null;
    }
}
