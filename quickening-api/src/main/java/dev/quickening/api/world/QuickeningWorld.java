package dev.quickening.api.world;

import dev.quickening.api.brain.EcoBrain;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;

import java.util.Optional;

/**
 * Conexion del motor con el juego. Punto de entrada para otros mods que quieran leer el cerebro de
 * una criatura.
 */
public final class QuickeningWorld {
    private QuickeningWorld() {}

    /** Engancha todo a NeoForge. Lo llama {@link dev.quickening.api.QuickeningApiMod}. */
    public static void init(IEventBus modBus) {
        QuickeningAttachments.register(modBus);
        NeoForge.EVENT_BUS.addListener(CreatureTicker::onEntityTick);
        NeoForge.EVENT_BUS.addListener(CreatureTicker::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener(CreatureTicker::onDeath);
        NeoForge.EVENT_BUS.addListener(QuickeningCommands::register);
        NeoForge.EVENT_BUS.addListener(dev.quickening.api.data.SpeciesReloadListener::register);
        NeoForge.EVENT_BUS.addListener(dev.quickening.api.data.BreedReloadListener::register);
        NeoForge.EVENT_BUS.addListener(Breeds::onDatapackSync);
        modBus.addListener(Breeds::registerPayloads);
        dev.quickening.api.world.taming.TamingRules.init();
        dev.quickening.api.pheromone.PheromoneWorld.init();
        NeoForge.EVENT_BUS.addListener(WorldSenses::onGameEvent);
        Blood.init();
        Grudge.register();
        Guard.register();
        Individuals.init();
    }

    /** El cerebro de una entidad, si Quickening la controla. */
    public static Optional<EcoBrain> brainOf(Entity entity) {
        if (!entity.hasData(QuickeningAttachments.CREATURE)) return Optional.empty();
        return Optional.ofNullable(entity.getData(QuickeningAttachments.CREATURE).brain());
    }
}
