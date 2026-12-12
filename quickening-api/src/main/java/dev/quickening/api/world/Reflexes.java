package dev.quickening.api.world;

import dev.quickening.api.world.behavior.Movement;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation;
import net.minecraft.world.entity.ambient.Bat;

/**
 * Reflejos: lo que el cuerpo hace solo, cada tick, sin pasar por una decision. Como la IA de
 * Minecraft esta apagada, Quickening tiene que hacerlo el mismo.
 * <ul>
 *   <li>Mantenerse a flote en el agua o la lava (los que no nadan de verdad).</li>
 *   <li>El aleteo del murcielago hacia su destino.</li>
 *   <li>Los movimientos propios (saltos del slime, vuelo del phantom) hacia su destino.</li>
 * </ul>
 */
public final class Reflexes {
    private Reflexes() {}

    static void tick(Mob mob) {
        Movement.tickSteer(mob);
        if (mob instanceof Bat bat) {
            Movement.tickFlight(bat);
            return;
        }
        if (Movement.kindOf(mob) == Movement.Kind.LAND && !(mob.getNavigation() instanceof AmphibiousPathNavigation)) {
            boolean deepWater = mob.isInWater() && mob.getFluidHeight(FluidTags.WATER) > mob.getFluidJumpThreshold();
            if ((deepWater || mob.isInLava()) && mob.getRandom().nextFloat() < 0.8f) {
                mob.getJumpControl().jump();
            }
        }
    }
}
