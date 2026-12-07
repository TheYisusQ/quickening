package dev.quickening.wildlife.client;

import dev.quickening.wildlife.QuickeningWildlifeMod;
import dev.quickening.wildlife.client.anim.AnimProfile;
import dev.quickening.wildlife.client.anim.CowAnimatable;
import dev.quickening.wildlife.client.anim.CowGeoRenderer;
import dev.quickening.wildlife.client.anim.CowTextures;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.entity.EntityTypes;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Parte de cliente de Wildlife: animaciones (GeckoLib + capa procedural). */
@Mod(value = QuickeningWildlifeMod.MOD_ID, dist = Dist.CLIENT)
public final class WildlifeClient {
    private static final Identifier COW_PROFILE = id("quickening/animation/cow.json");
    private static final Identifier COW_BABY_PROFILE = id("quickening/animation/cow_baby.json");

    public WildlifeClient(IEventBus modBus) {
        modBus.addListener(WildlifeClient::renderers);
        modBus.addListener(WildlifeClient::reloadListeners);
    }

    private static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(EntityTypes.COW, CowGeoRenderer::new);
    }

    private static void reloadListeners(AddClientReloadListenersEvent event) {
        event.addListener(id("cow_textures"), CowTextures.INSTANCE);
        event.addListener(id("animation_profiles"), (ResourceManagerReloadListener) manager -> {
            CowAnimatable.ADULT.setProfile(AnimProfile.load(manager, COW_PROFILE));
            CowAnimatable.BABY.setProfile(AnimProfile.load(manager, COW_BABY_PROFILE));
        });
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(QuickeningWildlifeMod.MOD_ID, path);
    }
}
