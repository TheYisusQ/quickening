package dev.ecotone.wildlife.anim;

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

/**
 * La textura que compone el mod en tiempo de ejecucion debe salir igual que la de referencia del
 * repo ({@code arte/blockbench/vaca/vaca.png}, hecha con {@code vaca_ojos_orejas.py}).
 */
class CowTextureEditTest {
    private static CowTextureEdit.Pixels wrap(BufferedImage im) {
        return new CowTextureEdit.Pixels() {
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

    /** La textura de Minecraft, del jar que prepara ModDevGradle (no esta en el classpath de pruebas). */
    private static BufferedImage vanilla() throws Exception {
        Path jar;
        try (var files = Files.list(Path.of("build/moddev/artifacts"))) {
            jar = files.filter(p -> p.getFileName().toString().endsWith("-merged.jar")).findFirst().orElse(null);
        }
        assertNotNull(jar, "jar de Minecraft de ModDevGradle");
        try (ZipFile zip = new ZipFile(jar.toFile());
             InputStream in = zip.getInputStream(zip.getEntry("assets/minecraft/textures/entity/cow/cow_temperate.png"))) {
            return argb(ImageIO.read(in));
        }
    }

    @Test
    void igualQueLaReferencia() throws Exception {
        BufferedImage vanilla = vanilla();
        BufferedImage expected = argb(ImageIO.read(new File("../arte/blockbench/vaca/vaca.png")));
        BufferedImage out = argb(vanilla);
        CowTextureEdit.apply(wrap(vanilla), wrap(out));
        int diff = 0;
        for (int y = 0; y < expected.getHeight(); y++) {
            for (int x = 0; x < expected.getWidth(); x++) {
                int a = expected.getRGB(x, y), b = out.getRGB(x, y);
                // Los pixeles transparentes pueden diferir en el color
                if ((a >>> 24) == 0 && (b >>> 24) == 0) continue;
                if (a != b) diff++;
            }
        }
        assertEquals(0, diff, "pixeles distintos");
    }

    @Test
    void escalaDoble() throws Exception {
        BufferedImage vanilla = vanilla();
        BufferedImage big = new BufferedImage(128, 128, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 128; y++) for (int x = 0; x < 128; x++) big.setRGB(x, y, vanilla.getRGB(x / 2, y / 2));
        BufferedImage small = argb(vanilla);
        CowTextureEdit.apply(wrap(vanilla), wrap(small));
        BufferedImage bigOut = argb(big);
        CowTextureEdit.apply(wrap(big), wrap(bigOut));
        for (int y = 0; y < 128; y++) {
            for (int x = 0; x < 128; x++) {
                assertEquals(small.getRGB(x / 2, y / 2), bigOut.getRGB(x, y), "pixel " + x + "," + y);
            }
        }
    }
}
