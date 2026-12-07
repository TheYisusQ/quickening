package dev.ecotone.wildlife.anim;

/**
 * Cambios que el modelo animado de la vaca necesita en la textura de Minecraft (los mismos que
 * {@code arte/herramientas/vaca_ojos_orejas.py}): ojos en blanco, orejas pintadas convertidas en
 * pelo, orejas en su sitio nuevo con el rosa en la cara interior, parpado y pupila.
 *
 * <p>Trabaja sobre una imagen cualquiera ({@link Pixels}) para poder probarse sin el juego. Las
 * coordenadas son de la textura de 64 pixeles de ancho; con paquetes de recursos de mas resolucion
 * cada pixel es un bloque de {@code escala x escala}.
 */
public final class CowTextureEdit {
    private CowTextureEdit() {}

    /** Imagen ARGB. */
    public interface Pixels {
        int width();
        int height();
        int get(int x, int y);
        void set(int x, int y, int argb);
    }

    /** Alto minimo (en pixeles de 64) que necesita la textura editada. */
    public static final int MIN_HEIGHT = 48;

    private static final int WHITE = 0xFFFFFFFF;
    private static final int BLACK = 0xFF000000;

    /**
     * Aplica los cambios de {@code src} (sin tocar) en {@code dst}, que debe tener ya una copia de
     * {@code src} y al menos {@link #MIN_HEIGHT} pixeles de alto (en escala).
     */
    public static void apply(Pixels src, Pixels dst) {
        int s = Math.max(1, src.width() / 64);
        Edit e = new Edit(src, dst, s);

        // 1) Ojos: zona 2x2 de cada ojo en blanco (cara frontal de la cabeza)
        for (int x : new int[] {6, 7, 12, 13}) {
            for (int y = 8; y <= 9; y++) e.fill(x, y, WHITE);
        }
        // 2) Orejas pintadas de la cabeza -> pelo (copia de las filas de pelo de debajo)
        for (int x0 : new int[] {1, 16}) {
            for (int r = 0; r < 4; r++) {
                for (int c = 0; c < 3; c++) e.copy(x0 + c, 11 + (r % 3), x0 + c, 7 + r, false);
            }
        }
        // 3) Orejas nuevas en box UV (caja 1x4x3): pelo de la nuca y el dibujo de la oreja, en
        // espejo, en la cara interior. Oreja derecha (+x): cara oeste; izquierda: cara este.
        earRegion(e, 0, 40, 1, 4);
        earRegion(e, 8, 40, 16, 8);
        // 4) Parpado (mismo gris que el ojo de Minecraft) y pupila negra
        e.copy(6, 8, 16, 40, false);
        e.copy(7, 8, 17, 40, false);
        e.fill(18, 40, BLACK);
    }

    /**
     * @param earX  columna del dibujo de la oreja en la cabeza (filas 7-10)
     * @param faceX columna donde va el dibujo dentro de la region de la oreja
     */
    private static void earRegion(Edit e, int ox, int oy, int earX, int faceX) {
        int k = 0;
        for (int y = oy; y < oy + 7; y++) {
            for (int x = ox; x < ox + 8; x++) {
                int i = k % 24; // pelo de la nuca: 6x4 pixeles desde (20,10)
                e.copy(20 + i % 6, 10 + i / 6, x, y, false);
                k += 5;
            }
        }
        for (int r = 0; r < 4; r++) {
            for (int c = 0; c < 3; c++) e.copy(earX + 2 - c, 7 + r, faceX + c, oy + 3 + r, true);
        }
    }

    private record Edit(Pixels src, Pixels dst, int s) {
        void fill(int x, int y, int argb) {
            for (int dy = 0; dy < s; dy++) {
                for (int dx = 0; dx < s; dx++) dst.set(x * s + dx, y * s + dy, argb);
            }
        }

        /** Copia un pixel (un bloque, en escala); {@code mirror} lo voltea en horizontal. */
        void copy(int sx, int sy, int x, int y, boolean mirror) {
            for (int dy = 0; dy < s; dy++) {
                for (int dx = 0; dx < s; dx++) {
                    int from = mirror ? s - 1 - dx : dx;
                    dst.set(x * s + dx, y * s + dy, src.get(sx * s + from, sy * s + dy));
                }
            }
        }
    }
}
