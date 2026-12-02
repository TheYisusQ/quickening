package dev.ecotone.wildlife.behavior;

import dev.ecotone.api.brain.EcoBrain;
import dev.ecotone.api.core.EcoId;
import dev.ecotone.api.need.Needs;
import dev.ecotone.api.world.behavior.ActionBehavior;
import dev.ecotone.wildlife.EcotoneWildlifeMod;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.phys.Vec3;

/**
 * Picotear o hozar: ir dando pasos cortos por el suelo y comer lo que encuentra (semillas, raices,
 * bichos). No cambia ningun bloque. Lo usan la gallina, el cerdo y la champinaca.
 *
 * <p>Solo alimenta si pisa tierra natural (cesped, tierra, micelio, podsol...): en piedra o arena
 * no encuentra nada y se va a otro sitio.
 */
public final class Forage implements ActionBehavior {
    public static final EcoId ID = EcoId.of(EcotoneWildlifeMod.MOD_ID, "forage");

    /** Hambre que quita cada segundo buscando comida en buen suelo. */
    private static final float PER_SECOND = 1f / 40f;

    @Override
    public Status tick(PathfinderMob mob, EcoBrain brain, long gameTime, float seconds) {
        BlockPos below = mob.blockPosition().below();
        boolean goodGround = mob.level().getBlockState(below).is(BlockTags.SUBSTRATE_OVERWORLD);
        if (goodGround) {
            brain.needs().satisfy(Needs.HUNGER, PER_SECOND * seconds);
            if (brain.needs().get(Needs.HUNGER) <= 0.02f) return Status.SUCCESS;
        }
        if (mob.getNavigation().isDone()) {
            // Pasos cortos mientras come; mas largos si el suelo no sirve.
            Vec3 next = LandRandomPos.getPos(mob, goodGround ? 3 : 10, 3);
            if (next != null) mob.getNavigation().moveTo(next.x, next.y, next.z, goodGround ? 0.6 : 1.0);
        }
        return Status.RUNNING;
    }
}
