package dev.quickening.wildlife.body;

import dev.quickening.api.world.behavior.Posture;
import dev.quickening.wildlife.WildlifeConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Lo comodo que esta un animal con {@link LongBody}: con suelo bajo las cuatro patas, sin cuesta de mas,
 * con sitio para el cuerpo y sin tener que torcer el cuello.
 */
public final class Comfort {
    private Comfort() {}

    /** Lo que se pregunta del mundo. */
    interface Place {
        /** Altura del suelo en ese punto, cerca de {@code y}, o NaN si no hay. */
        double floor(double x, double y, double z);

        /** Si el cuerpo cabe con las patas de delante ahi y ese giro. */
        boolean body(double x, double y, double z, float yaw);

        /** Si el cuello y la cabeza caben apartados esos grados de donde mira el cuerpo. */
        boolean neck(double x, double y, double z, float yaw, float aside);
    }

    /** De las patas al centro, a los lados (bloques, adulta), y lo que puede bajar una sin quedarse colgando. */
    private static final double SIDE = 0.25, REACH = 0.55;
    /** Una cuesta de mas grados que estos ya es incomoda. */
    private static final double SLOPE = 27;
    /** Lo que se puede apartar la cabeza sin que moleste, y lo mas que se aparta (grados). */
    private static final float NECK_EASY = 12f, NECK_MOST = 84f;

    /** Lo incomodo de una postura. {@code size}: 1 = adulta; {@code length}: de las patas de delante a las de atras. */
    static double of(Place place, double x, double y, double z, float yaw, double size, double length) {
        double rad = yaw * Mth.DEG_TO_RAD, sin = Math.sin(rad), cos = Math.cos(rad), side = SIDE * size;
        double hx = x + sin * length, hz = z - cos * length;
        double fl = place.floor(x + cos * side, y, z + sin * side), fr = place.floor(x - cos * side, y, z - sin * side);
        double hl = place.floor(hx + cos * side, y, hz + sin * side), hr = place.floor(hx - cos * side, y, hz - sin * side);
        double bad = 0;
        // Las de delante son las que sostienen: a mas bajo de lo que llegan, cuelgan
        double low = y - REACH * size;
        if (!(fl >= low)) bad += 0.5;
        if (!(fr >= low)) bad += 0.5;
        if (Double.isNaN(hl) || Double.isNaN(hr)) bad += 0.6;
        else {
            // Con un lado mas alto que otro, el cuerpo se ladea o una pata no llega
            bad += Math.abs(hl - hr) / size;
            double slope = Math.toDegrees(Math.atan(Math.abs((hl + hr) / 2 - y) / length));
            bad += slope <= SLOPE ? 0.25 * slope / SLOPE : Posture.UNCOMFORTABLE + (slope - SLOPE) / 40;
        }
        if (fl >= low && fr >= low) bad += Math.abs(fl - fr) / size;
        if (!place.body(x, y, z, yaw)) bad += 0.8;
        // Lo mas caro de mirar, solo si lo demas esta bien
        if (bad < 1) bad += neck(place, x, y, z, yaw);
        return bad;
    }

    private static double neck(Place place, double x, double y, double z, float yaw) {
        if (place.neck(x, y, z, yaw, 0)) return 0;
        for (float a = NECK_EASY; a <= NECK_MOST; a += NECK_EASY) {
            if (place.neck(x, y, z, yaw, a) || place.neck(x, y, z, yaw, -a)) return a <= NECK_EASY ? 0.1 : Posture.UNCOMFORTABLE + a / 120;
        }
        return 1.1;
    }

    private record World(Mob mob, LongBody shape) implements Place {
        @Override
        public double floor(double x, double y, double z) {
            Level level = mob.level();
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            int bx = Mth.floor(x), bz = Mth.floor(z);
            for (int by = Mth.floor(y + 1.05); by >= Mth.floor(y - 1.3); by--) {
                pos.set(bx, by, bz);
                VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
                if (shape.isEmpty()) continue;
                double h = by + shape.max(Direction.Axis.Y, z - bz, x - bx);
                if (h < by) continue;
                return h > y + 1.05 || h < y - 1.3 ? Double.NaN : h;
            }
            return Double.NaN;
        }

        @Override
        public boolean body(double x, double y, double z, float yaw) {
            double size = shape.size(), rad = yaw * Mth.DEG_TO_RAD, length = shape.length();
            double back = floor(x + Math.sin(rad) * length, y, z - Math.cos(rad) * length);
            if (Double.isNaN(back)) back = y;
            return clear(x + Math.sin(rad) * length, back + 0.6 * size, z - Math.cos(rad) * length, 0.4 * size, size)
                    && clear(x + Math.sin(rad) * length / 2, (back + y) / 2 + 0.6 * size, z - Math.cos(rad) * length / 2, 0.3 * size, size);
        }

