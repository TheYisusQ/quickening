package dev.ecotone.wildlife.behavior;

import dev.ecotone.api.brain.EcoBrain;
import dev.ecotone.api.core.EcoId;
import dev.ecotone.api.need.Needs;
import dev.ecotone.api.world.behavior.ActionBehavior;
import dev.ecotone.api.world.behavior.Movement;
import dev.ecotone.wildlife.EcotoneWildlifeMod;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * Picotear o hozar: ir dando pasos cortos por el suelo y comer lo que encuentra (semillas, raices,
 * bichos). No cambia ningun bloque. Lo usan la gallina, el cerdo, la champinaca y el hoglin (en el
 * nylium del Nether).
 *
 * <p>Solo alimenta si pisa tierra natural (cesped, tierra, micelio, podsol, nylium...): en piedra o arena
 * no encuentra nada y se va a otro sitio.
 */
public final class Forage implements ActionBehavior {
    /** Con la cabeza metida en la comida ve y oye menos: por eso los rebanos tienen centinelas. */
    @Override
    public float perceptionFactor() {
        return 0.6f;
    }

    public static final EcoId ID = EcoId.of(EcotoneWildlifeMod.MOD_ID, "forage");

    /** Hambre que quita cada segundo buscando comida en buen suelo. */
    private static final float PER_SECOND = 1f / 40f;

    @Override
    public Status tick(Mob mob, EcoBrain brain, long gameTime, float seconds) {
        BlockPos below = mob.blockPosition().below();
        var ground = mob.level().getBlockState(below);
        boolean goodGround = ground.is(BlockTags.SUBSTRATE_OVERWORLD) || ground.is(BlockTags.NYLIUM);
        if (goodGround) {
            brain.needs().satisfy(Needs.HUNGER, PER_SECOND * seconds);
            if (brain.needs().get(Needs.HUNGER) <= 0.02f) return Status.SUCCESS;
        }
        if (Movement.isDone(mob)) {
            // Pasos cortos mientras come; mas largos si el suelo no sirve.
            Vec3 next = Movement.randomTarget(mob, goodGround ? 3 : 10);
            if (next != null) Movement.moveTo(mob, next.x, next.y, next.z, goodGround ? 0.6 : 1.0);
        }
        return Status.RUNNING;
    }
}
