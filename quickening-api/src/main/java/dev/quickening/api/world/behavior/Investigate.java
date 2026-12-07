package dev.quickening.api.world.behavior;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.perception.PerceptionMemory;
import dev.quickening.api.perception.StimulusKinds;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/**
 * Ir a mirar: va hasta el ruido, la luz o la figura sin reconocer mas fuerte que recuerda. Si es una luz, al llegar se acerca
 * a lo mas brillante de alrededor (la antorcha). Despues se queda un momento mirando a los lados y
 * lo olvida.
 */
public final class Investigate implements ActionBehavior {
    private static final long LOOK_TICKS = 60;

    @Override
    public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
        Optional<PerceptionMemory.Memory> noise = brain.memory().strongest(StimulusKinds.NOISE, now);
        Optional<PerceptionMemory.Memory> light = brain.memory().strongest(StimulusKinds.LIGHT, now);
        Optional<PerceptionMemory.Memory> unknown = brain.memory().strongest(StimulusKinds.UNKNOWN, now);
        PerceptionMemory.Memory target = pick(pick(noise, light), unknown);
        if (target == null) return Status.FAILURE;
        long t = brain.actionTimer();
        if (t > 0L) {
            // Ya llego: mira alrededor y lo da por visto.
            if (mob.getRandom().nextInt(2) == 0) {
                double a = mob.getRandom().nextDouble() * Math.PI * 2;
                mob.getLookControl().setLookAt(mob.getX() + Math.cos(a) * 6, mob.getEyeY(), mob.getZ() + Math.sin(a) * 6);
            }
            if (now < t) return Status.RUNNING;
            brain.memory().forgetSource(target.sourceKey());
            return Status.SUCCESS;
        }
        BlockPos at = BlockPos.containing(target.x(), target.y(), target.z());
        if (StimulusKinds.LIGHT.equals(target.kind())) at = brightestNear(mob, at, 4);
        // Una figura que no reconoce: se acerca despacio mirandola.
        if (StimulusKinds.UNKNOWN.equals(target.kind())) {
            mob.getLookControl().setLookAt(target.x(), target.y() + 1.0, target.z());
        }
        if (mob.position().distanceToSqr(Vec3.atBottomCenterOf(at)) < 2.5 * 2.5) {
            Movement.stop(mob);
            brain.setActionTimer(now + LOOK_TICKS);
            return Status.RUNNING;
        }
        if (Movement.isDone(mob) && !Movement.moveTo(mob, at.getX() + 0.5, at.getY(), at.getZ() + 0.5,
                StimulusKinds.UNKNOWN.equals(target.kind()) ? 0.7 : 1.0)) {
            brain.memory().forgetSource(target.sourceKey());
            return Status.FAILURE;
        }
        return Status.RUNNING;
    }

    private static PerceptionMemory.Memory pick(PerceptionMemory.Memory a, Optional<PerceptionMemory.Memory> b) {
        return pick(Optional.ofNullable(a), b);
    }

    private static PerceptionMemory.Memory pick(Optional<PerceptionMemory.Memory> a, Optional<PerceptionMemory.Memory> b) {
        if (a.isEmpty()) return b.orElse(null);
        if (b.isEmpty()) return a.get();
        return a.get().confidence() >= b.get().confidence() ? a.get() : b.get();
    }

    /** El bloque con mas luz de bloque cerca de {@code around}. */
    static BlockPos brightestNear(Mob mob, BlockPos around, int radius) {
        BlockPos best = around;
        int bestLight = mob.level().getBrightness(LightLayer.BLOCK, around);
        BlockPos.MutableBlockPos c = new BlockPos.MutableBlockPos();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    c.set(around.getX() + dx, around.getY() + dy, around.getZ() + dz);
                    if (!mob.level().isEmptyBlock(c)) continue;
                    int l = mob.level().getBrightness(LightLayer.BLOCK, c);
                    if (l > bestLight) {
                        bestLight = l;
                        best = c.immutable();
                    }
                }
            }
        }
        return best;
    }
}
