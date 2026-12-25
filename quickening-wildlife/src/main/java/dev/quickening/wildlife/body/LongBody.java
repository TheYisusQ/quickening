package dev.quickening.wildlife.body;

import dev.quickening.api.world.behavior.Posture;
import dev.quickening.api.world.path.Navigator;
import dev.quickening.wildlife.anim.AnimSync;
import dev.quickening.wildlife.anim.AnimTracker;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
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
            // Una cria parada no se queda con la grupa contra un bloque: se aparta como de una pared
            return (idle < 5 || !mob.isBaby()) && LongBody.this.fits(yaw, true);
        }
    };
    public final Rump rump;
    /** De las patas de delante a las de atras (pixeles): recien nacido y lo que gana al crecer. */
    private final double bornLength, grownLength;
    private double size = 1, length;
    /** Donde estaban las patas de delante en el ultimo tic. */
    private double x = Double.NaN, y, z;
    /** El ultimo suelo mirado en este tic, que se pide varias veces en el mismo punto. */
    private double groundX = Double.NaN, groundZ, ground;
    /** Tics seguidos sin moverse nada. */
    private int idle;
    private float lastYaw = Float.NaN;
    private double lastSize, lastLength;

    public LongBody(Mob mob, double bornLength, double grownLength) {
        this.mob = mob;
        this.bornLength = bornLength;
        this.grownLength = grownLength;
        rump = new Rump(mob);
    }

    public static LongBody of(LivingEntity entity) {
        return entity instanceof Owner owner ? owner.quickening$longBody() : null;
    }

    /** Tamano (1 = una adulta mediana). */
    public double size() {
        return size;
    }

    /** De las patas de delante a las de atras (bloques). */
    public double length() {
        return length;
    }

    /** Medidas de una vaca adulta (bloques): de las patas de delante al cuello, el cuello, la cabeza y su media anchura. */
    public static final double NECK_AT = 0.16, NECK = 0.42, HEAD = 0.52, HEAD_HALF = 0.25;

    /** De donde sale el cuello con las patas de delante ahi y el cuerpo con ese giro (grados). */
    public static Vec3 throat(double x, double y, double z, float body, double size) {
        double rad = body * Mth.DEG_TO_RAD;
        return new Vec3(x - Math.sin(rad) * NECK_AT * size, y + 1.15 * size, z + Math.cos(rad) * NECK_AT * size);
    }

    /** De ahi a un lado del hocico, con esos giros del cuello y de la cabeza. */
    public static Vec3 muzzle(float neck, float head, int side, double size) {
        double n = neck * Mth.DEG_TO_RAD, h = head * Mth.DEG_TO_RAD;
        return new Vec3(-Math.sin(n) * NECK - Math.sin(h) * HEAD - Math.cos(h) * side * HEAD_HALF, 0,
                Math.cos(n) * NECK + Math.cos(h) * HEAD - Math.sin(h) * side * HEAD_HALF).scale(size);
    }

    /** Desnivel entre las patas de delante y las de atras, comparado con lo que las separa, que una cria no puede salvar parada. */
    public static final double STEEP = 0.95;

    /** Lo mas que se aparta por tic a un jugador que se ha quedado dentro del cuerpo. */
    private static final double SHOVE = 0.25;
    /** Con los pies hundidos menos que esto en el lomo, se le sube; con mas, se le aparta de lado. */
    private static final double SUNK = 0.3;
    /** Lo que puede hundirse uno en el lomo para que el animal no lo tome por alguien que tiene delante. */
    private static final double ON_TOP = 0.6;
    private static boolean ignored;

    /**
     * Un jugador no atraviesa el cuerpo de un animal vivo. Quien lo para es su propio cliente, que es quien lo mueve;
     * al servidor solo le hace falta saber que esta de pie encima, o creeria que vuela.
     */
    public static boolean solidFor(Mob mob, Entity part, Entity other) {
        if (!(other instanceof Player) || !mob.isAlive() || mob.isPassengerOfSameVehicle(other)) return false;
        return other.level().isClientSide() || !ignored && other.getY() > part.getBoundingBox().maxY - 0.01;
    }

    /** Hace algo en el hilo del servidor como si los cuerpos no fueran firmes. */
    public static <T> T withoutBodies(Supplier<T> what) {
        ignored = true;
        try {
            return what.get();
        } finally {
            ignored = false;
        }
    }

    /** Si el animal se para ante el: un jugador que tiene delante, no uno que lleva encima ni uno sobre el que cae. */
    public static boolean blocks(Mob mob, Entity other) {
        return other instanceof Player player && player.isAlive() && !player.isSpectator() && !mob.isPassengerOfSameVehicle(player)
                && player.getY() < mob.getBoundingBox().maxY - ON_TOP && player.getBoundingBox().maxY > mob.getY() + ON_TOP;
    }

    /** Un tic, con el animal ya movido. Devuelve el giro del cuerpo. */
    public float tick() {
        AnimSync sync = mob.getExistingDataOrNull(AnimTracker.ANIM.get());
        double age = !mob.isBaby() ? 1 : sync == null || sync.growth() >= AnimSync.GROWN ? 0 : sync.growth() / (double) AnimSync.GROWN;
        size = mob.getScale() * (0.5 + 0.5 * age);
        length = Mth.lerp(age, bornLength, grownLength) / 16 * mob.getScale();
        double dx = Double.isNaN(x) ? 0 : mob.getX() - x, dz = Double.isNaN(x) ? 0 : mob.getZ() - z;
        boolean jump = Double.isNaN(x) || dx * dx + dz * dz > 1 || Math.abs(mob.getY() - y) > 4;
        boolean same = dx == 0 && dz == 0 && mob.getY() == y;
        x = mob.getX();
        y = mob.getY();
        z = mob.getZ();
        groundX = Double.NaN;
        // Recien llegada, el cliente aun no sabe la edad de una cria: al saberla, el cuerpo se coloca de nuevo
        if (jump || Math.abs(length - lastLength) > 0.05) {
            trunk.reset(mob.getYRot(), room);
            dx = dz = 0;
        }
        boolean lying = sync != null && sync.has(AnimSync.LYING);
        float yaw = trunk.tick(dx, dz, mob.getYRot(), mob.getYHeadRot(), length, lying || !mob.isAlive(), room);
        // Quieta del todo, la grupa ya esta en su sitio; de vez en cuando se mira si ha cambiado el suelo
        same &= !jump && yaw == lastYaw && size == lastSize && length == lastLength;
        lastYaw = yaw;
        lastSize = size;
        lastLength = length;
        idle = same ? idle + 1 : 0;
        if (idle < 2 || idle % 10 == 0 || idle % 10 == 1) {
            double rad = yaw * Mth.DEG_TO_RAD, rx = x + Math.sin(rad) * length, rz = z - Math.cos(rad) * length;
            rump.place(rx, ground(rx, rz), rz, (float) (0.9 * size), (float) (1.4 * size));
        }
        if (!mob.level().isClientSide()) {
            if (!lying) finishStep();
        } else {
            for (Player player : mob.level().players()) {
                if (!player.isLocalPlayer() || player.isSpectator() || player.noPhysics || player.isPassenger()) continue;
                if (solidFor(mob, mob, player)) shove(player, mob.getBoundingBox());
                if (solidFor(mob, rump, player)) shove(player, rump.getBoundingBox());
            }
        }
        return yaw;
    }

    /** Lo que avanza una cria por tic para acabar de pasar un bloque. */
    private static final double FINISH = 0.07;

    /** Una cria parada a medias de un bloque (la han dejado ahi, o algo la ha frenado) no se queda: acaba de pasarlo. */
    private void finishStep() {
        if (!mob.isBaby() || length >= 1 || mob.isNoAi() || !mob.isAlive() || mob.getDeltaMovement().horizontalDistanceSqr() > 1e-4
                || !Navigator.isDone(mob) || !Posture.halfway(mob)) return;
        double rad = mob.getYRot() * Mth.DEG_TO_RAD;
        if (Comfort.leaning(mob)) {
            Navigator.hopDown(mob, new Vec3(-Math.sin(rad), 0, Math.cos(rad)));
            return;
        }
        mob.move(MoverType.SELF, new Vec3(-Math.sin(rad) * FINISH, 0, Math.cos(rad) * FINISH));
    }

    /** Si el animal se le ha echado encima, aparta al jugador por el lado mas corto; dentro, lo atravesaria. */
    private static void shove(Player player, AABB box) {
        AABB own = player.getBoundingBox();
        if (!own.deflate(1e-4).intersects(box)) return;
        double up = box.maxY - own.minY;
        if (up < SUNK) {
            player.move(MoverType.SELF, new Vec3(0, Math.min(up, SHOVE), 0));
            return;
        }
        double east = box.maxX - own.minX, west = own.maxX - box.minX, south = box.maxZ - own.minZ, north = own.maxZ - box.minZ;
        double x = east < west ? east : -west, z = south < north ? south : -north;
        boolean alongX = Math.abs(x) < Math.abs(z);
        double by = Mth.clamp(alongX ? x : z, -SHOVE, SHOVE);
        player.move(MoverType.SELF, alongX ? new Vec3(by, 0, 0) : new Vec3(0, 0, by));
    }

    /** Si el cuerpo puede girar de un giro a otro por el lado mas corto sin tropezar. */
    boolean turns(float from, float to) {
        float left = Mth.wrapDegrees(to - from);
        int steps = Mth.ceil(Math.abs(left) / 8);
        for (int i = 1; i <= steps; i++) if (!fits(from + left * i / steps, false)) return false;
        return true;
    }

    private boolean fits(float yaw, boolean overSteps) {
        double rad = yaw * Mth.DEG_TO_RAD, sin = Math.sin(rad), cos = -Math.cos(rad);
        double back = ground(x + sin * length, z + cos * length);
        double low = overSteps ? Math.min(back, y) + 1.02 : -1e9;
        AABB rear = box(sin, cos, length, Math.max(back + 0.6 * size, low), 0.4), middle = box(sin, cos, length * 0.5, Math.max((back + y) / 2 + 0.6 * size, low), 0.3);
        // Casi siempre no hay nada alrededor, y basta una pregunta
        return clear(rear.minmax(middle)) || clear(rear) && clear(middle);
    }

    /** El trozo de tronco a esa distancia de las patas de delante. Lo que hay bajo la panza no cuenta. */
    private AABB box(double sin, double cos, double at, double bottom, double half) {
        double cx = x + sin * at, cz = z + cos * at, r = half * size;
        return new AABB(cx - r, bottom, cz - r, cx + r, bottom + 0.65 * size, cz + r);
    }

    private boolean clear(AABB box) {
        return mob.level().noBlockCollision(mob, box);
    }

    /** Altura del suelo bajo la grupa: hasta un bloque mas arriba o mas abajo que las patas de delante. */
    private double ground(double gx, double gz) {
        if (gx != groundX || gz != groundZ) {
            ground = findGround(gx, gz);
            groundX = gx;
            groundZ = gz;
        }
        return ground;
    }

    /** Lo mas alto que puede tener el suelo de la grupa sobre el de las patas de delante: para una cria, un bloque es una pared. */
    private double step() {
        return mob.isBaby() ? Math.min(1.05, length * STEEP) : 1.05;
    }

    private double findGround(double gx, double gz) {
        Level level = mob.level();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int bx = Mth.floor(gx), bz = Mth.floor(gz);
        for (int by = Mth.floor(y + 1.05); by >= Mth.floor(y - 1.3); by--) {
            pos.set(bx, by, bz);
            VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
            if (shape.isEmpty()) continue;
            double h = by + shape.max(Direction.Axis.Y, gz - bz, gx - bx);
            if (h < by || h > y + step()) continue;
            // Lo que tiene algo encima no es suelo, es una pared
            if (h > y + 0.5 && !level.getBlockState(pos.setY(by + 1)).getCollisionShape(level, pos).isEmpty()) return y;
            return Math.max(h, y - 1.3);
        }
        return y - 1;
    }
}
