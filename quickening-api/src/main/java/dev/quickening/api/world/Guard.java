package dev.quickening.api.world;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.world.behavior.ActionBehavior;
import dev.quickening.api.world.behavior.Behaviors;
import dev.quickening.api.world.behavior.Movement;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiPredicate;

/**
 * Proteger una zona o a alguien. Un guardian (el golem de hierro de una aldea, el que alguien ha
 * construido) tiene una zona: un punto y un radio, o una entidad a la que acompaña (su protegido), y
 * entonces la zona va con ella. Si alguien hace daño dentro de la zona a lo que protege (o al
 * protegido, este donde este cerca), el guardian le guarda rencor ({@link Grudge}) y lo caza.
 *
 * <p>Cada mod lo activa por tipo con {@link #enable}. La zona se pone con {@link #setZone} o
 * {@link #setWard}; si no tiene, es donde aparecio. Las acciones {@code quickening:guard_return}
 * (volver a la zona o al lado del protegido) y {@code quickening:patrol} (dar vueltas por la zona) y la
 * entrada {@code {"type": "data", "key": "quickening:guard_far"}} (0 dentro, 1 a un radio de mas)
 * sirven para escribirlo en el JSON.
 */
public final class Guard {
    private Guard() {}

    /**
     * Como protege una especie.
     *
     * @param radius     radio de la zona (alrededor de su punto)
     * @param wardRadius radio cuando acompaña a alguien
     * @param protects   a quien defiende dentro de la zona (ademas del protegido y de si mismo)
     * @param grudgeTicks cuanto dura el rencor contra quien ataca lo que protege
     * @param defendsItself si tambien se revuelve contra quien le pega a el (el golem de hierro si; el de
     *                      nieve, como en Minecraft, no)
     */
    public record Rule(int radius, int wardRadius, BiPredicate<Mob, LivingEntity> protects, long grudgeTicks,
                       boolean defendsItself) {}

    public static final String HOME = "quickening:guard_home";
    public static final String WARD = "quickening:guard_ward";
    public static final String FAR = "quickening:guard_far";
    public static final EcoId RETURN = EcoId.of("guard_return");
    public static final EcoId PATROL = EcoId.of("patrol");

    private static final Map<EntityType<?>, Rule> RULES = new ConcurrentHashMap<>();

    /** Que los mobs de este tipo protejan con esta regla (tambien les activa el rencor si no lo tenian). */
    public static void enable(EntityType<?> type, Rule rule) {
        RULES.put(type, rule);
        if (Grudge.rule(type) == null) {
            Grudge.enable(type, new Grudge.Rule(rule.grudgeTicks(), 0, rule.radius() + 16.0, rule.defendsItself()));
        }
    }

    public static @Nullable Rule rule(Entity entity) {
        return RULES.isEmpty() ? null : RULES.get(entity.getType());
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(Guard::onDamage);
        NeoForge.EVENT_BUS.addListener(Guard::onTick);
        Behaviors.register(RETURN, new Return());
        Behaviors.register(PATROL, new Patrol());
    }

    // ---- Cuentas puras (se prueban aparte) ----

    /** Fuera de la zona, de 0 (dentro) a 1 (a un radio mas de distancia). */
    public static float far(double distance, double radius) {
        if (radius <= 0) return 0f;
        return (float) Math.max(0, Math.min(1, (distance - radius) / radius));
    }

    /** Si algo a esta distancia del centro cuenta como dentro de la zona (con 8 bloques de margen). */
    public static boolean inZone(double distance, double radius) {
        return distance <= radius + 8;
    }

    // ---- Zona ----

    public static void setZone(Mob mob, BlockPos center) {
        mob.getPersistentData().putLong(HOME, center.asLong());
    }

    public static void setWard(Mob mob, @Nullable LivingEntity ward) {
        if (ward == null) mob.getPersistentData().remove(WARD);
        else mob.getPersistentData().putString(WARD, ward.getUUID().toString());
    }

