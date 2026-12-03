package dev.ecotone.api.world;

import dev.ecotone.api.brain.EcoBrain;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;

import java.util.Optional;

/**
 * Conexion del motor con el juego. Punto de entrada para otros mods que quieran leer el cerebro de
 * una criatura.
 */
public final class EcotoneWorld {
    private EcotoneWorld() {}

    /** Engancha todo a NeoForge. Lo llama {@link dev.ecotone.api.EcotoneApiMod}. */
    public static void init(IEventBus modBus) {
        EcotoneAttachments.register(modBus);
        NeoForge.EVENT_BUS.addListener(CreatureTicker::onEntityTick);
        NeoForge.EVENT_BUS.addListener(CreatureTicker::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener(CreatureTicker::onDeath);
        NeoForge.EVENT_BUS.addListener(EcotoneCommands::register);
        NeoForge.EVENT_BUS.addListener(dev.ecotone.api.data.SpeciesReloadListener::register);
        dev.ecotone.api.world.taming.TamingRules.init();
        dev.ecotone.api.pheromone.PheromoneWorld.init();
        NeoForge.EVENT_BUS.addListener(WorldSenses::onGameEvent);
    }

    /** El cerebro de una entidad, si Ecotone la controla. */
    public static Optional<EcoBrain> brainOf(Entity entity) {
        if (!entity.hasData(EcotoneAttachments.CREATURE)) return Optional.empty();
        return Optional.ofNullable(entity.getData(EcotoneAttachments.CREATURE).brain());
    }
}
