package dev.quickening.nightfall.behavior;

import dev.quickening.api.core.EcoId;
import dev.quickening.api.perception.Sense;
import dev.quickening.api.perception.Stimulus;
import dev.quickening.api.perception.StimulusKinds;
import dev.quickening.api.world.QuickeningWorld;
import dev.quickening.api.world.behavior.Behaviors;
import dev.quickening.api.world.behavior.Combat;
import dev.quickening.api.world.behavior.Teleport;
import dev.quickening.nightfall.QuickeningNightfallMod;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.UUID;

/**
 * El enderman: pacifico mientras no le mires a los ojos ni le hagas daño. Entonces te guarda rencor
 * largo (2 minutos aunque te pierda de vista, mucho mas que un no muerto), se teletransporta a tu lado
 * si estas lejos o no te alcanza andando, y si le miras de cerca salta a otro sitio. Recoge y deja
 * bloques por la necesidad de coleccion (respeta {@code mobGriefing}). Caza endermites.
 *
 * <p>Lo de Minecraft que no es IA sigue igual: esquiva los proyectiles teletransportandose, el agua le
 * hace daño y huye de ella, y de dia a cielo abierto se va solo de vez en cuando.
 *
 * <p>El rencor no es una relacion del JSON (el jugador no es presa): mientras dura, este codigo le
 * recuerda al jugador como presa y el JSON caza a lo que recuerde como presa.
 */
public final class Endermen {
    private Endermen() {}

    public static final EcoId HUNT = EcoId.of(QuickeningNightfallMod.MOD_ID, "enderman_hunt");
    public static final String GRUDGE_UNTIL = QuickeningNightfallMod.MOD_ID + ":grudge_until";
    public static final String GRUDGE_TARGET = QuickeningNightfallMod.MOD_ID + ":grudge_target";
    /** Cuanto dura el rencor sin volver a provocarle. */
    public static final long GRUDGE_TICKS = 2400;
    /** A que distancia nota que le miran (como Minecraft). */
    private static final double STARE_RANGE = 64;

    public static void registerAll() {
        Behaviors.register(HUNT, new Teleport.Blink(Combat.Melee.DEFAULT, StimulusKinds.PREY, 16f, 40));
    }

    /** Si un jugador le esta mirando a los ojos, con las mismas reglas que Minecraft (calabaza incluida). */
    static boolean staredBy(Enderman enderman, Player player) {
        if (player.isCreative() || player.isSpectator()) return false;
        if (!LivingEntity.PLAYER_NOT_WEARING_DISGUISE_ITEM_FOR_TARGET.test(player, enderman)) return false;
        return enderman.isLookingAtMe(player, 0.025, true, false, enderman.getEyeY())
                && !CommonHooks.shouldSuppressEnderManAnger(enderman, player);
    }

    /** Le guarda rencor a {@code target} (o se lo renueva). */
    static void anger(Enderman enderman, LivingEntity target, long now) {
        if (QuickeningWorld.brainOf(enderman).isEmpty() || target == enderman) return;
        if (target instanceof Player p && (p.isCreative() || p.isSpectator())) return;
        var data = enderman.getPersistentData();
        data.putLong(GRUDGE_UNTIL, now + GRUDGE_TICKS);
        data.putString(GRUDGE_TARGET, target.getUUID().toString());
        remind(enderman, target, now);
    }

    private static void remind(Enderman enderman, LivingEntity target, long now) {
        QuickeningWorld.brainOf(enderman).ifPresent(brain -> brain.perceive(new Stimulus(StimulusKinds.PREY, target.getId(),
                Sense.SIGHT, target.getX(), target.getY(), target.getZ(), 1f, now)));
    }

    public static void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Enderman enderman) || !(enderman.level() instanceof ServerLevel level)
                || enderman.tickCount % 5 != 0 || QuickeningWorld.brainOf(enderman).isEmpty()) return;
        long now = level.getGameTime();
        for (Player player : level.players()) {
            if (player.distanceToSqr(enderman) < STARE_RANGE * STARE_RANGE && staredBy(enderman, player)) anger(enderman, player, now);
        }
        var data = enderman.getPersistentData();
        long until = data.getLongOr(GRUDGE_UNTIL, 0L);
        if (until == 0L) return;
        LivingEntity target = grudgeTarget(level, data.getStringOr(GRUDGE_TARGET, ""));
        if (now > until || target == null || !target.isAlive()) {
            data.remove(GRUDGE_UNTIL);
            data.remove(GRUDGE_TARGET);
            return;
        }
        if (target.distanceToSqr(enderman) > STARE_RANGE * STARE_RANGE) return;
        // Mientras le dure el rencor sabe donde esta (como el de Minecraft, que no lo pierde por no verlo).
        if (enderman.tickCount % 20 == 0) remind(enderman, target, now);
        // Si le miras de cerca, se va a otro sitio (y vuelve).
        if (target instanceof Player p && enderman.distanceToSqr(p) < 16 && staredBy(enderman, p)
                && enderman.getRandom().nextFloat() < 0.3f) {
            Teleport.away(enderman, p.position(), 10);
        }
    }

    private static @org.jspecify.annotations.Nullable LivingEntity grudgeTarget(ServerLevel level, String uuid) {
        if (uuid.isEmpty()) return null;
        try {
            Entity e = level.getEntity(UUID.fromString(uuid));
            return e instanceof LivingEntity l ? l : null;
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    /** Quien le hace daño se gana su rencor. */
    public static void onDamage(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof Enderman enderman && enderman.level() instanceof ServerLevel level
                && event.getSource().getEntity() instanceof LivingEntity attacker) {
            anger(enderman, attacker, level.getGameTime());
        }
    }

    /** Los proyectiles no le hacen daño (los esquiva), pero quien los tira tambien se gana su rencor. */
    public static void onProjectile(ProjectileImpactEvent event) {
        if (event.getRayTraceResult() instanceof EntityHitResult hit && hit.getEntity() instanceof Enderman enderman
                && enderman.level() instanceof ServerLevel level
                && event.getProjectile().getOwner() instanceof LivingEntity owner) {
            anger(enderman, owner, level.getGameTime());
        }
    }
}
