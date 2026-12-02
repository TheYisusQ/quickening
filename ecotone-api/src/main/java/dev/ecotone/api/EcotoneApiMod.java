package dev.ecotone.api;

import com.mojang.logging.LogUtils;
import dev.ecotone.api.world.EcotoneWorld;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent;
import org.slf4j.Logger;

/**
 * Punto de entrada de Ecotone API dentro de NeoForge.
 *
 * <p>Registra la configuracion, engancha el motor al juego ({@link EcotoneWorld}) y congela los
 * registros al terminar la carga.
 */
@Mod(EcotoneApiMod.MOD_ID)
public final class EcotoneApiMod {
    public static final String MOD_ID = "ecotone_api";
    public static final Logger LOGGER = LogUtils.getLogger();

    public EcotoneApiMod(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SYNCED, EcotoneConfig.SPEC);
        EcotoneWorld.init(modBus);
        modBus.addListener(this::onLoadComplete);
    }

    private void onLoadComplete(FMLLoadCompleteEvent event) {
        EcotoneRegistries.freezeAll();
        LOGGER.info("Ecotone API listo: {} necesidades registradas", EcotoneRegistries.NEEDS.size());
    }
}
