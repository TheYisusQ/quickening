package dev.quickening.api.world.behavior;

import dev.quickening.api.world.path.Navigator;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.behavior.BehaviorUtils;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation;
import net.minecraft.world.entity.ai.util.AirAndWaterRandomPos;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.ai.util.HoverRandomPos;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.animal.squid.Squid;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Como se mueve un animal. Todos los comportamientos de Quickening pasan por aqui para moverlo, y la
 * IA de Minecraft esta apagada para los animales que controla Quickening, asi que nadie mas lo mueve.
 *
 * <ul>
 *   <li>Elige destinos al azar segun si va por tierra, nadando o volando.</li>
 *   <li>Los de tierra usan las rutas de Quickening ({@link Navigator}): en cualquier angulo, con
 *       giros, aceleracion y andar de lado segun la especie. Se pueden apagar en la configuracion.</li>
 *   <li>Los demas usan la navegacion de Minecraft.</li>
 *   <li>El calamar no tiene rutas: se empuja solo con un vector, y Quickening se lo apunta.</li>
 *   <li>El murcielago tampoco: Quickening lo hace volar hacia su destino tick a tick
 *       ({@link #tickFlight}), con el mismo vuelo nervioso que en Minecraft.</li>
 *   <li>Los que tienen un movimiento propio de Minecraft que no usa rutas (el slime y el cubo de
 *       magma saltan, el phantom planea) van con un {@link Steer}: el motor trae {@link #HOP} y
 *       {@link #GLIDE}, y cada mod puede registrar el suyo con {@link #registerSteer}.</li>
 * </ul>
 */
public final class Movement {
    private Movement() {}

    public enum Kind { LAND, SWIM, FLY }

    /** Destinos de los animales sin rutas (calamar, murcielago). */
    private static final Map<Mob, Vec3> TARGETS = new WeakHashMap<>();
    /** Velocidad base del calamar por tick, como la de Minecraft. */
    private static final double SQUID_SPEED = 0.2;

    /**
     * Cuando puede volver a pedir ruta a la navegacion de Minecraft cada criatura. Pedirla en cada
     * pensamiento (cada 4 ticks) rehace la busqueda entera: con diez ahogados persiguiendo algo que
     * no alcanzan se iban varios milisegundos por tick. Se espera como en el ataque de Minecraft:
     * 4-10 ticks, mas si esta lejos y bastante mas si no habia camino.
     */
    private static final Map<Mob, Repath> REPATH = new WeakHashMap<>();

    private record Repath(@Nullable Entity entity, @Nullable Vec3 point, long next, boolean failed) {}

    private static boolean waitRepath(Mob mob, @Nullable Entity entity, @Nullable Vec3 point) {
        Repath r = REPATH.get(mob);
        if (r == null || mob.level().getGameTime() >= r.next()) return false;
        boolean same = entity != null ? r.entity() == entity
                : r.point() != null && point != null && r.point().distanceToSqr(point) < 1.0;
        return same && (r.failed() || !mob.getNavigation().isDone());
    }

    private static boolean repathed(Mob mob, @Nullable Entity entity, @Nullable Vec3 point, boolean ok) {
        double d = entity != null ? mob.distanceToSqr(entity) : point != null ? mob.distanceToSqr(point) : 0;
        int wait = 4 + mob.getRandom().nextInt(7) + (d > 1024 ? 10 : d > 256 ? 5 : 0) + (ok ? 0 : 20);
        REPATH.put(mob, new Repath(entity, point, mob.level().getGameTime() + wait, !ok));
        return ok;
    }

    private static boolean hasNoPaths(Mob mob) {
        return mob instanceof Squid || mob instanceof Bat;
    }

    // ---- Movimientos propios (saltar, planear) ----

    /**
     * Como llevar a un mob que no va por rutas sino con su propio control de movimiento de Minecraft.
     * El motor le da un destino (un punto o una entidad que seguir) y lo llama cada tick mientras lo
     * tenga.
     */
    public interface Steer {
        /** Si sabe mover a este mob. */
        boolean handles(Mob mob);

        /**
         * Un tick hacia {@code target} a {@code speed} (1 = su velocidad normal). Devuelve true si ya ha
         * llegado.
         */
        boolean tick(Mob mob, Vec3 target, double speed);

        /** Parar (sin destino). */
        default void stop(Mob mob) {
        }

        /** Cuanto cerca cuenta como llegar, al cuadrado. */
        default double arriveDistanceSqr(Mob mob) {
            return 2.0;
        }
    }

    private static final java.util.List<Steer> STEERS = new java.util.concurrent.CopyOnWriteArrayList<>();

    /** Destino de un mob con movimiento propio: un punto o una entidad. */
    private record Steering(Steer steer, @Nullable Vec3 point, @Nullable Entity entity, double speed) {
        Vec3 target() {
            return entity != null ? new Vec3(entity.getX(), entity.getY(0.5), entity.getZ()) : point;
        }
    }

    private static final Map<Mob, Steering> STEERING = new WeakHashMap<>();

    /** Registra un movimiento propio. Los registrados despues tienen prioridad. */
    public static void registerSteer(Steer steer) {
        STEERS.add(0, steer);
    }

    private static @Nullable Steer steerOf(Mob mob) {
        for (Steer s : STEERS) if (s.handles(mob)) return s;
        return null;
    }

    /**
     * Saltos del slime y el cubo de magma: el motor le dice hacia donde mirar y su propio control de
     * Minecraft salta (mas a menudo si esta atacando).
     */
    public static final Steer HOP = new Steer() {
        @Override
        public boolean handles(Mob mob) {
            return mob.getMoveControl() instanceof net.minecraft.world.entity.monster.cubemob.AbstractCubeMob.CubeMobMoveControl<?>;
        }

        @Override
        public boolean tick(Mob mob, Vec3 target, double speed) {
            var control = (net.minecraft.world.entity.monster.cubemob.AbstractCubeMob.CubeMobMoveControl<?>) mob.getMoveControl();
            double dx = target.x - mob.getX(), dz = target.z - mob.getZ();
            if (dx * dx + dz * dz < arriveDistanceSqr(mob)) return true;
            float yaw = (float) (Mth.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F;
            control.setDirection(yaw, mob.isAggressive());
            control.setWantedMovement(speed);
            return false;
        }

        @Override
        public double arriveDistanceSqr(Mob mob) {
            double r = Math.max(1.0, mob.getBbWidth() * 0.6);
            return r * r;
        }
    };

    /**
     * Vuelo del phantom: su propio control de Minecraft planea hacia el punto que guarda (con sus
     * giros amplios y su aceleracion); el motor solo le cambia el punto.
     */
    public static final Steer GLIDE = new Steer() {
        @Override
        public boolean handles(Mob mob) {
            return mob instanceof net.minecraft.world.entity.monster.Phantom;
        }

        @Override
        public boolean tick(Mob mob, Vec3 target, double speed) {
            var phantom = (net.minecraft.world.entity.monster.Phantom) mob;
            phantom.moveTargetPoint = target;
            return mob.position().distanceToSqr(target) < arriveDistanceSqr(mob);
        }

        @Override
        public double arriveDistanceSqr(Mob mob) {
            return 4.0;
        }
    };

    /**
     * El punto sobre el que da vueltas un phantom (su "nido" en el aire). Se guarda en el propio mob
     * de Minecraft; si no tiene, es donde esta.
     */
    public static BlockPos glideAnchor(net.minecraft.world.entity.monster.Phantom phantom) {
        if (phantom.anchorPoint == null) phantom.anchorPoint = phantom.blockPosition();
        return phantom.anchorPoint;
    }

    /** Cambia el punto sobre el que da vueltas un phantom. */
    public static void setGlideAnchor(net.minecraft.world.entity.monster.Phantom phantom, BlockPos anchor) {
        phantom.anchorPoint = anchor;
    }

    /**
     * Flotar del ghast: su propio control de Minecraft empuja hacia el punto deseado (a tirones, como
     * siempre) si no hay nada en medio; el motor solo le cambia el punto. Sirve para cualquier mob con el
     * control de vuelo del ghast.
     */
    public static final Steer FLOAT = new Steer() {
        @Override
        public boolean handles(Mob mob) {
            return mob.getMoveControl() instanceof net.minecraft.world.entity.monster.Ghast.GhastMoveControl<?>;
        }

        @Override
        public boolean tick(Mob mob, Vec3 target, double speed) {
            if (mob.position().distanceToSqr(target) < arriveDistanceSqr(mob)) return true;
            mob.getMoveControl().setWantedPosition(target.x, target.y, target.z, speed);
            return false;
        }

        @Override
        public void stop(Mob mob) {
            // Su control seguiria empujando hacia el ultimo punto: se le da el sitio donde esta.
            mob.getMoveControl().setWantedPosition(mob.getX(), mob.getY(), mob.getZ(), 0);
        }

        @Override
        public double arriveDistanceSqr(Mob mob) {
            double r = Math.max(2.0, mob.getBbWidth());
            return r * r;
        }
    };

    static {
        STEERS.add(HOP);
        STEERS.add(GLIDE);
        STEERS.add(FLOAT);
    }

    /** Un tick de los movimientos propios. Lo llama el motor cada tick (ver {@code Reflexes}). */
    public static void tickSteer(Mob mob) {
        Steering s = STEERING.get(mob);
        if (s == null) return;
        if (s.entity() != null && !s.entity().isAlive()) {
            STEERING.remove(mob);
            return;
        }
        if (s.steer().tick(mob, s.target(), s.speed()) && s.entity() == null) STEERING.remove(mob);
    }

    /** Si este mob va con un movimiento propio (y no con rutas). */
    public static boolean steered(Mob mob) {
        return steerOf(mob) != null;
    }

    /**
     * Punto al que vuela el murcielago (lo usa su propio vuelo de Minecraft). El motor lo pone en
     * cada tramo de la ruta; null lo borra.
     */
    public static void setFlightTarget(Bat bat, @Nullable Vec3 target) {
        if (target == null) TARGETS.remove(bat);
        else TARGETS.put(bat, target);
    }

    /** Ir a un punto. Devuelve false si se sabe que no hay camino. */
    public static boolean moveTo(Mob mob, double x, double y, double z, double speed) {
        if (Navigator.handles(mob)) return Navigator.moveTo(mob, x, y, z, speed);
        Steer steer = steerOf(mob);
        if (steer != null) {
            STEERING.put(mob, new Steering(steer, new Vec3(x, y, z), null, speed));
            return true;
        }
        if (hasNoPaths(mob)) {
            Vec3 target = new Vec3(x, y, z);
            TARGETS.put(mob, target);
            if (mob instanceof Squid squid) {
                Vec3 dir = target.subtract(squid.position());
                squid.movementVector = dir.lengthSqr() < 1.0E-4 ? Vec3.ZERO : dir.normalize().scale(SQUID_SPEED * speed);
            }
            if (mob instanceof Bat bat) bat.setResting(false);
            return true;
        }
        Vec3 point = new Vec3(x, y, z);
        if (waitRepath(mob, null, point)) return !REPATH.get(mob).failed();
        return repathed(mob, null, point, mob.getNavigation().moveTo(x, y, z, speed));
    }

    /** Ir detras de una entidad. */
    public static void follow(Mob mob, Entity target, double speed) {
        if (Navigator.handles(mob)) {
            Navigator.follow(mob, target, speed);
        } else if (steerOf(mob) instanceof Steer steer) {
            STEERING.put(mob, new Steering(steer, null, target, speed));
        } else if (hasNoPaths(mob)) {
            moveTo(mob, target.getX(), target.getY(), target.getZ(), speed);
        } else if (!waitRepath(mob, target, null)) {
            repathed(mob, target, null, mob.getNavigation().moveTo(target, speed));
        }
    }

    /** Pararse. */
    public static void stop(Mob mob) {
        TARGETS.remove(mob);
        if (STEERING.remove(mob) != null) {
            Steer steer = steerOf(mob);
            if (steer != null) steer.stop(mob);
        }
        if (mob instanceof Squid squid) squid.movementVector = Vec3.ZERO;
        Navigator.stop(mob);
        REPATH.remove(mob);
        mob.getNavigation().stop();
    }

    /** Si ya no va a ninguna parte. */
    public static boolean isDone(Mob mob) {
        if (Navigator.handles(mob)) return Navigator.isDone(mob);
        if (steerOf(mob) != null) {
            Steering s = STEERING.get(mob);
            return s == null || s.entity() == null && mob.position().distanceToSqr(s.target()) < s.steer().arriveDistanceSqr(mob) + 1.0;
        }
        if (hasNoPaths(mob)) {
            Vec3 target = TARGETS.get(mob);
            if (target == null) return true;
            if (mob instanceof Squid squid && !squid.hasMovementVector()) return true;
            return mob.position().distanceToSqr(target) < 4.0;
        }
        if (Navigator.handles(mob)) return Navigator.isDone(mob);
        return mob.getNavigation().isDone();
    }

    /**
     * Encarar una entidad mientras se mueve: el cuerpo la mira y, si la especie puede, anda de lado
     * o de espaldas en vez de darle la espalda. Tambien gira la cabeza. Hay que renovarlo mientras
     * se quiera (dura unos 2 segundos).
     */
    public static void face(Mob mob, Entity target) {
        mob.getLookControl().setLookAt(target, 30f, 30f);
        if (Navigator.handles(mob)) Navigator.face(mob, target);
    }

    /** Encarar un punto mientras se mueve (igual que {@link #face(Mob, Entity)}). */
    public static void face(Mob mob, Vec3 point) {
        mob.getLookControl().setLookAt(point.x, point.y, point.z);
        if (Navigator.handles(mob)) Navigator.face(mob, point);
    }

    /** Dejar de encarar: vuelve a mirar hacia donde va. */
    public static void stopFacing(Mob mob) {
        Navigator.stopFacing(mob);
    }

    public static Kind kindOf(Mob mob) {
        if (mob instanceof Squid || mob.getNavigation() instanceof WaterBoundPathNavigation) return Kind.SWIM;
        if (mob instanceof Bat || mob instanceof net.minecraft.world.entity.monster.Phantom
                || mob.getNavigation() instanceof FlyingPathNavigation || FLOAT.handles(mob)) return Kind.FLY;
        return Kind.LAND;
    }

    /** Un sitio al azar a unos {@code radius} bloques por donde el animal puede ir. */
    public static @Nullable Vec3 randomTarget(Mob mob, int radius) {
        if (swimsNow(mob)) {
            Vec3 water = randomWaterTarget(mob, radius, null);
            if (water != null) return water;
        }
        if (!(mob instanceof PathfinderMob pm)) return randomAirTarget(mob, radius);
        return switch (kindOf(pm)) {
            case SWIM -> BehaviorUtils.getRandomSwimmablePos(pm, radius, 4);
            case FLY -> {
                Vec3 view = pm.getViewVector(0f);
                Vec3 pos = HoverRandomPos.getPos(pm, radius, 7, view.x, view.z, (float) (Math.PI / 2), 3, 1);
                yield pos != null ? pos : AirAndWaterRandomPos.getPos(pm, radius, 4, -2, view.x, view.z, (float) (Math.PI / 2));
            }
            case LAND -> {
                Vec3 pos = LandRandomPos.getPos(pm, radius, 7);
                if (pos == null || !Posture.known(mob)) yield pos;
                // De unos cuantos, donde vaya a estar mas comodo
                double bad = Posture.discomfortAt(mob, pos);
                for (int i = 0; i < 4 && bad >= Posture.UNCOMFORTABLE; i++) {
                    Vec3 other = LandRandomPos.getPos(pm, radius, 7);
                    double b = other == null ? bad : Posture.discomfortAt(mob, other);
                    if (b < bad) {
                        bad = b;
                        pos = other;
                    }
                }
                yield pos;
            }
        };
    }

    /** Un sitio al azar alejado de {@code from}. */
    public static @Nullable Vec3 awayFrom(Mob mob, int radius, Vec3 from) {
        if (swimsNow(mob)) {
            Vec3 water = randomWaterTarget(mob, radius, from);
            if (water != null) return water;
        }
        if (!(mob instanceof PathfinderMob pm)) {
            Vec3 away = mob.position().subtract(from);
            Vec3 dir = away.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : away.normalize();
            return mob.position().add(dir.scale(radius)).add(0, 1, 0);
        }
        return switch (kindOf(pm)) {
            case LAND -> LandRandomPos.getPosAway(pm, radius, 7, from);
            case SWIM, FLY -> DefaultRandomPos.getPosAway(pm, radius, 7, from);
        };
    }

    /** Si ahora nada por las rutas 3D del motor (pez, delfin, ajolote o calamar dentro del agua). */
    private static boolean swimsNow(Mob mob) {
        Navigator.Mode mode = Navigator.modeOf(mob);
        return mode != null && mode.swims();
    }

    /**
     * Un sitio al azar bajo el agua donde quepa el cuerpo, a unos {@code radius} bloques en horizontal
     * y hasta 4 arriba o abajo. Con {@code away}, alejandose de ese punto.
     */
    private static @Nullable Vec3 randomWaterTarget(Mob mob, int radius, @Nullable Vec3 away) {
        var random = mob.getRandom();
        int height = Math.max(1, Mth.ceil(mob.getBbHeight()));
        BlockPos.MutableBlockPos cell = new BlockPos.MutableBlockPos();
        for (int i = 0; i < 16; i++) {
            int dx = random.nextInt(radius * 2 + 1) - radius;
            int dz = random.nextInt(radius * 2 + 1) - radius;
            int dy = random.nextInt(9) - 4;
            if (away != null) {
                double ax = mob.getX() - away.x, az = mob.getZ() - away.z;
                if (dx * ax + dz * az < 0) {
                    dx = -dx;
                    dz = -dz;
                }
            }
            int x = Mth.floor(mob.getX()) + dx, y = Mth.floor(mob.getY()) + dy, z = Mth.floor(mob.getZ()) + dz;
            if (!mob.level().hasChunkAt(cell.set(x, y, z))) continue;
            boolean fits = true;
            for (int h = 0; h < height && fits; h++) {
                var state = mob.level().getBlockState(cell.set(x, y + h, z));
                fits = state.getFluidState().is(FluidTags.WATER)
                        && state.isPathfindable(net.minecraft.world.level.pathfinder.PathComputationType.WATER);
            }
            if (fits) return new Vec3(x + 0.5, y, z + 0.5);
        }
        return null;
    }

    /** Un punto de aire al azar, para los que vuelan sin rutas. */
    private static @Nullable Vec3 randomAirTarget(Mob mob, int radius) {
        var random = mob.getRandom();
        for (int i = 0; i < 8; i++) {
            BlockPos pos = BlockPos.containing(mob.getX() + random.nextInt(radius * 2 + 1) - radius,
                    mob.getY() + random.nextInt(7) - 3, mob.getZ() + random.nextInt(radius * 2 + 1) - radius);
            if (mob.level().isEmptyBlock(pos) && pos.getY() > mob.level().getMinY()) return Vec3.atCenterOf(pos);
        }
        return null;
    }

    /**
     * Vuelo del murcielago, cada tick: acelera hacia su destino con el mismo vuelo nervioso que en
     * Minecraft. Sin destino, revolotea en el sitio.
     */
    public static void tickFlight(Bat bat) {
        if (bat.isResting()) return;
        Vec3 target = TARGETS.get(bat);
        if (target == null) target = bat.position();
        double dx = target.x - bat.getX(), dy = target.y - bat.getY(), dz = target.z - bat.getZ();
        Vec3 movement = bat.getDeltaMovement();
        Vec3 next = movement.add((Math.signum(dx) * 0.5 - movement.x) * 0.1, (Math.signum(dy) * 0.7 - movement.y) * 0.1,
                (Math.signum(dz) * 0.5 - movement.z) * 0.1);
        bat.setDeltaMovement(next);
        float yaw = (float) (Mth.atan2(next.z, next.x) * 180.0 / Math.PI) - 90.0F;
        bat.zza = 0.5F;
        bat.setYRot(bat.getYRot() + Mth.wrapDegrees(yaw - bat.getYRot()));
    }
}
