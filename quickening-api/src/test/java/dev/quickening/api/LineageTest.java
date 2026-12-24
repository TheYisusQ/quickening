package dev.quickening.api;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.data.BreedFile;
import dev.quickening.api.data.EcoCodecs;
import dev.quickening.api.data.SpeciesFile;
import dev.quickening.api.genetics.*;
import dev.quickening.api.personality.Trait;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.*;

class LineageTest {
    private static final EcoId ANGUS = EcoId.parse("test:angus"), JERSEY = EcoId.parse("test:jersey");

    @Test
    void sevenEighthsIsPurebred() {
        Ancestry angus = Ancestry.of(ANGUS), a = Ancestry.mix(angus, Ancestry.of(JERSEY));
        assertEquals(0.5f, a.share(ANGUS));
        assertEquals(Optional.empty(), a.main());
        a = Ancestry.mix(a, angus);
        assertEquals(0.75f, a.share(ANGUS));
        assertEquals(Optional.empty(), a.main());
        a = Ancestry.mix(a, angus);
        assertEquals(0.875f, a.share(ANGUS));
        assertEquals(Optional.of(ANGUS), a.main());
    }

    @Test
    void distantBreedsAreForgottenAndThePartsAddUpToOne() {
        Ancestry a = Ancestry.of(JERSEY);
        for (int i = 0; i < 7; i++) {
            a = Ancestry.mix(a, Ancestry.of(ANGUS));
            assertEquals(1.0, a.parts().values().stream().mapToDouble(v -> v).sum(), 1e-5);
        }
        assertEquals(1f, a.share(ANGUS));
        assertEquals(0f, a.share(JERSEY));
        assertEquals(a, Ancestry.mix(a, Ancestry.NONE));
        assertTrue(Ancestry.of(Map.of(ANGUS, Float.NaN, JERSEY, -1f)).isEmpty());
    }

    @Test
    void youngTakeOneCopyFromEachParent() {
        Alleles black = Alleles.of(Map.of("color", List.of("black", "red"))), red = Alleles.of(Map.of("color", List.of("red", "red")));
        SplittableRandom rng = new SplittableRandom(1);
        int carriers = 0, n = 20_000;
        for (int i = 0; i < n; i++) {
            Alleles child = Alleles.cross(black, red, rng);
            assertTrue(child.count("color", "red") >= 1);
            carriers += child.count("color", "black");
        }
        assertEquals(0.5, carriers / (double) n, 0.02);
        assertEquals(2, Alleles.cross(Alleles.NONE, red, rng).count("color", "red"), "si a uno le falta, las dos son del otro");
        assertThrows(IllegalArgumentException.class, () -> Alleles.of(Map.of("color", List.of("black"))));
    }

    @Test
    void breedFrequenciesAreRespected() {
        SplittableRandom rng = new SplittableRandom(2);
        int red = 0, n = 20_000;
        for (int i = 0; i < n; i++) red += Alleles.random(Map.of("color", Map.of("black", 0.93f, "red", 0.07f)), rng).count("color", "red");
        assertEquals(0.07, red / (2.0 * n), 0.006);
    }

    @Test
    void lineageSurvivesSaving() {
        for (Sex sex : new Sex[]{Sex.MALE, null}) {
            Lineage l = new Lineage(Ancestry.mix(Ancestry.of(ANGUS), Ancestry.of(EcoId.parse("gone:breed"))),
                    Alleles.of(Map.of("horns", List.of("polled", "horned"))), -5L, sex);
            var json = EcoCodecs.LINEAGE.codec().encodeStart(JsonOps.INSTANCE, l).getOrThrow();
            assertEquals(l, EcoCodecs.LINEAGE.codec().parse(JsonOps.INSTANCE, json).getOrThrow());
        }
    }

