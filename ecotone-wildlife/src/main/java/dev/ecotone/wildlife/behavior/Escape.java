package dev.ecotone.wildlife.behavior;

import dev.ecotone.api.brain.EcoBrain;
import dev.ecotone.api.core.EcoId;
import dev.ecotone.api.need.Needs;
import dev.ecotone.api.perception.PerceptionMemory;
import dev.ecotone.api.perception.StimulusKinds;
import dev.ecotone.api.personality.Trait;
import dev.ecotone.api.world.PackLogic;
import dev.ecotone.api.world.behavior.ActionBehavior;
import dev.ecotone.api.world.behavior.Behaviors;
import dev.ecotone.api.world.behavior.Movement;
import dev.ecotone.wildlife.EcotoneWildlifeMod;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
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

    public static final EcoId FLEE_ZIGZAG = EcoId.of(EcotoneWildlifeMod.MOD_ID, "flee_zigzag");
    public static final EcoId RETREAT = EcoId.of(EcotoneWildlifeMod.MOD_ID, "retreat");
    public static final EcoId TRAIL_LEADER = EcoId.of(EcotoneWildlifeMod.MOD_ID, "trail_leader");

    public static void registerAll() {
        Behaviors.register(FLEE_ZIGZAG, new Zigzag());
        Behaviors.register(RETREAT, new Retreat());
        Behaviors.register(TRAIL_LEADER, new TrailLeader());
    }

    /** Velocidad de huida: cuanto mas cansado, mas despacio (como la huida del motor). */
    private static double fleeSpeed(EcoBrain brain) {
        return 1.6 - 0.6 * brain.needs().get(Needs.FATIGUE);
    }

    private static Optional<PerceptionMemory.Memory> threat(EcoBrain brain, long now) {
        return brain.memory().strongest(StimulusKinds.THREAT, now);
    }

    /** Un sitio a unos {@code dist} bloques en la direccion {@code dir} (horizontal, normalizada). */
    private static Vec3 toward(Mob mob, Vec3 dir, int dist) {
        // awayFrom busca un sitio pisable alejado de un punto: le damos uno a nuestra espalda.
        Vec3 behind = mob.position().subtract(dir.scale(4));
        return Movement.awayFrom(mob, dist, behind);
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
                    Vec3 away = Movement.awayFrom(mob, 16, from);
                    if (away != null) Movement.moveTo(mob, away.x, away.y, away.z, fleeSpeed(brain));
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
                double angle = Math.toRadians(35 + mob.getRandom().nextInt(36)) * (left ? 1 : -1);
                double cos = Math.cos(angle), sin = Math.sin(angle);
                Vec3 dir = new Vec3(away.x * cos - away.z * sin, 0, away.x * sin + away.z * cos);
                Vec3 target = toward(mob, dir, 7);
                if (target != null) Movement.moveTo(mob, target.x, target.y, target.z, fleeSpeed(brain));
                long next = now + MIN_TICKS + mob.getRandom().nextInt((int) (MAX_TICKS - MIN_TICKS + 1));
                // Guarda el lado en el bit 1 del temporizador para alternar la proxima vez.
                next = (next & ~2L) | (left ? 2L : 0L);
                brain.setActionTimer(next);
            }
            return Status.RUNNING;
        }
    }

    /**
     * Recular encarando: mientras la amenaza esta a cierta distancia, se aparta mirandola (de
     * espaldas, si su especie sabe; si no, gira y se aparta). Si se acerca a menos de su distancia
     * de panico, se da la vuelta y corre. La distancia de panico depende de lo valiente que sea:
     * de unos 10 bloques el mas miedoso a 4 el mas valiente.
     */
    public static final class Retreat implements ActionBehavior {
        private static final long REPATH_TICKS = 30;

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            Optional<PerceptionMemory.Memory> t = threat(brain, now);
            if (t.isEmpty()) return Status.SUCCESS;
            Vec3 from = new Vec3(t.get().x(), t.get().y(), t.get().z());
            double d2 = mob.distanceToSqr(from);
            double safe = brain.species().perception().sightRange();
            if (d2 > safe * safe) return Status.SUCCESS;

            float boldness = brain.personality().get(Trait.BOLDNESS);
            double panic = 4.0 + 6.0 * (1.0 - boldness);
            if (d2 < panic * panic) {
                // Demasiado cerca: media vuelta y a correr.
                brain.needs().add(Needs.FATIGUE, seconds / 60f);
                Movement.stopFacing(mob);
                if (Movement.isDone(mob) || now >= brain.actionTimer()) {
                    Vec3 away = Movement.awayFrom(mob, 16, from);
                    if (away != null) Movement.moveTo(mob, away.x, away.y, away.z, fleeSpeed(brain));
                    brain.setActionTimer(now + REPATH_TICKS);
                }
                return Status.RUNNING;
            }
            // A distancia: lo encara y se aparta despacio.
            brain.needs().add(Needs.FATIGUE, seconds / 200f);
            Entity source = mob.level().getEntity((int) t.get().sourceKey());
            if (source != null && source.isAlive()) Movement.face(mob, source);
            else Movement.face(mob, from.add(0, 1, 0));
            if (Movement.isDone(mob) || now >= brain.actionTimer()) {
                Vec3 away = Movement.awayFrom(mob, 5, from);
                if (away != null) Movement.moveTo(mob, away.x, away.y, away.z, 0.8);
                brain.setActionTimer(now + REPATH_TICKS);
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
            if (d2 < 3.0 * 3.0) {
                brain.needs().satisfy(Needs.SOCIAL, seconds / 30f);
                if (leaderStill) {
                    Movement.stop(mob);
                    return Status.SUCCESS;
                }
            }
            if (Movement.isDone(mob) || now >= brain.actionTimer()) {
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
}
