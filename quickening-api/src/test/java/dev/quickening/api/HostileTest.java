package dev.quickening.api;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.data.InputSpec;
import dev.quickening.api.perception.Sense;
import dev.quickening.api.perception.Stimulus;
import dev.quickening.api.perception.StimulusKinds;
import dev.quickening.api.world.WorldEnvironment;
import dev.quickening.api.world.behavior.Combat;
import org.junit.jupiter.api.Test;

import java.util.SplittableRandom;

import static dev.quickening.api.TestSupport.*;
import static org.junit.jupiter.api.Assertions.*;

/** Las piezas puras que usan los enemigos: eleccion de objetivo, distancia de tiro, entorno y entradas nuevas. */
class HostileTest {

    @Test
    void prefersWeakUnarmedAndCurrentTargets() {
        float healthy = Combat.score(1f, 1f, false, 1f, false);
        assertTrue(Combat.score(1f, 0.2f, false, 1f, false) > healthy, "herido atrae mas");
        assertTrue(Combat.score(1f, 1f, true, 1f, false) < healthy, "armado atrae menos");
        assertTrue(Combat.score(1f, 1f, false, 1f, true) > healthy, "el objetivo actual se mantiene");
        assertTrue(Combat.score(1f, 1f, false, 1.6f, false) > healthy, "la preferencia de la especie pesa");
        assertTrue(Combat.score(0.3f, 1f, false, 1f, false) < healthy, "lo que apenas recuerda pesa menos");
    }

    @Test
    void rangedPlanKeepsDistance() {
        assertEquals(Combat.Plan.RETREAT, Combat.Ranged.plan(3, true, 0, 5, 16));
        assertEquals(Combat.Plan.STRAFE, Combat.Ranged.plan(10, true, 0, 5, 16));
        assertEquals(Combat.Plan.APPROACH, Combat.Ranged.plan(20, true, 0, 5, 16));
        assertEquals(Combat.Plan.REPOSITION, Combat.Ranged.plan(10, false, 40, 5, 16), "sin linea de tiro busca otro sitio");
        assertEquals(Combat.Plan.STRAFE, Combat.Ranged.plan(10, false, 5, 5, 16), "un instante sin verlo no cambia nada");
    }

    @Test
    void moonAndDifficultyScale() {
        assertEquals(1f, WorldEnvironment.moonFullness(0), 1e-6);
        assertEquals(0f, WorldEnvironment.moonFullness(4), 1e-6);
        assertEquals(0.5f, WorldEnvironment.moonFullness(2), 1e-6);
        assertEquals(0.5f, WorldEnvironment.moonFullness(6), 1e-6);
        assertEquals(0f, WorldEnvironment.difficulty(net.minecraft.world.Difficulty.PEACEFUL), 1e-6);
        assertEquals(1f, WorldEnvironment.difficulty(net.minecraft.world.Difficulty.HARD), 1e-6);
    }

    @Test
    void lostAndNotInputs() {
        EcoBrain b = EcoBrain.create(sheep(), needRegistry(), new SplittableRandom(1));
        b.perceive(new Stimulus(StimulusKinds.PREY, 7L, Sense.SIGHT, 5, 64, 5, 0.9f, 0));
        InputSpec lost = new InputSpec.Lost(StimulusKinds.PREY, 3f);
        assertEquals(0f, lost.read(new Ctx(b, 20, 0.75f)), "lo acaba de ver");
        assertEquals(1f, lost.read(new Ctx(b, 100, 0.75f)), "4 s sin notarlo: le ha perdido el rastro");
        assertEquals(0f, new InputSpec.Not(lost).read(new Ctx(b, 100, 0.75f)));
        EcoBrain empty = EcoBrain.create(sheep(), needRegistry(), new SplittableRandom(1));
        assertEquals(0f, lost.read(new Ctx(empty, 100, 0.75f)), "sin recuerdo no hay rastro que perder");
    }

    @Test
    void parsesNewInputs() {
        String json = """
                {"type": "any", "inputs": [
                  {"type": "not", "input": {"type": "lost", "kind": "quickening:prey"}},
                  {"type": "target_in_water", "kind": "quickening:prey"},
                  {"type": "dimension", "dimension": "minecraft:the_nether"},
                  {"type": "moon_phase"}, {"type": "difficulty"}, {"type": "light_level"},
                  {"type": "daylight_burns"}, {"type": "sun_exposed"}, {"type": "holding_ranged"}
                ]}
                """;
        var r = InputSpec.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json));
        assertTrue(r.isSuccess(), () -> r.error().orElseThrow().message());
        var lost = InputSpec.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"type\":\"lost\",\"kind\":\"quickening:prey\"}")).getOrThrow();
        assertEquals(3f, ((InputSpec.Lost) lost).seconds(), "3 s por defecto");
    }
}