    @Test
    void theLimitCountsWhatTheBreedGives() {
        SplittableRandom rng = new SplittableRandom(3);
        float[] shift = new float[Gene.all().length];
        shift[Gene.MILK.ordinal()] = 0.8f;
        Genes top = Genes.NEUTRAL.with(Gene.MILK, 2.2f);
        double sum = 0;
        for (int i = 0; i < 5_000; i++) {
            float total = Genes.breed(top, top, rng, Genes.BRED_LIMIT, shift).plus(shift).get(Gene.MILK);
            assertTrue(total <= 3f + 1e-5f);
            float natural = Genes.breed(top, top, rng, Genes.WILD_LIMIT, shift).plus(shift).get(Gene.MILK);
            assertTrue(natural <= 1f + 1e-5f);
            sum += Genes.breed(Genes.NEUTRAL, Genes.NEUTRAL, rng, Genes.BRED_LIMIT, shift).get(Gene.MILK);
        }
        assertEquals(0.0, sum / 5_000, 0.02, "los genes propios no incluyen lo de la raza");
    }

    @Test
    void lowIsOnlyForTheWayDown() {
        GeneRange size = new GeneRange(0.1f, 0.1f, 0.2f);
        assertEquals(0.8f, size.factor(-1f), 1e-5);
        assertEquals(1f, size.factor(0f), 1e-5);
        assertEquals(1.1f, size.factor(1f), 1e-5);
        assertEquals(1.1f, size.factor(3f), 1e-5);
        assertThrows(IllegalArgumentException.class, () -> new GeneRange(0.1f, 0.1f, 1f));
    }

    @Test
    void parsesBreeds() {
        Breed b = breed("""
                {"entity": "minecraft:cow", "weight": 2, "biomes": {"#minecraft:is_forest": 8}, "genes": {"milk": -0.5},
                 "personality": {"curiosity": 0.1}, "alleles": {"horns": {"polled": 1}}, "shape": {"test:build": 1.5}}""");
        assertEquals(8f, b.biomes().get("#minecraft:is_forest"));
        assertEquals(-0.5f, b.genes().get(Gene.MILK));
        assertEquals(0.2f, b.spread());
        assertEquals(1.5f, b.shape().get(EcoId.parse("test:build")));
        assertEquals(1f, breed("{\"entity\": \"minecraft:cow\"}").weight());
        assertThrows(RuntimeException.class, () -> breed("{\"entity\": \"minecraft:cow\", \"genes\": {\"milk\": 4}}"));
        assertThrows(RuntimeException.class, () -> breed("{\"entity\": \"minecraft:cow\", \"genes\": {\"wool\": 1}}"));
        assertThrows(RuntimeException.class, () -> breed("{\"entity\": \"minecraft:cow\", \"alleles\": {\"horns\": {}}}"));
        assertThrows(RuntimeException.class, () -> breed("{\"entity\": \"minecraft:cow\", \"weight\": -1}"));
    }

    private static Breed breed(String json) {
        return BreedFile.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow().toBreed(ANGUS);
    }

    @Test
    void parsesSexesAndTheyAreOptional() {
        String json = "{\"entity\": \"minecraft:cow\", \"actions\": [], \"stats\": {\"size\": {\"wild\": 0.1, \"low\": 0.2}}%s}";
        SpeciesFile plain = species(json.formatted(""));
        assertTrue(plain.toBinding().sexes().isEmpty());
        assertEquals(0.2f, plain.stats().ranges().get(Gene.SIZE).low());
        Sexes s = species(json.formatted(", \"sexes\": {\"male_share\": 0.3, \"male\": {\"genes\": {\"size\": 0.4}, \"personality\": {\"boldness\": 0.15}}}"))
                .toBinding().sexes().orElseThrow();
        assertEquals(0.3f, s.maleShare());
        assertEquals(0.4f, s.of(Sex.MALE).genes().get(Gene.SIZE));
        assertEquals(0.15f, s.male().personality().get(Trait.BOLDNESS));
        assertEquals(Sexes.Shift.NONE, s.of(Sex.FEMALE));
        assertTrue(SpeciesFile.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json.formatted(", \"sexes\": {\"male_share\": 2}"))).isError());
    }

    private static SpeciesFile species(String json) {
        return SpeciesFile.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
    }
}
