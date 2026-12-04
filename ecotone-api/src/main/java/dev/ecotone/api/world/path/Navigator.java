package dev.ecotone.api.world.path;

import dev.ecotone.api.EcotoneConfig;
import dev.ecotone.api.path.Locomotion;
import dev.ecotone.api.path.PathAgent;
import dev.ecotone.api.path.PathCosts;
import dev.ecotone.api.path.PathPoint;
import dev.ecotone.api.path.ThetaStar;
import dev.ecotone.api.perception.StimulusKinds;
import dev.ecotone.api.world.EcotoneControl;
import dev.ecotone.api.world.EcotoneSpecies;
import dev.ecotone.api.world.EcotoneWorld;
import dev.ecotone.api.world.SpeciesBinding;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.entity.animal.panda.Panda;
import net.minecraft.world.entity.monster.Strider;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Rutas y movimiento de Ecotone para los animales de tierra: busca la ruta con {@link ThetaStar} y
 * la sigue con el cuerpo de cada especie ({@link Locomotion}): giro limitado, aceleracion y frenado,
 * curvas en vez de esquinas, separacion entre vecinos y, si el comportamiento lo pide, mirar a un
 * sitio mientras anda hacia otro (de lado o de espaldas).
 *
 * <p>Sustituye al control de movimiento de Minecraft solo mientras tiene algo que hacer; si se
 * atasca, prueba otra vez y despues deja la ruta a Minecraft.
 */
public final class Navigator {
    private Navigator() {}

    private static final Map<Mob, State> STATES = new WeakHashMap<>();

    /** Ticks que dura una orden de mirar (el comportamiento la renueva cada vez que piensa). */
    private static final int FACE_TICKS = 40;
    /** Distancia a la que, si hay linea libre, persigue directo sin ruta. */
    private static final double DIRECT_RANGE = 10.0;

    private static final class State {
        @Nullable List<PathPoint> route;
        int index;
        @Nullable Vec3 goal;
        double speed = 1.0;
        @Nullable Entity chase;
        boolean direct;
        long lastPlan = -1000, lastDirectCheck = -1000;
        @Nullable Entity faceEntity;
        @Nullable Vec3 facePoint;
        long faceTick = -1000;
        float throttle;
        boolean vanilla;
        long vanillaSince;
        @Nullable Vec3 stuckPos;
        long stuckCheck;
        int stuck;
        double backDistance;
        Vec3 separation = Vec3.ZERO;
        long separationTick = -1000;
        Locomotion loco;
        PathAgent agent;

        boolean active() {
            return route != null || chase != null || direct;
        }
    }

    // ---- Configuracion ----

    private static boolean configOn(java.util.function.Supplier<Boolean> v) {
        try {
            return v.get();
        } catch (RuntimeException e) {
            return true;
        }
    }

    /**
     * Si este mob usa las rutas de Ecotone: los que andan por tierra con el control de movimiento
     * normal. Quedan fuera (de momento) los que se mueven a saltos (conejo, slimes), las arañas que
     * trepan, el strider sobre la lava y el creaking.
     */
    public static boolean handles(Mob mob) {
        return mob.getNavigation() instanceof GroundPathNavigation
                && !(mob.getNavigation() instanceof WallClimberNavigation)
                && !(mob instanceof Strider)
                && (mob.getMoveControl().getClass() == MoveControl.class
                    || mob instanceof Fox || mob instanceof Panda || mob instanceof Camel)
                && !mob.isPassenger()
                && EcotoneControl.isControlled(mob)
                && configOn(EcotoneConfig.INSTANCE.ecotonePaths::get);
    }

    /** Como se mueve el cuerpo de este mob: lo de su especie y, lo que falte, lo de su forma. */
    public static Locomotion locomotionOf(Mob mob) {
        Locomotion base = Locomotion.forShape(Locomotion.shapeOf(mob.getBbWidth(), mob.getBbHeight()));
        return EcotoneSpecies.get(mob.getType()).map(b -> b.locomotion().orElse(base)).orElse(base);
    }

    private static State state(Mob mob) {
        State st = STATES.computeIfAbsent(mob, m -> new State());
        st.loco = locomotionOf(mob);
        st.agent = PathAgent.of(mob.getBbWidth(), mob.getBbHeight(), true, Math.max(1, mob.getMaxFallDistance()));
        return st;
    }

    // ---- Ordenes ----

