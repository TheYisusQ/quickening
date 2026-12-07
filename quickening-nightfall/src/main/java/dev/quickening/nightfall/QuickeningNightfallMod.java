package dev.quickening.nightfall;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

/**
 * Quickening: Nightfall. Los enemigos de las tres dimensiones y los golems, con el motor Quickening API.
 *
 * <p>De momento es solo la base del mod: no cambia ningun mob. El plan esta en docs/nightfall.md.
 * Las especies iran en data/quickening_nightfall/quickening/species/, como en Wildlife, y los
 * comportamientos propios en el paquete {@code dev.quickening.nightfall.behavior}.
 */
@Mod(QuickeningNightfallMod.MOD_ID)
public final class QuickeningNightfallMod {
    public static final String MOD_ID = "quickening_nightfall";
    public static final Logger LOGGER = LogUtils.getLogger();

    public QuickeningNightfallMod(IEventBus modBus, ModContainer container) {
        LOGGER.info("Quickening: Nightfall cargado (sin mobs todavia)");
    }
}
