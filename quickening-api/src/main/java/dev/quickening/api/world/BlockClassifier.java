package dev.quickening.api.world;

import dev.quickening.api.core.EcoId;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Que bloques le interesan a una especie, como se escribe en su JSON:
 *
 * <pre>
 * "block_relations": {
 *   "minecraft:water": "quickening:water",
 *   "#minecraft:edible_for_sheep": "quickening:food"
 * }
 * </pre>
 */
public final class BlockClassifier {
    public static final BlockClassifier NONE = new BlockClassifier(Map.of());

    private final Map<String, EcoId> raw;
    private final Map<Identifier, EcoId> byBlock = new HashMap<>();
    private final List<Map.Entry<TagKey<Block>, EcoId>> byTag = new ArrayList<>();

    public BlockClassifier(Map<String, EcoId> relations) {
        this.raw = new LinkedHashMap<>(relations);
        for (Map.Entry<String, EcoId> e : relations.entrySet()) {
            String key = e.getKey();
            if (key.startsWith("#")) {
                byTag.add(Map.entry(TagKey.create(Registries.BLOCK, Identifier.parse(key.substring(1))), e.getValue()));
            } else {
                byBlock.put(Identifier.parse(key), e.getValue());
            }
        }
    }

    public boolean isEmpty() {
        return raw.isEmpty();
    }

    public Map<String, EcoId> relations() {
        return raw;
    }

    /** Tipos de estimulo distintos que puede dar. */
    public Set<EcoId> kinds() {
        return Set.copyOf(raw.values());
    }

    public @Nullable EcoId classify(BlockState state) {
        if (state.isAir()) return null;
        EcoId kind = byBlock.get(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
        if (kind != null) return kind;
        for (Map.Entry<TagKey<Block>, EcoId> e : byTag) {
            if (state.is(e.getKey())) return e.getValue();
        }
        return null;
    }
}
