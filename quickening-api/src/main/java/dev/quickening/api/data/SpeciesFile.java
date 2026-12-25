package dev.quickening.api.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.decision.ActionDefinition;
import dev.quickening.api.genetics.Sexes;
import dev.quickening.api.genetics.StatRanges;
import dev.quickening.api.path.Locomotion;
import dev.quickening.api.path.PathCosts;
import dev.quickening.api.species.PerceptionProfile;
import dev.quickening.api.species.SocialMode;
import dev.quickening.api.species.SpeciesProfile;
import dev.quickening.api.world.BlockClassifier;
import dev.quickening.api.world.RelationClassifier;
import dev.quickening.api.world.SpeciesBinding;
import dev.quickening.api.world.VanillaSwitches;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Una especie tal como se escribe en un datapack, en
 * {@code data/<espacio>/quickening/species/<nombre>.json}. Ejemplo minimo:
 *
 * <pre>
 * {
 *   "entity": "minecraft:sheep",
 *   "social": "herd",
 *   "actions": [ {"id": "quickening:idle", "weight": 0.15} ]
 * }
 * </pre>
 *
 * Ver los JSON de Quickening: Wildlife para ejemplos completos.
 */
public record SpeciesFile(EcoId entity, SocialMode social, PerceptionProfile perception,
                          Map<EcoId, Float> needRates, float personalitySpread,
                          Map<String, EcoId> relations, boolean defaultRelations, Map<String, EcoId> blockRelations,
                          List<ActionDefinition> actions, List<String> senses,
                          Locomotion locomotion, PathCosts pathCosts, dev.quickening.api.species.Vision vision,
                          Variation variation, Map<EcoId, VanillaSwitches.When> vanillaOff) {

    /** En que se diferencian los individuos: {@code stats} y {@code sexes}, sueltos en el JSON. Van juntos porque un codec no admite mas de 16 campos. */
    public record Variation(StatRanges stats, Optional<Sexes> sexes) {
        static final MapCodec<Variation> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                EcoCodecs.STATS.optionalFieldOf("stats", StatRanges.NONE).forGetter(Variation::stats),
                EcoCodecs.SEXES.optionalFieldOf("sexes").forGetter(Variation::sexes)
        ).apply(i, Variation::new));
    }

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
            EcoCodecs.VISION.optionalFieldOf("vision", dev.quickening.api.species.Vision.UNSET).forGetter(SpeciesFile::vision),
            Variation.CODEC.forGetter(SpeciesFile::variation),
            Codec.unboundedMap(EcoCodecs.ID, EcoCodecs.VANILLA_OFF).optionalFieldOf("vanilla_off", Map.of()).forGetter(SpeciesFile::vanillaOff)
    ).apply(i, SpeciesFile::new));

    public StatRanges stats() {
        return variation.stats();
    }

    public SpeciesBinding toBinding() {
        SpeciesProfile.Builder b = SpeciesProfile.builder(entity)
                .social(social)
                .perception(perception)
                .personalitySpread(personalitySpread);
        needRates.forEach(b::needRate);
        actions.forEach(b::action);
        return new SpeciesBinding(b.build(), new RelationClassifier(relations, defaultRelations),
                blockRelations.isEmpty() ? BlockClassifier.NONE : new BlockClassifier(blockRelations),
                java.util.Set.copyOf(senses), locomotion, pathCosts, vision, variation.stats(), vanillaOff, variation.sexes());
    }
}
