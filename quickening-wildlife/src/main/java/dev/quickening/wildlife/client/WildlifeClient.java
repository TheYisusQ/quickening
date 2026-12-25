package dev.quickening.wildlife.client;

import dev.quickening.wildlife.QuickeningWildlifeMod;
import dev.quickening.wildlife.client.anim.AnimProfile;
import dev.quickening.wildlife.client.anim.CowGeoRenderer;
import dev.quickening.wildlife.client.anim.CamelGeoRenderer;
import dev.quickening.wildlife.client.anim.ChestedHorseGeoRenderer;
import dev.quickening.wildlife.client.anim.GoatGeoRenderer;
import dev.quickening.wildlife.client.anim.HorseGeoRenderer;
import dev.quickening.wildlife.client.anim.LlamaGeoRenderer;
import dev.quickening.wildlife.client.anim.MooshroomGeoRenderer;
import dev.quickening.wildlife.client.anim.CowTails;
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
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Parte de cliente de Wildlife: animaciones (GeckoLib + capa procedural). */
@Mod(value = QuickeningWildlifeMod.MOD_ID, dist = Dist.CLIENT)
public final class WildlifeClient {
    /** Modelos animados; cada uno con su perfil en quickening/animation/<modelo>.json. */
    private static final String[] MODELS = {"cow", "sheep", "sheep_baby", "pig", "pig_baby", "goat", "goat_baby",
            "horse", "horse_baby", "donkey", "donkey_baby", "mule", "mule_baby", "llama", "llama_baby", "camel", "camel_baby"};

    public WildlifeClient(IEventBus modBus, net.neoforged.fml.ModContainer container) {
        container.registerExtensionPoint(net.neoforged.neoforge.client.gui.IConfigScreenFactory.class,
                net.neoforged.neoforge.client.gui.ConfigurationScreen::new);
        modBus.addListener(WildlifeClient::renderers);
        modBus.addListener(WildlifeClient::reloadListeners);
        dev.quickening.wildlife.client.anim.Vocal.init();
        NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Post event) -> CowTails.flush());
    }

    private static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(EntityTypes.COW, CowGeoRenderer::new);
        event.registerEntityRenderer(EntityTypes.SHEEP, SheepGeoRenderer::new);
        event.registerEntityRenderer(EntityTypes.PIG, PigGeoRenderer::new);
        event.registerEntityRenderer(EntityTypes.MOOSHROOM, MooshroomGeoRenderer::new);
        event.registerEntityRenderer(EntityTypes.GOAT, GoatGeoRenderer::new);
        event.registerEntityRenderer(EntityTypes.HORSE, HorseGeoRenderer::new);
        event.registerEntityRenderer(EntityTypes.DONKEY, ChestedHorseGeoRenderer::donkey);
        event.registerEntityRenderer(EntityTypes.MULE, ChestedHorseGeoRenderer::mule);
        event.registerEntityRenderer(EntityTypes.LLAMA, LlamaGeoRenderer::new);
        event.registerEntityRenderer(EntityTypes.TRADER_LLAMA, LlamaGeoRenderer::new);
        event.registerEntityRenderer(EntityTypes.CAMEL, CamelGeoRenderer::new);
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
