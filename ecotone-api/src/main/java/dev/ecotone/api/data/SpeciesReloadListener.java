package dev.ecotone.api.data;

import dev.ecotone.api.EcotoneApiMod;
import dev.ecotone.api.world.EcotoneSpecies;
import dev.ecotone.api.world.SpeciesBinding;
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
 * Carga las especies de los datapacks ({@code data/<espacio>/ecotone/species/*.json}) al arrancar
 * el mundo y con {@code /reload}. Una especie de datapack sustituye a la registrada en codigo con
 * el mismo tipo de entidad.
 */
public final class SpeciesReloadListener extends SimpleJsonResourceReloadListener<SpeciesFile> {
    public static final Identifier ID = Identifier.fromNamespaceAndPath(EcotoneApiMod.MOD_ID, "species");

    public SpeciesReloadListener() {
        super(SpeciesFile.CODEC, FileToIdConverter.json("ecotone/species"));
    }

    @Override
    protected void apply(Map<Identifier, SpeciesFile> files, ResourceManager manager, ProfilerFiller profiler) {
        List<SpeciesBinding> bindings = new ArrayList<>();
        files.forEach((file, species) -> {
            try {
                bindings.add(species.toBinding());
            } catch (RuntimeException e) {
                EcotoneApiMod.LOGGER.error("Especie no valida en {}: {}", file, e.getMessage());
            }
        });
        EcotoneSpecies.replaceDataDriven(bindings);
        EcotoneApiMod.LOGGER.info("Ecotone: {} especies cargadas de datapacks", bindings.size());
    }

    public static void register(AddServerReloadListenersEvent event) {
        event.addListener(ID, new SpeciesReloadListener());
    }
}