    /** Ir a un punto. Devuelve false si no hay manera de acercarse. */
    public static boolean moveTo(Mob mob, double x, double y, double z, double speed) {
        State st = state(mob);
        Vec3 goal = new Vec3(x, y, z);
        long now = mob.level().getGameTime();
        st.speed = speed;
        st.chase = null;
        st.direct = false;
        if (st.goal != null && (st.route != null || st.vanilla)) {
            double d = mob.position().distanceTo(goal);
            double moved = st.goal.distanceTo(goal);
            // El mismo destino, o casi: se sigue con la ruta que ya tiene.
            if (moved < 0.5 || (moved < area(d) && now - st.lastPlan < 10)) {
                if (st.vanilla) mob.getNavigation().setSpeedModifier(speed);
                return true;
            }
        }
        st.goal = goal;
        st.vanilla = false;
        st.stuck = 0;
        return plan(mob, st, 0.6);
    }

    /** Ir detras de una entidad. Solo se recalcula la ruta si sale de un area alrededor del destino. */
    public static void follow(Mob mob, Entity target, double speed) {
        State st = state(mob);
        st.speed = speed;
        if (st.chase != target) {
            st.chase = target;
            st.goal = null;
            st.route = null;
            st.vanilla = false;
            st.stuck = 0;
        }
        if (st.vanilla) {
            long now = mob.level().getGameTime();
            if (mob.getNavigation().isDone() || now % 10 == 0) mob.getNavigation().moveTo(target, speed);
        }
    }

    /** Pararse (frenando segun su aceleracion). */
    public static void stop(Mob mob) {
        State st = STATES.get(mob);
        if (st == null) return;
        st.route = null;
        st.chase = null;
        st.direct = false;
        st.goal = null;
        if (st.vanilla) {
            st.vanilla = false;
            mob.getNavigation().stop();
        }
    }

    /** Si ya no va a ninguna parte. */
    public static boolean isDone(Mob mob) {
        State st = STATES.get(mob);
        if (st == null) return true;
        if (st.vanilla) return mob.getNavigation().isDone();
        return !st.active();
    }

    /**
     * Mirar a una entidad mientras se mueve: el cuerpo la encara y anda de lado o de espaldas si su
     * especie puede ({@link Locomotion#strafeSpeed()}, {@link Locomotion#backwardSpeed()}). Dura
     * unos segundos; el comportamiento la renueva mientras la quiera.
     */
    public static void face(Mob mob, Entity target) {
        State st = state(mob);
        st.faceEntity = target;
        st.facePoint = null;
        st.faceTick = mob.level().getGameTime();
    }

    /** Mirar a un punto mientras se mueve. */
    public static void face(Mob mob, Vec3 point) {
        State st = state(mob);
        st.faceEntity = null;
        st.facePoint = point;
        st.faceTick = mob.level().getGameTime();
    }

    /** Dejar de encarar: vuelve a mirar hacia donde va. */
    public static void stopFacing(Mob mob) {
        State st = STATES.get(mob);
        if (st != null) {
            st.faceEntity = null;
            st.facePoint = null;
        }
    }

    /** Area alrededor del destino dentro de la que no merece la pena recalcular: mayor cuanto mas lejos. */
    private static double area(double distance) {
        return Mth.clamp(distance * 0.2, 1.0, 5.0);
    }

    // ---- Buscar la ruta ----

    private static boolean plan(Mob mob, State st, double goalRadius) {
        Vec3 goal = st.goal;
        if (goal == null) return false;
        st.lastPlan = mob.level().getGameTime();
        PathAgent agent = st.agent;
        int fp = agent.footprint();
        int sx = Mth.floor(mob.getX() - fp * 0.5 + 0.5);
        int sz = Mth.floor(mob.getZ() - fp * 0.5 + 0.5);
        int sy = mob.onGround() ? Mth.floor(mob.getY() + 0.5) : Mth.floor(mob.getY());
        WorldTerrain terrain = terrain(mob, agent);
        if (terrain.standCost(sx, sy, sz) < 0f) {
            if (terrain.standCost(sx, sy - 1, sz) >= 0f) sy--;
            else if (terrain.standCost(sx, sy + 1, sz) >= 0f) sy++;
        }
        int budget = Math.max(256, (int) (mob.getAttributeValue(Attributes.FOLLOW_RANGE) * 24));
        long t0 = System.nanoTime();
        ThetaStar.Result r = ThetaStar.find(terrain, agent, sx, sy, sz, goal.x, Math.floor(goal.y + 0.01), goal.z,
                budget, goalRadius);
        PathStats.record(r.expanded(), System.nanoTime() - t0);
        if (r.isEmpty()) {
            st.route = null;
            return r.reachesGoal();
        }
        st.route = r.points();
        st.index = 1;
        return true;
    }

