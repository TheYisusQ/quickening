package dev.quickening.api.world.path;

import dev.quickening.api.QuickeningApiMod;
import dev.quickening.api.QuickeningConfig;
import dev.quickening.api.path.ClimbEffort;
import dev.quickening.api.path.Locomotion;
import dev.quickening.api.path.PathAgent;
import dev.quickening.api.path.PathCosts;
import dev.quickening.api.path.PathPoint;
import dev.quickening.api.path.ThetaStar;
import dev.quickening.api.perception.StimulusKinds;
import dev.quickening.api.world.QuickeningControl;
import dev.quickening.api.world.QuickeningSpecies;
import dev.quickening.api.world.QuickeningWorld;
import dev.quickening.api.world.SpeciesBinding;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.control.SmoothSwimmingMoveControl;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.animal.fish.AbstractFish;
import net.minecraft.world.entity.animal.squid.Squid;
import dev.quickening.api.path.ThetaStar3D;
import dev.quickening.api.world.behavior.Movement;
import dev.quickening.api.world.behavior.Posture;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.entity.animal.panda.Panda;
import net.minecraft.world.entity.monster.Strider;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Rutas y movimiento de Quickening para los animales de tierra: busca la ruta con {@link ThetaStar} y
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
    /** Lo que insiste una cria en acabar de pasar un bloque. */
    private static final int FINISH_TICKS = 30;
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
        long lastJump = -1000, lastDrop = -1000;
        boolean shortJump, leap;
        /** Hacia donde baja de un saltito, mientras esta en el aire. */
        @Nullable Vec3 hop;
        double hopSpeed;
        /** Tics que lleva acabando de pasar un bloque sin tener ya a donde ir. */
        int finishing;
        final ClimbEffort climb = new ClimbEffort();
        Locomotion loco;
        PathAgent agent;
        Mode mode;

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

    /** Como se mueve un mob por las rutas de Quickening. */
    public enum Mode {
        /** Andando, con el control de movimiento normal. */
        LAND,
        /** Volando con el control de vuelo de Minecraft (abeja, loro, allay...). */
        FLY,
        /** El murcielago, con su aleteo nervioso. */
        BAT,
        /** Peces, con su control de nado. */
        FISH,
        /** Nado suave, dentro del agua (delfin, ajolote, nautilo, rana...). */
        SWIM,
        /** El calamar, que se empuja con un chorro. */
        SQUID;

        public boolean is3D() {
            return this != LAND;
        }

        /** Si se mueve por el agua (peces, nado suave, calamar). */
        public boolean swims() {
            return this == FISH || this == SWIM || this == SQUID;
        }
    }

    /**
     * Como se mueve este mob por las rutas de Quickening, o null si sigue con las de Minecraft. Por
     * tierra, los que andan con el control de movimiento normal; en 3D, los que nadan (dentro del
     * agua) y los que vuelan. Quedan fuera (de momento) los que se mueven a saltos (conejo, slimes),
     * las arañas que trepan, el strider sobre la lava, la tortuga y el creaking.
     */
    public static @Nullable Mode modeOf(Mob mob) {
        if (mob.isPassenger()) return null;
        if (mob instanceof Squid) return mob.isInWater() ? Mode.SQUID : null;
        if (mob instanceof Bat) return Mode.BAT;
        if (mob.getMoveControl() instanceof FlyingMoveControl) return Mode.FLY;
        if (mob instanceof AbstractFish) return mob.isInWater() ? Mode.FISH : null;
        if (mob.getMoveControl() instanceof SmoothSwimmingMoveControl) return mob.isInWater() ? Mode.SWIM : null;
        if (mob.getNavigation() instanceof GroundPathNavigation
                && !(mob.getNavigation() instanceof WallClimberNavigation)
                && !(mob instanceof Strider)
                && (mob.getMoveControl().getClass() == MoveControl.class
                    || mob instanceof Fox || mob instanceof Panda || mob instanceof Camel)) return Mode.LAND;
        return null;
    }

    /** Si este mob usa ahora las rutas de Quickening ({@link #modeOf}). */
    public static boolean handles(Mob mob) {
        return modeOf(mob) != null
                && QuickeningControl.isControlled(mob)
                && !QuickeningControl.isDelegated(mob)
                && configOn(QuickeningConfig.INSTANCE.quickeningPaths::get);
    }

    /** Como se mueve el cuerpo de este mob: lo que ponga su especie y, lo que falte, sin limitar. */
    public static Locomotion locomotionOf(Mob mob) {
        return QuickeningSpecies.get(mob.getType()).map(b -> b.locomotion().orElse(Locomotion.UNLIMITED)).orElse(Locomotion.UNLIMITED);
    }

    private static State state(Mob mob) {
        State st = STATES.computeIfAbsent(mob, m -> new State());
        Mode mode = modeOf(mob);
        if (st.mode != mode) {
            st.route = null;
            st.direct = false;
            st.mode = mode;
        }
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
        if (mob instanceof Bat bat) bat.setResting(false);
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
        if (st.mode != null && st.mode.is3D()) return plan3D(mob, st, goalRadius);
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
        SpeciesBinding binding = QuickeningSpecies.get(mob.getType()).orElse(null);
        PathCosts costs = binding == null ? PathCosts.NONE : binding.pathCosts();
        List<Vec3> threats = List.of();
        if (costs.threats() > 0f) {
            long now = mob.level().getGameTime();
            List<Vec3> list = new ArrayList<>();
            QuickeningWorld.brainOf(mob).ifPresent(brain -> brain.memory().forEach(now, m -> {
                if (m.kind().equals(StimulusKinds.THREAT)) list.add(new Vec3(m.x(), m.y(), m.z()));
            }));
            threats = list;
        }
        boolean holes = configOn(QuickeningConfig.INSTANCE.openTrapdoorsAreHoles::get);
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
        if (st.mode != modeOf(mob)) {
            // Ha cambiado de medio (un ajolote que sale del agua): se empieza de nuevo.
            STATES.remove(mob);
            return false;
        }
        if (st.mode.is3D()) return tick3D(mob, st, now);
        if (st.hop != null) {
            // En el aire de un saltito para bajar: sigue adelante hasta tocar el suelo
            if (now > st.lastJump + 1 && mob.onGround() || now - st.lastJump > 30 || mob.isInWater()) {
                passed(mob, st);
                // Clava las manos: apenas resbala, menos cuanto mas torpe
                double slide = 1 - 0.7 * st.climb.effort();
                if (mob.onGround()) mob.setDeltaMovement(mob.getDeltaMovement().multiply(slide, 1, slide));
                st.hop = null;
            } else {
                push(mob, st.hop, st.hopSpeed);
                mob.setZza(0f);
                mob.setXxa(0f);
                return true;
            }
        }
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
            // Una cria no se queda a medias de un bloque: acaba de pasarlo
            if (st.loco.youngClimb() > 0f && mob.isBaby() && !st.active() && st.finishing < FINISH_TICKS && !mob.horizontalCollision
                    && Posture.halfway(mob)) {
                st.finishing++;
                st.speed = 1.0;
                st.throttle = Math.min(1f, st.throttle + accel * 2f);
                applyInput(mob, st, Vec3.directionFromRotation(0, mob.getYRot()), false, 1f);
                return true;
            }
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

        st.finishing = 0;
        double dist = horizontal(pos, target);
        // Si el saltito ha dejado a la cria un poco mas alla de a donde iba, ya vale: no se da la vuelta
        boolean young = mob.isBaby() && st.loco.youngClimb() > 0f;
        boolean hopped = young && last && !st.direct && st.chase == null && now - st.lastDrop < 25 && dist < HOP_PAST && mob.onGround();
        // Ni si lo ha pasado de largo al subir de un salto
        if (young && last && !st.direct && st.chase == null && now - st.lastJump < 30 && dist < 0.7 && mob.onGround()) {
            double rad = mob.getYRot() * Mth.DEG_TO_RAD;
            hopped |= (target.x - mob.getX()) * -Math.sin(rad) + (target.z - mob.getZ()) * Math.cos(rad) < 0;
        }
        if ((last && dist < arrive || hopped) && Math.abs(target.y - mob.getY()) < 0.7 + (hopped ? 0 : 0.8)) {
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
        if (last && !st.direct && lo.acceleration() < 10f) wanted = Math.min(wanted, (float) (0.35 + dist / 2.0));
        if (wanted > st.throttle) st.throttle = Math.min(wanted, st.throttle + accel);
        else st.throttle = Math.max(wanted, st.throttle - accel * 2f);

        st.climb.tick(now, climbEffort(mob, st), mob.getY(), mob.onGround());
        float limit = st.climb.limit(now);
        if (limit < 1f) st.throttle = Math.min(st.throttle, wanted * limit);
        applyInput(mob, st, strafing ? move : facing, strafing, dirFactor);

        // Saltar a un bloque mas alto. Se mira la altura real del suelo (una losa o una escalera se
        // suben andando) y el escalon que tiene justo delante: solo salta al llegar al borde, si el
        // escalon es mas alto de lo que sube andando, si se puede subir de un salto (una valla no) y
        // si cabe encima. Rozar una pared o una esquina no es motivo para saltar.
        double targetFloor = WalkNodeEvaluator.getFloorLevel(mob.level(), BlockPos.containing(target.x, target.y + 0.01, target.z));
        double climb = targetFloor - mob.getY();
        if (mob.isInWater() && !mob.onGround()) {
            if (climb > mob.maxUpStep() + 0.05 && dist < mob.getBbWidth() * 0.5 + 1.1) mob.getJumpControl().jump();
        } else if (climb < -0.7 && dist < 2.2 && mob.isBaby() && st.loco.youngClimb() > 0f) {
            // Una cria mira abajo desde el borde y baja de un saltito
            if (mob.onGround() && !floorNear(mob, move, EDGE)) {
                if (now - st.lastJump >= 8 && angle < Math.toRadians(40)
                        && st.climb.jump(now, true, mob.getRandom()::nextDouble) == ClimbEffort.Jump.FULL) hopDown(mob, move);
                else {
                    // Mientras se lo piensa no sigue andando, o caeria sin saltar
                    st.throttle = 0f;
                    mob.setZza(0f);
                    mob.setXxa(0f);
                }
            }
        } else if (mob.onGround() && st.throttle > 0.2f && now - st.lastJump >= 8) {
            boolean routeGoesUp = climb > mob.maxUpStep() + 0.05 && dist < mob.getBbWidth() * 0.5 + 1.1;
            boolean blocked = mob.horizontalCollision && !last && climb > -0.5;
            if (routeGoesUp || blocked) {
                Vec3 ahead = strafing ? move : facing;
                // Una cria mide el salto desde mas atras, con la cabeza fuera del bloque
                float effort = st.climb.effort();
                double rise = ledgeAhead(mob, ahead, effort > 0f ? YOUNG_ROOM * mob.getScale() : 0);
                if (rise > mob.maxUpStep() + 0.05 && !(effort > 0f && stairAhead(mob, ahead))) {
                    switch (st.climb.jump(now, false, mob.getRandom()::nextDouble)) {
                        case FULL -> {
                            mob.getJumpControl().jump();
                            if (effort > 0f) {
                                push(mob, ahead, YOUNG_LEAP);
                                st.leap = true;
                            }
                            st.lastJump = now;
                            PathStats.jump();
                        }
                        case SHORT -> {
                            // Medio salto: las patas dan contra el borde y vuelve a caer
                            mob.setDeltaMovement(ahead.x * YOUNG_LEAP, 0.27, ahead.z * YOUNG_LEAP);
                            mob.needsSync = true;
                            st.shortJump = true;
                            st.lastJump = now;
                        }
                        case WAIT -> { }
                    }
                }
            } else if (climb < -0.7 && dist < mob.getBbWidth() * 0.5 + 0.8 && now - st.lastDrop > 40) {
                // Una cria duda antes de bajar un bloque
                if (st.climb.jump(now, true, mob.getRandom()::nextDouble) == ClimbEffort.Jump.FULL) st.lastDrop = now;
            }
        }

        // Rozar la pared al subir la frena: sigue empujando hasta pasar el borde
        if (st.leap && now > st.lastJump + 1) {
            if (mob.onGround() || now - st.lastJump > 20) st.leap = false;
            else push(mob, strafing ? move : facing, YOUNG_LEAP);
        }

        // Al caer de un intento fallido, el borde lo echa hacia atras
        if (st.shortJump && now > st.lastJump && (mob.onGround() || mob.getDeltaMovement().y < -0.05)) {
            st.shortJump = false;
            if (!mob.onGround()) push(mob, strafing ? move : facing, -YOUNG_LEAP);
        }

        if (mob.horizontalCollision && st.agent.footprint() == 1 && mob.getBbWidth() > 0.9f) centerInGap(mob, move);
        checkStuck(mob, st, now, st.climb.busy(now) ? 0f : wanted);
        return true;
    }

    private static final Identifier SHORT_STEP = Identifier.fromNamespaceAndPath(QuickeningApiMod.MOD_ID, "young_climb");
    /** Con mas esfuerzo que este, a una cria no le llegan las patas para subir un bloque andando y tiene que saltarlo. */
    private static final float SHORT_LEGS = 0.1f;
    /** Lo que sube andando entonces: losas y escaleras. */
    private static final double YOUNG_STEP = 0.6;
    /** Lo que se separa de mas del bloque para medir el salto, y la velocidad que coge al saltar (bloques por tic). */
    private static final double YOUNG_ROOM = 0.4, YOUNG_LEAP = 0.11;

    private static void shortStep(Mob mob, boolean on) {
        AttributeInstance step = mob.getAttribute(Attributes.STEP_HEIGHT);
        if (step == null || step.hasModifier(SHORT_STEP) == on) return;
        if (!on) step.removeModifier(SHORT_STEP);
        else if (step.getValue() > YOUNG_STEP) step.addTransientModifier(new AttributeModifier(SHORT_STEP, YOUNG_STEP - step.getValue(), AttributeModifier.Operation.ADD_VALUE));
    }

    /** Lo que le cuesta subir un escalon: solo a las crias, cada vez menos, y menos si va con prisa. */
    private static float climbEffort(Mob mob, State st) {
        if (st.loco.youngClimb() <= 0f || !(mob instanceof AgeableMob young)) return 0f;
        if (!young.isBaby()) {
            shortStep(mob, false);
            return 0f;
        }
        float youth = Mth.clamp(young.getAge() / (float) AgeableMob.BABY_START_AGE, 0f, 1f);
        shortStep(mob, st.loco.youngClimb() * youth > SHORT_LEGS);
        return st.loco.youngClimb() * youth * (1f - 0.65f * (float) Mth.clamp((st.speed - 1.0) / 0.6, 0.0, 1.0));
    }

    /** Si es una cria que esta cogiendo impulso para subir o bajar un bloque, o en pleno intento. */
    public static boolean climbing(Mob mob) {
        State st = STATES.get(mob);
        return st != null && st.climb.busy(mob.level().getGameTime());
    }

    /**
     * Un cuerpo de casi un bloque de ancho solo entra por un hueco de un bloque si va justo por el
     * centro: cuando roza el borde, se recoloca de lado lo poco que le falta.
     */
    private static void centerInGap(Mob mob, Vec3 move) {
        double dx = Mth.floor(mob.getX()) + 0.5 - mob.getX(), dz = Mth.floor(mob.getZ()) + 0.5 - mob.getZ();
        Vec3 side = Math.abs(move.x) > Math.abs(move.z) ? new Vec3(0, 0, dz) : new Vec3(dx, 0, 0);
        if (side.lengthSqr() > 1.0E-8 && side.lengthSqr() < 0.1 * 0.1) mob.move(MoverType.SELF, side);
    }

    /** Lo mas alto que se sube de un salto (el salto normal llega a unos 1,25 bloques). */
    private static final double MAX_JUMP_RISE = 1.2;

    /**
     * Cuanto mas alto que los pies esta el suelo justo delante (en la direccion dada), si se puede
     * subir de un salto y cabe el cuerpo encima; si no hay escalon, 0; si no se puede, -1.
     */
    private static double ledgeAhead(Mob mob, Vec3 dir, double room) {
        double reach = mob.getBbWidth() * 0.5 + 0.3 + room;
        double px = mob.getX() + dir.x * reach, pz = mob.getZ() + dir.z * reach;
        BlockPos p = BlockPos.containing(px, mob.getY() + 0.01, pz);
        var level = mob.level();
        var shape = level.getBlockState(p).getCollisionShape(level, p);
        if (shape.isEmpty()) return 0;
        double rise = p.getY() + shape.max(net.minecraft.core.Direction.Axis.Y) - mob.getY();
        if (rise > MAX_JUMP_RISE) return -1;
        double step = Math.min(0.5, reach);
        var box = mob.getBoundingBox().move(dir.x * step, rise + 0.01, dir.z * step);
        return level.noCollision(mob, box) ? rise : -1;
    }

    /** Si lo que tiene delante empieza por medio escalon, como una escalera por su lado bajo: una cria lo sube andando. */
    private static boolean stairAhead(Mob mob, Vec3 dir) {
        for (double reach = mob.getBbWidth() * 0.5 + 0.05; reach < mob.getBbWidth() * 0.5 + 0.8; reach += 0.1) {
            double px = mob.getX() + dir.x * reach, pz = mob.getZ() + dir.z * reach;
            BlockPos p = BlockPos.containing(px, mob.getY() + 0.01, pz);
            double top = mob.level().getBlockState(p).getCollisionShape(mob.level(), p)
                    .max(net.minecraft.core.Direction.Axis.Y, pz - p.getZ(), px - p.getX());
            double rise = p.getY() + top - mob.getY();
            if (rise > 0.05) return rise <= mob.maxUpStep();
        }
        return false;
    }

    /** A que distancia del borde se para una cria a mirar antes de bajar. */
    private static final double EDGE = 0.4;
    /** Lo que puede pasarse de su destino al caer sin que tenga que volver. */
    private static final double HOP_PAST = 1.8;
    /** Impulso de su saltito (bloques por tic): hacia arriba, hacia delante y hacia delante con poco sitio. */
    private static final double HOP_UP = 0.22, HOP = 0.14, HOP_SHORT = 0.1;

    /** Si a esa distancia en esa direccion el suelo sigue a menos de medio bloque de los pies. */
    private static boolean floorNear(Mob mob, Vec3 dir, double at) {
        double x = mob.getX() + dir.x * at, z = mob.getZ() + dir.z * at;
        return !mob.level().noBlockCollision(mob, new net.minecraft.world.phys.AABB(x - 0.02, mob.getY() - 0.6, z - 0.02, x + 0.02, mob.getY() - 0.01, z + 0.02));
    }

    /**
     * Baja de un bloque de un saltito, lo bastante largo para que la grupa caiga ya por delante del borde. Con una
     * pared o un hueco donde iba a caer, salta mas corto.
     */
    public static void hopDown(Mob mob, Vec3 dir) {
        State st = state(mob);
        double drop = 0;
        while (drop < 3 && mob.level().noBlockCollision(mob, mob.getBoundingBox().move(dir.x * 0.8, -drop - 0.5, dir.z * 0.8))) drop += 0.5;
        var landing = mob.getBoundingBox().move(dir.x * 1.35, -drop, dir.z * 1.35);
        boolean room = mob.level().noBlockCollision(mob, landing.deflate(0.05)) && !mob.level().noBlockCollision(mob, landing.move(0, -0.6, 0));
        // En un escalon de un bloque caeria con el centro fuera, y de ahi se escurriria al siguiente sin saltar
        double x = mob.getX() + dir.x * 1.5, z = mob.getZ() + dir.z * 1.5, y = mob.getY() - drop;
        room &= !mob.level().noBlockCollision(mob, new net.minecraft.world.phys.AABB(x - 0.02, y - 0.6, z - 0.02, x + 0.02, y - 0.01, z + 0.02));
        st.hop = dir;
        st.hopSpeed = Math.max(room ? HOP : HOP_SHORT, Math.min(0.25, horizontalSpeed(mob)));
        st.lastJump = st.lastDrop = mob.level().getGameTime();
        mob.setDeltaMovement(dir.x * st.hopSpeed, HOP_UP, dir.z * st.hopSpeed);
        mob.needsSync = true;
    }

    /** Al caer de un saltito, los puntos de la ruta que ha pasado por el aire ya no cuentan. */
    private static void passed(Mob mob, State st) {
        if (st.route == null || st.hop == null) return;
        while (st.index < st.route.size() - 1) {
            PathPoint p = st.route.get(st.index);
            boolean behind = (p.x() - mob.getX()) * st.hop.x + (p.z() - mob.getZ()) * st.hop.z < 0.2;
            if (!behind || p.horizontalDistance(mob.getX(), mob.getZ()) > 2.5 || p.y() < mob.getY() - 0.5) return;
            st.index++;
        }
    }

    private static void push(Mob mob, Vec3 dir, double speed) {
        mob.setDeltaMovement(dir.x * speed, mob.getDeltaMovement().y, dir.z * speed);
        mob.needsSync = true;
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
        // El calamar avanza a impulsos, con pausas largas: se le mira con mas calma.
        int window = st.mode == Mode.SQUID ? 80 : 30;
        if (st.stuckPos == null || now - st.stuckCheck >= window) {
            Vec3 pos = mob.position();
            double moved = st.mode != null && st.mode.is3D() ? pos.distanceTo(st.stuckPos == null ? pos : st.stuckPos)
                    : st.stuckPos == null ? 0 : horizontal(pos, st.stuckPos);
            if (st.stuckPos != null && wanted > 0.3f && moved < 0.3) {
                st.stuck++;
                if (st.stuck == 1 && st.goal != null && !st.direct) {
                    plan(mob, st, st.chase != null ? 1.0 : 0.6);
                } else if (st.stuck >= 2 && st.mode != null && st.mode.is3D()) {
                    // En el agua o el aire no hay ruta de Minecraft a la que pasar: se rinde.
                    stop(mob);
                    PathStats.fallback();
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

    // ---- Nadar y volar (3D) ----

    private static boolean plan3D(Mob mob, State st, double goalRadius) {
        Vec3 goal = st.goal;
        if (goal == null) return false;
        st.lastPlan = mob.level().getGameTime();
        PathAgent agent = st.agent;
        WorldVolume volume = volume(mob, st);
        int fp = agent.footprint();
        int sx = Mth.floor(mob.getX() - fp * 0.5 + 0.5);
        int sz = Mth.floor(mob.getZ() - fp * 0.5 + 0.5);
        int sy = Mth.floor(mob.getY() + 0.01);
        // Si la base del cuerpo no esta en un sitio libre (un pez asomando, una abeja en una flor),
        // empieza en el bloque libre mas cercano.
        if (volume.cost(sx, sy, sz) < 0f) {
            int[][] tries = {{0, 1, 0}, {0, -1, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}};
            for (int[] t : tries) {
                if (volume.cost(sx + t[0], sy + t[1], sz + t[2]) >= 0f) {
                    sx += t[0];
                    sy += t[1];
                    sz += t[2];
                    break;
                }
            }
        }
        long t0 = System.nanoTime();
        // Un destino que no esta en el agua (o en el aire) se acerca al sitio libre mas cercano; si
        // no hay ninguno cerca, no hay manera de llegar.
        int gcx = Mth.floor(goal.x), gcy = Mth.floor(goal.y), gcz = Mth.floor(goal.z);
        if (volume.cost(gcx, gcy, gcz) < 0f) {
            BlockPos free = nearestFree(volume, gcx, gcy, gcz, 2);
            if (free == null) {
                st.route = null;
                return false;
            }
            goal = new Vec3(free.getX() + 0.5, free.getY(), free.getZ() + 0.5);
            st.goal = goal;
        }
        // En agua o aire abiertos casi siempre se puede ir en linea recta: se mira antes de buscar.
        double bx = agent.center(sx), bz = agent.center(sz);
        if (ThetaStar3D.clearLine(volume, agent, bx, sy, bz, goal.x, goal.y, goal.z)) {
            PathStats.record(0, System.nanoTime() - t0);
            st.route = List.of(new PathPoint(bx, sy, bz, false), new PathPoint(goal.x, goal.y, goal.z, false));
            st.index = 1;
            return true;
        }
        int budget = Math.max(800, (int) (mob.getAttributeValue(Attributes.FOLLOW_RANGE) * 48));
        ThetaStar.Result r = ThetaStar3D.find(volume, agent, sx, sy, sz, goal.x, goal.y, goal.z, budget, goalRadius);
        PathStats.record(r.expanded(), System.nanoTime() - t0);
        if (r.isEmpty()) {
            st.route = null;
            return r.reachesGoal();
        }
        List<PathPoint> pts = new ArrayList<>(r.points());
        // El destino exacto puede no estar libre (una flor, la colmena): si la ruta acaba al lado, se
        // termina yendo en linea recta hasta el.
        PathPoint end = pts.get(pts.size() - 1);
        double gap = Math.sqrt(Math.pow(end.x() - goal.x, 2) + Math.pow(end.y() - goal.y, 2) + Math.pow(end.z() - goal.z, 2));
        if (gap > 0.2 && gap < 1.6) pts.add(new PathPoint(goal.x, goal.y, goal.z, false));
        st.route = pts;
        st.index = 1;
        return true;
    }

    /** El bloque libre mas cercano a uno dado, hasta {@code radius} de distancia en cada eje. */
    private static @Nullable BlockPos nearestFree(WorldVolume volume, int x, int y, int z, int radius) {
        BlockPos best = null;
        int bestD = Integer.MAX_VALUE;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    int d = dx * dx + dy * dy + dz * dz;
                    if (d < bestD && volume.cost(x + dx, y + dy, z + dz) >= 0f) {
                        bestD = d;
                        best = new BlockPos(x + dx, y + dy, z + dz);
                    }
                }
            }
        }
        return best;
    }

    private static WorldVolume volume(Mob mob, State st) {
        SpeciesBinding binding = QuickeningSpecies.get(mob.getType()).orElse(null);
        PathCosts costs = binding == null ? PathCosts.NONE : binding.pathCosts();
        List<Vec3> threats = List.of();
        if (costs.threats() > 0f) {
            long now = mob.level().getGameTime();
            List<Vec3> list = new ArrayList<>();
            QuickeningWorld.brainOf(mob).ifPresent(brain -> brain.memory().forEach(now, m -> {
                if (m.kind().equals(StimulusKinds.THREAT)) list.add(new Vec3(m.x(), m.y(), m.z()));
            }));
            threats = list;
        }
        boolean swim = st.mode == Mode.FISH || st.mode == Mode.SWIM || st.mode == Mode.SQUID;
        return new WorldVolume(mob, swim, costs, threats);
    }

    private static boolean tick3D(Mob mob, State st, long now) {
        Vec3 pos = mob.position();
        Vec3 target = null;
        boolean last = false;
        double arrive = 0.5;
        if (st.chase != null) {
            Entity c = st.chase;
            if (!c.isAlive() || c.level() != mob.level()) {
                stop(mob);
            } else {
                double d = pos.distanceTo(c.position());
                if (now - st.lastDirectCheck >= 5) {
                    st.lastDirectCheck = now;
                    st.direct = d < DIRECT_RANGE && ThetaStar3D.clearLine(volume(mob, st), st.agent,
                            mob.getX(), mob.getY(), mob.getZ(), c.getX(), c.getY(), c.getZ());
                }
                if (st.direct) {
                    st.route = null;
                    target = c.position();
                    last = true;
                    arrive = (mob.getBbWidth() + c.getBbWidth()) * 0.5 + 0.2;
                } else if ((st.route == null || st.goal == null || c.position().distanceTo(st.goal) > area(d))
                        && now - st.lastPlan >= 10) {
                    st.goal = c.position();
                    plan3D(mob, st, 1.0);
                }
            }
        }
        List<PathPoint> route = st.route;
        if (target == null && route != null) {
            double look = Mth.clamp(0.8 + mob.getDeltaMovement().length() * 6.0, 1.0, 3.0);
            while (st.index < route.size() - 1) {
                PathPoint p = route.get(st.index);
                double dp = Math.sqrt(Math.pow(p.x() - pos.x, 2) + Math.pow(p.y() - pos.y, 2) + Math.pow(p.z() - pos.z, 2));
                PathPoint after = route.get(st.index + 1);
                boolean cut = dp < look && (now + mob.getId()) % 2 == 0
                        && ThetaStar3D.clearLine(volume(mob, st), st.agent, pos.x, pos.y, pos.z, after.x(), after.y(), after.z());
                if (dp < 0.4 || cut) st.index++;
                else break;
            }
            PathPoint p = route.get(Math.min(st.index, route.size() - 1));
            target = new Vec3(p.x(), p.y(), p.z());
            last = st.index >= route.size() - 1;
        }

        Locomotion lo = st.loco;
        float accel = Math.max(0.05f, lo.acceleration()) / 20f;
        // Al final de la ruta, quien va rapido y gira despacio no puede clavar el punto: daria vueltas
        // alrededor. Llega cuando esta dentro de su radio de giro (velocidad / giro), hasta 3 bloques.
        if (last && !st.direct) arrive = Math.max(arrive, Math.min(3.0, turnRadius(mob, st)));
        if (target == null || (last && pos.distanceTo(target) < arrive)) {
            if (target != null && !st.direct) {
                st.route = null;
                st.goal = st.chase == null ? null : st.goal;
            }
            st.throttle = Math.max(0f, st.throttle - accel * 2f);
            idle3D(mob, st);
            if (!st.active() && st.throttle <= 0.05f && now - st.faceTick > FACE_TICKS) STATES.remove(mob);
            // Parado: lo deja al control de Minecraft (flotar, posarse, quedarse en el sitio).
            return st.mode == Mode.SQUID || st.mode == Mode.BAT;
        }

        Vec3 dir = target.subtract(pos);
        double dist = dir.length();
        dir = dist < 1.0E-4 ? Vec3.ZERO : dir.scale(1.0 / dist);
        if (lo.separation() > 0f && now - st.separationTick >= 4) {
            st.separationTick = now;
            st.separation = separation(mob);
        }
        if (lo.separation() > 0f && st.separation != Vec3.ZERO) dir = dir.add(st.separation.scale(lo.separation())).normalize();
        double horiz = Math.sqrt(dir.x * dir.x + dir.z * dir.z);

        // Giro: hacia donde mira el cuerpo (en horizontal y arriba/abajo), limitado por su especie.
        Vec3 face = faceTarget(st, now);
        boolean strafing = face != null && (lo.strafeSpeed() > 0f || lo.backwardSpeed() > 0f);
        float desiredYaw = strafing ? yawTo(face.x - pos.x, face.z - pos.z)
                : horiz > 0.05 ? yawTo(dir.x, dir.z) : mob.getYRot();
        float sprint = (float) Mth.clamp((st.speed - 1.0) / 0.6, 0.0, 1.0) * st.throttle;
        float rate = Mth.lerp(sprint, lo.turnRate(), lo.turnRateSprint());
        if (st.direct && dist < 3.0) rate *= 1.5f;
        float yaw = rotlerp(mob.getYRot(), desiredYaw, rate / 20f);
        mob.setYRot(yaw);
        float desiredPitch = (float) Mth.clamp(-Math.atan2(dir.y, Math.max(horiz, 1.0E-4)) * Mth.RAD_TO_DEG, -85.0, 85.0);
        mob.setXRot(Mth.clamp(rotlerp(mob.getXRot(), desiredPitch, rate / 20f), -85f, 85f));

        Vec3 facing = Vec3.directionFromRotation(0, yaw);
        double angle = horiz > 0.05
                ? Math.acos(Mth.clamp((facing.x * dir.x + facing.z * dir.z) / horiz, -1.0, 1.0)) : 0.0;
        float wanted;
        if (strafing) {
            wanted = 1f;
        } else if (lo.pivots() && angle > Math.toRadians(50)) {
            wanted = 0f;
        } else {
            wanted = (float) Math.max(Math.cos(angle), lo.pivots() ? 0.0 : 0.25);
        }
        if (last && !st.direct && lo.acceleration() < 10f) wanted = Math.min(wanted, (float) (0.35 + dist / 2.0));
        if (wanted > st.throttle) st.throttle = Math.min(wanted, st.throttle + accel);
        else st.throttle = Math.max(wanted, st.throttle - accel * 2f);

        apply3D(mob, st, dir, horiz, strafing, strafing ? lo.directionFactor(angle) : 1f, target);
        checkStuck(mob, st, now, wanted);
        return true;
    }

    /** Radio de giro ahora mismo: lo que avanza por tick entre lo que gira por tick (en radianes). */
    private static double turnRadius(Mob mob, State st) {
        Locomotion lo = st.loco;
        float sprint = (float) Mth.clamp((st.speed - 1.0) / 0.6, 0.0, 1.0) * st.throttle;
        double rate = Mth.lerp(sprint, lo.turnRate(), lo.turnRateSprint()) * Mth.DEG_TO_RAD / 20.0;
        if (rate <= 1.0E-4) return 3.0;
        return mob.getDeltaMovement().length() / rate;
    }

    /** Aplica el movimiento con la fisica de cada tipo de cuerpo. */
    private static void apply3D(Mob mob, State st, Vec3 dir, double horiz, boolean strafing, float dirFactor, Vec3 target) {
        float t = st.throttle;
        // Subir y bajar no depende de hacia donde mire: se hace aunque este girando.
        float vt = Math.max(t, 0.3f);
        switch (st.mode) {
            case FLY -> {
                mob.setNoGravity(true);
                boolean hasFlying = mob.getAttributes().hasAttribute(Attributes.FLYING_SPEED);
                double base = mob.onGround() || !hasFlying ? mob.getAttributeValue(Attributes.MOVEMENT_SPEED)
                        : mob.getAttributeValue(Attributes.FLYING_SPEED);
                float s = (float) (st.speed * base);
                mob.setSpeed(s);
                horizontalInput(mob, s, strafing ? new Vec3(dir.x, 0, dir.z) : Vec3.directionFromRotation(0, mob.getYRot()).scale(horiz),
                        t * (strafing ? dirFactor : 1f));
                mob.setYya((float) (s * dir.y * vt));
            }
            case FISH -> {
                float s = (float) (st.speed * mob.getAttributeValue(Attributes.MOVEMENT_SPEED));
                mob.setSpeed(s * t);
                mob.setZza((float) (s * t * Math.max(horiz, 0.3)));
                Vec3 v = mob.getDeltaMovement();
                double up = s * vt * dir.y * 0.1 + (mob.isUnderWater() ? 0.005 : 0.0);
                mob.setDeltaMovement(v.x, v.y + up, v.z);
                mob.yBodyRot = mob.getYRot();
            }
            case SWIM -> {
                SmoothSwimmingMoveControl control = (SmoothSwimmingMoveControl) mob.getMoveControl();
                float s = (float) (st.speed * mob.getAttributeValue(Attributes.MOVEMENT_SPEED));
                mob.setSpeed(s * SwimFields.inWaterSpeed(control));
                float pitch = mob.getXRot() * Mth.DEG_TO_RAD;
                mob.setZza((float) (Math.cos(pitch) * s * t));
                mob.setYya((float) (-Math.sin(pitch) * s * vt));
                if (SwimFields.applyGravity(control)) mob.setDeltaMovement(mob.getDeltaMovement().add(0, 0.005, 0));
                mob.yBodyRot = mob.getYRot();
                mob.yHeadRot = mob.getYRot();
            }
            case SQUID -> ((Squid) mob).movementVector = dir.scale(0.2 * st.speed * Math.max(t, 0.3f));
            case BAT -> Movement.setFlightTarget((Bat) mob, target);
            case LAND -> { }
        }
    }

    private static void horizontalInput(Mob mob, float speed, Vec3 dir, float k) {
        double rad = mob.getYRot() * Mth.DEG_TO_RAD;
        double sin = Math.sin(rad), cos = Math.cos(rad);
        double dx = dir.x * k, dz = dir.z * k;
        mob.setZza((float) (speed * (-dx * sin + dz * cos)));
        mob.setXxa((float) (speed * (dx * cos + dz * sin)));
    }

    /** Parado en el agua o el aire. */
    private static void idle3D(Mob mob, State st) {
        switch (st.mode) {
            case SQUID -> ((Squid) mob).movementVector = Vec3.ZERO;
            case BAT -> Movement.setFlightTarget((Bat) mob, null);
            default -> {
                mob.setZza(0f);
                mob.setYya(0f);
                mob.setXxa(0f);
            }
        }
    }

    /** Lee dos datos privados del nado suave de Minecraft (la velocidad en el agua y si flota). */
    private static final class SwimFields {
        private static java.lang.reflect.Field speed, gravity;
        private static boolean tried;

        private static void init() {
            if (tried) return;
            tried = true;
            try {
                speed = SmoothSwimmingMoveControl.class.getDeclaredField("inWaterSpeedModifier");
                speed.setAccessible(true);
                gravity = SmoothSwimmingMoveControl.class.getDeclaredField("applyGravity");
                gravity.setAccessible(true);
            } catch (ReflectiveOperationException | RuntimeException e) {
                speed = null;
                gravity = null;
            }
        }

        static float inWaterSpeed(SmoothSwimmingMoveControl c) {
            init();
            try {
                return speed == null ? 0.02f : speed.getFloat(c);
            } catch (ReflectiveOperationException e) {
                return 0.02f;
            }
        }

        static boolean applyGravity(SmoothSwimmingMoveControl c) {
            init();
            try {
                return gravity != null && gravity.getBoolean(c);
            } catch (ReflectiveOperationException e) {
                return false;
            }
        }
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
