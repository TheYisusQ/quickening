package dev.quickening.api;

import dev.quickening.api.core.EcoId;
import dev.quickening.api.core.EcoRegistry;
import dev.quickening.api.decision.ResponseCurve;
import dev.quickening.api.need.NeedState;
import dev.quickening.api.need.NeedType;
import dev.quickening.api.need.Needs;
import dev.quickening.api.perception.PerceptionMemory;
import dev.quickening.api.perception.Sense;
import dev.quickening.api.perception.Stimulus;
import dev.quickening.api.perception.StimulusKinds;
import dev.quickening.api.personality.Personality;
import dev.quickening.api.personality.Trait;
import dev.quickening.api.schedule.ThinkScheduler;
import dev.quickening.api.spatial.SpatialGrid;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.*;

class CoreTest {

    @Test
    void ecoIdParsesAndValidates() {
        assertEquals(EcoId.of("minecraft", "wolf"), EcoId.parse("minecraft:wolf"));
        assertEquals("quickening:hunger", EcoId.parse("hunger").toString());
        assertThrows(IllegalArgumentException.class, () -> EcoId.parse("Bad:Id"));
    }

    @Test
    void registryRejectsDuplicatesAndLateEntries() {
        EcoRegistry<NeedType> r = new EcoRegistry<>("t");
        r.register(Needs.HUNGER);
        assertThrows(IllegalArgumentException.class, () -> r.register(Needs.HUNGER));
        r.freeze();
        assertThrows(IllegalStateException.class, () -> r.register(Needs.THIRST));
        assertEquals(0, r.indexOf(Needs.HUNGER));
        assertEquals(-1, r.indexOf(Needs.THIRST));
    }

    @Test
    void needsRiseAndClamp() {
        EcoRegistry<NeedType> r = TestSupport.needRegistry();
        NeedState s = new NeedState(r);
        s.set(Needs.HUNGER, 0f);
        s.setRateMultiplier(Needs.HUNGER.id(), 2f);
        s.tick(600f);
        assertEquals(0.5f, s.get(Needs.HUNGER), 1e-4);
        s.tick(1_000_000f);
        assertEquals(1f, s.get(Needs.HUNGER));
        assertEquals(0f, s.get(Needs.SAFETY), "SAFETY no sube sola");
        s.satisfy(Needs.HUNGER, 5f);
        assertEquals(0f, s.get(Needs.HUNGER));
    }

    @Test
    void curvesStayInRange() {
        ResponseCurve[] curves = {ResponseCurve.IDENTITY, ResponseCurve.INVERSE, ResponseCurve.power(3f),
                ResponseCurve.logistic(10f, 0.5f), ResponseCurve.step(0.5f), ResponseCurve.linear(4f, -1f)};
        for (ResponseCurve c : curves) {
            for (float x = -0.5f; x <= 1.5f; x += 0.05f) {
                float y = c.apply(x);
                assertTrue(y >= 0f && y <= 1f, c + " fuera de rango en " + x);
            }
        }
        assertEquals(0.25f, ResponseCurve.power(2f).apply(0.5f), 1e-6);
        assertEquals(0.7f, ResponseCurve.INVERSE.apply(0.3f), 1e-6);
        assertEquals(0.5f, ResponseCurve.logistic(10f, 0.5f).apply(0.5f), 1e-6);
    }

