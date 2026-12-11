package dev.quickening.wildlife.client;

import dev.quickening.wildlife.QuickeningWildlifeMod;
import dev.quickening.wildlife.client.anim.AnimProfile;
import dev.quickening.wildlife.client.anim.CowGeoRenderer;
import dev.quickening.wildlife.client.anim.MooshroomGeoRenderer;
import dev.quickening.wildlife.client.anim.CreatureAnimatable;
import dev.quickening.wildlife.client.anim.CreatureTextures;
import dev.quickening.wildlife.client.anim.PigGeoRenderer;
import dev.quickening.wildlife.client.anim.SheepGeoRenderer;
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
    /** Modelos animados; cada uno con su perfil en quickening/animation/<modelo>.json. */
    private static final String[] MODELS = {"cow", "cow_baby", "sheep", "sheep_baby", "pig", "pig_baby"};

    public WildlifeClient(IEventBus modBus) {
        modBus.addListener(WildlifeClient::renderers);
        modBus.addListener(WildlifeClient::reloadListeners);
    }

    private static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(EntityTypes.COW, CowGeoRenderer::new);
        event.registerEntityRenderer(EntityTypes.SHEEP, SheepGeoRenderer::new);
        event.registerEntityRenderer(EntityTypes.PIG, PigGeoRenderer::new);
        event.registerEntityRenderer(EntityTypes.MOOSHROOM, MooshroomGeoRenderer::new);
    }

    private static void reloadListeners(AddClientReloadListenersEvent event) {
        event.addListener(id("creature_textures"), CreatureTextures.INSTANCE);
        event.addListener(id("animation_profiles"), (ResourceManagerReloadListener) manager -> {
            for (String model : MODELS) {
                CreatureAnimatable.of(model).setProfile(AnimProfile.load(manager, id("quickening/animation/" + model + ".json")));
            }
        });
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(QuickeningWildlifeMod.MOD_ID, path);
    }
}
