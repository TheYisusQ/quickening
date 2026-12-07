package dev.quickening.api;

import com.mojang.logging.LogUtils;
import dev.quickening.api.world.QuickeningWorld;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent;
import org.slf4j.Logger;

/**
 * Punto de entrada de Quickening API dentro de NeoForge.
 *
 * <p>Registra la configuracion, engancha el motor al juego ({@link QuickeningWorld}) y congela los
 * registros al terminar la carga.
 */
@Mod(QuickeningApiMod.MOD_ID)
public final class QuickeningApiMod {
    public static final String MOD_ID = "quickening_api";
    public static final Logger LOGGER = LogUtils.getLogger();

    public QuickeningApiMod(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SYNCED, QuickeningConfig.SPEC);
        QuickeningWorld.init(modBus);
        modBus.addListener(this::onLoadComplete);
    }

    private void onLoadComplete(FMLLoadCompleteEvent event) {
        QuickeningRegistries.freezeAll();
        LOGGER.info("Quickening API listo: {} necesidades registradas", QuickeningRegistries.NEEDS.size());
    }
}
