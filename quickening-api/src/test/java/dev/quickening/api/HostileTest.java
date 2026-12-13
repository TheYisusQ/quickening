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

    @Test
    void chargedAbilityStartsCloseAndCancelsFar() {
        assertTrue(Combat.Charged.shouldStart(2.5, true, 3f));
        assertFalse(Combat.Charged.shouldStart(2.5, false, 3f), "sin verlo no empieza");
        assertFalse(Combat.Charged.shouldStart(4, true, 3f));
        assertTrue(Combat.Charged.shouldCancel(7, true, 0, 6f), "se aleja: se desinfla");
        assertFalse(Combat.Charged.shouldCancel(5, true, 0, 6f));
        assertTrue(Combat.Charged.shouldCancel(2, false, 30, 6f), "un rato sin verlo");
    }

    @Test
    void lookFactorSeesWhatIsInFront() {
        var eye = new net.minecraft.world.phys.Vec3(0, 1.6, 0);
        var view = new net.minecraft.world.phys.Vec3(1, 0, 0);
        assertTrue(WorldEnvironment.lookFactor(view, eye, new net.minecraft.world.phys.Vec3(10, 1.6, 0), 1.7) > 0.99);
        assertTrue(WorldEnvironment.lookFactor(view, eye, new net.minecraft.world.phys.Vec3(0, 1.6, 10), 1.7) < 0.1, "de lado");
        assertTrue(WorldEnvironment.lookFactor(view, eye, new net.minecraft.world.phys.Vec3(-10, 1.6, 0), 1.7) < 0, "detras");
        // Mirando al suelo delante: ve los pies del creeper aunque no los ojos.
        var down = new net.minecraft.world.phys.Vec3(1, -0.3, 0).normalize();
        assertTrue(WorldEnvironment.lookFactor(down, eye, new net.minecraft.world.phys.Vec3(5, 1.6, 0), 1.7) > 0.95);
    }

    @Test
    void ambushPrefersDarkHighCover() {
        float open = dev.quickening.api.world.behavior.Stalking.Ambush.hideScore(0f, 0, 0);
        assertTrue(dev.quickening.api.world.behavior.Stalking.Ambush.hideScore(1f, 0, 0) > open, "oscuro");
        assertTrue(dev.quickening.api.world.behavior.Stalking.Ambush.hideScore(0f, 3, 0) > open, "alto");
        assertTrue(dev.quickening.api.world.behavior.Stalking.Ambush.hideScore(0f, 0, 3) > open, "con paredes");
        assertTrue(dev.quickening.api.world.behavior.Stalking.Ambush.hideScore(1f, 4, 3) <= 1f);
    }

    @Test
    void parsesStageThreeInputs() {
        var r = InputSpec.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(
                "{\"type\": \"any\", \"inputs\": [{\"type\": \"looked_at\"}, {\"type\": \"target_visibility\", \"kind\": \"quickening:prey\"}]}"));
        assertTrue(r.isSuccess(), () -> r.error().orElseThrow().message());
        var looked = (InputSpec.LookedAt) InputSpec.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"type\": \"looked_at\"}")).getOrThrow();
        assertEquals(24f, looked.range());
        assertEquals(0.9f, looked.cone(), 1e-6);
    }

    @Test
    void blinkWhenFarStuckOrHidden() {
        var T = dev.quickening.api.world.behavior.Teleport.class;
        assertTrue(dev.quickening.api.world.behavior.Teleport.shouldBlink(20, 16f, false, true), "lejos");
        assertFalse(dev.quickening.api.world.behavior.Teleport.shouldBlink(10, 16f, false, true), "cerca y a la vista");
        assertTrue(dev.quickening.api.world.behavior.Teleport.shouldBlink(10, 16f, true, true), "sin camino");
        assertFalse(dev.quickening.api.world.behavior.Teleport.shouldBlink(3, 16f, true, true), "ya al lado");
        assertTrue(dev.quickening.api.world.behavior.Teleport.shouldBlink(8, 16f, false, false), "no lo ve");
        assertNotNull(T);
    }

    @Test
    void collectionNeedIsRegistered() {
        assertEquals(dev.quickening.api.core.EcoId.of("collection"), dev.quickening.api.need.Needs.COLLECTION.id());
        assertTrue(dev.quickening.api.need.Needs.COLLECTION.ratePerSecond() > 0);
        assertTrue(dev.quickening.api.need.Needs.COLLECTION.optIn(), "solo en quien la declara");
    }

    @Test
    void optInNeedOnlyRisesWhenDeclared() {
        var registry = new dev.quickening.api.core.EcoRegistry<dev.quickening.api.need.NeedType>("needs");
        dev.quickening.api.need.Needs.registerDefaults(registry);
        var plain = new dev.quickening.api.need.NeedState(registry);
        plain.tick(600f);
        assertEquals(0f, plain.get(dev.quickening.api.need.Needs.COLLECTION), 1e-6, "un animal no la nota");
        var collector = new dev.quickening.api.need.NeedState(registry);
        collector.setRateMultiplier(dev.quickening.api.need.Needs.COLLECTION.id(), 1f);
        collector.tick(60f);
        assertTrue(collector.get(dev.quickening.api.need.Needs.COLLECTION) > 0.1f, "el enderman si");
    }

    @Test
    void grudgeLastsAndSpreadsOnlyNearby() {
        assertTrue(dev.quickening.api.world.Grudge.active(1000, 999));
        assertFalse(dev.quickening.api.world.Grudge.active(1000, 1001), "caducado");
        assertFalse(dev.quickening.api.world.Grudge.active(0, 5), "sin rencor");
        assertTrue(dev.quickening.api.world.Grudge.sharesWith(20, 32, false));
        assertFalse(dev.quickening.api.world.Grudge.sharesWith(40, 32, false), "demasiado lejos");
        assertFalse(dev.quickening.api.world.Grudge.sharesWith(5, 32, true), "ya enfadado");
        assertFalse(dev.quickening.api.world.Grudge.sharesWith(5, 0, false), "especie que no comparte");
    }

    @Test
    void standoffKeepsItsDistance() {
        assertEquals(-1, dev.quickening.api.world.behavior.Combat.Standoff.between(5, 10, 20), "se aparta");
        assertEquals(0, dev.quickening.api.world.behavior.Combat.Standoff.between(22, 10, 20), "se queda");
        assertEquals(1, dev.quickening.api.world.behavior.Combat.Standoff.between(40, 10, 20), "se acerca");
    }

    @Test
    void standoffHoversAboveItsPrey() {
        assertEquals(64, Combat.Standoff.approachY(70, 64, 0f), "sin altura propia va a la de la presa");
        assertEquals(72, Combat.Standoff.approachY(70, 64, 8f), "sube a 8 por encima");
        assertEquals(90, Combat.Standoff.approachY(90, 64, 8f), "si ya esta mas alto no baja");
    }

    @Test
    void guardKnowsItsZone() {
        assertEquals(0f, dev.quickening.api.world.Guard.far(10, 32), "dentro");
        assertEquals(0.5f, dev.quickening.api.world.Guard.far(48, 32), 1e-6, "a medio radio de mas");
        assertEquals(1f, dev.quickening.api.world.Guard.far(100, 32), "muy lejos");
        assertTrue(dev.quickening.api.world.Guard.inZone(38, 32), "con margen");
        assertFalse(dev.quickening.api.world.Guard.inZone(45, 32), "fuera");
    }
}
