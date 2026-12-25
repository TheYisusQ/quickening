package dev.quickening.wildlife.behavior;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.need.Needs;
import dev.quickening.api.world.behavior.ActionBehavior;
import dev.quickening.api.world.behavior.Movement;
import dev.quickening.api.world.behavior.Posture;
import dev.quickening.wildlife.QuickeningWildlifeMod;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

/**
 * Pastar: buscar hierba cerca, ir hasta ella y comerla a bocados, en el sitio, hasta saciarse;
 * de vez en cuando da un paso corto a la hierba de al lado. Igual que la oveja original, la hierba
 * alta desaparece y el bloque de cesped se vuelve tierra (si las reglas del mundo lo permiten),
 * pero no a cada bocado: uno de cada {@link #SPOIL_ONE_IN}, para que pastar un rato largo no deje
 * el prado pelado.
 *
 * <p>Tres formas, como en Minecraft:
 * <ul>
 *   <li>{@code graze} (oveja): come sobre el cesped y lo deja en tierra.</li>
 *   <li>{@code graze_gentle} (vaca, caballos, llamas): come sobre el cesped sin estropearlo.</li>
 *   <li>{@code nibble} (conejo): solo plantas sueltas.</li>
 * </ul>
 */
public final class Graze implements ActionBehavior {
    /** Con la cabeza metida en la comida ve y oye menos: por eso los rebanos tienen centinelas. */
    @Override
    public float perceptionFactor() {
        return 0.6f;
    }

    @Override
    public Posture.Settle settles(Mob mob, EcoBrain brain) {
        return Posture.Settle.STANDING;
    }

    public static final EcoId ID = EcoId.of(QuickeningWildlifeMod.MOD_ID, "graze");
    public static final EcoId NIBBLE_ID = EcoId.of(QuickeningWildlifeMod.MOD_ID, "nibble");
    public static final EcoId GENTLE_ID = EcoId.of(QuickeningWildlifeMod.MOD_ID, "graze_gentle");

    private final boolean eatsGrassBlocks;
    private final boolean leavesDirt;

    public Graze(boolean eatsGrassBlocks) {
        this(eatsGrassBlocks, eatsGrassBlocks);
    }

    public Graze(boolean eatsGrassBlocks, boolean leavesDirt) {
        this.eatsGrassBlocks = eatsGrassBlocks;
        this.leavesDirt = leavesDirt;
    }

    /**
     * Ticks de cada bocado: lo que dura el clip de pastar (arrancar la hierba y masticarla, unos 4
     * segundos; 0.31.0). Antes 40, como en Minecraft, y el animal se movia antes de acabar de masticar.
     */
    private static final int EAT_TICKS = 80;
    /** Evento que hace bajar la cabeza a la oveja en el cliente. */
    private static final byte EAT_EVENT = 10;
    private static final int SEARCH_RADIUS = 8;
    private static final int SEARCH_TRIES = 12;
    /**
     * Cuanta hambre quita cada bocado (unos 4 segundos). Antes 0,35: un bocado y a andar. Con 0,012 (0,006
     * por cada 2 segundos, como antes) una vaca (hambre x2) pasa algo mas de un tercio del tiempo
     * pastando, en ratos de casi un minuto.
     */
    private static final float BITE = 0.012f;
    /** Con esta hambre ya esta saciado y deja de pastar. */
    private static final float FULL = 0.05f;
    /** Uno de cada tantos bocados se come la planta o deja la tierra. */
    private static final int SPOIL_ONE_IN = 20;
    /** Uno de cada tantos bocados da un paso a la hierba de al lado. */
    private static final int STEP_ONE_IN = 5;

