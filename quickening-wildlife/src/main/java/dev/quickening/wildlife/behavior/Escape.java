package dev.quickening.wildlife.behavior;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.need.Needs;
import dev.quickening.api.perception.PerceptionMemory;
import dev.quickening.api.perception.StimulusKinds;
import dev.quickening.api.personality.Trait;
import dev.quickening.api.world.PackLogic;
import dev.quickening.api.world.Signals;
import dev.quickening.api.world.behavior.ActionBehavior;
import dev.quickening.api.world.behavior.Behaviors;
import dev.quickening.api.world.behavior.Movement;
import dev.quickening.wildlife.QuickeningWildlifeMod;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.util.GoalUtils;
import net.minecraft.world.entity.animal.rabbit.Rabbit;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/**
 * Formas de escapar y de moverse en grupo que aprovechan las rutas y los giros del motor (0.17):
 *
 * <ul>
 *   <li>{@code flee_zigzag}: las presas agiles (conejo, gallina, rana, lepisma) huyen en zigzag
 *       cuando el peligro esta cerca. Giran mucho mas rapido que quien las persigue, asi que un
 *       lobo se pasa de largo en cada quiebro.</li>
 *   <li>{@code retreat}: los cuadrupedos que no viven de correr reculan encarando la amenaza
 *       mientras esta a cierta distancia, sin darle la espalda, y solo se dan la vuelta y corren si
 *       se acerca demasiado.</li>
 *   <li>{@code trail_leader}: los rebanos siguen al lider en fila suelta, cada uno en su hueco
 *       detras de el, en vez de ir todos al mismo punto.</li>
 * </ul>
 */
public final class Escape {
    private Escape() {}

    public static final EcoId FLEE_ZIGZAG = EcoId.of(QuickeningWildlifeMod.MOD_ID, "flee_zigzag");
    public static final EcoId RETREAT = EcoId.of(QuickeningWildlifeMod.MOD_ID, "retreat");
    public static final EcoId TRAIL_LEADER = EcoId.of(QuickeningWildlifeMod.MOD_ID, "trail_leader");
    public static final EcoId FLEE_DART = EcoId.of(QuickeningWildlifeMod.MOD_ID, "flee_dart");

    public static void registerAll() {
        Behaviors.register(FLEE_ZIGZAG, new Zigzag());
        Behaviors.register(RETREAT, new Retreat());
        Behaviors.register(TRAIL_LEADER, new TrailLeader());
        Behaviors.register(FLEE_DART, new Dart());
    }

    /** Velocidad de huida: cuanto mas cansado, mas despacio (como la huida del motor). */
    private static double fleeSpeed(EcoBrain brain) {
        return 1.6 - 0.6 * brain.needs().get(Needs.FATIGUE);
    }

    /**
     * Velocidad de huida en zigzag. El conejo de Minecraft solo salta seguido a partir de 2.2 (por
     * debajo espera medio segundo entre salto y salto, como cuando pasea): descansado huye a 2.2 y,
     * agotado, vuelve a los saltos lentos y se le puede alcanzar.
     */
    private static double zigzagSpeed(Mob mob, EcoBrain brain) {
        if (mob instanceof Rabbit) return brain.needs().get(Needs.FATIGUE) < 0.5f ? Rabbit.FLEE_SPEED_MOD : 1.4;
        return fleeSpeed(brain);
    }

    private static Optional<PerceptionMemory.Memory> threat(EcoBrain brain, long now) {
        return brain.memory().strongest(StimulusKinds.THREAT, now);
    }

