package dev.ecotone.api.world.behavior;

import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.behavior.BehaviorUtils;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation;
import net.minecraft.world.entity.ai.util.AirAndWaterRandomPos;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.ai.util.HoverRandomPos;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Elige destinos al azar segun como se mueve el animal: por tierra, nadando o volando. Asi los
 * mismos comportamientos (pasear, explorar, huir) valen para una oveja, un pez o un loro.
 */
public final class Movement {
    private Movement() {}

    public enum Kind { LAND, SWIM, FLY }

    public static Kind kindOf(PathfinderMob mob) {
        if (mob.getNavigation() instanceof WaterBoundPathNavigation) return Kind.SWIM;
        if (mob.getNavigation() instanceof FlyingPathNavigation) return Kind.FLY;
        return Kind.LAND;
    }

    /** Un sitio al azar a unos {@code radius} bloques por donde el animal puede ir. */
    public static @Nullable Vec3 randomTarget(PathfinderMob mob, int radius) {
        return switch (kindOf(mob)) {
            case SWIM -> BehaviorUtils.getRandomSwimmablePos(mob, radius, 4);
            case FLY -> {
                Vec3 view = mob.getViewVector(0f);
                Vec3 pos = HoverRandomPos.getPos(mob, radius, 7, view.x, view.z, (float) (Math.PI / 2), 3, 1);
                yield pos != null ? pos : AirAndWaterRandomPos.getPos(mob, radius, 4, -2, view.x, view.z, (float) (Math.PI / 2));
            }
            case LAND -> LandRandomPos.getPos(mob, radius, 7);
        };
    }

    /** Un sitio al azar alejado de {@code from}. */
    public static @Nullable Vec3 awayFrom(PathfinderMob mob, int radius, Vec3 from) {
        return switch (kindOf(mob)) {
            case LAND -> LandRandomPos.getPosAway(mob, radius, 7, from);
            case SWIM, FLY -> DefaultRandomPos.getPosAway(mob, radius, 7, from);
        };
    }
}
