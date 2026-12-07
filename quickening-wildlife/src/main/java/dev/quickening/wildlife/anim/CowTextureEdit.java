package dev.quickening.wildlife.anim;

/**
 * Cambios que el modelo animado de la vaca (adulta o cria) necesita en la textura de Minecraft (los
 * mismos que {@code arte/herramientas/textura_vaca.py}): ojos en blanco, orejas pintadas convertidas
 * en pelo, orejas en su sitio nuevo con el rosa en la cara interior, parpado y pupila.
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
    public static void apply(Pixels src, Pixels dst, boolean baby) {
        if (baby) applyBaby(src, dst);
        else apply(src, dst);
    }

    /** Vaca adulta ({@code CowModel}). */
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
        int[] nape = furSource(20, 10, 6, 4);
        earRegion(e, 0, 40, 1, 4, 3, nape, 1, 7, 4);
        earRegion(e, 8, 40, 1, 4, 3, nape, 16, 7, 8);
        // 4) Parpado (mismo gris que el ojo de Minecraft) y pupila negra
        e.copy(6, 8, 16, 40, false);
        e.copy(7, 8, 17, 40, false);
        e.fill(18, 40, BLACK);
    }

    /**
     * Cria ({@code BabyCowModel}, cabeza 6x6x5 en (0,18)). Su ojo dobla la esquina de la cabeza: una
     * columna en la cara de delante (x=5 y x=10, filas 24-25) y el pixel de arriba en la del lado
     * (x=4 y x=11, fila 24). La oreja pintada es de 2x2 (columnas 1-2 y 13-14, filas 24-25).
     */
    public static void applyBaby(Pixels src, Pixels dst) {
        int s = Math.max(1, src.width() / 64);
        Edit e = new Edit(src, dst, s);
        // 1) Ojos en blanco
        for (int x : new int[] {5, 10}) {
            for (int y = 24; y <= 25; y++) e.fill(x, y, WHITE);
        }
        e.fill(4, 24, WHITE);
        e.fill(11, 24, WHITE);
        // 2) Orejas pintadas -> pelo de debajo
        for (int x0 : new int[] {1, 13}) {
            for (int r = 0; r < 2; r++) {
                for (int c = 0; c < 2; c++) e.copy(x0 + c, 26 + r, x0 + c, 24 + r, false);
            }
        }
        // 3) Orejas nuevas (caja 1x2x2): pelo del lado de la cabeza y el dibujo en la cara interior
        int[] side = furSource(0, 26, 5, 3);
        earRegion(e, 0, 40, 1, 2, 2, side, 1, 24, 3);
        earRegion(e, 8, 40, 1, 2, 2, side, 13, 24, 8);
        // 4) Parpado (delante y lado, color de la fila de arriba del ojo) y pupila
        e.copy(5, 24, 16, 40, false);
        e.copy(4, 24, 17, 40, false);
        e.fill(18, 40, BLACK);
    }

    /** Pixeles de pelo de donde se rellenan las orejas: {x, y} de cada uno, por filas. */
    private static int[] furSource(int x0, int y0, int w, int h) {
        int[] out = new int[w * h * 2];
        for (int r = 0, i = 0; r < h; r++) {
            for (int c = 0; c < w; c++, i++) { out[i * 2] = x0 + c; out[i * 2 + 1] = y0 + r; }
        }
        return out;
    }

    /**
     * Region de una oreja en box UV (caja w x h x d en (ox, oy)): todo de pelo y el dibujo de la
     * oreja (d x h pixeles desde (earX, earY) en la cabeza), en espejo, en la cara interior.
     *
     * @param faceX columna donde empieza la cara interior dentro de la textura
     */
    private static void earRegion(Edit e, int ox, int oy, int w, int h, int d, int[] fur,
                                  int earX, int earY, int faceX) {
        int n = fur.length / 2, k = 0;
        for (int y = oy; y < oy + d + h; y++) {
            for (int x = ox; x < ox + 2 * d + 2 * w; x++) {
                int i = k % n;
                e.copy(fur[i * 2], fur[i * 2 + 1], x, y, false);
                k += 5;
            }
        }
        for (int r = 0; r < h; r++) {
            for (int c = 0; c < d; c++) e.copy(earX + d - 1 - c, earY + r, faceX + c, oy + d + r, true);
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
