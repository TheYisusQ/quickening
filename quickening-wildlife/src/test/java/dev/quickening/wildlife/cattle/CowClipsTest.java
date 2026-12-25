package dev.quickening.wildlife.cattle;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Los clips de la vaca que se suceden en el cuerpo. */
class CowClipsTest {
    /**
     * Todos mueven los mismos huesos de las mismas maneras. Si a uno le falta la pista de un hueso que
     * el anterior giraba, GeckoLib lo devuelve a su sitio en un solo fotograma.
     */
    @Test
    void allBodyClipsHaveTheSameTracks() throws Exception {
        JsonObject clips;
        try (var in = CowClipsTest.class.getResourceAsStream("/assets/quickening_wildlife/geckolib/animations/entity/cow.animation.json")) {
            clips = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("animations");
        }
        Set<String> all = new TreeSet<>();
        for (var clip : clips.entrySet()) if (onBody(clip)) all.addAll(tracks(clip));
        for (var clip : clips.entrySet()) if (onBody(clip)) assertEquals(all, tracks(clip), clip.getKey());
    }

    /** Rumiar se suma encima de los demas. */
    private static boolean onBody(Map.Entry<String, ?> clip) {
        return !clip.getKey().startsWith("chew");
    }

    private static Set<String> tracks(Map.Entry<String, JsonElement> clip) {
        Set<String> out = new TreeSet<>();
        for (var bone : clip.getValue().getAsJsonObject().getAsJsonObject("bones").entrySet()) {
            for (String track : bone.getValue().getAsJsonObject().keySet()) out.add(bone.getKey() + "." + track);
        }
        return out;
    }
}
