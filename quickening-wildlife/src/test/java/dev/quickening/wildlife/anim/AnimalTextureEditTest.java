package dev.quickening.wildlife.anim;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * La textura que compone el mod en tiempo de ejecucion debe salir igual que la de referencia del
 * copia local ({@code arte/blockbench/...}, hechas con {@code arte/herramientas/textura_animal.py}).
 */
class AnimalTextureEditTest {
    private static AnimalTextureEdit.Pixels wrap(BufferedImage im) {
        return new AnimalTextureEdit.Pixels() {
            public int width() { return im.getWidth(); }
            public int height() { return im.getHeight(); }
            public int get(int x, int y) { return im.getRGB(x, y); }
            public void set(int x, int y, int argb) { im.setRGB(x, y, argb); }
        };
    }

    private static BufferedImage argb(BufferedImage src) {
        BufferedImage out = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
        out.getGraphics().drawImage(src, 0, 0, null);
        return out;
    }

    /** Una textura de Minecraft, del jar que prepara ModDevGradle (no esta en el classpath de pruebas). */
    private static BufferedImage vanilla(String path) throws Exception {
        Path jar;
        try (var files = Files.list(Path.of("build/moddev/artifacts"))) {
            jar = files.filter(p -> p.getFileName().toString().endsWith("-merged.jar")).findFirst().orElse(null);
        }
        assertNotNull(jar, "jar de Minecraft de ModDevGradle");
        try (ZipFile zip = new ZipFile(jar.toFile());
             InputStream in = zip.getInputStream(zip.getEntry("assets/minecraft/textures/entity/" + path + ".png"))) {
            return argb(ImageIO.read(in));
        }
    }

    @Test
    void vaca() throws Exception {
        comparar("cow/cow_temperate", "vaca/vaca.png", AnimalTextureEdit.Kind.COW);
        comparar("cow/cow_temperate_baby", "vaca_cria/vaca_cria.png", AnimalTextureEdit.Kind.COW_BABY);
    }

    @Test
    void oveja() throws Exception {
        comparar("sheep/sheep", "oveja/oveja.png", AnimalTextureEdit.Kind.SHEEP);
        comparar("sheep/sheep_baby", "oveja_cria/oveja_cria.png", AnimalTextureEdit.Kind.SHEEP_BABY);
        comparar("sheep/sheep_wool_undercoat", "oveja/oveja_sublana.png", AnimalTextureEdit.Kind.SHEEP_UNDERCOAT);
    }

    @Test
    void cerdo() throws Exception {
        comparar("pig/pig_temperate", "cerdo/cerdo.png", AnimalTextureEdit.Kind.PIG);
        comparar("pig/pig_cold", "cerdo/cerdo_frio.png", AnimalTextureEdit.Kind.PIG);
        comparar("pig/pig_warm", "cerdo/cerdo_calido.png", AnimalTextureEdit.Kind.PIG);
        comparar("pig/pig_temperate_baby", "cerdo_cria/cerdo_cria.png", AnimalTextureEdit.Kind.PIG_BABY);
    }

    private static BufferedImage edit(BufferedImage vanilla, AnimalTextureEdit.Kind kind) {
        int[] size = AnimalTextureEdit.outputSize(kind, vanilla.getWidth(), vanilla.getHeight());
        BufferedImage out = new BufferedImage(size[0], size[1], BufferedImage.TYPE_INT_ARGB);
        out.getGraphics().drawImage(vanilla, 0, 0, null);
        AnimalTextureEdit.apply(kind, wrap(vanilla), wrap(out));
        return out;
    }

    private static void comparar(String vanilla, String reference, AnimalTextureEdit.Kind kind) throws Exception {
        // Las texturas de referencia derivan de las de Mojang: solo estan en local, no en el repo publico
        File ref = new File("../arte/blockbench/" + reference);
        assumeTrue(ref.isFile(), "Falta la textura de referencia local " + reference);
        BufferedImage expected = argb(ImageIO.read(ref));
        BufferedImage out = edit(vanilla(vanilla), kind);
        assertEquals(expected.getWidth(), out.getWidth(), reference + ": ancho");
        assertEquals(expected.getHeight(), out.getHeight(), reference + ": alto");
        int diff = 0;
        for (int y = 0; y < expected.getHeight(); y++) {
            for (int x = 0; x < expected.getWidth(); x++) {
                int a = expected.getRGB(x, y), b = out.getRGB(x, y);
                // Los pixeles transparentes pueden diferir en el color
                if ((a >>> 24) == 0 && (b >>> 24) == 0) continue;
                if (a != b) diff++;
            }
        }
        assertEquals(0, diff, reference + ": pixeles distintos");
    }

    @Test
    void escalaDoble() throws Exception {
        for (var kind : new Object[][] {{"cow/cow_temperate", AnimalTextureEdit.Kind.COW},
                {"sheep/sheep", AnimalTextureEdit.Kind.SHEEP}, {"pig/pig_temperate_baby", AnimalTextureEdit.Kind.PIG_BABY}}) {
            BufferedImage vanilla = vanilla((String) kind[0]);
            AnimalTextureEdit.Kind k = (AnimalTextureEdit.Kind) kind[1];
            int w = vanilla.getWidth(), h = vanilla.getHeight();
            BufferedImage big = new BufferedImage(w * 2, h * 2, BufferedImage.TYPE_INT_ARGB);
            for (int y = 0; y < h * 2; y++) for (int x = 0; x < w * 2; x++) big.setRGB(x, y, vanilla.getRGB(x / 2, y / 2));
            BufferedImage small = edit(vanilla, k), bigOut = edit(big, k);
            assertEquals(small.getWidth() * 2, bigOut.getWidth());
            for (int y = 0; y < bigOut.getHeight(); y++) {
                for (int x = 0; x < bigOut.getWidth(); x++) {
                    assertEquals(small.getRGB(x / 2, y / 2), bigOut.getRGB(x, y), kind[0] + " pixel " + x + "," + y);
                }
            }
        }
    }
}
