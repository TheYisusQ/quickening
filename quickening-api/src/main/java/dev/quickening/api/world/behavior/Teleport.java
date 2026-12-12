package dev.quickening.api.world.behavior;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.core.EcoId;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Teletransportarse, para mods de monstruos (el enderman, el shulker...). Usa el teletransporte de
 * Minecraft (busca suelo firme bajo el punto y no cae en el agua si el mob no quiere); el enderman con
 * el suyo propio, con sus particulas y su sonido.
 */
public final class Teleport {
    private Teleport() {}

    /** Intentos al buscar un sitio. */
    private static final int TRIES = 16;

    /** Saltar a un punto (o al suelo bajo el). Devuelve true si ha ido. */
    public static boolean to(Mob mob, double x, double y, double z) {
        if (mob.isPassenger()) return false;
        if (mob instanceof Enderman enderman) return enderman.teleport(x, y, z);
        Vec3 from = mob.position();
        if (!mob.randomTeleport(x, y, z, true, state -> false)) return false;
        mob.level().gameEvent(GameEvent.TELEPORT, from, GameEvent.Context.of(mob));
        if (!mob.isSilent()) mob.playSound(SoundEvents.ENDERMAN_TELEPORT, 1f, 1f);
        Movement.stop(mob);
        return true;
    }

    /** Aparecer cerca de {@code target}, a entre {@code min} y {@code max} bloques de el. */
    public static boolean near(Mob mob, Entity target, double min, double max) {
        var random = mob.getRandom();
        for (int i = 0; i < TRIES; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double dist = Mth.lerp(random.nextDouble(), min, max);
            double x = target.getX() + Math.cos(angle) * dist;
            double z = target.getZ() + Math.sin(angle) * dist;
            double y = target.getY() + random.nextInt(5) - 2;
            if (to(mob, x, y, z)) return true;
        }
        return false;
    }

    /** Alejarse de un punto unos {@code distance} bloques (con algo de azar). */
    public static boolean away(Mob mob, Vec3 from, double distance) {
        var random = mob.getRandom();
        Vec3 dir = mob.position().subtract(from);
        dir = dir.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : new Vec3(dir.x, 0, dir.z).normalize();
        for (int i = 0; i < TRIES; i++) {
            double spread = (random.nextDouble() - 0.5) * Math.PI * 0.8;
            double cos = Math.cos(spread), sin = Math.sin(spread);
            double dx = dir.x * cos - dir.z * sin, dz = dir.x * sin + dir.z * cos;
            double d = distance * (0.7 + random.nextDouble() * 0.6);
            if (to(mob, mob.getX() + dx * d, mob.getY() + random.nextInt(9) - 4, mob.getZ() + dz * d)) return true;
        }
        return false;
    }

    /** A un sitio al azar a unos {@code radius} bloques. */
    public static boolean random(Mob mob, double radius) {
        var random = mob.getRandom();
        for (int i = 0; i < TRIES; i++) {
            if (to(mob, mob.getX() + (random.nextDouble() - 0.5) * 2 * radius, mob.getY() + random.nextInt(17) - 8,
                    mob.getZ() + (random.nextDouble() - 0.5) * 2 * radius)) return true;
        }
        return false;
    }

    /**
     * Cuando acortar camino: si el objetivo esta lejos, no lo alcanza andando o no se le ve (sin efectos:
     * se prueba aparte).
     */
    public static boolean shouldBlink(double distance, float minDistance, boolean pathStuck, boolean sees) {
        return distance > minDistance || (pathStuck && distance > 4) || (!sees && distance > 6);
    }

    /**
     * Otro comportamiento que, si el objetivo esta lejos o no hay camino, se teletransporta a su lado
     * antes de seguir (el enderman acercandose).
     *
     * @param inner       lo que hace (normalmente cuerpo a cuerpo)
     * @param kind        a quien busca
     * @param minDistance mas lejos que esto, salta
     * @param cooldown    ticks entre saltos
     */
    public record Blink(ActionBehavior inner, EcoId kind, float minDistance, int cooldown) implements ActionBehavior {
        private static final Map<Mob, Long> NEXT = new WeakHashMap<>();

        @Override
        public void start(Mob mob, EcoBrain brain) {
            inner.start(mob, brain);
        }

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            LivingEntity target = Combat.pickTarget(mob, brain, now, kind, Combat.Preference.NONE, Combat.LOST_SECONDS);
            if (target != null && now >= NEXT.getOrDefault(mob, 0L)) {
                double dist = mob.distanceTo(target);
                boolean stuck = !Movement.steered(mob) && Movement.isDone(mob) && dist > 3;
                if (shouldBlink(dist, minDistance, stuck, mob.getSensing().hasLineOfSight(target))) {
                    NEXT.put(mob, now + cooldown);
                    if (near(mob, target, 2.5, 5)) return Status.RUNNING;
                }
            }
            return inner.tick(mob, brain, now, seconds);
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            inner.stop(mob, brain);
        }
    }
}
