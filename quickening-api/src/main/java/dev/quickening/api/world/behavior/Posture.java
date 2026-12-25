package dev.quickening.api.world.behavior;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Buscar una postura comoda. Un animal no se queda por gusto con una pata colgando, a horcajadas de un
 * escalon o con el cuello torcido por una pared: antes de tumbarse, o al poco de quedarse de pie en un
 * sitio asi, se gira o da unos pasos hasta otro mejor.
 *
 * <p>Que es comodo depende del cuerpo, y lo dice cada mod con un {@link Body}. Sin el, la especie se queda
 * donde este. Los comportamientos que se quedan en un sitio lo indican con {@link ActionBehavior#settles}.
 */
public final class Posture {
    private Posture() {}

    /** El cuerpo de una especie. */
    public interface Body {
        /**
         * Lo incomodo que estaria con las patas en ese punto y el cuerpo con ese giro (grados): 0 es
         * perfecto y desde {@link #UNCOMFORTABLE} se busca otra postura.
         */
        double discomfort(Mob mob, double x, double y, double z, float yaw);

        /** Altura del suelo en ese punto, cerca de {@code y}, o NaN si no hay. */
        double floor(Mob mob, double x, double y, double z);

        /** Si tiene las patas de delante y las de atras a alturas tan distintas que ahi no puede quedarse, y sitio delante. */
        default boolean halfway(Mob mob) {
            return false;
        }

        /** De las patas de delante a las de atras (bloques), si lo que se mueve son las de delante y el resto las sigue. */
        default double length(Mob mob) {
            return 0.5;
        }

        /** Si puede llegar a ese giro sin moverse del sitio: la grupa no pasa por encima de un bloque. */
        default boolean turns(Mob mob, float yaw) {
            return true;
        }
    }

    /** Si va por la mitad de un escalon que no puede quedarse pisando y puede acabar de pasarlo andando recto. */
    public static boolean halfway(Mob mob) {
        Body body = BODIES.get(mob.getType());
        return body != null && body.halfway(mob);
    }

    /** Como se queda un animal con un comportamiento. */
    public enum Settle {
        /** Se esta moviendo, o tiene algo mas urgente que estar comodo. */
        NO,
        /** De pie: se recoloca si lleva un poco incomodo. */
        STANDING,
        /** Tumbado: busca el sitio antes de echarse, y ya no se mueve. */
        LYING
    }

    public static final double UNCOMFORTABLE = 0.35;
    /** Desde aqui no se espera ni un momento. */
    private static final double UNBEARABLE = 0.8;
    /** Para echarse es mas exigente: en una cuesta que de pie no molesta, tumbado queda torcido. */
    private static final double UNCOMFORTABLE_LYING = 0.18;
    /** Los sitios que prueba antes de echarse donde este. */
    private static final int LYING_TRIES = 3;

    /** Lo lejos que busca (bloques), y tics que tiene para llegar o para girarse. */
    private static final int RANGE = 4, WALK_TICKS = 160, TURN_TICKS = 80;
    /** Cada cuanto se mira a si mismo, y cada cuanto si no se ha movido. */
    private static final int CHECK = 10, CHECK_STILL = 100;
    /**
     * Lo que espera entre un intento y otro. Se dobla con cada uno en el mismo sitio (en un corral lleno los demas
     * lo mueven todo el rato), y se olvida al irse a esa distancia o al pasar ese tiempo.
     */
    private static final int REST = 50, REST_MAX = 1600, REST_FORGET = 2400;
    private static final double REST_PLACE = 3;
    private static final double SPEED = 0.7;
    /** Tics que se le dejan a una cria para acabar de pasar un bloque antes de buscar otra cosa. */
    private static final int FINISH = 15;

    private static final class State {
        long nextCheck, since = -1, until, notBefore;
        double x = Double.NaN, y, z;
        /** Lo incomodo que estaba al empezar a moverse. */
        double before;
        float yaw;
        int failures;
        /** Intentos en este sitio, donde y cuando fue el ultimo. */
        int tries;
        double triedX, triedZ;
        long triedAt;
        boolean lying;
        /** A donde va, o a donde gira (si no hay punto). */
        @Nullable Vec3 target;
        boolean turning;
        float turnTo;

        boolean active() {
            return target != null || turning;
        }
    }

    private static final Map<Mob, State> STATES = new WeakHashMap<>();
    private static final Map<net.minecraft.world.entity.EntityType<?>, Body> BODIES = new java.util.concurrent.ConcurrentHashMap<>();

    /** Dice como es el cuerpo de una especie. */
    public static void register(net.minecraft.world.entity.EntityType<?> type, Body body) {
        BODIES.put(type, body);
    }

    /** Si ahora mismo se esta recolocando. */
    public static boolean adjusting(Mob mob) {
        State st = STATES.get(mob);
        return st != null && st.active();
    }

    /** Lo incomodo que quedaria si va andando desde donde esta hasta ese sitio y se para. 0 si no se sabe. */
    public static double discomfortAt(Mob mob, Vec3 place) {
        Body body = BODIES.get(mob.getType());
        return body == null ? 0 : arriving(mob, body, place.x, place.y, place.z);
    }

    /** Si para esa especie se sabe lo que es estar comodo. */
    public static boolean known(Mob mob) {
        return BODIES.containsKey(mob.getType());
    }

    /**
     * Se llama al pensar, antes del comportamiento. Devuelve true mientras se recoloca: entonces el
     * comportamiento espera.
     */
    public static boolean adjust(Mob mob, Settle settle, long now) {
        Body body = BODIES.get(mob.getType());
        if (body == null) return false;
        State st = STATES.get(mob);
        if (settle == Settle.NO || mob.isPassenger() || mob.isVehicle() || mob.isLeashed() || mob.isInWater() || mob.isNoAi()) {
            // Lo que venga ahora ya decide a donde va: solo se olvida
            if (st != null) {
                st.target = null;
                st.turning = st.lying = false;
                st.since = -1;
            }
            return false;
        }
        if (st == null) STATES.put(mob, st = new State());
        if (st.active()) return go(mob, body, st, settle == Settle.LYING, now);
        if (settle == Settle.STANDING) st.lying = false;
        else if (st.lying) return false;
        if (!Movement.isDone(mob) || !mob.onGround()) return false;
        if (settle == Settle.LYING) {
            // Antes de echarse, siempre mira; despues, aunque no haya encontrado nada mejor, se queda
            st.lying = true;
            return discomfort(mob, body) >= UNCOMFORTABLE_LYING && search(mob, body, st, 0.1, now);
        }
        if (now < st.nextCheck || now < st.notBefore) return false;
        boolean still = mob.getX() == st.x && mob.getY() == st.y && mob.getZ() == st.z && Math.abs(Mth.wrapDegrees(mob.yBodyRot - st.yaw)) < 1f;
        double now0 = discomfort(mob, body);
        st.x = mob.getX();
        st.y = mob.getY();
        st.z = mob.getZ();
        st.yaw = mob.yBodyRot;
        if (now0 < UNCOMFORTABLE) {
            st.nextCheck = now + (still ? CHECK_STILL : CHECK);
            if (still) st.failures = 0;
            st.since = -1;
            return false;
        }
        st.nextCheck = now + (now0 >= UNBEARABLE ? 1 : CHECK);
        if (st.since < 0) {
            // Tarda un momento en darse cuenta, mas cuanto menos le molesta; de lo que no se aguanta, se quita ya
            st.since = now0 >= UNBEARABLE ? now : now + 10 + mob.getRandom().nextInt(20) + (now0 < 0.6 ? 20 : 0);
        }
        // Una cria a medias de un bloque primero acaba de pasarlo
        if (now < st.since + FINISH && mob.isBaby() && body.halfway(mob)) return false;
        return now >= st.since && search(mob, body, st, 0.15, now);
    }

    private static double discomfort(Mob mob, Body body) {
        return body.discomfort(mob, mob.getX(), mob.getY(), mob.getZ(), mob.yBodyRot);
    }

    /** Un pensamiento con la recolocacion en marcha. */
    private static boolean go(Mob mob, Body body, State st, boolean lying, long now) {
        boolean arrived;
        if (st.turning) {
            face(mob, st.turnTo);
            arrived = Math.abs(Mth.wrapDegrees(mob.yBodyRot - st.turnTo)) < 6f;
        } else {
            arrived = !Movement.moveTo(mob, st.target.x, st.target.y, st.target.z, SPEED) || Movement.isDone(mob);
        }
        if (!arrived && now < st.until) return true;
        st.target = null;
        st.turning = false;
        st.since = -1;
        Movement.stop(mob);
        Movement.stopFacing(mob);
        double bad = discomfort(mob, body);
        st.failures = bad < UNCOMFORTABLE || bad < st.before - 0.2 ? 0 : st.failures + 1;
        rest(mob, st, now);
        // Va mejor, pero aun no esta comodo: sigue enseguida
        if (bad >= UNCOMFORTABLE && st.failures == 0) {
            st.notBefore = now + CHECK;
            st.tries--;
        }
        // Aun no se ha echado: puede probar en otro sitio
        if (lying && bad >= UNCOMFORTABLE_LYING && st.failures < LYING_TRIES) return search(mob, body, st, 0.1, now);
        return false;
    }

    private static void rest(Mob mob, State st, long now) {
        boolean here = now - st.triedAt < REST_FORGET && Mth.square(mob.getX() - st.triedX) + Mth.square(mob.getZ() - st.triedZ) < REST_PLACE * REST_PLACE;
        st.tries = here ? st.tries + 1 : 1;
        st.triedX = mob.getX();
        st.triedZ = mob.getZ();
        st.triedAt = now;
        st.notBefore = now + Math.min(REST_MAX, (long) REST << Math.min(5, st.tries));
    }

    private static void face(Mob mob, float yaw) {
        double rad = yaw * Mth.DEG_TO_RAD;
        Vec3 point = new Vec3(mob.getX() - Math.sin(rad) * 6, mob.getEyeY(), mob.getZ() + Math.cos(rad) * 6);
        Movement.face(mob, point);
    }

    /** Busca donde estaria mejor (al menos {@code worth}): girado en el sitio o a unos pasos. Devuelve si va hacia alli. */
    private static boolean search(Mob mob, Body body, State st, double worth, long now) {
        double own = discomfort(mob, body), best = own - worth;
        st.before = own;
        Vec3 target = null;
        float turn = Float.NaN;
        // Si girarse ya no le ha servido, prueba a andar
        if (st.failures % 2 == 0) {
            for (int a = 45; a <= 180; a += 15) {
                for (int side = -1; side <= 1; side += 2) {
                    float yaw = Mth.wrapDegrees(mob.yBodyRot + side * a);
                    double cost = body.discomfort(mob, mob.getX(), mob.getY(), mob.getZ(), yaw) + a / 180.0 * 0.3;
                    if (cost < best && body.turns(mob, yaw)) {
                        best = cost;
                        turn = yaw;
                    }
                }
            }
        }
        if (Float.isNaN(turn) || best > 0.15) {
            List<Mob> near = mob.level().getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(RANGE + 1, 2, RANGE + 1), o -> o != mob && o.isAlive());
            int bx = Mth.floor(mob.getX()), bz = Mth.floor(mob.getZ());
            for (int dx = -RANGE; dx <= RANGE; dx++) {
                for (int dz = -RANGE; dz <= RANGE; dz++) {
                    double x = bx + dx + 0.5, z = bz + dz + 0.5, d = Math.hypot(x - mob.getX(), z - mob.getZ());
                    // Mas cerca que eso no llega ni a dar un paso
                    if (d < 0.8 || d > RANGE + 0.5) continue;
                    double cost = 0.08 * d;
                    if (cost >= best) continue;
                    double y = across(mob, body, x, z, d);
                    if (Double.isNaN(y) || !free(mob, x, y, z)) continue;
                    cost += 0.15 * Math.abs(y - mob.getY());
                    for (Entity o : near) if (o.distanceToSqr(x, y, z) < 1.2) cost += 0.5;
                    if (cost >= best) continue;
                    cost += arriving(mob, body, x, y, z);
                    if (cost < best && reachable(mob, x, y, z)) {
                        best = cost;
                        target = new Vec3(x, y, z);
                        turn = Float.NaN;
                    }
                }
            }
        }
        if (target != null && Movement.moveTo(mob, target.x, target.y, target.z, SPEED)) {
            st.target = target;
            st.until = now + WALK_TICKS;
            return true;
        }
        if (!Float.isNaN(turn)) {
            st.turning = true;
            st.turnTo = turn;
            st.until = now + TURN_TICKS;
            face(mob, turn);
            return true;
        }
        st.failures++;
        st.since = -1;
        rest(mob, st, now);
        return false;
    }

    /** Lo peor de pararse justo en ese punto o un poco antes, con el cuerpo como quede al llegar. */
    private static double arriving(Mob mob, Body body, double x, double y, double z) {
        double dx = x - mob.getX(), dz = z - mob.getZ(), d = Math.hypot(dx, dz);
        if (d < 1.0E-3) return body.discomfort(mob, x, y, z, mob.yBodyRot);
        float way = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90f;
        // Si un bloque no deja girar a la grupa, llega torcido
        float yaw = body.turns(mob, way) ? way + trailing(Mth.wrapDegrees(mob.yBodyRot - way), d, body.length(mob)) : mob.yBodyRot;
        double at = body.discomfort(mob, x, y, z, yaw);
        if (at >= UNCOMFORTABLE) return at;
        double bx = x - dx / d * 0.4, bz = z - dz / d * 0.4, by = body.floor(mob, bx, y, bz);
        return Double.isNaN(by) ? 1 : Math.max(at, body.discomfort(mob, bx, by, bz, yaw));
    }

    /** Lo que le queda por enderezar a un cuerpo de ese largo, torcido {@code bend} grados, tras andar recto {@code d} bloques. */
    static float trailing(float bend, double d, double length) {
        double half = Math.min(Math.abs(bend), 170) * 0.5 * Mth.DEG_TO_RAD;
        double left = 2 * Math.atan(Math.tan(half) * Math.exp(-d / Math.max(0.1, length))) * Mth.RAD_TO_DEG;
        return Math.copySign((float) left, bend);
    }

    /** Altura del suelo alli, siguiendolo desde donde esta: por una escalera se llega mas abajo que de un salto. */
    private static double across(Mob mob, Body body, double x, double z, double d) {
        int steps = Mth.ceil(d / 0.6);
        double y = mob.getY();
        for (int i = 1; i <= steps && !Double.isNaN(y); i++) {
            y = body.floor(mob, Mth.lerp(i / (double) steps, mob.getX(), x), y, Mth.lerp(i / (double) steps, mob.getZ(), z));
        }
        return y;
    }

    /** Si cabe ahi de pie y no es un sitio malo (agua, fuego, cactus...). */
    private static boolean free(Mob mob, double x, double y, double z) {
        if (mob.getPathfindingMalus(WalkNodeEvaluator.getPathTypeStatic(mob, BlockPos.containing(x, y + 0.5, z))) != 0f) return false;
        return mob.level().noBlockCollision(mob, mob.getBoundingBox().move(x - mob.getX(), y + 0.01 - mob.getY(), z - mob.getZ()));
    }

    /** Si no hay nada en medio: para ponerse comodo no da rodeos. */
    private static boolean reachable(Mob mob, double x, double y, double z) {
        double up = Math.max(mob.maxUpStep(), mob.getBbHeight() * 0.6);
        return mob.level().clip(new ClipContext(mob.position().add(0, up, 0), new Vec3(x, y + up, z),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob)).getType() == HitResult.Type.MISS;
    }
}
