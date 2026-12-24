package dev.quickening.api;

import dev.quickening.api.genetics.Gene;
import dev.quickening.api.genetics.GeneRange;
import dev.quickening.api.genetics.Genes;
import dev.quickening.api.genetics.StatRanges;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.*;

class GeneticsTest {
    private static final GeneRange HORSE_SPEED = new GeneRange(0.15f, 0.45f);

    @Test
    void wildAnimalsAreMostlyAverageAndNeverOutOfRange() {
        SplittableRandom rng = new SplittableRandom(1);
        int n = 50_000, good = 0;
        double sum = 0;
        for (int i = 0; i < n; i++) {
            float g = Genes.random(rng).get(Gene.SPEED);
            assertTrue(g >= -1f && g <= 1f);
            sum += g;
            if (g > 0.5f) good++;
        }
        assertEquals(0.0, sum / n, 0.01);
        assertEquals(0.105, good / (double) n, 0.01, "uno de cada diez pasa de 0,5");
    }

    @Test
    void factorFollowsTheRange() {
        assertEquals(0.85f, HORSE_SPEED.factor(-1f), 1e-5);
        assertEquals(1f, HORSE_SPEED.factor(0f), 1e-5);
        assertEquals(1.15f, HORSE_SPEED.factor(1f), 1e-5);
        assertEquals(1.30f, HORSE_SPEED.factor(2f), 1e-5);
        assertEquals(1.45f, HORSE_SPEED.factor(3f), 1e-5);
        assertEquals(1.45f, HORSE_SPEED.factor(9f), 1e-5);
        assertEquals(0.85f, HORSE_SPEED.factor(-9f), 1e-5);
        assertThrows(IllegalArgumentException.class, () -> new GeneRange(0.2f, 0.1f));
        assertThrows(IllegalArgumentException.class, () -> new GeneRange(1f, 2f));
        assertThrows(IllegalArgumentException.class, () -> new GeneRange(Float.NaN, 2f));
    }

    @Test
    void statsNotDeclaredDoNotVary() {
        StatRanges stats = new StatRanges(Map.of(Gene.SPEED, HORSE_SPEED));
        Genes g = Genes.NEUTRAL.with(Gene.SPEED, 1f).with(Gene.HEALTH, 1f);
        assertEquals(1.15f, stats.factor(Gene.SPEED, g), 1e-5);
        assertEquals(1f, stats.factor(Gene.HEALTH, g));
        assertTrue(StatRanges.NONE.isEmpty());
    }

    @Test
    void youngAreAroundTheirParents() {
        SplittableRandom rng = new SplittableRandom(2);
        Genes mother = Genes.NEUTRAL.with(Gene.SPEED, 0.8f), father = Genes.NEUTRAL.with(Gene.SPEED, 0.2f);
        double sum = 0;
        int better = 0, n = 20_000;
        for (int i = 0; i < n; i++) {
            float g = Genes.breed(mother, father, rng, Genes.BRED_LIMIT).get(Gene.SPEED);
            sum += g;
            if (g > 0.8f) better++;
        }
        assertEquals(0.5, sum / n, 0.01);
        assertTrue(better > 0 && better < n / 5, "alguna supera al mejor de sus padres, pero pocas: " + better);
    }

    @Test
    void breedingNeverPassesTheLimit() {
        SplittableRandom rng = new SplittableRandom(3);
        Genes top = Genes.NEUTRAL.with(Gene.SPEED, 3f), natural = Genes.NEUTRAL.with(Gene.SPEED, 1f);
        for (int i = 0; i < 5_000; i++) {
            assertTrue(Genes.breed(top, top, rng, Genes.BRED_LIMIT).get(Gene.SPEED) <= 3f);
            assertTrue(Genes.breed(natural, natural, rng, Genes.WILD_LIMIT).get(Gene.SPEED) <= 1f);
            assertTrue(Genes.breed(top, top, rng, Genes.WILD_LIMIT).get(Gene.SPEED) <= 1f);
            assertTrue(Genes.breedWild(top, top, rng).get(Gene.SPEED) <= 1f);
        }
    }

    /** Cruzar siempre a los dos mejores mejora generacion a generacion, cada vez menos y sin llegar al tope. */
    @Test
    void selectiveBreedingImprovesSlowly() {
        SplittableRandom rng = new SplittableRandom(4);
        Comparator<Genes> bySpeed = Comparator.comparing((Genes g) -> g.get(Gene.SPEED)).reversed();
        double[] best = new double[21];
        int runs = 1_000;
        for (int r = 0; r < runs; r++) {
            List<Genes> herd = new ArrayList<>();
            for (int i = 0; i < 6; i++) herd.add(Genes.random(rng));
            herd.sort(bySpeed);
            for (int gen = 1; gen <= 20; gen++) {
                Genes a = herd.get(0), b = herd.get(1);
                herd = new ArrayList<>(List.of(a, b));
                for (int i = 0; i < 4; i++) herd.add(Genes.breed(a, b, rng, Genes.BRED_LIMIT));
                herd.sort(bySpeed);
                best[gen] += herd.get(0).get(Gene.SPEED) / runs;
            }
        }
        assertEquals(1.24, best[5], 0.1);
        assertEquals(1.84, best[10], 0.1);
        assertEquals(2.50, best[20], 0.1);
        assertTrue(best[20] - best[15] < best[10] - best[5], "cada mejora cuesta mas");
    }

    /** Aunque los lentos mueran mas, una poblacion salvaje no se convierte en una de superanimales. */
    @Test
    void wildPopulationsDoNotDrift() {
        SplittableRandom rng = new SplittableRandom(5);
        List<Genes> herd = new ArrayList<>();
        for (int i = 0; i < 200; i++) herd.add(Genes.random(rng));
        for (int gen = 0; gen < 100; gen++) {
            herd.sort(Comparator.comparing((Genes g) -> g.get(Gene.SPEED)).reversed());
            List<Genes> parents = new ArrayList<>(herd.subList(0, 160));
            Collections.shuffle(parents, new java.util.Random(gen));
            List<Genes> next = new ArrayList<>();
            for (int i = 0; i < 200; i++) {
                next.add(Genes.breedWild(parents.get(i % 160), parents.get((i + 1) % 160), rng));
            }
            herd = next;
        }
        double mean = herd.stream().mapToDouble(g -> g.get(Gene.SPEED)).average().orElseThrow();
        assertTrue(mean < 0.35, "media tras 100 generaciones: " + mean);
    }

    @Test
    void savingKeepsGenesAndToleratesUnknownOnes() {
        Genes g = Genes.random(new SplittableRandom(6)).with(Gene.SPEED, 2.5f);
        assertEquals(g, Genes.of(g.toMap()));
        Map<String, Float> saved = new HashMap<>(g.toMap());
        saved.put("gen_del_futuro", 1f);
        saved.remove("jump");
        saved.put("health", Float.NaN);
        Genes read = Genes.of(saved);
        assertEquals(2.5f, read.get(Gene.SPEED));
        assertEquals(0f, read.get(Gene.JUMP));
        assertEquals(0f, read.get(Gene.HEALTH));
    }
}
