package dev.ecotone.api.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.ecotone.api.core.EcoId;
import dev.ecotone.api.decision.ActionDefinition;
import dev.ecotone.api.path.Locomotion;
import dev.ecotone.api.path.PathCosts;
import dev.ecotone.api.species.PerceptionProfile;
import dev.ecotone.api.species.SocialMode;
import dev.ecotone.api.species.SpeciesProfile;
import dev.ecotone.api.world.BlockClassifier;
import dev.ecotone.api.world.RelationClassifier;
import dev.ecotone.api.world.SpeciesBinding;

import java.util.List;
import java.util.Map;

/**
 * Una especie tal como se escribe en un datapack, en
 * {@code data/<espacio>/ecotone/species/<nombre>.json}. Ejemplo minimo:
 *
 * <pre>
 * {
 *   "entity": "minecraft:sheep",
 *   "social": "herd",
 *   "actions": [ {"id": "ecotone:idle", "weight": 0.15} ]
 * }
 * </pre>
 *
 * Ver los JSON de Ecotone: Wildlife para ejemplos completos.
 */
public record SpeciesFile(EcoId entity, SocialMode social, PerceptionProfile perception,
                          Map<EcoId, Float> needRates, float personalitySpread,
                          Map<String, EcoId> relations, boolean defaultRelations, Map<String, EcoId> blockRelations,
                          List<ActionDefinition> actions, List<String> senses,
                          Locomotion locomotion, PathCosts pathCosts, dev.ecotone.api.species.Vision vision) {

    public static final Codec<SpeciesFile> CODEC = RecordCodecBuilder.create(i -> i.group(
            EcoCodecs.ID.fieldOf("entity").forGetter(SpeciesFile::entity),
            EcoCodecs.SOCIAL.optionalFieldOf("social", SocialMode.SOLITARY).forGetter(SpeciesFile::social),
            EcoCodecs.PERCEPTION.optionalFieldOf("perception", PerceptionProfile.DEFAULT).forGetter(SpeciesFile::perception),
            Codec.unboundedMap(EcoCodecs.ID, Codec.FLOAT).optionalFieldOf("need_rates", Map.of()).forGetter(SpeciesFile::needRates),
            Codec.FLOAT.optionalFieldOf("personality_spread", 0.12f).forGetter(SpeciesFile::personalitySpread),
            Codec.unboundedMap(Codec.STRING, EcoCodecs.ID).optionalFieldOf("relations", Map.of()).forGetter(SpeciesFile::relations),
            Codec.BOOL.optionalFieldOf("default_relations", true).forGetter(SpeciesFile::defaultRelations),
            Codec.unboundedMap(Codec.STRING, EcoCodecs.ID).optionalFieldOf("block_relations", Map.of()).forGetter(SpeciesFile::blockRelations),
            EcoCodecs.ACTION.listOf().fieldOf("actions").forGetter(SpeciesFile::actions),
            Codec.STRING.listOf().optionalFieldOf("senses", List.of()).forGetter(SpeciesFile::senses),
            EcoCodecs.LOCOMOTION.optionalFieldOf("locomotion", Locomotion.UNSET).forGetter(SpeciesFile::locomotion),
            EcoCodecs.PATH_COSTS.optionalFieldOf("path_costs", PathCosts.NONE).forGetter(SpeciesFile::pathCosts),
            EcoCodecs.VISION.optionalFieldOf("vision", dev.ecotone.api.species.Vision.UNSET).forGetter(SpeciesFile::vision)
    ).apply(i, SpeciesFile::new));

    public SpeciesBinding toBinding() {
        SpeciesProfile.Builder b = SpeciesProfile.builder(entity)
                .social(social)
                .perception(perception)
                .personalitySpread(personalitySpread);
        needRates.forEach(b::needRate);
        actions.forEach(b::action);
        return new SpeciesBinding(b.build(), new RelationClassifier(relations, defaultRelations),
                blockRelations.isEmpty() ? BlockClassifier.NONE : new BlockClassifier(blockRelations),
                java.util.Set.copyOf(senses), locomotion, pathCosts, vision);
    }
}
