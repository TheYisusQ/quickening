package dev.ecotone.api.world;

import dev.ecotone.api.core.EcoId;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Que tipos de entidad controla Ecotone y con que perfil. Mas adelante se rellenara tambien desde
 * datapacks; por ahora los mods registran sus especies en codigo.
 */
public final class EcotoneSpecies {
    private EcotoneSpecies() {}

    private static final Map<EcoId, SpeciesBinding> BY_ID = new ConcurrentHashMap<>();
    /** Cache por tipo de entidad para no convertir identificadores en cada tick. */
    private static final Map<EntityType<?>, Optional<SpeciesBinding>> BY_TYPE = new ConcurrentHashMap<>();

    /** Registra o sustituye una especie. El id del perfil es el del tipo de entidad. */
    public static void register(SpeciesBinding binding) {
        BY_ID.put(binding.id(), binding);
        BY_TYPE.clear();
    }

    public static Optional<SpeciesBinding> get(EcoId id) {
        return Optional.ofNullable(BY_ID.get(id));
    }

    public static Optional<SpeciesBinding> get(EntityType<?> type) {
        return BY_TYPE.computeIfAbsent(type, t -> {
            Identifier key = BuiltInRegistries.ENTITY_TYPE.getKey(t);
            return get(EcoId.of(key.getNamespace(), key.getPath()));
        });
    }

    public static Collection<SpeciesBinding> all() {
        return Collections.unmodifiableCollection(BY_ID.values());
    }
}
