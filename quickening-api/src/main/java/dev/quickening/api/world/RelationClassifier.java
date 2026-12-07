package dev.quickening.api.world;

import dev.quickening.api.core.EcoId;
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
 *   "minecraft:wolf": "quickening:threat",
 *   "#minecraft:skeletons": "quickening:threat"
 * }
 * </pre>
 *
 * Lo que no aparece en la tabla se clasifica con {@link EntityClassifier#DEFAULT} (los suyos, los
 * monstruos como amenaza, los jugadores). Con {@code "default_relations": false} solo reconoce a los
 * suyos y lo que dice la tabla: una especie sin instinto de peligro, que solo aprende a temer lo que
 * la golpea.
 */
public final class RelationClassifier implements EntityClassifier {
    private final Map<String, EcoId> raw;
    private final boolean useDefaults;
    private final Map<Identifier, EcoId> byType = new HashMap<>();
    private final List<Map.Entry<TagKey<EntityType<?>>, EcoId>> byTag = new ArrayList<>();

    public RelationClassifier(Map<String, EcoId> relations) {
        this(relations, true);
    }

    public RelationClassifier(Map<String, EcoId> relations, boolean useDefaults) {
        this.raw = new LinkedHashMap<>(relations);
        this.useDefaults = useDefaults;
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

    public boolean usesDefaults() {
        return useDefaults;
    }

    @Override
    public @Nullable EcoId classify(Mob self, Entity other) {
        // Nadie caza ni teme a un jugador en creativo o espectador.
        if (other instanceof net.minecraft.world.entity.player.Player p && (p.isCreative() || p.isSpectator())) return null;
        EcoId kind = byType.get(BuiltInRegistries.ENTITY_TYPE.getKey(other.getType()));
        if (kind != null) return kind;
        for (Map.Entry<TagKey<EntityType<?>>, EcoId> e : byTag) {
            if (other.getType().builtInRegistryHolder().is(e.getKey())) return e.getValue();
        }
        if (useDefaults) return DEFAULT.classify(self, other);
        return other.getType() == self.getType() ? dev.quickening.api.perception.StimulusKinds.KIN : null;
    }
}
