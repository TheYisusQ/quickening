package dev.quickening.wildlife.behavior;

import dev.quickening.wildlife.WildlifeConfig;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Apoyo de los animales grandes (0.34.0). La caja de Minecraft de un camello, un caballo o una vaca
 * es un cuadrado mas ancho que el cuerpo: si solo una esquina queda sobre un bloque, el animal se
 * sostiene en el aire y las patas no tocan nada. No se cambia la caja (una caja pequena dejaria que el
 * cuerpo entrara en las paredes y obligaria a rehacer golpes, correas y visibilidad); se corrige la
 * postura en la que se queda:
 *
 * <ul>
 *   <li>Mira si hay suelo bajo cada pata (posiciones de las patas del modelo, girado como el cuerpo),
 *       a no mas de medio bloque.</li>
 *   <li>Ninguna pata con suelo (sobre una esquina): se baja, empujado lejos del bloque que le sostiene.</li>
 *   <li>Las de atras sin suelo: avanza un poco. Las de delante sin suelo: retrocede un poco (cada medio
 *       segundo, hasta que las cuatro patas, o las que pueda, tienen suelo).</li>
 * </ul>
 *
 * <p>Solo cuando esta quieto en el suelo (no corrige a mitad de un paseo). Lo que queda entre medias (un
 * escalon de un bloque bajo las patas de atras) lo resuelve la capa de terreno del cliente, que
 * inclina el cuerpo como mucho 18 grados. Opcion {@code body.support_fix}. La vaca y la champinaca, con su
 * caja en las patas de delante, lo hacen de otra manera: {@link dev.quickening.wildlife.body.Comfort}.
 */
public final class Support {
    private Support() {}

    /** Patas del modelo adulto: separacion a los lados y distancia de las de delante y de atras al centro (bloques). */
    private record Feet(double side, double front, double hind) {}

    private static final Map<EntityType<?>, Feet> ADULT = Map.of(
            EntityTypes.HORSE, new Feet(0.21, 0.68, 0.55), EntityTypes.DONKEY, new Feet(0.16, 0.54, 0.43),
            EntityTypes.MULE, new Feet(0.17, 0.57, 0.46), EntityTypes.LLAMA, new Feet(0.22, 0.31, 0.38),
            EntityTypes.TRADER_LLAMA, new Feet(0.22, 0.31, 0.38), EntityTypes.CAMEL, new Feet(0.31, 0.66, 0.59));
    /** Cuanto puede bajar una pata hasta el suelo y seguir apoyada (medio bloque). */
    private static final double REACH = 0.55;

    public static void register() {
        NeoForge.EVENT_BUS.addListener(Support::tick);
    }

    private static void tick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Mob mob) || !(mob.level() instanceof ServerLevel level)) return;
        Feet base = ADULT.get(mob.getType());
        if (base == null || (mob.tickCount + mob.getId()) % 10 != 0) return;
        if (!WildlifeConfig.INSTANCE.supportFix.get()) return;
        if (!mob.onGround() || mob.isPassenger() || mob.isVehicle() || mob.isInWater() || mob.isNoAi()) return;
        Vec3 v = mob.getDeltaMovement();
        if (v.x * v.x + v.z * v.z > 0.0025 || !mob.getNavigation().isDone()) return;

        float k = mob.getAgeScale();
        double yaw = mob.yBodyRot * Mth.DEG_TO_RAD;
        double fx = -Math.sin(yaw), fz = Math.cos(yaw), rx = -fz, rz = fx;
        double s = base.side() * k, f = base.front() * k, h = base.hind() * k;
        int front = (ground(level, mob, fx * f + rx * s, fz * f + rz * s) ? 1 : 0)
                + (ground(level, mob, fx * f - rx * s, fz * f - rz * s) ? 1 : 0);
        int hind = (ground(level, mob, -fx * h + rx * s, -fz * h + rz * s) ? 1 : 0)
                + (ground(level, mob, -fx * h - rx * s, -fz * h - rz * s) ? 1 : 0);
        if (front + hind == 0) {
            // Sobre una esquina: se baja hacia donde no hay bloque
            Vec3 away = awayFromSupport(level, mob);
            if (away != null) {
                mob.setDeltaMovement(v.add(away.x * 0.14, 0, away.z * 0.14));
                mob.needsSync = true;
                Medir.anotar("apoyo_esquina", mob);
            }
        } else if (hind == 0) {
            mob.setDeltaMovement(v.add(fx * 0.12, 0, fz * 0.12));
            mob.needsSync = true;
            Medir.anotar("apoyo_atras", mob);
        } else if (front == 0) {
            mob.setDeltaMovement(v.add(-fx * 0.12, 0, -fz * 0.12));
            mob.needsSync = true;
            Medir.anotar("apoyo_delante", mob);
        }
    }

    /** Si hay suelo bajo la pata (dx, dz desde el centro), a no mas de {@link #REACH} por debajo. */
    private static boolean ground(ServerLevel level, Mob mob, double dx, double dz) {
        double x = mob.getX() + dx, y = mob.getY(), z = mob.getZ() + dz;
        int bx = Mth.floor(x), bz = Mth.floor(z);
        for (int by = Mth.floor(y - 0.01); by >= Mth.floor(y - REACH); by--) {
            BlockPos pos = new BlockPos(bx, by, bz);
            BlockState st = level.getBlockState(pos);
            VoxelShape shape = st.getCollisionShape(level, pos);
            if (shape.isEmpty()) continue;
            AABB b = shape.bounds();
            double lx = x - bx, lz = z - bz;
            if (lx < b.minX || lx > b.maxX || lz < b.minZ || lz > b.maxZ) continue;
            double top = by + b.maxY;
            if (top <= y + 0.05 && top >= y - REACH) return true;
        }
        return false;
    }

    /** Direccion (horizontal) desde los bloques que sostienen la caja hacia el centro del animal. */
    private static Vec3 awayFromSupport(ServerLevel level, Mob mob) {
        AABB box = mob.getBoundingBox();
        int y = Mth.floor(mob.getY() - 0.01);
        double sx = 0, sz = 0;
        int n = 0;
        for (int x = Mth.floor(box.minX); x <= Mth.floor(box.maxX - 1.0E-6); x++) {
            for (int z = Mth.floor(box.minZ); z <= Mth.floor(box.maxZ - 1.0E-6); z++) {
                BlockPos pos = new BlockPos(x, y, z);
                if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                    sx += x + 0.5;
                    sz += z + 0.5;
                    n++;
                }
            }
        }
        if (n == 0) return null;
        Vec3 d = new Vec3(mob.getX() - sx / n, 0, mob.getZ() - sz / n);
        return d.lengthSqr() < 1.0E-4 ? null : d.normalize();
    }
}