    /**
     * Hasta donde se puede correr en linea recta en la direccion {@code dir} (horizontal,
     * normalizada), como mucho {@code max} bloques: avanza bloque a bloque subiendo o bajando uno
     * como mucho y se para ante una pared, agua o un sitio peligroso. Null si no llega a 3 bloques.
     * (Los sitios al azar de Minecraft se desvian hasta 90 grados, demasiado para un quiebro.)
     */
    private static Vec3 runToward(Mob mob, Vec3 dir, int max) {
        if (!(mob instanceof PathfinderMob pm)) return null;
        BlockPos last = null;
        int y = pm.getBlockY();
        int steps = 0;
        for (int i = 1; i <= max; i++) {
            double x = pm.getX() + dir.x * i, z = pm.getZ() + dir.z * i;
            BlockPos found = null;
            for (int dy : new int[] {0, 1, -1}) {
                BlockPos p = BlockPos.containing(x, y + dy, z);
                if (standable(pm, p)) { found = p; break; }
            }
            if (found == null) break;
            last = found;
            y = found.getY();
            steps = i;
        }
        return steps < 3 ? null : Vec3.atBottomCenterOf(last);
    }

    /**
     * Un sitio a unos {@code dist} bloques justo detras, alejandose de {@code from} en linea recta
     * (o algo torcido si detras hay pared), para recular de espaldas: los animales que no saben
     * andar de lado solo avanzan bien hacia atras. Null si no hay sitio.
     */
    static Vec3 straightBack(Mob mob, Vec3 from, int dist) {
        Vec3 dir = new Vec3(mob.getX() - from.x, 0, mob.getZ() - from.z);
        if (dir.lengthSqr() < 1.0E-4) return null;
        dir = dir.normalize();
        Vec3 back = runToward(mob, dir, dist);
        if (back == null) back = runToward(mob, rotate(dir, 40), dist);
        if (back == null) back = runToward(mob, rotate(dir, -40), dist);
        return back;
    }

    private static boolean standable(PathfinderMob pm, BlockPos p) {
        if (GoalUtils.isOutsideLimits(p, pm) || GoalUtils.isSolid(pm, p)) return false;
        if (pm.getBbHeight() > 1f && GoalUtils.isSolid(pm, p.above())) return false;
        return !GoalUtils.isNotStable(pm.getNavigation(), p) && !GoalUtils.isWater(pm, p) && !GoalUtils.hasMalus(pm, p);
    }

    /** {@code dir} girada {@code degrees} grados en horizontal. */
    private static Vec3 rotate(Vec3 dir, double degrees) {
        double a = Math.toRadians(degrees), cos = Math.cos(a), sin = Math.sin(a);
        return new Vec3(dir.x * cos - dir.z * sin, 0, dir.x * sin + dir.z * cos);
    }

    /** Huida en zigzag: lejos del peligro va recto; cerca, quiebra a un lado y a otro. */
    public static final class Zigzag implements ActionBehavior {
        /** Por debajo de esta distancia empieza a quebrar. */
        private static final double CLOSE = 8.0;
        private static final long MIN_TICKS = 12, MAX_TICKS = 24;

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            Optional<PerceptionMemory.Memory> t = threat(brain, now);
            if (t.isEmpty()) return Status.SUCCESS;
            brain.needs().add(Needs.FATIGUE, seconds / 60f);
            Vec3 from = new Vec3(t.get().x(), t.get().y(), t.get().z());
            double d2 = mob.distanceToSqr(from);
            double safe = brain.species().perception().sightRange();
            if (d2 > safe * safe) return Status.SUCCESS;

