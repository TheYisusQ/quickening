package dev.quickening.wildlife.cattle;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.data.BreedFile;
import dev.quickening.api.genetics.Alleles;
import dev.quickening.api.genetics.Breed;
import dev.quickening.wildlife.cattle.CowCoat.Color;
import dev.quickening.wildlife.cattle.CowCoat.Pattern;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.*;

class CowCoatTest {
    private static final Path BREEDS = Path.of("src/main/resources/data/quickening_wildlife/quickening/breed/cow");

    private static Breed breed(String name) throws Exception {
        return BreedFile.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(BREEDS.resolve(name + ".json"))))
                .getOrThrow().toBreed(EcoId.of("quickening_wildlife", "cow/" + name));
    }

    private static Alleles genes(String extension, String dilution, String fawn, String pattern, String horns) {
        Map<String, List<String>> m = new HashMap<>();
        String[] names = {"extension", "dilution", "fawn", "pattern", "horns"}, values = {extension, dilution, fawn, pattern, horns};
        for (int i = 0; i < names.length; i++) m.put(names[i], List.of(values[i].split("/")));
        return Alleles.of(m);
    }

    @Test
    void purebredsLookLikeTheirBreed() throws Exception {
        SplittableRandom rng = new SplittableRandom(1);
        int red = 0;
        for (int i = 0; i < 2_000; i++) {
            CowCoat angus = CowCoat.of(Alleles.random(breed("angus").alleles(), rng));
            if (angus.color() == Color.ROJO) red++;
            else assertEquals(Color.NEGRO, angus.color());
            assertEquals(Pattern.LISO, angus.pattern());
            assertFalse(angus.horned());
            CowCoat hereford = CowCoat.of(Alleles.random(breed("hereford").alleles(), rng));
            assertEquals(Color.ROJO, hereford.color());
            assertEquals(Pattern.CARA_BLANCA, hereford.pattern());
            assertEquals(Pattern.MANCHAS, CowCoat.of(Alleles.random(breed("holstein").alleles(), rng)).pattern());
            assertEquals(new CowCoat(Color.CAFE_CLARO, Pattern.LISO, true), CowCoat.of(Alleles.random(breed("jersey").alleles(), rng)));
            CowCoat charolais = CowCoat.of(Alleles.random(breed("charolais").alleles(), rng));
            assertEquals(Color.CREMA, charolais.color());
            assertEquals(Pattern.LISO, charolais.pattern());
        }
        assertTrue(red > 0 && red < 30, "alguna angus roja (0,5 %): " + red);
    }

    @Test
    void angusByHerefordIsBlackBaldy() {
        SplittableRandom rng = new SplittableRandom(2);
        Alleles angus = genes("black/black", "none/none", "none/none", "solid/solid", "polled/polled");
        Alleles hereford = genes("red/red", "none/none", "none/none", "hereford/hereford", "horned/horned");
        for (int i = 0; i < 200; i++) {
            assertEquals(new CowCoat(Color.NEGRO, Pattern.CARA_BLANCA, false), CowCoat.of(Alleles.cross(angus, hereford, rng)));
        }
    }

    @Test
    void twoBlackCarriersHaveOneRedInFour() {
        SplittableRandom rng = new SplittableRandom(3);
        Alleles carrier = genes("black/red", "none/none", "none/none", "solid/solid", "horned/horned");
        int red = 0, n = 20_000;
        for (int i = 0; i < n; i++) if (CowCoat.of(Alleles.cross(carrier, carrier, rng)).color() == Color.ROJO) red++;
        assertEquals(0.25, red / (double) n, 0.015);
    }

    @Test
    void dilutionLightensOnceOrTwice() {
        assertEquals(Color.GRIS, color("black/red", "charolais/none", "none/none"));
        assertEquals(Color.CREMA, color("black/black", "charolais/charolais", "none/none"));
        assertEquals(Color.ROJO_CLARO, color("red/red", "charolais/none", "none/none"));
        assertEquals(Color.ROJO_CLARO, color("wild/red", "none/charolais", "none/fawn"));
        assertEquals(Color.CREMA, color("wild/wild", "charolais/none", "fawn/fawn"));
        assertEquals(Color.MARRON, color("wild/red", "none/none", "fawn/none"));
        assertEquals(Color.CAFE_CLARO, color("wild/red", "none/none", "fawn/fawn"));
    }

    @Test
    void withoutGenesItIsAPlainBrownCow() {
        assertEquals(new CowCoat(Color.MARRON, Pattern.LISO, true), CowCoat.of(Alleles.NONE));
    }

    private static Color color(String extension, String dilution, String fawn) {
        return CowCoat.of(genes(extension, dilution, fawn, "solid/solid", "horned/horned")).color();
    }
}
