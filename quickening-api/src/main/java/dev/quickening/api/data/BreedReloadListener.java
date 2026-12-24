package dev.quickening.api.data;

import dev.quickening.api.QuickeningApiMod;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.genetics.Breed;
import dev.quickening.api.world.Breeds;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Carga las razas de los datapacks al arrancar el mundo y con {@code /reload}. */
public final class BreedReloadListener extends SimpleJsonResourceReloadListener<BreedFile> {
    public static final Identifier ID = Identifier.fromNamespaceAndPath(QuickeningApiMod.MOD_ID, "breed");

    public BreedReloadListener() {
        super(BreedFile.CODEC, FileToIdConverter.json("quickening/breed"));
    }

    @Override
    protected void apply(Map<Identifier, BreedFile> files, ResourceManager manager, ProfilerFiller profiler) {
        List<Breed> breeds = new ArrayList<>();
        files.forEach((file, breed) -> {
            try {
                breeds.add(breed.toBreed(EcoId.of(file.getNamespace(), file.getPath())));
            } catch (RuntimeException e) {
                QuickeningApiMod.LOGGER.error("Raza no valida en {}: {}", file, e.getMessage());
            }
        });
        Breeds.replaceAll(breeds);
        QuickeningApiMod.LOGGER.info("Quickening: {} breeds loaded from datapacks", breeds.size());
    }

    public static void register(AddServerReloadListenersEvent event) {
        event.addListener(ID, new BreedReloadListener());
    }
}
