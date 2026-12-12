package dev.quickening.nightfall.behavior;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.nightfall.QuickeningNightfallMod;
import dev.quickening.api.world.behavior.ActionBehavior;
import dev.quickening.api.world.behavior.Movement;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * La casa de los enemigos que viven en un sitio (la bruja, el guardian): donde aparecieron. Lejos de
 * casa lo dice la entrada {@code {"type": "data", "key": "quickening_nightfall:far_from_home"}}, de 0 a
 * 1 entre {@code near} y {@code near + 20} bloques.
 */
public final class Homes {
    private Homes() {}

    public static final String HOME = QuickeningNightfallMod.MOD_ID + ":home";
    public static final String FAR = QuickeningNightfallMod.MOD_ID + ":far_from_home";

    static boolean hasHome(Mob mob) {
        return mob.getPersistentData().contains(HOME);
    }

    static BlockPos home(Mob mob) {
        var data = mob.getPersistentData();
        if (!data.contains(HOME)) data.putLong(HOME, mob.blockPosition().asLong());
        return BlockPos.of(data.getLongOr(HOME, mob.blockPosition().asLong()));
    }

    static void update(Mob mob, double near) {
        mob.getPersistentData().putFloat(FAR, Territory.farFromHome(Math.sqrt(mob.blockPosition().distSqr(home(mob))), near));
    }

    /** Volver a casa hasta estar a {@code near} bloques. */
    record GoHome(int near) implements ActionBehavior {
        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            BlockPos home = home(mob);
            if (mob.blockPosition().distSqr(home) < near * near) return Status.SUCCESS;
            if (Movement.isDone(mob)) {
                Vec3 to = Vec3.atBottomCenterOf(home);
                if (!Movement.moveTo(mob, to.x, to.y, to.z, 1.0)) {
                    // Sin camino hasta casa: se queda donde esta como su nueva casa.
                    mob.getPersistentData().putLong(HOME, mob.blockPosition().asLong());
                    return Status.SUCCESS;
                }
            }
            return Status.RUNNING;
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            Movement.stop(mob);
        }
    }
}
