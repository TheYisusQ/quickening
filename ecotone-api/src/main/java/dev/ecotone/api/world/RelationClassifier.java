package dev.ecotone.api.world;

import dev.ecotone.api.core.EcoId;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Clasificador hecho de una tabla "tipo de entidad o etiqueta -> tipo de estimulo", como se escribe
 * en el JSON de una especie:
 *
 * <pre>
 * "relations": {
 *   "minecraft:wolf": "ecotone:threat",
 *   "#minecraft:skeletons": "ecotone:threat"
 * }
 * </pre>
 *
 * Lo que no aparece en la tabla se clasifica con {@link EntityClassifier#DEFAULT}.
 */
public final class RelationClassifier implements EntityClassifier {
    private final Map<String, EcoId> raw;
    private final Map<Identifier, EcoId> byType = new HashMap<>();
    private final List<Map.Entry<TagKey<EntityType<?>>, EcoId>> byTag = new ArrayList<>();

    public RelationClassifier(Map<String, EcoId> relations) {
        this.raw = new LinkedHashMap<>(relations);
        for (Map.Entry<String, EcoId> e : relations.entrySet()) {
            String key = e.getKey();
            if (key.startsWith("#")) {
                byTag.add(Map.entry(TagKey.create(Registries.ENTITY_TYPE, Identifier.parse(key.substring(1))), e.getValue()));
            } else {
                byType.put(Identifier.parse(key), e.getValue());
            }
        }
    }

    public Map<String, EcoId> relations() {
        return raw;
    }

    @Override
    public @Nullable EcoId classify(Mob self, Entity other) {
        EcoId kind = byType.get(BuiltInRegistries.ENTITY_TYPE.getKey(other.getType()));
        if (kind != null) return kind;
        for (Map.Entry<TagKey<EntityType<?>>, EcoId> e : byTag) {
            if (other.getType().builtInRegistryHolder().is(e.getKey())) return e.getValue();
        }
        return DEFAULT.classify(self, other);
    }
}
