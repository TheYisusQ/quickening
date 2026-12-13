package dev.quickening.nightfall.behavior;

import dev.quickening.api.core.EcoId;
import dev.quickening.api.perception.StimulusKinds;
import dev.quickening.api.world.Grudge;
import dev.quickening.api.world.QuickeningWorld;
import dev.quickening.api.world.behavior.Behaviors;
import dev.quickening.api.world.behavior.Combat;
import dev.quickening.api.world.behavior.Teleport;
import dev.quickening.nightfall.QuickeningNightfallMod;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * El enderman: pacifico mientras no le mires a los ojos ni le hagas daño. Entonces te guarda rencor
 * largo (2 minutos aunque te pierda de vista, mucho mas que un no muerto), se teletransporta a tu lado
 * si estas lejos o no te alcanza andando, y si le miras de cerca salta a otro sitio. Recoge y deja
 * bloques por la necesidad de coleccion (respeta {@code mobGriefing}). Caza endermites.
 *
 * <p>Lo de Minecraft que no es IA sigue igual: esquiva los proyectiles teletransportandose, el agua le
 * hace daño y huye de ella, y de dia a cielo abierto se va solo de vez en cuando.
 *
 * <p>El rencor no es una relacion del JSON (el jugador no es presa): es el {@link Grudge} de la API, que
 * mientras dura le recuerda al culpable como presa; el JSON caza a lo que recuerde como presa.
 */
public final class Endermen {
    private Endermen() {}

    public static final EcoId HUNT = EcoId.of(QuickeningNightfallMod.MOD_ID, "enderman_hunt");
    /** Cuanto dura el rencor sin volver a provocarle. */
    public static final long GRUDGE_TICKS = 2400;
    /** A que distancia nota que le miran (como Minecraft). */
    private static final double STARE_RANGE = 64;

    public static void registerAll() {
        Behaviors.register(HUNT, new Teleport.Blink(Combat.Melee.DEFAULT, StimulusKinds.PREY, 16f, 40));
        // El rencor (pegarle, tirarle algo, mirarle a los ojos) es el de la API, sin compartir.
        Grudge.enable(EntityTypes.ENDERMAN, new Grudge.Rule(GRUDGE_TICKS, 0, STARE_RANGE));
    }

    /** Si un jugador le esta mirando a los ojos, con las mismas reglas que Minecraft (calabaza incluida). */
    static boolean staredBy(Enderman enderman, Player player) {
        if (player.isCreative() || player.isSpectator()) return false;
        if (!LivingEntity.PLAYER_NOT_WEARING_DISGUISE_ITEM_FOR_TARGET.test(player, enderman)) return false;
        return enderman.isLookingAtMe(player, 0.025, true, false, enderman.getEyeY())
                && !CommonHooks.shouldSuppressEnderManAnger(enderman, player);
    }

    public static void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Enderman enderman) || !(enderman.level() instanceof ServerLevel level)
                || enderman.tickCount % 5 != 0 || QuickeningWorld.brainOf(enderman).isEmpty()) return;
        long now = level.getGameTime();
        for (Player player : level.players()) {
            if (player.distanceToSqr(enderman) < STARE_RANGE * STARE_RANGE && staredBy(enderman, player)) {
                Grudge.provoke(enderman, player, now);
            }
        }
        LivingEntity target = Grudge.culprit(enderman);
        if (target == null) return;
        // Si le miras de cerca, se va a otro sitio (y vuelve).
        if (target instanceof Player p && enderman.distanceToSqr(p) < 16 && staredBy(enderman, p)
                && enderman.getRandom().nextFloat() < 0.3f) {
            Teleport.away(enderman, p.position(), 10);
        }
    }
}