    @Test
    void memoryDecaysMergesAndReplacesWeakest() {
        PerceptionMemory m = new PerceptionMemory(2, 10f);
        m.remember(new Stimulus(StimulusKinds.FOOD, 1, Sense.SMELL, 0, 0, 0, 0.4f, 0));
        m.remember(new Stimulus(StimulusKinds.THREAT, 2, Sense.SIGHT, 0, 0, 0, 0.8f, 0));
        // Vida media de 10 s = 200 ticks.
        assertEquals(0.4f, m.strongestConfidence(StimulusKinds.THREAT, 200), 1e-4);
        // Mismo origen: se actualiza, no se duplica.
        m.remember(new Stimulus(StimulusKinds.THREAT, 2, Sense.SIGHT, 3, 0, 0, 0.9f, 200));
        assertEquals(1, m.count(StimulusKinds.THREAT, 200));
        assertEquals(3.0, m.strongest(StimulusKinds.THREAT, 200).orElseThrow().x());
        // Llena: un estimulo fuerte sustituye al mas debil (la comida).
        assertTrue(m.remember(new Stimulus(StimulusKinds.KIN, 3, Sense.SIGHT, 0, 0, 0, 0.7f, 200)));
        assertEquals(0, m.count(StimulusKinds.FOOD, 200));
        // Uno debil no entra.
        assertFalse(m.remember(new Stimulus(StimulusKinds.NOISE, 4, Sense.HEARING, 0, 0, 0, 0.05f, 200)));
        // Mucho despues, todo olvidado.
        assertTrue(m.strongest(StimulusKinds.THREAT, 200 + 20 * 200).isEmpty());
    }

    @Test
    void personalityInheritanceStaysInRange() {
        SplittableRandom rng = new SplittableRandom(7);
        Personality mother = Personality.uniform(0.9f);
        Personality father = Personality.uniform(0.1f);
        for (int i = 0; i < 1000; i++) {
            Personality child = Personality.inherit(mother, father, rng, 0.05f);
            for (Trait t : Trait.all()) {
                assertTrue(child.get(t) >= 0f && child.get(t) <= 1f);
            }
        }
    }

    @Test
    void spatialGridFindsNeighbours() {
        SpatialGrid<String> g = new SpatialGrid<>(16);
        g.put("a", 0, 64, 0);
        g.put("b", 10, 64, 10);
        g.put("c", 100, 64, 100);
        g.put("d", -5, 64, -5);
        List<String> found = new ArrayList<>();
        g.forEachInRadius(0, 64, 0, 15, found::add);
        assertEquals(3, found.size());
        assertFalse(found.contains("c"));
        g.put("c", 1, 64, 1); // mover
        assertEquals(4, g.countInRadius(0, 64, 0, 15));
        g.remove("a");
        assertEquals(3, g.countInRadius(0, 64, 0, 15));
        assertEquals(3, g.size());
    }

    @Test
    void schedulerSpreadsWorkAndRespectsDistance() {
        ThinkScheduler s = ThinkScheduler.DEFAULT;
        assertEquals(4, s.intervalFor(10 * 10));
        assertEquals(0, s.intervalFor(500 * 500));
        // Con 1000 criaturas cercanas, en cada tick piensa aproximadamente 1/4.
        int[] perTick = new int[4];
        for (long id = 0; id < 1000; id++) {
            for (int t = 0; t < 4; t++) {
                if (s.shouldThink(id, t, 100)) perTick[t]++;
            }
        }
        int total = 0;
        for (int n : perTick) {
            assertTrue(n > 180 && n < 320, "reparto desigual: " + n);
            total += n;
        }
        assertEquals(1000, total, "cada criatura piensa exactamente una vez cada 4 ticks");
    }

    @Test
    void placesMergeAndLastLonger() {
        PerceptionMemory m = new PerceptionMemory(4, 10f);
        // Un lago: diez bloques juntos ocupan un solo recuerdo.
        for (int i = 0; i < 10; i++) {
            m.rememberPlace(new Stimulus(StimulusKinds.WATER, 100 + i, Sense.SIGHT, i, 0, 0, 0.5f, 0), 8f, 300f);
        }
        assertEquals(1, m.count(StimulusKinds.WATER, 0));
        // Otro lago lejos es otro recuerdo.
        m.rememberPlace(new Stimulus(StimulusKinds.WATER, 200, Sense.SIGHT, 40, 0, 0, 0.5f, 0), 8f, 300f);
        assertEquals(2, m.count(StimulusKinds.WATER, 0));
        // Tras 2 minutos un recuerdo normal estaria olvidado; un lugar no.
        assertTrue(m.strongest(StimulusKinds.WATER, 20 * 120).isPresent());
    }
}
