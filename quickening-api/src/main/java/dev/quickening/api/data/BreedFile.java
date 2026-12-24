package dev.quickening.api.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.genetics.Breed;
import dev.quickening.api.genetics.Gene;
import dev.quickening.api.personality.Trait;

import java.util.Map;

/**
 * Una raza tal como se escribe en un datapack, en
 * {@code data/<espacio>/quickening/breed/<ruta>.json}. Su id es {@code <espacio>:<ruta>}.
 */
public record BreedFile(EcoId entity, float weight, Map<String, Float> biomes, Map<Gene, Float> genes, float spread,
                        Map<Trait, Float> personality, Map<String, Map<String, Float>> alleles, Map<EcoId, Float> shape) {
    public static final Codec<BreedFile> CODEC = RecordCodecBuilder.create(i -> i.group(
            EcoCodecs.ID.fieldOf("entity").forGetter(BreedFile::entity),
            Codec.FLOAT.optionalFieldOf("weight", 1f).forGetter(BreedFile::weight),
            Codec.unboundedMap(Codec.STRING, Codec.FLOAT).optionalFieldOf("biomes", Map.of()).forGetter(BreedFile::biomes),
            EcoCodecs.GENE_VALUES.optionalFieldOf("genes", Map.of()).forGetter(BreedFile::genes),
            Codec.FLOAT.optionalFieldOf("spread", Breed.DEFAULT_SPREAD).forGetter(BreedFile::spread),
            EcoCodecs.TRAIT_VALUES.optionalFieldOf("personality", Map.of()).forGetter(BreedFile::personality),
            Codec.unboundedMap(Codec.STRING, Codec.unboundedMap(Codec.STRING, Codec.FLOAT))
                    .optionalFieldOf("alleles", Map.of()).forGetter(BreedFile::alleles),
            Codec.unboundedMap(EcoCodecs.ID, Codec.FLOAT).optionalFieldOf("shape", Map.of()).forGetter(BreedFile::shape)
    ).apply(i, BreedFile::new));

    /** @throws IllegalArgumentException si algun valor no vale */
    public Breed toBreed(EcoId id) {
        return new Breed(id, entity, weight, biomes, genes, spread, personality, alleles, shape);
    }
}
