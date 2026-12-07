package dev.quickening.wildlife.behavior;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.need.Needs;
import dev.quickening.api.world.behavior.ActionBehavior;
import dev.quickening.api.world.behavior.Movement;
import dev.quickening.wildlife.QuickeningWildlifeMod;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.level.Level;

/**
 * Colgarse a dormir (murcielago): busca un techo encima, vuela justo debajo y se cuelga. Mientras
 * esta colgado recupera sueno. Si elige otra cosa, se descuelga.
 */
public final class Roost implements ActionBehavior {
    public static final EcoId ID = EcoId.of(QuickeningWildlifeMod.MOD_ID, "roost");
    private static final int CEILING_SEARCH = 10;

    @Override
    public Status tick(Mob mob, EcoBrain brain, long gameTime, float seconds) {
        if (!(mob instanceof Bat bat)) return Status.FAILURE;
        Level level = bat.level();
        BlockPos above = bat.blockPosition().above();
        if (bat.isResting() || level.getBlockState(above).isRedstoneConductor(level, above)) {
            Movement.stop(bat);
            bat.setResting(true);
            brain.needs().satisfy(Needs.SLEEP, seconds / 120f);
            brain.needs().satisfy(Needs.FATIGUE, seconds / 30f);
            return Status.RUNNING;
        }
        if (!Movement.isDone(bat)) return Status.RUNNING;
        BlockPos.MutableBlockPos cursor = bat.blockPosition().mutable();
        for (int i = 0; i < CEILING_SEARCH; i++) {
            cursor.move(0, 1, 0);
            if (level.getBlockState(cursor).isRedstoneConductor(level, cursor)) {
                Movement.moveTo(bat, bat.getX(), cursor.getY() - 0.6, bat.getZ(), 1.0);
                return Status.RUNNING;
            }
            if (!level.getBlockState(cursor).isAir()) break;
        }
        // Sin techo encima: se mueve un poco y vuelve a mirar.
        var next = Movement.randomTarget(bat, 6);
        if (next != null) Movement.moveTo(bat, next.x, next.y + 2, next.z, 1.0);
        return Status.RUNNING;
    }

    @Override
    public void stop(Mob mob, EcoBrain brain) {
        if (mob instanceof Bat bat) bat.setResting(false);
        Movement.stop(mob);
    }
}
