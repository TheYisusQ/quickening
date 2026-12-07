package dev.quickening.wildlife.anim;

/**
 * Cambios que los modelos animados (vaca, oveja y cerdo; adultos y crias) necesitan en la textura de
 * Minecraft: ojos en blanco, orejas pintadas convertidas en pelo, orejas en su sitio nuevo con el
 * dibujo en la cara interior, parpado y pupila. Son los mismos que {@code arte/herramientas/textura_animal.py},
 * con los mismos datos (un {@link Kind} por cada tipo de alli).
 *
 * <p>Trabaja sobre una imagen cualquiera ({@link Pixels}) para poder probarse sin el juego. Las
 * coordenadas son de la textura de referencia ({@link Kind#ref} de ancho: 64, o 32 en la cria de
 * cerdo); con paquetes de recursos de mas resolucion cada pixel es un bloque de {@code escala x escala}.
 * La salida mide {@link #SIZE}x{@link #SIZE} pixeles de referencia (en escala): lo que falta queda
 * transparente y la zona libre de abajo, desde (0,40), lleva las orejas, el parpado y la pupila.
 */
public final class AnimalTextureEdit {
    private AnimalTextureEdit() {}

    /** Imagen ARGB. */
    public interface Pixels {
        int width();
        int height();
        int get(int x, int y);
        void set(int x, int y, int argb);
    }

    /** Lado de la textura editada, en pixeles de referencia. */
    public static final int SIZE = 64;

    private static final int WHITE = 0xFFFFFFFF;
    private static final int BLACK = 0xFF000000;

    /**
     * Datos de un tipo de textura.
     *
     * @param whites  pixeles {x, y} del ojo que pasan a blanco
     * @param painted orejas pintadas -> pelo: {x, y, ancho, alto, fx, fy, fh}; cada (x+c, y+r) se copia de (fx+c, fy + r % fh)
     * @param fur     rectangulo {x, y, ancho, alto} de donde sale el pelo de las orejas nuevas
     * @param ears    orejas nuevas: {ox, oy, w, h, d, caraX, dibujoX, dibujoY}
     * @param lid     pixeles {x, y} cuyo color va a (16,40), (17,40)...
     */
    public enum Kind {
        COW(64, pts(6, 8, 6, 9, 7, 8, 7, 9, 12, 8, 12, 9, 13, 8, 13, 9),
                new int[][] {{1, 7, 3, 4, 1, 11, 3}, {16, 7, 3, 4, 16, 11, 3}}, new int[] {20, 10, 6, 4},
                new int[][] {{0, 40, 1, 4, 3, 4, 1, 7}, {8, 40, 1, 4, 3, 8, 16, 7}}, pts(6, 8, 7, 8), true),
        COW_BABY(64, pts(5, 24, 5, 25, 10, 24, 10, 25, 4, 24, 11, 24),
                new int[][] {{1, 24, 2, 2, 1, 26, 2}, {13, 24, 2, 2, 13, 26, 2}}, new int[] {0, 26, 5, 3},
                new int[][] {{0, 40, 1, 2, 2, 3, 1, 24}, {8, 40, 1, 2, 2, 8, 13, 24}}, pts(5, 24, 4, 24), true),
        /** Oveja adulta (SheepModel): ojo de 2x1 en la fila 10; orejas pintadas 3x3 a los lados. */
        SHEEP(64, pts(8, 10, 9, 10, 12, 10, 13, 10),
                new int[][] {{4, 9, 3, 3, 4, 12, 2}, {15, 9, 3, 3, 15, 12, 2}}, new int[] {8, 11, 6, 1},
                new int[][] {{0, 40, 1, 3, 3, 4, 4, 9}, {8, 40, 1, 3, 3, 8, 15, 9}}, pts(8, 9, 9, 9), true),
        /** Cria de oveja (BabySheepModel): ojo de 1 pixel; no tiene orejas pintadas. */
        SHEEP_BABY(64, pts(5, 7, 9, 7), new int[0][], new int[] {6, 7, 3, 1},
                new int[][] {{0, 40, 1, 1, 2, 3, 7, 8}, {8, 40, 1, 1, 2, 8, 7, 8}}, pts(5, 6, 5, 6), true),
        /** Lana (adulta y cria): solo se agranda. */
        SHEEP_WOOL(64, new int[0][], new int[0][], null, new int[0][], new int[0][], false),
        /** Subcapa de lana: se tapan los huecos de las orejas pintadas. */
        SHEEP_UNDERCOAT(64, new int[0][], new int[][] {{4, 9, 3, 3, 4, 12, 2}, {15, 9, 3, 3, 15, 12, 2}}, null,
                new int[0][], new int[0][], false),
        /** Cerdo adulto (templado, calido y frio): ojo de 2x1 en la fila 11; orejas pintadas en 4-6 y 17-19, filas 10-13. */
        PIG(64, pts(8, 11, 9, 11, 14, 11, 15, 11),
                new int[][] {{4, 10, 3, 4, 4, 8, 2}, {17, 10, 3, 4, 17, 8, 2}}, new int[] {9, 1, 6, 4},
                new int[][] {{0, 40, 1, 4, 3, 4, 4, 10}, {8, 40, 1, 4, 3, 8, 17, 10}}, pts(8, 10, 9, 10), true),
        /** Cria de cerdo (textura de 32x32): ojo de 1 pixel; orejas pintadas 3x3 en 2-4 y 14-16, filas 22-24. */
        PIG_BABY(32, pts(7, 23, 11, 23),
                new int[][] {{2, 22, 3, 3, 2, 25, 1}, {14, 22, 3, 3, 14, 25, 1}}, new int[] {7, 16, 5, 3},
                new int[][] {{0, 40, 1, 3, 3, 4, 2, 22}, {8, 40, 1, 3, 3, 8, 14, 22}}, pts(7, 22, 7, 22), true);