    private static WorldTerrain terrain(Mob mob, PathAgent agent) {
        SpeciesBinding binding = EcotoneSpecies.get(mob.getType()).orElse(null);
        PathCosts costs = binding == null ? PathCosts.NONE : binding.pathCosts();
        List<Vec3> threats = List.of();
        if (costs.threats() > 0f) {
            long now = mob.level().getGameTime();
            List<Vec3> list = new ArrayList<>();
            EcotoneWorld.brainOf(mob).ifPresent(brain -> brain.memory().forEach(now, m -> {
                if (m.kind().equals(StimulusKinds.THREAT)) list.add(new Vec3(m.x(), m.y(), m.z()));
            }));
            threats = list;
        }
        boolean holes = configOn(EcotoneConfig.INSTANCE.openTrapdoorsAreHoles::get);
        return new WorldTerrain(mob, agent.height(), holes, costs, threats);
    }

    // ---- Seguir la ruta, cada tick ----

    /**
     * Mueve el cuerpo este tick en lugar del control de movimiento de Minecraft. Devuelve false si
     * no tiene nada que hacer y se deja a Minecraft.
     */
    public static boolean tickControl(Mob mob) {
        State st = STATES.get(mob);
        if (st == null) return false;
        if (!handles(mob)) {
            STATES.remove(mob);
            return false;
        }
        long now = mob.level().getGameTime();
        if (st.vanilla) {
            // Tras un rato con la ruta de Minecraft, vuelve a probar con la suya.
            if (now - st.vanillaSince < 100 || !mob.getNavigation().isDone() && now - st.vanillaSince < 200) return false;
            st.vanilla = false;
            st.stuck = 0;
            mob.getNavigation().stop();
            if (st.chase == null && st.goal != null) plan(mob, st, 0.6);
        }
        Vec3 pos = mob.position();
        Vec3 target = null;
        @Nullable PathPoint next = null;
        boolean last = false;
        double arrive = 0.4;

        if (st.chase != null) {
            Entity c = st.chase;
            if (!c.isAlive() || c.level() != mob.level()) {
                stop(mob);
            } else {
                double d = horizontal(pos, c.position());
                if (now - st.lastDirectCheck >= 5) {
                    st.lastDirectCheck = now;
                    st.direct = d < DIRECT_RANGE && Math.abs(c.getY() - mob.getY()) < 1.0
                            && ThetaStar.clearLine(terrain(mob, st.agent), st.agent, mob.getX(), mob.getZ(),
                            c.getX(), c.getZ(), Mth.floor(mob.getY() + 0.5));
                }
                if (st.direct) {
                    st.route = null;
                    target = c.position();
                    last = true;
                    arrive = (mob.getBbWidth() + c.getBbWidth()) * 0.5 + 0.2;
                } else if ((st.route == null || st.goal == null || c.position().distanceTo(st.goal) > area(d))
                        && now - st.lastPlan >= 10) {
                    st.goal = c.position();
                    plan(mob, st, 1.0);
                }
            }
        }

        List<PathPoint> route = st.route;
        if (target == null && route != null) {
            double speedNow = horizontalSpeed(mob);
            double look = Mth.clamp(0.8 + speedNow * 6.0, 1.0, 2.5);
            int y = Mth.floor(mob.getY() + 0.5);
            while (st.index < route.size() - 1) {
                PathPoint p = route.get(st.index);
                double dh = p.horizontalDistance(mob.getX(), mob.getZ());
                if (p.fixed()) {
                    if (dh < 0.45 && Math.abs(mob.getY() - p.y()) < 1.1) st.index++;
                    else break;
                } else {
                    PathPoint after = route.get(st.index + 1);
                    // Recorta la esquina solo si cabe en linea recta hasta el siguiente punto.
                    boolean cut = dh < look && Math.abs(after.y() - p.y()) < 0.5 && (now + mob.getId()) % 2 == 0
                            && ThetaStar.clearLine(terrain(mob, st.agent), st.agent, mob.getX(), mob.getZ(), after.x(), after.z(), y);
                    if (dh < 0.35 || cut) st.index++;
                    else break;
                }
            }
            PathPoint p = route.get(Math.min(st.index, route.size() - 1));
            target = new Vec3(p.x(), p.y(), p.z());
            last = st.index >= route.size() - 1;
            if (!last) next = route.get(st.index + 1);
        }

        Locomotion lo = st.loco;
        float accel = Math.max(0.05f, lo.acceleration()) / 20f;

        if (target == null) {
            // Sin destino: frena poco a poco y despues lo deja.
            st.throttle = Math.max(0f, st.throttle - accel * 2f);
            if (st.throttle <= 0.05f) {
                if (!st.active() && now - st.faceTick > FACE_TICKS) STATES.remove(mob);
                mob.setZza(0f);
                mob.setXxa(0f);
                return st.throttle > 0f || faceInPlace(mob, st, now);
            }
            applyInput(mob, st, Vec3.directionFromRotation(0, mob.getYRot()), false, 1f);
            return true;
        }

        double dist = horizontal(pos, target);
        if (last && dist < arrive && Math.abs(target.y - mob.getY()) < 1.5) {
            if (!st.direct) {
                st.route = null;
                st.goal = st.chase == null ? null : st.goal;
            }
            st.throttle = Math.max(0f, st.throttle - accel * 2f);
            mob.setZza(0f);
            mob.setXxa(0f);
            faceInPlace(mob, st, now);
            return true;
        }

        // Direccion de avance, con un poco de separacion de los vecinos de su especie.
        Vec3 move = new Vec3(target.x - pos.x, 0, target.z - pos.z).normalize();
        if (st.loco.separation() > 0f && now - st.separationTick >= 4) {
            st.separationTick = now;
            st.separation = separation(mob);
        }
        if (st.loco.separation() > 0f && st.separation != Vec3.ZERO) {
            move = move.add(st.separation.scale(st.loco.separation())).normalize();
        }

        // Hacia donde mira el cuerpo.
        Vec3 face = faceTarget(st, now);
        boolean strafing = face != null && (lo.strafeSpeed() > 0f || lo.backwardSpeed() > 0f);
        if (strafing && lo.backwardMaxDistance() > 0f && st.backDistance > lo.backwardMaxDistance()) strafing = false;
        float desiredYaw = strafing
                ? yawTo(face.x - pos.x, face.z - pos.z)
                : yawTo(move.x, move.z);
        float sprint = (float) Mth.clamp((st.speed - 1.0) / 0.6, 0.0, 1.0) * st.throttle;
        float rate = Mth.lerp(sprint, lo.turnRate(), lo.turnRateSprint());
        if (st.direct && dist < 3.0) rate *= 1.5f;
        float yaw = rotlerp(mob.getYRot(), desiredYaw, rate / 20f);
        mob.setYRot(yaw);
        Vec3 facing = Vec3.directionFromRotation(0, yaw);
        double angle = Math.acos(Mth.clamp(facing.x * move.x + facing.z * move.z, -1.0, 1.0));

        float wanted;
        float dirFactor = 1f;
        if (strafing) {
            dirFactor = lo.directionFactor(angle);
            wanted = 1f;
            if (Math.cos(angle) < -0.3) st.backDistance += horizontalSpeed(mob);
            else st.backDistance = Math.max(0, st.backDistance - 0.05);
        } else {
            st.backDistance = 0;
            double ca = Math.cos(angle);
            if (lo.pivots() && angle > Math.toRadians(50)) wanted = 0f;
            else wanted = (float) Math.max(ca, lo.pivots() ? 0.0 : 0.25);
            // Frenar antes de una curva cerrada (los que giran despacio).
            if (next != null && lo.turnRate() < 400f && dist < 2.0) {
                Vec3 a = new Vec3(target.x - pos.x, 0, target.z - pos.z).normalize();
                Vec3 b = new Vec3(next.x() - target.x, 0, next.z() - target.z).normalize();
                double turn = Math.acos(Mth.clamp(a.dot(b), -1.0, 1.0));
                if (turn > Math.toRadians(60)) wanted = Math.min(wanted, (float) (0.4 + 0.3 * dist / 2.0));
            }
        }
        // Llegar despacio al final.
        if (last && !st.direct) wanted = Math.min(wanted, (float) (0.35 + dist / 2.0));
        if (wanted > st.throttle) st.throttle = Math.min(wanted, st.throttle + accel);
        else st.throttle = Math.max(wanted, st.throttle - accel * 2f);

        applyInput(mob, st, strafing ? move : facing, strafing, dirFactor);

        // Saltar a un bloque mas alto.
        if ((mob.onGround() || mob.isInWater()) && target.y - mob.getY() > mob.maxUpStep() + 0.05
                && dist < mob.getBbWidth() * 0.5 + 1.1) {
            mob.getJumpControl().jump();
        } else if (mob.onGround() && mob.horizontalCollision && st.throttle > 0.3f && target.y >= mob.getY() - 0.5
                && !last) {
            mob.getJumpControl().jump();
        }

        checkStuck(mob, st, now, wanted);
        return true;
    }

