package dev.quickening.api.world;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.decision.DecisionContext;
import net.minecraft.world.entity.Mob;

/**
 * Contexto de decision dentro del mundo. Las {@link dev.quickening.api.decision.Input} de otros mods
 * pueden hacer {@code if (ctx instanceof WorldDecisionContext w)} para leer la entidad.
 */
public record WorldDecisionContext(EcoBrain brain, Mob mob, long gameTime, float dayTime)
        implements DecisionContext {

    @Override
    public double distanceTo(double x, double y, double z) {
        return Math.sqrt(mob.distanceToSqr(x, y, z));
    }
}
