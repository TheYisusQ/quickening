package dev.ecotone.api;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.ecotone.api.data.SpeciesFile;
import dev.ecotone.api.decision.ActionDefinition;
import dev.ecotone.api.species.SocialMode;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SpeciesJsonTest {

    private static final String JSON = """
            {
              "entity": "minecraft:wolf",
              "social": "pack",
              "perception": { "sight": 24 },
              "need_rates": { "ecotone:hunger": 1.5 },
              "vanilla_ai": "remove_wandering",
              "relations": { "minecraft:sheep": "ecotone:prey", "#minecraft:skeletons": "ecotone:threat" },
              "actions": [
                { "id": "ecotone:idle", "weight": 0.15 },
                { "id": "ecotone:hunt", "weight": 1.5, "considerations": [
                  { "name": "hambre", "input": { "type": "need", "need": "ecotone:hunger" }, "curve": { "type": "logistic", "slope": 10, "x_shift": 0.45 } },
                  { "input": { "type": "knows", "kind": "ecotone:prey" } },
                  { "input": { "type": "leader_far" }, "curve": "inverse" }
                ]}
              ]
            }
            """;

    @Test
    void parsesSpeciesFile() {
        SpeciesFile f = SpeciesFile.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(JSON)).getOrThrow();
        assertEquals("minecraft:wolf", f.entity().toString());
        assertEquals(SocialMode.PACK, f.social());
        assertEquals(24f, f.perception().sightRange());
        assertEquals(12f, f.perception().hearingRange(), "los campos que faltan toman su valor por defecto");
        assertEquals(2, f.actions().size());
        ActionDefinition hunt = f.actions().get(1);
        assertEquals(3, hunt.considerations().size());
        assertEquals(0.5f, hunt.considerations().get(0).curve().apply(0.45f), 1e-5);
    }

    @Test
    void reportsUnknownInputType() {
        String bad = JSON.replace("\"type\": \"knows\"", "\"type\": \"telepatia\"");
        var result = SpeciesFile.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(bad));
        assertTrue(result.isError());
        assertTrue(result.error().orElseThrow().message().contains("telepatia"));
    }

    @Test
    void parsesLocomotionPathCostsAndVision() {
        String json = JSON.replace("\"social\": \"pack\",", """
                "social": "pack",
                "locomotion": {"turn_rate": 200, "pivot_when_stopped": true, "backward_speed": 0.3},
                "path_costs": {"blocks": {"#minecraft:sand": 2}, "default": 0.5, "open_sky": 1},
                "vision": {"night_vision": 0.8, "silhouette": "small_quadruped"},
                """);
        SpeciesFile f = SpeciesFile.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
        var lo = f.locomotion().orElse(dev.ecotone.api.path.Locomotion.forShape(dev.ecotone.api.path.Locomotion.Shape.QUADRUPED));
        assertEquals(200f, lo.turnRate());
        assertTrue(lo.pivots());
        assertEquals(0.3f, lo.backwardSpeed());
        assertEquals(120f, lo.turnRateSprint(), "lo que falta sale de la forma del cuerpo");
        assertEquals(2f, f.pathCosts().blocks().get("#minecraft:sand"));
        assertEquals(0.5f, f.pathCosts().defaultCost());
        assertEquals(0.8f, f.vision().nightVisionOrDefault());
        assertEquals("small_quadruped", f.vision().silhouette());
        // Sin los bloques, todo por defecto.
        SpeciesFile plain = SpeciesFile.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(JSON)).getOrThrow();
        assertTrue(plain.pathCosts().isEmpty());
        assertEquals(0.3f, plain.vision().nightVisionOrDefault());
    }
}