    @Override
    public Status tick(Mob mob, EcoBrain brain, long gameTime, float seconds) {
        Level level = mob.level();
        long eatUntil = brain.actionTimer();

        if (eatUntil > 0L) {
            if (gameTime < eatUntil) return Status.RUNNING;
            brain.setActionTimer(0L);
            if (!eat(mob, brain)) return Status.FAILURE;
            if (brain.needs().get(Needs.HUNGER) <= FULL) return Status.SUCCESS;
            // Sigue pastando: casi siempre en el sitio; a veces, un paso a la hierba de al lado.
            if (mob.getRandom().nextInt(STEP_ONE_IN) == 0) {
                BlockPos next = findGrass(mob, 2);
                if (next != null && !next.equals(mob.blockPosition())) {
                    Movement.moveTo(mob, next.getX() + 0.5, next.getY(), next.getZ() + 0.5, 0.6);
                    return Status.RUNNING;
                }
            }
        }

        if (isEdibleHere(level, mob.blockPosition()) && Movement.isDone(mob)) {
            Movement.stop(mob);
            // El evento 10 solo significa "comer" para la oveja; en otras entidades es otra cosa.
            if (mob instanceof Sheep) level.broadcastEntityEvent(mob, EAT_EVENT);
            brain.setActionTimer(gameTime + EAT_TICKS);
            return Status.RUNNING;
        }

        if (!Movement.isDone(mob)) return Status.RUNNING;
        // Primero cerca (un paso o dos); si no hay, mas lejos.
        BlockPos target = findGrass(mob, 2);
        if (target == null) target = findGrass(mob, SEARCH_RADIUS);
        if (target == null) return Status.FAILURE;
        Movement.moveTo(mob, target.getX() + 0.5, target.getY(), target.getZ() + 0.5, 1.0);
        return Status.RUNNING;
    }

    private boolean isEdibleHere(Level level, BlockPos feet) {
        return level.getBlockState(feet).is(BlockTags.EDIBLE_FOR_SHEEP)
                || (eatsGrassBlocks && level.getBlockState(feet.below()).is(Blocks.GRASS_BLOCK));
    }

    private boolean eat(Mob mob, EcoBrain brain) {
        Level level = mob.level();
        BlockPos feet = mob.blockPosition();
        boolean spoil = mob.getRandom().nextInt(SPOIL_ONE_IN) == 0;
        boolean grief = spoil && level instanceof ServerLevel server && EventHooks.canEntityGrief(server, mob);
        if (level.getBlockState(feet).is(BlockTags.EDIBLE_FOR_SHEEP)) {
            if (grief) level.destroyBlock(feet, false);
        } else if (eatsGrassBlocks && level.getBlockState(feet.below()).is(Blocks.GRASS_BLOCK)) {
            if (grief && leavesDirt) {
                level.levelEvent(2001, feet.below(), Block.getId(Blocks.GRASS_BLOCK.defaultBlockState()));
                level.setBlock(feet.below(), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        } else {
            return false; // la empujaron fuera de la hierba
        }
        // A la oveja le vuelve a crecer la lana al comer (como en Minecraft, una vez por comida).
        if (spoil) mob.ate();
        brain.needs().satisfy(Needs.HUNGER, BITE);
        return true;
    }

    /** Busca al azar un sitio con hierba donde ponerse. Devuelve la posicion de los pies. */
    private BlockPos findGrass(Mob mob, int radius) {
        Level level = mob.level();
        BlockPos origin = mob.blockPosition(), best = null;
        double worst = Double.MAX_VALUE;
        var random = mob.getRandom();
        for (int i = 0; i < SEARCH_TRIES; i++) {
            BlockPos feet = origin.offset(random.nextInt(radius * 2 + 1) - radius,
                    random.nextInt(3) - 1, random.nextInt(radius * 2 + 1) - radius);
            if (!isEdibleHere(level, feet) || !level.getBlockState(feet.above()).isAir()) continue;
            // Si puede elegir, donde este comodo
            double bad = Posture.discomfortAt(mob, Vec3.atBottomCenterOf(feet));
            if (bad < Posture.UNCOMFORTABLE) return feet;
            if (bad < worst) {
                worst = bad;
                best = feet;
            }
        }
        return best;
    }
}
