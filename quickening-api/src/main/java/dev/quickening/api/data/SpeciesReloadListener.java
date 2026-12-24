package dev.quickening.api.data;

import dev.quickening.api.QuickeningApiMod;
import dev.quickening.api.world.QuickeningSpecies;
import dev.quickening.api.world.SpeciesBinding;
import dev.quickening.api.world.VanillaSwitches;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Carga las especies de los datapacks ({@code data/<espacio>/quickening/species/*.json}) al arrancar
 * el mundo y con {@code /reload}. Una especie de datapack sustituye a la registrada en codigo con
 * el mismo tipo de entidad.
 */
public final class SpeciesReloadListener extends SimpleJsonResourceReloadListener<SpeciesFile> {
    public static final Identifier ID = Identifier.fromNamespaceAndPath(QuickeningApiMod.MOD_ID, "species");

    public SpeciesReloadListener() {
        super(SpeciesFile.CODEC, FileToIdConverter.json("quickening/species"));
    }

    @Override
    protected void apply(Map<Identifier, SpeciesFile> files, ResourceManager manager, ProfilerFiller profiler) {
        List<SpeciesBinding> bindings = new ArrayList<>();
        files.forEach((file, species) -> {
            try {
                bindings.add(species.toBinding());
                var unknown = VanillaSwitches.unknown(species.vanillaOff());
                if (!unknown.isEmpty()) {
                    QuickeningApiMod.LOGGER.warn("{}: unknown ids in vanilla_off, ignored: {}", file, unknown);
                }
            } catch (RuntimeException e) {
                QuickeningApiMod.LOGGER.error("Especie no valida en {}: {}", file, e.getMessage());
            }
        });
        QuickeningSpecies.replaceDataDriven(bindings);
        QuickeningApiMod.LOGGER.info("Quickening: {} species loaded from datapacks", bindings.size());
    }

    public static void register(AddServerReloadListenersEvent event) {
        event.addListener(ID, new SpeciesReloadListener());
    }
}
