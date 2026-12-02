package dev.ecotone.wildlife;

import com.mojang.logging.LogUtils;
import dev.ecotone.api.world.behavior.Behaviors;
import dev.ecotone.wildlife.behavior.Graze;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/**
 * Ecotone: Wildlife. Aplica el motor Ecotone API a las criaturas de Minecraft.
 * Especies: oveja, vaca, conejo, lobo y zorro.
 */
@Mod(EcotoneWildlifeMod.MOD_ID)
public final class EcotoneWildlifeMod {
    public static final String MOD_ID = "ecotone_wildlife";
    public static final Logger LOGGER = LogUtils.getLogger();

    public EcotoneWildlifeMod(IEventBus modBus, ModContainer container) {
        Behaviors.register(Graze.ID, new Graze(true));
        Behaviors.register(Graze.NIBBLE_ID, new Graze(false));
        NeoForge.EVENT_BUS.addListener(NoTaming::onTame);
        // Las especies (oveja, lobo...) estan en data/ecotone_wildlife/ecotone/species/*.json
        LOGGER.info("Ecotone: Wildlife cargado");
    }
}
