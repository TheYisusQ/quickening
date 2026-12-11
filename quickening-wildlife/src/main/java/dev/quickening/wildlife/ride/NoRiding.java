package dev.quickening.wildlife.ride;

import dev.quickening.wildlife.WildlifeConfig;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityMountEvent;

/**
 * Sin montura (provisional, hasta el sistema de monta universal): un jugador no puede subirse a los
 * animales de {@link WildlifeConfig#noRidingList}. Se corta al subirse (en cliente y servidor), asi
 * que vale para cualquier via (clic derecho, silla, animal ya domesticado, ordenes) y no toca nada
 * mas: comida, cofres, alfombras, sillas y correa siguen como en Minecraft. Bajarse siempre se puede.
 */
public final class NoRiding {
    private NoRiding() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(NoRiding::onMount);
    }

    /** Si un jugador no puede montar este animal ahora. */
    public static boolean blocked(Entity mount) {
        if (!WildlifeConfig.SPEC.isLoaded() || !WildlifeConfig.INSTANCE.noRiding.get()) return false;
        return WildlifeConfig.INSTANCE.noRidingList.get().contains(BuiltInRegistries.ENTITY_TYPE.getKey(mount.getType()).toString());
    }

    private static void onMount(EntityMountEvent event) {
        if (event.isMounting() && event.getEntityMounting() instanceof Player && blocked(event.getEntityBeingMounted())) {
            event.setCanceled(true);
        }
    }
}