            if (d2 > CLOSE * CLOSE) {
                if (Movement.isDone(mob)) {
                    Vec3 dir = new Vec3(mob.getX() - from.x, 0, mob.getZ() - from.z);
                    Vec3 away = dir.lengthSqr() < 1.0E-4 ? null : runToward(mob, dir.normalize(), 12);
                    if (away == null) away = Movement.awayFrom(mob, 16, from);
                    if (away != null) Movement.moveTo(mob, away.x, away.y, away.z, zigzagSpeed(mob, brain));
                }
                return Status.RUNNING;
            }
            // Cerca: cada poco cambia de lado, entre 35 y 70 grados respecto a "lejos del peligro".
            if (now >= brain.actionTimer() || Movement.isDone(mob)) {
                Vec3 away = mob.position().subtract(from);
                away = new Vec3(away.x, 0, away.z);
                if (away.lengthSqr() < 1.0E-4) away = new Vec3(1, 0, 0);
                away = away.normalize();
                // El lado se alterna con el temporizador: par a la izquierda, impar a la derecha.
                boolean left = (brain.actionTimer() / 2) % 2 == 0;
                double angle = 35 + mob.getRandom().nextInt(36);
                // Si por ese lado hay pared, prueba el otro; si tambien, quiebra mas abierto
                // (acorralado contra una pared, corre pegado a ella).
                Vec3 target = runToward(mob, rotate(away, left ? angle : -angle), 7);
                if (target == null) {
                    target = runToward(mob, rotate(away, left ? -angle : angle), 7);
                    if (target != null) left = !left;
                }
                if (target == null) target = runToward(mob, rotate(away, left ? 110 : -110), 7);
                if (target == null) target = runToward(mob, rotate(away, left ? -110 : 110), 7);
                if (target == null) target = Movement.awayFrom(mob, 7, from);
                if (target != null) Movement.moveTo(mob, target.x, target.y, target.z, zigzagSpeed(mob, brain));
                long next = now + MIN_TICKS + mob.getRandom().nextInt((int) (MAX_TICKS - MIN_TICKS + 1));
                // Guarda el lado en el bit 1 del temporizador para alternar la proxima vez.
                next = (next & ~2L) | (left ? 2L : 0L);
                brain.setActionTimer(next);
            }
            return Status.RUNNING;
        }
    }

    /**
     * Ante una amenaza (0.31.0). Lo normal es lo de una presa: darse la vuelta y huir, o alejarse
     * andando si aun esta lejos. Solo se queda encarandola (recula de espaldas mirandola) en los casos
     * en que un animal de verdad lo hace:
     *
     * <ul>
     *   <li>una madre con su cria cerca;</li>
     *   <li>acorralado, sin sitio adonde huir;</li>
     *   <li>un animal con defensas y valiente (cabra, llama, vaca: {@code stand_ground} en
     *       {@code susto.json}) ante algo mas pequeno que el que se acerca despacio.</li>
     * </ul>
     *
     * <p>Tras un golpe manda {@link Fright}: corre hasta alejarse lo de su especie, sin mirar atras;
     * despues, nervioso, se aparta andando si se le acerca y mira atras de vez en cuando.
     */
    public static final class Retreat implements ActionBehavior {
        private static final long REPATH_TICKS = 30;
        /** Bloques de cada tramo de la carrera. */
        private static final int RUN_AHEAD = 14;
        /** Bloques que recula de una vez y pausa entre una vez y otra (encarando). */
        private static final int BACK_STEP = 3;
        private static final long PAUSE_TICKS = 50;
        /** Marca en el temporizador: esta reculando. */
        private static final long MOVING = Long.MAX_VALUE;
        /** Cada cuanto mira atras, nervioso, y cuanto rato. */
        private static final int GLANCE_EVERY = 140, GLANCE_FOR = 30;

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            Optional<PerceptionMemory.Memory> t = threat(brain, now);
            if (t.isEmpty()) return Status.SUCCESS;
            Vec3 from = new Vec3(t.get().x(), t.get().y(), t.get().z());
            Entity source = mob.level().getEntity((int) t.get().sourceKey());
            if (source != null && !source.isAlive()) source = null;
            double d2 = mob.distanceToSqr(from);
            double sight = brain.species().perception().sightRange();
            Fright.State fright = Fright.get(mob);

            // Recien golpeado (o con quien le pego encima): carrera larga, sin mirar atras.
            if (fright != null && fright.running()) {
                Movement.stopFacing(mob);
                return run(mob, brain, now, seconds, from);
            }
            if (d2 > sight * sight) return Status.SUCCESS;

            float boldness = brain.personality().get(Trait.BOLDNESS);
            String why = guardsBaby(mob) ? "madre" : standsGround(mob, brain, source, boldness) ? "defensa"
                    : cornered(mob, from) ? "acorralado" : null;
            if (why != null) {
                if (brain.actionTimer() == 0L) Medir.anotar("encara_" + why, mob);
                return face(mob, brain, now, seconds, from, source);
            }
            double panic = 4.0 + 6.0 * (1.0 - boldness);
            if (d2 < panic * panic) {
                Movement.stopFacing(mob);
                return run(mob, brain, now, seconds, from);
            }
            // Lejos: se aleja andando, de cara a donde va. Si esta nervioso, mira atras a ratos.
            if (brain.actionTimer() < 0) brain.setActionTimer(0);
            boolean nervous = fright != null && fright.nervous(now);
            if (nervous && (now + mob.getId() * 37L) % GLANCE_EVERY < GLANCE_FOR) {
                Movement.stop(mob);
                if (source != null) Movement.face(mob, source);
                else Movement.face(mob, from.add(0, 1, 0));
                return Status.RUNNING;
            }
            Movement.stopFacing(mob);
            double calm = nervous ? 14 : 10;
            if (d2 < calm * calm) {
                if (Movement.isDone(mob)) {
                    Vec3 away = Movement.awayFrom(mob, 10, from);
                    if (away != null) Movement.moveTo(mob, away.x, away.y, away.z, 1.0);
                }
                return Status.RUNNING;
            }
            if (nervous) {
                Movement.stop(mob);
                return Status.RUNNING;
            }
            return Status.SUCCESS;
        }

        /** Huir corriendo: lejos y en linea recta si se puede (asi la carrera es larga). */
        private static Status run(Mob mob, EcoBrain brain, long now, float seconds, Vec3 from) {
            brain.needs().add(Needs.FATIGUE, seconds / 60f);
            long timer = brain.actionTimer();
            if (Movement.isDone(mob) || timer >= 0 || now >= -timer) {
                Vec3 dir = new Vec3(mob.getX() - from.x, 0, mob.getZ() - from.z);
                Vec3 away = dir.lengthSqr() < 1.0E-4 ? null : runToward(mob, dir.normalize(), RUN_AHEAD);
                if (away == null) away = Movement.awayFrom(mob, 16, from);
                if (away != null) Movement.moveTo(mob, away.x, away.y, away.z, fleeSpeed(brain));
                brain.setActionTimer(-(now + repathTicks(mob)));
            }
            return Status.RUNNING;
        }

        /** Busca el siguiente tramo antes de llegar al final de este: si llega, frena (los rapidos corrian a tirones). */
        private static long repathTicks(Mob mob) {
            double speed = Math.max(Sprint.speedOf(mob), Sprint.ownRun(mob));
            return speed <= 0 ? REPATH_TICKS : (long) Math.clamp(0.6 * RUN_AHEAD / speed * 20, 5, REPATH_TICKS);
        }

        /** Sin salida: no puede correr ni recto ni torcido (hasta 70 grados) lejos de la amenaza. */
        private static boolean cornered(Mob mob, Vec3 from) {
            Vec3 dir = new Vec3(mob.getX() - from.x, 0, mob.getZ() - from.z);
            if (dir.lengthSqr() < 1.0E-4) return false;
            dir = dir.normalize();
            for (double a : new double[] {0, 35, -35, 70, -70}) {
                if (runToward(mob, rotate(dir, a), 6) != null) return false;
            }
            return Movement.awayFrom(mob, 8, from) == null;
        }

        /** Una madre con su cria a menos de 10 bloques. */
        private static boolean guardsBaby(Mob mob) {
            if (!(mob instanceof AgeableMob ageable) || ageable.isBaby()) return false;
            return !mob.level().getEntitiesOfClass(AgeableMob.class, mob.getBoundingBox().inflate(10),
                    m -> m.getType() == mob.getType() && m.isBaby() && m.isAlive()).isEmpty();
        }

        /** Con defensas y valiente, ante algo mas pequeno que se acerca despacio. */
        private static boolean standsGround(Mob mob, EcoBrain brain, Entity threat, float boldness) {
            double stand = Fright.params(mob).standGround();
            if (stand <= 0 || threat == null || boldness < 1.0 - stand) return false;
            if (mob instanceof AgeableMob a && a.isBaby()) return false;
            Fright.State f = Fright.get(mob);
            if (f != null && f.isAttacker(threat)) return false; // quien ya le ha pegado no es pequeno
            double size = threat.getBbWidth() * threat.getBbWidth() * threat.getBbHeight();
            double own = mob.getBbWidth() * mob.getBbWidth() * mob.getBbHeight();
            return size < own * 0.5 && threat.getDeltaMovement().horizontalDistanceSqr() < 0.15 * 0.15;
        }

        /** Encarar: recula unos pasos de espaldas mirandola, se para y vuelve a recular. */
        private Status face(Mob mob, EcoBrain brain, long now, float seconds, Vec3 from, Entity source) {
            brain.needs().add(Needs.FATIGUE, seconds / 200f);
            if (brain.actionTimer() < 0) {
                if (!Movement.isDone(mob)) return Status.RUNNING;
                brain.setActionTimer(0);
            }
            if (source != null) Movement.face(mob, source);
            else Movement.face(mob, from.add(0, 1, 0));
            // De espaldas solo avanza bien hacia atras (de lado no sabe). La pausa deja que se le pase
            // el limite de pasos seguidos de espaldas de su especie (backward_max_distance).
            if (brain.actionTimer() == 0L && !Movement.isDone(mob)) Movement.stop(mob);
            if (!Movement.isDone(mob)) return Status.RUNNING;
            if (brain.actionTimer() == MOVING) {
                brain.setActionTimer(now + PAUSE_TICKS);
                return Status.RUNNING;
            }
            if (now < brain.actionTimer()) return Status.RUNNING;
            Vec3 back = straightBack(mob, from, BACK_STEP);
            if (back != null && Movement.moveTo(mob, back.x, back.y, back.z, 1.0)) {
                // Un tick sin encarar al arrancar: el motor cuenta los pasos de espaldas seguidos y
                // solo pone la cuenta a cero cuando anda sin encarar.
                Movement.stopFacing(mob);
                brain.setActionTimer(MOVING);
            } else {
                brain.setActionTimer(now + PAUSE_TICKS);
            }
            return Status.RUNNING;
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            Movement.stopFacing(mob);
        }
    }

    /**
     * Seguir al lider del rebano en fila suelta: cada animal tiene su hueco detras del lider (a una
     * distancia y a un lado que salen de su id), asi el rebano se estira detras de el en vez de
     * amontonarse en un punto.
     */
    public static final class TrailLeader implements ActionBehavior {
        private static final long REPATH_TICKS = 30;

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            Entity leader = PackLogic.findLeader(mob, brain, now);
            if (leader == null) return Status.FAILURE;
            Vec3 slot = slotBehind(mob, leader);
            double d2 = mob.position().distanceToSqr(slot);
            boolean leaderStill = leader.getDeltaMovement().horizontalDistanceSqr() < 1.0E-3;
            if (d2 < 3.0 * 3.0) brain.needs().satisfy(Needs.SOCIAL, seconds / 30f);
            // Con el lider parado le basta estar cerca: no se recoloca cada vez que el lider se gira
            // (su hueco va con hacia donde mira) y asi el rebano se queda quieto mas rato.
            if (leaderStill && (d2 < 6.0 * 6.0 || mob.distanceToSqr(leader) < 8.0 * 8.0)) {
                Movement.stop(mob);
                return Status.SUCCESS;
            }
            // Cada 30 ticks se rehace la ruta hacia el hueco (el lider se mueve). Antes, si ya
            // habia llegado o el hueco no se puede alcanzar (dentro de una valla o del agua), la
            // rehacia en cada tick: era de lo que mas costaba con muchos animales. Ahora como
            // mucho una vez cada 5 ticks, y nada si ya esta cerca.
            boolean early = Movement.isDone(mob) && d2 >= 3.0 * 3.0 && now >= brain.actionTimer() - (REPATH_TICKS - 5);
            if (early || now >= brain.actionTimer()) {
                double speed = d2 > 12.0 * 12.0 ? 1.2 : 1.0;
                Movement.moveTo(mob, slot.x, slot.y, slot.z, speed);
                brain.setActionTimer(now + REPATH_TICKS);
            }
            return Status.RUNNING;
        }

        /** Su hueco: detras del lider segun hacia donde mira, a 3-6 bloques y algo a un lado. */
        private static Vec3 slotBehind(Mob mob, Entity leader) {
            int id = mob.getId();
            double back = 3.0 + (Math.floorMod(id, 3)) * 1.5;
            double side = (Math.floorMod(id / 3, 5) - 2) * 1.2;
            float yaw = leader.getYRot() * ((float) Math.PI / 180f);
            // Hacia delante del lider: (-sin(yaw), cos(yaw)) en Minecraft.
            double fx = -Math.sin(yaw), fz = Math.cos(yaw);
            double sx = -fz, sz = fx;
            return new Vec3(leader.getX() - fx * back + sx * side, leader.getY(), leader.getZ() - fz * back + sz * side);
        }
    }

    /**
     * Huida a quiebros en 3D (peces, renacuajos, calamares): sale disparado lejos del peligro con un
     * quiebro a un lado y algo arriba o abajo, y cambia de rumbo cada poco. Al empezar avisa a su
     * banco (los peces cercanos de su especie se enteran y huyen a la vez: el banco "estalla").
     */
    public static final class Dart implements ActionBehavior {
        private static final long MIN_TICKS = 10, MAX_TICKS = 20;
        private static final double SCHOOL_RANGE = 8;

        @Override
        public void start(Mob mob, EcoBrain brain) {
            long now = mob.level().getGameTime();
            threat(brain, now).ifPresent(t -> Signals.alarm(mob, mob.level().getEntity((int) t.sourceKey()), SCHOOL_RANGE));
        }

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            Optional<PerceptionMemory.Memory> t = threat(brain, now);
            if (t.isEmpty()) return Status.SUCCESS;
            brain.needs().add(Needs.FATIGUE, seconds / 60f);
            Vec3 from = new Vec3(t.get().x(), t.get().y(), t.get().z());
            double safe = brain.species().perception().sightRange();
            if (mob.distanceToSqr(from) > safe * safe) return Status.SUCCESS;
            if (now < brain.actionTimer() && !Movement.isDone(mob)) return Status.RUNNING;

            Vec3 away = mob.position().subtract(from);
            if (away.lengthSqr() < 1.0E-4) away = new Vec3(1, 0, 0);
            away = away.normalize();
            var random = mob.getRandom();
            double side = 30 + random.nextInt(31);
            double pitch = (random.nextDouble() - 0.5) * 0.6;
            double first = random.nextBoolean() ? 1 : -1;
            boolean inWater = mob.isInWater();
            boolean moved = false;
            for (double sign : new double[] {first, -first, 0}) {
                // Primero un lado, luego el otro y por ultimo recto.
                Vec3 h = rotate(new Vec3(away.x, 0, away.z).normalize(), side * sign);
                Vec3 dir = new Vec3(h.x, away.y * 0.5 + pitch, h.z).normalize();
                Vec3 target = mob.position().add(dir.scale(7));
                // Si el quiebro le mete en el fondo o le saca del agua (o del aire), lo hace al reves en
                // vertical: si no, pegado al fondo o a la superficie apenas se mueve.
                if (!sameMedium(mob, target, inWater)) {
                    target = mob.position().add(new Vec3(dir.x, -dir.y, dir.z).scale(7));
                    if (!sameMedium(mob, target, inWater)) target = mob.position().add(new Vec3(dir.x, 0, dir.z).scale(7));
                }
                if (Movement.moveTo(mob, target.x, target.y, target.z, fleeSpeed(brain) * 1.2)) {
                    moved = true;
                    break;
                }
            }
            // Sin salida: lo vuelve a intentar enseguida en vez de esperar al siguiente quiebro.
            brain.setActionTimer(moved ? now + MIN_TICKS + random.nextInt((int) (MAX_TICKS - MIN_TICKS + 1)) : now + 5);
            return Status.RUNNING;
        }

        private static boolean sameMedium(Mob mob, Vec3 at, boolean water) {
            BlockPos pos = BlockPos.containing(at);
            return water ? mob.level().getFluidState(pos).is(FluidTags.WATER) : mob.level().isEmptyBlock(pos);
        }
    }
}
