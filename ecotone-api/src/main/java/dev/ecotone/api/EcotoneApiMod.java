package dev.ecotone.api;

import com.mojang.logging.LogUtils;
import dev.ecotone.api.world.EcotoneWorld;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent;
import org.slf4j.Logger;

/**
 * Punto de entrada de Ecotone API dentro de NeoForge.
 *
 * <p>Por ahora solo prepara los registros del motor. La conexion con las entidades (adjuntar un
 * cerebro a cada criatura, percepcion en el mundo, datapacks de especies) llega en el siguiente paso.
 */
@Mod(EcotoneApiMod.MOD_ID)
public final class EcotoneApiMod {
    public static final String MOD_ID = "ecotone_api";
    public static final Logger LOGGER = LogUtils.getLogger();

    public EcotoneApiMod(IEventBus modBus, ModContainer container) {
        EcotoneWorld.init(modBus);
        modBus.addListener(this::onLoadComplete);
    }

    private void onLoadComplete(FMLLoadCompleteEvent event) {
        EcotoneRegistries.freezeAll();
        LOGGER.info("Ecotone API listo: {} necesidades registradas", EcotoneRegistries.NEEDS.size());
    }
}