        public final int ref;
        final int[][] whites, painted, ears, lid;
        final int[] fur;
        final boolean pupil;

        Kind(int ref, int[][] whites, int[][] painted, int[] fur, int[][] ears, int[][] lid, boolean pupil) {
            this.ref = ref;
            this.whites = whites;
            this.painted = painted;
            this.fur = fur;
            this.ears = ears;
            this.lid = lid;
            this.pupil = pupil;
        }

        /** Escala de una textura de {@code width} pixeles de ancho. */
        public int scale(int width) {
            return Math.max(1, width / ref);
        }
    }

    private static int[][] pts(int... xy) {
        int[][] out = new int[xy.length / 2][];
        for (int i = 0; i < out.length; i++) out[i] = new int[] {xy[i * 2], xy[i * 2 + 1]};
        return out;
    }

    /** Ancho y alto de la textura editada para una original de {@code width} x {@code height}. */
    public static int[] outputSize(Kind kind, int width, int height) {
        int s = kind.scale(width);
        return new int[] {Math.max(width, SIZE * s), Math.max(height, SIZE * s)};
    }

    /**
     * Aplica los cambios de {@code src} (sin tocar) en {@code dst}, que debe tener ya una copia de
     * {@code src} arriba a la izquierda y el tamano de {@link #outputSize}.
     */
    public static void apply(Kind kind, Pixels src, Pixels dst) {
        Edit e = new Edit(src, dst, kind.scale(src.width()));
        for (int[] p : kind.whites) e.fill(p[0], p[1], WHITE);
        for (int[] p : kind.painted) {
            for (int r = 0; r < p[3]; r++) {
                for (int c = 0; c < p[2]; c++) e.copy(p[4] + c, p[5] + r % p[6], p[0] + c, p[1] + r, false);
            }
        }
        if (kind.ears.length > 0) {
            int[] fur = furSource(kind.fur[0], kind.fur[1], kind.fur[2], kind.fur[3]);
            for (int[] o : kind.ears) earRegion(e, o[0], o[1], o[2], o[3], o[4], fur, o[6], o[7], o[5]);
        }
        for (int i = 0; i < kind.lid.length; i++) e.copy(kind.lid[i][0], kind.lid[i][1], 16 + i, 40, false);
        if (kind.pupil) e.fill(18, 40, BLACK);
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
                    int px = sx * s + from, py = sy * s + dy;
                    // Fuera de la original (no pasa con las texturas de Minecraft): transparente
                    int v = px < src.width() && py < src.height() ? src.get(px, py) : 0;
                    dst.set(x * s + dx, y * s + dy, v);
                }
            }
        }
    }
}
