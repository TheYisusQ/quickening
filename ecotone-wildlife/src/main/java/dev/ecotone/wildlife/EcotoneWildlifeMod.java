package dev.ecotone.wildlife;

import com.mojang.logging.LogUtils;
import dev.ecotone.api.world.EcotoneSpecies;
import dev.ecotone.api.world.SpeciesBinding;
import dev.ecotone.api.world.behavior.Behaviors;
import dev.ecotone.wildlife.behavior.Graze;
import dev.ecotone.wildlife.species.SheepSpecies;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

/**
 * Ecotone: Wildlife. Aplica el motor Ecotone API a las criaturas de Minecraft.
 * Por ahora solo la oveja; despues lobo, conejo, vaca y zorro.
 */
@Mod(EcotoneWildlifeMod.MOD_ID)
public final class EcotoneWildlifeMod {
    public static final String MOD_ID = "ecotone_wildlife";
    public static final Logger LOGGER = LogUtils.getLogger();

    public EcotoneWildlifeMod(IEventBus modBus, ModContainer container) {
        Behaviors.register(Graze.ID, new Graze());
        EcotoneSpecies.register(SpeciesBinding.of(SheepSpecies.create()));
        LOGGER.info("Ecotone: Wildlife cargado ({} especies)", EcotoneSpecies.all().size());
    }
}
