package dev.quickening.wildlife.body;

import dev.quickening.wildlife.anim.AnimSync;
import dev.quickening.wildlife.anim.AnimTracker;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

/** El {@link Trunk} de un animal del juego: sus medidas, los bloques que lo rodean y la caja de la grupa. */
public final class LongBody {
    /** Los animales que lo tienen (lo pone el mixin de cada uno). */
    public interface Owner {
        LongBody quickening$longBody();
    }

    private final Mob mob;
    private final Trunk trunk = new Trunk();
    private final Trunk.Room room = new Trunk.Room() {
        @Override
        public boolean fits(float yaw) {
            return LongBody.this.fits(yaw, false);
        }

        @Override
        public boolean overSteps(float yaw) {
            return LongBody.this.fits(yaw, true);
        }
    };
    public final Rump rump;
    /** De las patas de delante a las de atras (pixeles): recien nacido y lo que gana al crecer. */
    private final double bornLength, grownLength;
    private double size = 1, length;
    /** Donde estaban las patas de delante en el ultimo tic. */
    private double x = Double.NaN, y, z;

    public LongBody(Mob mob, double bornLength, double grownLength) {
        this.mob = mob;
        this.bornLength = bornLength;
        this.grownLength = grownLength;
        rump = new Rump(mob);
    }

    public static LongBody of(LivingEntity entity) {
        return entity instanceof Owner owner ? owner.quickening$longBody() : null;
    }

    /** Un tic, con el animal ya movido. Devuelve el giro del cuerpo. */
    public float tick() {
        AnimSync sync = mob.getExistingDataOrNull(AnimTracker.ANIM.get());
        double age = !mob.isBaby() ? 1 : sync == null || sync.growth() >= AnimSync.GROWN ? 0 : sync.growth() / (double) AnimSync.GROWN;
        size = mob.getScale() * (0.5 + 0.5 * age);
        length = Mth.lerp(age, bornLength, grownLength) / 16 * mob.getScale();
        double dx = Double.isNaN(x) ? 0 : mob.getX() - x, dz = Double.isNaN(x) ? 0 : mob.getZ() - z;
        boolean jump = Double.isNaN(x) || dx * dx + dz * dz > 4 || Math.abs(mob.getY() - y) > 4;
        x = mob.getX();
        y = mob.getY();
        z = mob.getZ();
        if (jump) {
            trunk.reset(mob.getYRot(), room);
            dx = dz = 0;
        }
        boolean lying = sync != null && sync.has(AnimSync.LYING);
        float yaw = trunk.tick(dx, dz, mob.getYRot(), mob.getYHeadRot(), length, lying || !mob.isAlive(), room);
        double rad = yaw * Mth.DEG_TO_RAD, rx = x + Math.sin(rad) * length, rz = z - Math.cos(rad) * length;
        rump.place(rx, ground(rx, rz), rz, (float) (0.9 * size), (float) (1.4 * size));
        // En el cliente cada animal empuja al jugador con su propia caja, y la grupa no esta en esa cuenta
        if (mob.level().isClientSide() && rump.isPushable()) {
            for (Player player : mob.level().players()) {
                if (player.isLocalPlayer() && player.isPushable() && player.getBoundingBox().intersects(rump.getBoundingBox())) rump.push(player);
            }
        }
        return yaw;
    }

    private boolean fits(float yaw, boolean overSteps) {
        double rad = yaw * Mth.DEG_TO_RAD, sin = Math.sin(rad), cos = -Math.cos(rad);
        double back = ground(x + sin * length, z + cos * length);
        double low = overSteps ? Math.min(back, y) + 1.02 : -1e9;
        return clear(sin, cos, length, Math.max(back + 0.6 * size, low), 0.4) && clear(sin, cos, length * 0.5, Math.max((back + y) / 2 + 0.6 * size, low), 0.3);
    }

    /** Si el tronco no toca bloques a esa distancia de las patas de delante. Lo que hay bajo la panza no cuenta. */
    private boolean clear(double sin, double cos, double at, double bottom, double half) {
        double cx = x + sin * at, cz = z + cos * at, r = half * size;
        return mob.level().noBlockCollision(mob, new AABB(cx - r, bottom, cz - r, cx + r, bottom + 0.65 * size, cz + r));
    }

    /** Altura del suelo bajo la grupa: hasta un bloque mas arriba o mas abajo que las patas de delante. */
    private double ground(double gx, double gz) {
        Level level = mob.level();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int bx = Mth.floor(gx), bz = Mth.floor(gz);
        for (int by = Mth.floor(y + 1.05); by >= Mth.floor(y - 1.3); by--) {
            pos.set(bx, by, bz);
            VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
            if (shape.isEmpty()) continue;
            double h = by + shape.max(Direction.Axis.Y, gz - bz, gx - bx);
            if (h < by || h > y + 1.05) continue;
            // Lo que tiene algo encima no es suelo, es una pared
            if (h > y + 0.5 && !level.getBlockState(pos.setY(by + 1)).getCollisionShape(level, pos).isEmpty()) return y;
            return Math.max(h, y - 1.3);
        }
        return y - 1;
    }
}