        private boolean clear(double x, double y, double z, double r, double size) {
            return mob.level().noBlockCollision(mob, new AABB(x - r, y, z - r, x + r, y + 0.65 * size, z + r));
        }

        @Override
        public boolean neck(double x, double y, double z, float yaw, float aside) {
            double size = shape.size();
            Vec3 from = LongBody.throat(x, y, z, yaw, size);
            for (int side = -1; side <= 1; side += 2) {
                Vec3 to = from.add(LongBody.muzzle(yaw - 0.6f * aside, yaw - aside, side, size));
                if (mob.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob)).getType() != HitResult.Type.MISS) return false;
            }
            return true;
        }
    }

    private static final Posture.Body BODY = new Posture.Body() {
        @Override
        public double discomfort(Mob mob, double x, double y, double z, float yaw) {
            LongBody body = LongBody.of(mob);
            if (body == null || !WildlifeConfig.INSTANCE.supportFix.get()) return 0;
            return of(new World(mob, body), x, y, z, yaw, body.size(), body.length());
        }

        @Override
        public double floor(Mob mob, double x, double y, double z) {
            return new World(mob, null).floor(x, y, z);
        }

        @Override
        public boolean halfway(Mob mob) {
            LongBody body = LongBody.of(mob);
            if (body == null || !mob.onGround() || mob.isInWater() || mob.isPassenger()) return false;
            double rad = mob.yBodyRot * Mth.DEG_TO_RAD, sin = Math.sin(rad), cos = Math.cos(rad), y = mob.getY();
            // Las patas de atras, y un poco mas alla: los cascos no caben justo en el borde
            boolean apart = false;
            for (double back = body.length(); !apart && back < body.length() + 0.3 * body.size(); back += 0.25 * body.size()) {
                double hind = floor(mob, mob.getX() + sin * back, y, mob.getZ() - cos * back);
                apart = !Double.isNaN(hind) && Math.abs(hind - y) > body.length() * LongBody.STEEP;
            }
            // Hacia donde anda, no hacia donde le ha quedado el cuerpo; y sin meterse en otro escalon
            rad = mob.getYRot() * Mth.DEG_TO_RAD;
            double fx = -Math.sin(rad) * 0.5, fz = Math.cos(rad) * 0.5;
            double ahead = floor(mob, mob.getX() + fx, y, mob.getZ() + fz);
            if (Double.isNaN(ahead)) return false;
            // Asomada al borde, con las de delante ya en el aire: acaba de bajar
            if (leaning(mob)) return true;
            if (Math.abs(ahead - y) >= 0.6) return false;
            if (apart) return true;
            // De medio lado, una de atras arriba y otra abajo; si anda a lo largo del borde, seguir no lo arregla
            return uneven(mob, body, mob.getX(), y, mob.getZ(), sin, cos) && !uneven(mob, body, mob.getX() + fx, y, mob.getZ() + fz, sin, cos);
        }

        /** Si una pata de atras quedaria mucho mas alta que la otra. */
        private boolean uneven(Mob mob, LongBody body, double x, double y, double z, double sin, double cos) {
            double side = SIDE * body.size();
            for (int i = 0; i < 2; i++) {
                double back = body.length() + i * 0.25 * body.size(), hx = x + sin * back, hz = z - cos * back;
                double l = floor(mob, hx + cos * side, y, hz + sin * side), r = floor(mob, hx - cos * side, y, hz - sin * side);
                if (Math.abs(l - r) > body.length() * LongBody.STEEP) return true;
            }
            return false;
        }

        @Override
        public double length(Mob mob) {
            LongBody body = LongBody.of(mob);
            return body == null ? 0.5 : body.length();
        }

        @Override
        public boolean turns(Mob mob, float yaw) {
            LongBody body = LongBody.of(mob);
            return body == null || body.turns(mob.yBodyRot, yaw);
        }
    };

    /** Si esta asomado a un borde: la caja aun pisa arriba, pero bajo las patas de delante ya no hay suelo. */
    static boolean leaning(Mob mob) {
        double y = mob.getY(), rad = mob.getYRot() * Mth.DEG_TO_RAD, under = BODY.floor(mob, mob.getX(), y, mob.getZ());
        double ahead = BODY.floor(mob, mob.getX() - Math.sin(rad) * 0.5, y, mob.getZ() + Math.cos(rad) * 0.5);
        return under < y - 0.6 && Math.abs(ahead - under) < 0.6;
    }

    public static void register() {
        Posture.register(EntityTypes.COW, BODY);
        Posture.register(EntityTypes.MOOSHROOM, BODY);
    }
}