    private static void applyInput(Mob mob, State st, Vec3 dir, boolean strafing, float dirFactor) {
        float speed = (float) (st.speed * mob.getAttributeValue(Attributes.MOVEMENT_SPEED));
        mob.setSpeed(speed);
        double rad = mob.getYRot() * Mth.DEG_TO_RAD;
        double sin = Math.sin(rad), cos = Math.cos(rad);
        double k = st.throttle * (strafing ? dirFactor : 1f);
        double dx = dir.x * k, dz = dir.z * k;
        float za = (float) (-dx * sin + dz * cos);
        float xa = (float) (dx * cos + dz * sin);
        mob.setZza(speed * za);
        mob.setXxa(speed * xa);
    }

    /** Parado, gira hacia lo que tiene que encarar. Devuelve true si ha hecho algo. */
    private static boolean faceInPlace(Mob mob, State st, long now) {
        Vec3 face = faceTarget(st, now);
        if (face == null) return false;
        float desired = yawTo(face.x - mob.getX(), face.z - mob.getZ());
        mob.setYRot(rotlerp(mob.getYRot(), desired, st.loco.turnRate() / 20f));
        mob.setYBodyRot(mob.getYRot());
        return true;
    }

    private static @Nullable Vec3 faceTarget(State st, long now) {
        if (now - st.faceTick > FACE_TICKS) return null;
        if (st.faceEntity != null) return st.faceEntity.isAlive() ? st.faceEntity.position() : null;
        return st.facePoint;
    }

