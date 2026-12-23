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
    /** Interior de la boca: lengua (dos tonos) y fondo. */
    private static final int TONGUE = 0xFFB4606A, TONGUE_DARK = 0xFFA05460, MOUTH = 0xFF3E1C22,
            MOUTH_FLOOR = 0xFF2C1317, MOUTH_FLOOR_DARK = 0xFF261013;

    /**
     * Datos de un tipo de textura (ver {@link Recipe}). Coordenadas en pixeles de referencia.
     */
    public enum Kind {
        COW(cow().lid(6, 8, 7, 8)),
        /** Champinaca adulta: como la vaca, pero el ojo es todo negro; el parpado sale del pelo de encima. */
        MOOSHROOM(cow().lid(6, 7, 7, 7)),
        COW_BABY(new Recipe(64).whites(5, 24, 5, 25, 10, 24, 10, 25, 4, 24, 11, 24)
                .painted(new int[][] {{1, 24, 2, 2, 1, 26, 2}, {13, 24, 2, 2, 13, 26, 2}})
                .ears(new int[] {0, 26, 5, 3}, new int[][] {{0, 40, 1, 2, 2, 3, 1, 24}, {8, 40, 1, 2, 2, 8, 13, 24}})
                .lid(5, 24, 4, 24).pupil()
                // Cola (3D, no pintada en Minecraft): dos tramos de pelo y la borla oscura
                .box(20, 40, 1, 3, 1, 0, 26, 5, 3, 100).box(24, 40, 1, 3, 1, 0, 26, 5, 3, 100)
                .box(28, 40, 2, 2, 2, 0, 26, 5, 3, 40)),
        /** Oveja adulta (SheepModel): ojo de 2x1 en la fila 10; orejas pintadas 3x3 a los lados. */
        SHEEP(new Recipe(64).whites(8, 10, 9, 10, 12, 10, 13, 10)
                .painted(new int[][] {{4, 9, 3, 3, 4, 12, 2}, {15, 9, 3, 3, 15, 12, 2}})
                .ears(new int[] {8, 11, 6, 1}, new int[][] {{0, 40, 1, 3, 3, 4, 4, 9}, {8, 40, 1, 3, 3, 8, 15, 9}})
                .lid(8, 9, 9, 9).pupil()
                // Cola: de la piel de la cara
                .box(20, 40, 2, 3, 1, 8, 11, 6, 1, 100)),
        /** Cria de oveja (BabySheepModel): ojo de 1 pixel; no tiene orejas pintadas. */
        SHEEP_BABY(new Recipe(64).whites(5, 7, 9, 7)
                .ears(new int[] {6, 7, 3, 1}, new int[][] {{0, 40, 1, 1, 2, 3, 7, 8}, {8, 40, 1, 1, 2, 8, 7, 8}})
                .lid(5, 6, 5, 6).pupil()
                .box(20, 40, 1, 2, 1, 6, 7, 3, 1, 100)),
        /** Lana (adulta): se agranda y lleva la lana de la cola, del lomo. */
        SHEEP_WOOL(new Recipe(64).box(20, 40, 2, 3, 1, 42, 14, 6, 8, 100)),
        /** Lana de la cria. */
        SHEEP_WOOL_BABY(new Recipe(64).box(20, 40, 1, 2, 1, 15, 10, 6, 4, 100)),
        /** Subcapa de lana: se tapan los huecos de las orejas pintadas. */
        SHEEP_UNDERCOAT(new Recipe(64).painted(new int[][] {{4, 9, 3, 3, 4, 12, 2}, {15, 9, 3, 3, 15, 12, 2}})),
        /** Cerdo adulto (templado, calido y frio): ojo de 2x1 en la fila 11; orejas pintadas en 4-6 y 17-19, filas 10-13; cola enroscada pintada detras. */
        PIG(new Recipe(64).whites(8, 11, 9, 11, 14, 11, 15, 11)
                .painted(new int[][] {{4, 10, 3, 4, 4, 8, 2}, {17, 10, 3, 4, 17, 8, 2}, {49, 10, 4, 3, 49, 8, 2}})
                .ears(new int[] {9, 1, 6, 4}, new int[][] {{0, 40, 1, 4, 3, 4, 4, 10}, {8, 40, 1, 4, 3, 8, 17, 10}})
                .lid(8, 10, 9, 10).pupil()
                .box(20, 40, 1, 1, 2, 9, 1, 6, 4, 100).box(26, 40, 1, 2, 1, 9, 1, 6, 4, 100)
                .box(30, 40, 1, 1, 1, 9, 1, 6, 4, 100)),
        /** Cria de cerdo (textura de 32x32): ojo de 1 pixel; orejas pintadas 3x3 en 2-4 y 14-16, filas 22-24. */
        PIG_BABY(new Recipe(32).whites(7, 23, 11, 23)
                .painted(new int[][] {{2, 22, 3, 3, 2, 25, 1}, {14, 22, 3, 3, 14, 25, 1}, {26, 10, 4, 3, 26, 13, 1}})
                .ears(new int[] {7, 16, 5, 3}, new int[][] {{0, 40, 1, 3, 3, 4, 2, 22}, {8, 40, 1, 3, 3, 8, 14, 22}})
                .lid(7, 22, 7, 22).pupil()
                .box(20, 40, 1, 1, 1, 7, 16, 5, 3, 100).box(24, 40, 1, 1, 1, 7, 16, 5, 3, 100)),
        /**
         * Cabra adulta (GoatModel): ojo de 1x2 (negro sobre blanco) en los lados del hocico; solo
         * parpado, del pelo de encima. Cola corta (no esta en Minecraft) en la zona libre (52,17).
         */
        GOAT(new Recipe(64).lid(37, 57).lidAt(52, 22).box(52, 17, 2, 3, 1, 20, 18, 8, 4, 100).darkMouth(56, 0)),
        /** Cria de cabra (BabyGoatModel): ojo de 1 pixel en los lados de la cabeza. */
        GOAT_BABY(new Recipe(64).lid(2, 6).lidAt(40, 40).box(44, 40, 1, 2, 1, 21, 7, 6, 2, 100).darkMouth(60, 62)),
        /**
         * Caballo, burro y mula adultos (AbstractEquineModel; el caballo, con sus marcas ya encima): ojo
         * de 2x1 en los lados de la cabeza, blanco detras y negro delante. El negro pasa a la pupila;
         * parpado y pupila en la zona libre de arriba.
         */
        HORSE(new Recipe(64).whites(4, 21, 15, 21).lid(3, 20, 4, 20).lidAt(0, 0).pupilAt(4, 0).darkMouth(56, 0)),
        /** Cria de caballo (BabyHorseModel): como la adulta, en la fila 10. */
        HORSE_BABY(new Recipe(64).whites(3, 10, 20, 10).lid(2, 9, 3, 9).lidAt(32, 13).pupilAt(35, 13).darkMouth(60, 62)),
        /** Cria de burro y de mula (BabyDonkeyModel): ojo negro de un pixel; solo parpado. */
        DONKEY_BABY(new Recipe(64).lid(3, 9).lidAt(50, 13).darkMouth(60, 62)),
        /** Llama (128x64): parpado de pelo sobre el ojo de 2x2 y cola corta nueva, de lana del lomo. */
        LLAMA(new Recipe(128).lid(7, 20, 8, 20).lidAt(80, 0).box(84, 0, 2, 3, 1, 40, 14, 8, 6, 100).darkMouth(124, 62)),
        LLAMA_BABY(new Recipe(64).lid(5, 4).lidAt(32, 0).box(36, 0, 1, 2, 1, 14, 21, 8, 6, 100).darkMouth(60, 62)),
        /** Camello (128x128): parpado de la raya del ojo, dos pixeles de lado y uno delante. */
        CAMEL(new Recipe(128).lid(26, 7, 27, 7, 28, 7).lidAt(16, 0).mouth(124, 126)),
        CAMEL_BABY(new Recipe(64).lid(3, 5, 4, 5).lidAt(16, 0).mouth(60, 62));

        public final int ref;
        final Recipe recipe;

        Kind(Recipe recipe) {
            this.ref = recipe.ref;
            this.recipe = recipe;
        }

        /** Escala de una textura de {@code width} pixeles de ancho. */
        public int scale(int width) {
            return Math.max(1, width / ref);
        }
    }

    /** La vaca adulta (CowModel) sin el parpado: ojos 2x2, orejas pintadas 3x4 a los lados de la cabeza. */
    private static Recipe cow() {
        return new Recipe(64).whites(6, 8, 6, 9, 7, 8, 7, 9, 12, 8, 12, 9, 13, 8, 13, 9)
                .painted(new int[][] {{1, 7, 3, 4, 1, 11, 3}, {16, 7, 3, 4, 16, 11, 3}})
                .ears(new int[] {20, 10, 6, 4}, new int[][] {{0, 40, 1, 4, 3, 4, 1, 7}, {8, 40, 1, 4, 3, 8, 16, 7}})
                .pupil()
                // Cola (3D, no pintada en Minecraft): tres tramos de pelo del lomo y la borla oscura
                .box(20, 40, 1, 4, 1, 20, 10, 6, 4, 100).box(24, 40, 1, 4, 1, 20, 10, 6, 4, 100)
                .box(28, 40, 1, 3, 1, 20, 10, 6, 4, 100).box(32, 40, 2, 3, 2, 20, 10, 6, 4, 40);
    }

    /**
     * Receta de una textura.
     *
     * <ul>
     * <li>{@code whites}: pixeles {x, y} del ojo que pasan a blanco.</li>
     * <li>{@code painted}: zonas pintadas (orejas, cola) -> pelo: {x, y, ancho, alto, fx, fy, fh}; cada
     *     (x+c, y+r) se copia de (fx+c, fy + r % fh).</li>
     * <li>{@code fur} y {@code ears}: orejas nuevas, {ox, oy, w, h, d, caraX, dibujoX, dibujoY}, todas de
     *     pelo del rectangulo {@code fur} {x, y, ancho, alto} con el dibujo en la cara interior.</li>
     * <li>{@code lid}: pixeles {x, y} cuyo color va al parpado ({@code lidAt}, uno por columna).</li>
     * <li>{@code pupil}: pixel negro en {@code pupilAt}.</li>
     * <li>{@code boxes}: piezas nuevas sin dibujo (colas): caja {ox, oy, w, h, d} en box UV, toda de pelo
     *     del rectangulo {fx, fy, fw, fh}, con el color al {@code shade} por ciento (la borla, oscura).</li>
     * </ul>
     */
    public static final class Recipe {
        final int ref;
        int[][] whites = new int[0][], painted = new int[0][], ears = new int[0][], lid = new int[0][], boxes = new int[0][];
        int[] fur;
        boolean pupil;
        int lidX = 16, lidY = 40, pupilX = 18, pupilY = 40, mouthX = -1, mouthY = -1;
        boolean darkMouth;
        /** Lado de la salida (pixeles de referencia). */
        int outW = SIZE, outH = SIZE;

        public Recipe(int ref) {
            this.ref = ref;
        }

        Recipe whites(int... xy) { whites = pts(xy); return this; }
        Recipe painted(int[][] p) { painted = p; return this; }
        Recipe ears(int[] fur, int[][] ears) { this.fur = fur; this.ears = ears; return this; }
        Recipe lid(int... xy) { lid = pts(xy); return this; }
        Recipe lidAt(int x, int y) { lidX = x; lidY = y; return this; }
        Recipe pupil() { pupil = true; return this; }
        Recipe pupilAt(int x, int y) { pupil = true; pupilX = x; pupilY = y; return this; }
        Recipe out(int w, int h) { outW = w; outH = h; return this; }
        /** Interior de la boca (0.33.0; desde la 0.34.0 solo el camello): lengua 2x2 en (x, y) y fondo oscuro 2x2 en (x + 2, y); lo usa tools/bocas.py. */
        Recipe mouth(int x, int y) { mouthX = x; mouthY = y; return this; }
        /** Boca entreabierta sin lengua a la vista (0.39.0): como {@link #mouth}, pero el suelo de la boca tambien es oscuro. */
        Recipe darkMouth(int x, int y) { mouthX = x; mouthY = y; darkMouth = true; return this; }

        Recipe box(int ox, int oy, int w, int h, int d, int fx, int fy, int fw, int fh, int shade) {
            int[][] b = java.util.Arrays.copyOf(boxes, boxes.length + 1);
            b[boxes.length] = new int[] {ox, oy, w, h, d, fx, fy, fw, fh, shade};
            boxes = b;
            return this;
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
        return new int[] {Math.max(width, kind.recipe.outW * s), Math.max(height, kind.recipe.outH * s)};
    }

    /**
     * Aplica los cambios de {@code src} (sin tocar) en {@code dst}, que debe tener ya una copia de
     * {@code src} arriba a la izquierda y el tamano de {@link #outputSize}.
     */
    public static void apply(Kind kind, Pixels src, Pixels dst) {
        Recipe r = kind.recipe;
        Edit e = new Edit(src, dst, kind.scale(src.width()));
        for (int[] p : r.whites) e.fill(p[0], p[1], WHITE);
        for (int[] p : r.painted) {
            for (int y = 0; y < p[3]; y++) {
                for (int c = 0; c < p[2]; c++) e.copy(p[4] + c, p[5] + y % p[6], p[0] + c, p[1] + y, false);
            }
        }
        if (r.ears.length > 0) {
            int[] fur = furSource(r.fur[0], r.fur[1], r.fur[2], r.fur[3]);
            for (int[] o : r.ears) earRegion(e, o[0], o[1], o[2], o[3], o[4], fur, o[6], o[7], o[5]);
        }
        for (int i = 0; i < r.lid.length; i++) e.copy(r.lid[i][0], r.lid[i][1], r.lidX + i, r.lidY, false);
        if (r.pupil) e.fill(r.pupilX, r.pupilY, BLACK);
        for (int[] b : r.boxes) {
            int[] fur = furSource(b[5], b[6], b[7], b[8]);
            furBox(e, b[0], b[1], b[2], b[3], b[4], fur, b[9]);
        }
        if (r.mouthX >= 0) {
            for (int y = 0; y < 2; y++) {
                for (int x = 0; x < 2; x++) {
                    e.fill(r.mouthX + x, r.mouthY + y, r.darkMouth ? ((x + y) % 2 == 0 ? MOUTH_FLOOR : MOUTH_FLOOR_DARK)
                            : (x + y) % 2 == 0 ? TONGUE : TONGUE_DARK);
                    e.fill(r.mouthX + 2 + x, r.mouthY + y, MOUTH);
                }
            }
        }
    }

    /** Caja w x h x d en box UV en (ox, oy), toda de pelo, al {@code shade} por ciento de su color. */
    private static void furBox(Edit e, int ox, int oy, int w, int h, int d, int[] fur, int shade) {
        int n = fur.length / 2, k = 0;
        for (int y = oy; y < oy + d + h; y++) {
            for (int x = ox; x < ox + 2 * d + 2 * w; x++) {
                int i = k % n;
                e.copy(fur[i * 2], fur[i * 2 + 1], x, y, false);
                if (shade != 100) e.shade(x, y, shade);
                k += 5;
            }
        }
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

        /** Oscurece un pixel (un bloque) al {@code percent} por ciento. */
        void shade(int x, int y, int percent) {
            for (int dy = 0; dy < s; dy++) {
                for (int dx = 0; dx < s; dx++) {
                    int v = dst.get(x * s + dx, y * s + dy);
                    int r = ((v >> 16) & 0xFF) * percent / 100, g = ((v >> 8) & 0xFF) * percent / 100, b = (v & 0xFF) * percent / 100;
                    dst.set(x * s + dx, y * s + dy, (v & 0xFF000000) | (r << 16) | (g << 8) | b);
                }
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
