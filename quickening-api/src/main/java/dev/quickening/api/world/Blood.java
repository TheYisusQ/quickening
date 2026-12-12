package dev.quickening.api.world;

import dev.quickening.api.pheromone.PheromoneWorld;
import dev.quickening.api.pheromone.Pheromones;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * El rastro de sangre ({@link Pheromones#BLOOD}): quien recibe una herida deja sangre donde esta y,
 * durante unos segundos, gotas por donde pasa. Los no muertos, los golems y los que no sangran (en
 * creativo o espectador) no dejan nada. Los cazadores la huelen con la entrada
 * {@code {"type": "pheromone", "pheromone": "quickening:blood"}} y la siguen con
 * {@code quickening:follow_scent}.
 */
public final class Blood {
    private Blood() {}

    /** Ticks que sigue goteando tras una herida. */
    private static final int BLEED_TICKS = 200;
    /** Cada cuantos ticks deja una gota mientras sangra. */
    private static final int DRIP_EVERY = 10;

    private static final Map<LivingEntity, Long> BLEEDING = new WeakHashMap<>();

    static void init() {
        NeoForge.EVENT_BUS.addListener(Blood::onDamage);
        NeoForge.EVENT_BUS.addListener(Blood::onTick);
    }

    /** Si este ser deja sangre al herirse. */
    public static boolean bleeds(LivingEntity e) {
        if (e.getType().builtInRegistryHolder().is(EntityTypeTags.UNDEAD)) return false;
        if (e instanceof net.minecraft.world.entity.animal.golem.AbstractGolem) return false;
        return !(e instanceof Player p) || !(p.isCreative() || p.isSpectator());
    }

    private static void onDamage(LivingDamageEvent.Post event) {
        LivingEntity e = event.getEntity();
        if (!(e.level() instanceof ServerLevel server) || event.getInflictedDamage() <= 0f || !bleeds(e)) return;
        PheromoneWorld.deposit(server, e.blockPosition(), Pheromones.BLOOD, Math.min(4f, 1f + event.getInflictedDamage() * 0.5f));
        BLEEDING.put(e, server.getGameTime() + BLEED_TICKS);
    }

    private static void onTick(EntityTickEvent.Post event) {
        if (BLEEDING.isEmpty() || !(event.getEntity() instanceof LivingEntity e)
                || !(e.level() instanceof ServerLevel server)) return;
        Long until = BLEEDING.get(e);
        if (until == null) return;
        long now = server.getGameTime();
        if (now >= until || !e.isAlive()) {
            BLEEDING.remove(e);
            return;
        }
        if ((now + e.getId()) % DRIP_EVERY == 0) {
            PheromoneWorld.deposit(server, e.blockPosition(), Pheromones.BLOOD, 0.6f);
        }
    }
}
