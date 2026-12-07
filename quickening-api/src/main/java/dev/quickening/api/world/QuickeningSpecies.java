package dev.quickening.api.world;

import dev.quickening.api.core.EcoId;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Que tipos de entidad controla Quickening y con que perfil.
 *
 * <p>Hay dos fuentes: las especies registradas en codigo por los mods ({@link #register}) y las de
 * los datapacks ({@code data/<espacio>/quickening/species/*.json}). Si las dos definen la misma
 * entidad, gana el datapack, asi cualquiera puede ajustar una especie sin tocar codigo.
 */
public final class QuickeningSpecies {
    private QuickeningSpecies() {}

    private static final Map<EcoId, SpeciesBinding> CODE = new ConcurrentHashMap<>();
    private static volatile Map<EcoId, SpeciesBinding> data = Map.of();
    /** Cache por tipo de entidad para no convertir identificadores en cada tick. */
    private static final Map<EntityType<?>, Optional<SpeciesBinding>> BY_TYPE = new ConcurrentHashMap<>();

    /** Registra o sustituye una especie definida en codigo. */
    public static void register(SpeciesBinding binding) {
        CODE.put(binding.id(), binding);
        BY_TYPE.clear();
        WorldVision.clearCache();
    }

    /** Sustituye todas las especies de datapacks (lo llama la recarga de datos). */
    public static void replaceDataDriven(Collection<SpeciesBinding> bindings) {
        Map<EcoId, SpeciesBinding> m = new HashMap<>();
        for (SpeciesBinding b : bindings) m.put(b.id(), b);
        data = Map.copyOf(m);
        BY_TYPE.clear();
        WorldVision.clearCache();
    }

    public static Optional<SpeciesBinding> get(EcoId id) {
        SpeciesBinding b = data.get(id);
        return Optional.ofNullable(b != null ? b : CODE.get(id));
    }

    public static Optional<SpeciesBinding> get(EntityType<?> type) {
        return BY_TYPE.computeIfAbsent(type, t -> {
            Identifier key = BuiltInRegistries.ENTITY_TYPE.getKey(t);
            return get(EcoId.of(key.getNamespace(), key.getPath()));
        });
    }

    /** Todas las especies activas (datapacks primero). */
    public static Collection<SpeciesBinding> all() {
        Map<EcoId, SpeciesBinding> m = new HashMap<>(CODE);
        m.putAll(data);
        return m.values();
    }
}
