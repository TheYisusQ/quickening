package dev.ecotone.api.world;

import dev.ecotone.api.brain.EcoBrain;
import dev.ecotone.api.decision.DecisionContext;
import net.minecraft.world.entity.PathfinderMob;

/**
 * Contexto de decision dentro del mundo. Las {@link dev.ecotone.api.decision.Input} de otros mods
 * pueden hacer {@code if (ctx instanceof WorldDecisionContext w)} para leer la entidad.
 */
public record WorldDecisionContext(EcoBrain brain, PathfinderMob mob, long gameTime, float dayTime)
        implements DecisionContext {

    @Override
    public double distanceTo(double x, double y, double z) {
        return Math.sqrt(mob.distanceToSqr(x, y, z));
    }
}