    private static void checkStuck(Mob mob, State st, long now, float wanted) {
        if (st.stuckPos == null || now - st.stuckCheck >= 30) {
            Vec3 pos = mob.position();
            if (st.stuckPos != null && wanted > 0.3f && horizontal(pos, st.stuckPos) < 0.3) {
                st.stuck++;
                if (st.stuck == 1 && st.goal != null && !st.direct) {
                    plan(mob, st, st.chase != null ? 1.0 : 0.6);
                } else if (st.stuck >= 2) {
                    // Ultimo recurso: la ruta de Minecraft, bloque a bloque.
                    st.vanilla = true;
                    st.vanillaSince = now;
                    if (st.chase != null) mob.getNavigation().moveTo(st.chase, st.speed);
                    else if (st.goal != null) mob.getNavigation().moveTo(st.goal.x, st.goal.y, st.goal.z, st.speed);
                    PathStats.fallback();
                }
            } else if (st.stuckPos != null) {
                st.stuck = 0;
            }
            st.stuckPos = pos;
            st.stuckCheck = now;
        }
    }

    private static Vec3 separation(Mob mob) {
        double r = mob.getBbWidth() + 0.6;
        List<Mob> near = mob.level().getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(r * 0.5, 0.2, r * 0.5),
                o -> o != mob && o.getType() == mob.getType() && o.isAlive());
        if (near.isEmpty()) return Vec3.ZERO;
        double sx = 0, sz = 0;
        for (Mob o : near) {
            double dx = mob.getX() - o.getX(), dz = mob.getZ() - o.getZ();
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d < 1.0E-3) {
                dx = (mob.getId() & 1) == 0 ? 0.1 : -0.1;
                d = 0.1;
            }
            double w = Math.max(0, 1.0 - d / r);
            sx += dx / d * w;
            sz += dz / d * w;
        }
        double len = Math.sqrt(sx * sx + sz * sz);
        if (len < 1.0E-3) return Vec3.ZERO;
        double m = Math.min(1.0, len);
        return new Vec3(sx / len * m, 0, sz / len * m);
    }

    // ---- Utilidades ----

    private static double horizontal(Vec3 a, Vec3 b) {
        double dx = a.x - b.x, dz = a.z - b.z;
        return Math.sqrt(dx * dx + dz * dz);
    }

    private static double horizontalSpeed(Mob mob) {
        Vec3 v = mob.getDeltaMovement();
        return Math.sqrt(v.x * v.x + v.z * v.z);
    }

    private static float yawTo(double dx, double dz) {
        return (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90f;
    }

    private static float rotlerp(float from, float to, float max) {
        float diff = Mth.clamp(Mth.wrapDegrees(to - from), -max, max);
        return Mth.wrapDegrees(from + diff);
    }

    /** Ruta actual (para depurar), o una lista vacia. */
    public static List<PathPoint> routeOf(Mob mob) {
        State st = STATES.get(mob);
        return st == null || st.route == null ? List.of() : st.route;
    }
}
