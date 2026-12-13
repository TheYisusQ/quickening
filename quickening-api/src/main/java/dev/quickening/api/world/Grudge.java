package dev.quickening.api.world;

import dev.quickening.api.perception.Sense;
import dev.quickening.api.perception.Stimulus;
import dev.quickening.api.perception.StimulusKinds;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Rencor: el recuerdo de un individuo concreto que le ha provocado, con duracion propia por especie y,
 * si la especie lo pide, repartido a los suyos de alrededor (el piglin zombificado: si pegas a uno, se
 * enfadan todos los cercanos).
 *
 * <p>Mientras dura, el culpable se recuerda como presa ({@code quickening:prey}) aunque no se le vea, y
 * el JSON de la especie caza a lo que recuerde como presa: no hace falta que el culpable sea presa en
 * sus relaciones. Se guarda con el mob (sobrevive a salir y volver). Los mobs neutrales de Minecraft
 * ({@link NeutralMob}) tambien se enfadan a su manera (sonido, velocidad de enfado).
 *
 * <p>Cada mod activa el rencor para sus tipos con {@link #enable}. Quien hace daño (o tira un
 * proyectil que le da) provoca el rencor solo; otras provocaciones (mirar a los ojos al enderman) las
 * llama el mod con {@link #provoke}.
 */
public final class Grudge {
    private Grudge() {}

    /**
     * Como guarda rencor una especie.
     *
     * @param ticks       cuanto dura sin volver a provocarle
     * @param shareRadius a que distancia se lo cuenta a los suyos (0 = a nadie)
     * @param reach       mas lejos que esto del culpable, deja de recordarle donde esta (sigue enfadado)
     * @param provokable  si pegarle a el o tirarle un proyectil le enfada (false: solo le enfada lo que
     *                    pida su mod, como el golem de nieve con {@link Guard}, que no se revuelve)
     */
    public record Rule(long ticks, double shareRadius, double reach, boolean provokable) {
        public Rule(long ticks, double shareRadius, double reach) {
            this(ticks, shareRadius, reach, true);
        }
    }

    public static final String UNTIL = "quickening:grudge_until";
    public static final String TARGET = "quickening:grudge_target";

    private static final Map<EntityType<?>, Rule> RULES = new ConcurrentHashMap<>();

    /** Que los mobs de este tipo guarden rencor con esta regla. */
    public static void enable(EntityType<?> type, Rule rule) {
        RULES.put(type, rule);
    }

    public static @Nullable Rule rule(Entity entity) {
        return RULES.isEmpty() ? null : RULES.get(entity.getType());
    }

    public static @Nullable Rule rule(EntityType<?> type) {
        return RULES.get(type);
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(Grudge::onDamage);
        NeoForge.EVENT_BUS.addListener(Grudge::onProjectile);
        NeoForge.EVENT_BUS.addListener(Grudge::onTick);
    }

    /** Si el rencor sigue vivo (sin efectos: se prueba aparte). */
    public static boolean active(long until, long now) {
        return until != 0L && now <= until;
    }

    /** Si se lo cuenta a otro de los suyos (sin efectos: se prueba aparte). */
    public static boolean sharesWith(double distance, double shareRadius, boolean otherAlreadyAngry) {
        return shareRadius > 0 && distance <= shareRadius && !otherAlreadyAngry;
    }

    /** Le provoca {@code culprit}: rencor para el y, segun su regla, para los suyos de alrededor. */
    public static void provoke(Mob mob, LivingEntity culprit, long now) {
        Rule rule = rule(mob);
        if (rule == null || !hold(mob, culprit, now, rule.ticks())) return;
        if (rule.shareRadius() <= 0 || !(mob.level() instanceof ServerLevel level)) return;
        double r = rule.shareRadius();
        for (Mob other : level.getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(r, 10, r),
                o -> o != mob && o.getType() == mob.getType() && o.isAlive())) {
            if (sharesWith(other.distanceTo(mob), r, culprit.getUUID().equals(target(other)))) {
                hold(other, culprit, now, rule.ticks());
            }
        }
    }

    /** Le guarda rencor a {@code culprit} durante {@code ticks} (o se lo renueva). Sin compartir. */
    public static boolean hold(Mob mob, LivingEntity culprit, long now, long ticks) {
        if (culprit == mob || !culprit.isAlive() || QuickeningWorld.brainOf(mob).isEmpty()) return false;
        if (culprit instanceof Player p && (p.isCreative() || p.isSpectator())) return false;
        if (culprit.getType() == mob.getType() || !mob.canAttack(culprit)) return false;
        var data = mob.getPersistentData();
        data.putLong(UNTIL, now + ticks);
        data.putString(TARGET, culprit.getUUID().toString());
        if (mob instanceof NeutralMob neutral) {
            neutral.setPersistentAngerTarget(EntityReference.of(culprit));
            neutral.startPersistentAngerTimer();
        }
        remind(mob, culprit, now);
        CreatureState state = mob.getData(QuickeningAttachments.CREATURE);
        state.markUrgent();
        return true;
    }

    /** Olvida el rencor. */
    public static void forget(Mob mob) {
        mob.getPersistentData().remove(UNTIL);
        mob.getPersistentData().remove(TARGET);
    }

    /** A quien le guarda rencor ahora (su UUID), o null. */
    public static @Nullable UUID target(Mob mob) {
        String s = mob.getPersistentData().getStringOr(TARGET, "");
        if (s.isEmpty()) return null;
        try {
            return UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** El culpable, si sigue vivo, cargado y el rencor no ha caducado. */
    public static @Nullable LivingEntity culprit(Mob mob) {
        if (!(mob.level() instanceof ServerLevel level)) return null;
        if (!active(mob.getPersistentData().getLongOr(UNTIL, 0L), level.getGameTime())) return null;
        UUID id = target(mob);
        return id != null && level.getEntity(id) instanceof LivingEntity l && l.isAlive() ? l : null;
    }

    private static void remind(Mob mob, LivingEntity culprit, long now) {
        QuickeningWorld.brainOf(mob).ifPresent(brain -> brain.perceive(new Stimulus(StimulusKinds.PREY, culprit.getId(),
                Sense.SIGHT, culprit.getX(), culprit.getY(), culprit.getZ(), 1f, now)));
    }

    static void onTick(EntityTickEvent.Post event) {
        if (RULES.isEmpty() || !(event.getEntity() instanceof Mob mob) || mob.tickCount % 20 != 0
                || !(mob.level() instanceof ServerLevel level)) return;
        Rule rule = rule(mob);
        if (rule == null) return;
        long until = mob.getPersistentData().getLongOr(UNTIL, 0L);
        if (until == 0L) return;
        long now = level.getGameTime();
        LivingEntity culprit = culprit(mob);
        if (!active(until, now) || culprit == null) {
            forget(mob);
            return;
        }
        // Mientras le dure sabe donde esta (como el rencor de Minecraft, que no se pierde por no verlo).
        if (culprit.distanceToSqr(mob) <= rule.reach() * rule.reach()) remind(mob, culprit, now);
    }

    static void onDamage(LivingDamageEvent.Post event) {
        if (!RULES.isEmpty() && event.getEntity() instanceof Mob mob && rule(mob) != null && rule(mob).provokable()
                && mob.level() instanceof ServerLevel level && event.getSource().getEntity() instanceof LivingEntity attacker) {
            provoke(mob, attacker, level.getGameTime());
        }
    }

    /** Los proyectiles que esquiva (el enderman) tambien cuentan: quien los tira se gana su rencor. */
    static void onProjectile(ProjectileImpactEvent event) {
        if (!RULES.isEmpty() && event.getRayTraceResult() instanceof EntityHitResult hit && hit.getEntity() instanceof Mob mob
                && rule(mob) != null && rule(mob).provokable() && mob.level() instanceof ServerLevel level
                && event.getProjectile() instanceof Projectile p && p.getOwner() instanceof LivingEntity owner) {
            provoke(mob, owner, level.getGameTime());
        }
    }
}
