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
}