    public static @Nullable UUID wardId(Mob mob) {
        String s = mob.getPersistentData().getStringOr(WARD, "");
        if (s.isEmpty()) return null;
        try {
            return UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Su protegido, si lo tiene y esta en este mundo. */
    public static @Nullable LivingEntity ward(Mob mob) {
        UUID id = wardId(mob);
        if (id == null || !(mob.level() instanceof ServerLevel level)) return null;
        return level.getEntity(id) instanceof LivingEntity l && l.isAlive() ? l : null;
    }

    /** Su punto fijo (donde aparecio si no se le dio otro). */
    public static BlockPos home(Mob mob) {
        var data = mob.getPersistentData();
        if (!data.contains(HOME)) data.putLong(HOME, mob.blockPosition().asLong());
        return BlockPos.of(data.getLongOr(HOME, mob.blockPosition().asLong()));
    }

    /** El centro de la zona: su protegido si esta, si no su punto. */
    public static Vec3 center(Mob mob) {
        LivingEntity ward = ward(mob);
        return ward != null ? ward.position() : Vec3.atBottomCenterOf(home(mob));
    }

    public static int radius(Mob mob) {
        Rule rule = rule(mob);
        if (rule == null) return 16;
        return ward(mob) != null ? rule.wardRadius() : rule.radius();
    }

    static void onTick(EntityTickEvent.Post event) {
        if (RULES.isEmpty() || !(event.getEntity() instanceof Mob mob) || mob.tickCount % 20 != 0
                || !(mob.level() instanceof ServerLevel) || rule(mob) == null || QuickeningWorld.brainOf(mob).isEmpty()) return;
        mob.getPersistentData().putFloat(FAR, far(Math.sqrt(mob.distanceToSqr(center(mob))), radius(mob)));
    }

    static void onDamage(LivingDamageEvent.Post event) {
        if (RULES.isEmpty() || !(event.getSource().getEntity() instanceof LivingEntity attacker)
                || !(event.getEntity().level() instanceof ServerLevel level)) return;
        LivingEntity victim = event.getEntity();
        long now = level.getGameTime();
        AABB box = victim.getBoundingBox().inflate(48);
        for (Mob guard : level.getEntitiesOfClass(Mob.class, box, m -> m != attacker && m.isAlive() && rule(m) != null)) {
            if (guard == victim || !guard.canAttack(attacker)) continue;
            Rule rule = rule(guard);
            boolean isWard = victim.getUUID().equals(wardId(guard));
            boolean inZone = inZone(Math.sqrt(victim.distanceToSqr(center(guard))), radius(guard));
            if (attacker.getUUID().equals(wardId(guard))) continue; // no se vuelve contra su protegido
            if (isWard || (inZone && rule.protects().test(guard, victim))) {
                Grudge.hold(guard, attacker, now, rule.grudgeTicks());
            }
        }
    }

    /** Volver a la zona (o al lado del protegido) hasta estar a la mitad del radio. */
    static final class Return implements ActionBehavior {
        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            Vec3 c = center(mob);
            double r = Math.max(2, radius(mob) / 2.0);
            if (mob.distanceToSqr(c) < r * r) return Status.SUCCESS;
            LivingEntity ward = ward(mob);
            if (ward != null) {
                Movement.follow(mob, ward, 1.0);
            } else if (Movement.isDone(mob) && !Movement.moveTo(mob, c.x, c.y, c.z, 1.0)) {
                return Status.FAILURE;
            }
            return Status.RUNNING;
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            Movement.stop(mob);
        }
    }

    /** Dar vueltas por la zona: puntos al azar dentro de ella, despacio. */
    static final class Patrol implements ActionBehavior {
        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            if (!Movement.isDone(mob)) return Status.RUNNING;
            Vec3 c = center(mob);
            int r = Math.max(4, radius(mob) / 2);
            for (int i = 0; i < 4; i++) {
                Vec3 p = Movement.randomTarget(mob, r);
                if (p != null && p.distanceToSqr(c) <= (double) radius(mob) * radius(mob)) {
                    return Movement.moveTo(mob, p.x, p.y, p.z, 0.6) ? Status.RUNNING : Status.FAILURE;
                }
            }
            return Status.SUCCESS;
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            Movement.stop(mob);
        }
    }
}
