package dev.ecotone.nightfall;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

/**
 * Ecotone: Nightfall. Los enemigos de las tres dimensiones y los golems, con el motor Ecotone API.
 *
 * <p>De momento es solo la base del mod: no cambia ningun mob. El plan esta en docs/nightfall.md.
 * Las especies iran en data/ecotone_nightfall/ecotone/species/, como en Wildlife, y los
 * comportamientos propios en el paquete {@code dev.ecotone.nightfall.behavior}.
 */
@Mod(EcotoneNightfallMod.MOD_ID)
public final class EcotoneNightfallMod {
    public static final String MOD_ID = "ecotone_nightfall";
    public static final Logger LOGGER = LogUtils.getLogger();

    public EcotoneNightfallMod(IEventBus modBus, ModContainer container) {
        LOGGER.info("Ecotone: Nightfall cargado (sin mobs todavia)");
    }
}
