package dev.ecotone.api.world.behavior;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.WalkTarget;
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
 * Como se mueve un animal. Todos los comportamientos de Ecotone pasan por aqui para moverlo:
 * <ul>
 *   <li>Elige destinos al azar segun si va por tierra, nadando o volando.</li>
 *   <li>Habla con el sistema de movimiento que use el animal: la navegacion directa (animales con
 *       "ordenes", la mayoria) o el cerebro de Minecraft (cabra, rana, ajolote, camello...). Con
 *       cerebro, Ecotone le deja el destino en su memoria de "a donde ir" y el propio cerebro lo
 *       lleva, sin pelearse con el.</li>
 * </ul>
 */
public final class Movement {
    private Movement() {}

    public enum Kind { LAND, SWIM, FLY }

    /** Si el animal se mueve con el cerebro de Minecraft en vez de con ordenes. */
    public static boolean usesBrain(Mob mob) {
        return mob.getBrain().checkMemory(MemoryModuleType.WALK_TARGET, MemoryStatus.REGISTERED);
    }

    /** Ir a un punto. Devuelve false si se sabe que no hay camino. */
    public static boolean moveTo(PathfinderMob mob, double x, double y, double z, double speed) {
        if (usesBrain(mob)) {
            mob.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(new Vec3(x, y, z), (float) speed, 1));
            return true;
        }
        return mob.getNavigation().moveTo(x, y, z, speed);
    }

    /** Ir detras de una entidad. */
    public static void follow(PathfinderMob mob, Entity target, double speed) {
        if (usesBrain(mob)) {
            mob.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(target, (float) speed, 1));
        } else {
            mob.getNavigation().moveTo(target, speed);
        }
    }

    /** Pararse. */
    public static void stop(PathfinderMob mob) {
        if (usesBrain(mob)) mob.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        mob.getNavigation().stop();
    }

    /** Si ya no va a ninguna parte. */
    public static boolean isDone(PathfinderMob mob) {
        if (usesBrain(mob)) return !mob.getBrain().hasMemoryValue(MemoryModuleType.WALK_TARGET);
        return mob.getNavigation().isDone();
    }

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
