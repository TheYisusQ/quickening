package dev.quickening.wildlife.cattle;

import dev.quickening.wildlife.cattle.CowCoat.Color;
import dev.quickening.wildlife.cattle.CowCoat.Pattern;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Forma y textura de una vaca concreta, calculadas a partir de su semilla, su edad, su color y su
 * sexo. No lleva ningun pixel de Minecraft: todo se pinta aqui. Es Java puro (sin clases del juego),
 * asi que se puede calcular en otro hilo y probar sin arrancar Minecraft.
 *
 * <p>Las manchas salen de un campo continuo en el espacio de la adulta, el mismo a cualquier edad: la
 * cria nace con las que tendra de mayor. La forma cambia hueso a hueso, cada uno a su ritmo; la
 * textura se repinta en cinco etapas para que el pixel mida casi siempre lo mismo.
 *
 * <p>Medidas en pixeles del modelo (1/16 de bloque), con +X hacia la derecha del animal, +Y arriba y
 * -Z delante, y giros en grados: el convenio interno de GeckoLib.
 */
public final class CowShape {
    /** Lado de la textura. */
    public static final int SIZE = 128;
    /** Escalones de edad con forma propia: de 0 (recien nacida) a este (adulta). */
    public static final int GROWN = 15;

    /** Capa que lleva encima: ninguna o las setas de la champinaca. */
    public enum Kind { COW, RED_MOOSHROOM, BROWN_MOOSHROOM }

    /**
     * De que depende el aspecto.
     *
     * @param seed   de 0 a {@link #SEEDS}: manchas, cuernos y setas
     * @param growth de 0 a {@link #GROWN}
     * @param build  corpulencia de un macho en decimas (10 = 1,0); 0 en las hembras
     */
    public record Key(int seed, int growth, Kind kind, Color color, Pattern pattern, boolean horned, int build) {}

    public static final int SEEDS = 1_000_000;

    /** La semilla del animal, reducida al margen que usa el dibujo. */
    public static int seed(long value) {
        long v = value * 0x9E3779B97F4A7C15L;
        return (int) Math.floorMod(v ^ (v >>> 32), (long) SEEDS);
    }

    public static final class Bone {
        public final String name;
        public final Bone parent;
        public final double[] pivot, rotation;
        /** Pivote en la adulta, del que salen los tamanos de las demas edades. */
        private final double[] rest;

        Bone(String name, Bone parent, double[] pivot, double[] rotation) {
            this.name = name;
            this.parent = parent;
            this.rest = pivot;
            this.pivot = pivot.clone();
            this.rotation = rotation;
        }
    }

    /** Un cubo; {@code uv} trae por cada cara (en el orden de {@link Face}) x, y, ancho y alto en la textura. */
    public static final class Cube {
        public final Bone bone;
        public final String name;
        public final double[] from, to;
        public final double[][] uv = new double[6][];

        Cube(Bone bone, String name, double[] from, double[] to) {
            this.bone = bone;
            this.name = name;
            this.from = from;
            this.to = to;
        }

        /** Punto de la cara {@code f} que toca la esquina (s, t) de su trozo de textura, de 0 a 1 desde arriba a la izquierda. */
        public double[] point(Face f, double s, double t) {
            return CowShape.point(f, from, to, s, t);
        }
    }

    public enum Face { EAST, NORTH, WEST, SOUTH, UP, DOWN }

    private interface Paint {
        int at(Face f, double x, double y, double z);
    }

    public final Key key;
    public final Map<String, Bone> bones = new LinkedHashMap<>();
    public final List<Cube> cubes = new ArrayList<>();
    /** Textura, {@link #SIZE} x {@link #SIZE}, en ARGB. */
    public final int[] pixels = new int[SIZE * SIZE];

    // --- Tonos, de oscuro a claro -----------------------------------------------------------------

    private static final int[] WHITE = {rgb(150, 141, 132), rgb(168, 160, 151), rgb(184, 177, 168), rgb(198, 192, 184), rgb(209, 204, 197), rgb(219, 215, 209), rgb(228, 225, 220)};
    private static final int[] CREAM = {rgb(158, 134, 104), rgb(174, 151, 120), rgb(189, 167, 136), rgb(202, 182, 152), rgb(213, 195, 167), rgb(222, 206, 180), rgb(230, 216, 193)};
    private static final int[] FAWN = {rgb(98, 66, 40), rgb(116, 80, 49), rgb(134, 94, 59), rgb(151, 108, 70), rgb(167, 123, 82), rgb(181, 138, 96), rgb(194, 153, 111)};
    private static final int[] RED_SHROOM = {rgb(98, 18, 20), rgb(116, 22, 23), rgb(134, 27, 27), rgb(150, 33, 31), rgb(165, 41, 37), rgb(179, 52, 45), rgb(193, 66, 56)};
    private static final int[] BROWN_SHROOM = {rgb(84, 62, 46), rgb(98, 73, 55), rgb(112, 85, 65), rgb(126, 97, 75), rgb(140, 109, 86), rgb(154, 122, 98), rgb(168, 136, 111)};
    private static final int PINK = rgb(222, 160, 150), PINK_MID = rgb(196, 132, 124), PINK_DARK = rgb(172, 108, 104), MOUTH = rgb(44, 22, 22);
    private static final int[] HOOF = {rgb(28, 24, 23), rgb(40, 35, 33), rgb(54, 48, 45)};
    private static final int[] HORN = {rgb(96, 84, 72), rgb(140, 126, 106), rgb(182, 169, 144), rgb(200, 188, 163), rgb(222, 213, 191), rgb(150, 138, 120), rgb(92, 83, 76), rgb(52, 46, 44)};
    private static final int[] STEM = {rgb(196, 186, 166), rgb(214, 205, 186), rgb(228, 221, 205)};
    private static final int[] RED_CAP = {rgb(150, 24, 24), rgb(176, 32, 30), rgb(198, 42, 37), rgb(216, 58, 48)};
    private static final int[] BROWN_CAP = {rgb(92, 60, 40), rgb(112, 74, 49), rgb(131, 89, 60), rgb(150, 106, 74)};

    private static int[] tones(Color c) {
        return switch (c) {
            case NEGRO -> new int[]{rgb(17, 16, 18), rgb(23, 22, 24), rgb(30, 28, 30), rgb(37, 35, 37), rgb(45, 42, 44), rgb(54, 50, 51), rgb(64, 59, 59)};
            case MARRON -> new int[]{rgb(36, 26, 20), rgb(45, 33, 24), rgb(54, 40, 29), rgb(63, 47, 34), rgb(72, 55, 40), rgb(82, 63, 46), rgb(93, 73, 54)};
            case ROJO -> new int[]{rgb(74, 32, 18), rgb(88, 39, 22), rgb(102, 47, 27), rgb(116, 55, 32), rgb(130, 64, 38), rgb(143, 74, 45), rgb(156, 86, 54)};
            case CAFE_CLARO -> FAWN;
            case CREMA -> CREAM;
            case GRIS -> new int[]{rgb(70, 64, 60), rgb(84, 78, 73), rgb(98, 91, 86), rgb(112, 105, 99), rgb(127, 119, 113), rgb(142, 134, 127), rgb(157, 149, 141)};
            case ROJO_CLARO -> new int[]{rgb(132, 78, 48), rgb(150, 92, 58), rgb(167, 107, 69), rgb(183, 122, 81), rgb(197, 137, 95), rgb(209, 152, 110), rgb(220, 167, 126)};
        };
    }

    // --- Lo que decide la semilla -------------------------------------------------------------------

    private final int seed;
    /** Edad (0-1), etapa de la textura (0-1) y corpulencia que ya se nota a esta edad. */
    private final double age, stage, bulk;
    private final boolean male, shroom, plain, whiteFace, pinkNose, whiteTuft;
    private final Color color;
    private final int[] coat, muzzle;
    private final double amount, scale;
    private final int blaze;
    private final boolean[] socks = new boolean[4];
    private final double[] sockTop = new double[4];
    private final boolean belly;

    // Posicion de la pieza que se esta colocando y punto que se esta pintando
    private final double[] offset = new double[3];
    private double wx, wy, wz;
    private int faceW, faceH, atlasX, atlasY, atlasRow;

    public CowShape(Key key) {
        this.key = key;
        seed = key.seed();
        age = key.growth() / (double) GROWN;
        stage = Math.min(1, Math.rint(age * 4) / 4);
        male = key.build() > 0;
        bulk = key.build() / 10.0 * Math.pow(Math.max(0, (age - .25) / .75), 1.3);
        shroom = key.kind() != Kind.COW;
        color = key.color();
        plain = key.pattern() == Pattern.LISO;
        whiteFace = key.pattern() == Pattern.CARA_BLANCA;
        coat = shroom ? key.kind() == Kind.RED_MOOSHROOM ? RED_SHROOM : BROWN_SHROOM : tones(color);
        pinkNose = !shroom && (color == Color.ROJO || color == Color.CREMA || color == Color.ROJO_CLARO || color == Color.CAFE_CLARO && !plain);
        amount = .12 + .62 * rnd(1);
        scale = 8 + 4 * rnd(2);
        blaze = plain ? 0 : whiteFace ? 4 : (int) (rnd(3) * 4.99);
        for (int i = 0; i < 4; i++) {
            socks[i] = whiteFace || !plain && rnd(10 + i) < .25 + amount * .6;
            sockTop[i] = whiteFace ? 3.2 + 1.6 * rnd(20 + i) : 2.6 + 3.4 * rnd(20 + i);
        }
        belly = whiteFace || !plain && rnd(4) < .55;
        whiteTuft = whiteFace || rnd(5) < .5 && !plain;
        muzzle = muzzle();
        build();
        grow();
    }

    private int[] muzzle() {
        if (!plain || shroom) return WHITE;
        return switch (color) {
            case NEGRO -> coat;
            case MARRON -> dim(CREAM, .86);
            case ROJO -> FAWN;
            case ROJO_CLARO -> CREAM;
            case GRIS -> dim(WHITE, .9);
            default -> WHITE;
        };
    }

    private double rnd(int k) {
        return hash(seed * .5, k * .5, 11);
    }

    /** Si el hueso se dibuja a esta edad: los cuernos no asoman hasta los primeros meses, y hay vacas sin ellos. */
    private boolean hidden(Bone b) {
        return b.name.contains("_horn") && (!key.horned() || size("right_horn", age)[0] <= .02);
    }

    // --- Ruido ----------------------------------------------------------------------------------------

    static double hash(double... values) {
        long x = 0;
        for (double v : values) {
            x = (x * 1000003L ^ (long) Math.floor(v * 2 + 1000)) * 2654435761L & 0xFFFFFFFFL;
            x ^= x >>> 13;
        }
        return x / 4294967296.0;
    }

    /** Ruido suave, 0..1. */
    private static double smooth(double x, double y, double z, double k) {
        double ix = Math.floor(x), iy = Math.floor(y), iz = Math.floor(z);
        double fx = ease(x - ix), fy = ease(y - iy), fz = ease(z - iz), v = 0;
        for (int a = 0; a < 2; a++) for (int b = 0; b < 2; b++) for (int c = 0; c < 2; c++) {
            v += hash((ix + a) * .5, (iy + b) * .5, (iz + c) * .5, k * .5) * (a == 1 ? fx : 1 - fx) * (b == 1 ? fy : 1 - fy) * (c == 1 ? fz : 1 - fz);
        }
        return v;
    }

    private static double ease(double t) {
        return t * t * (3 - 2 * t);
    }

    private static final int[][] GRADIENTS = {{1, 1, 0}, {-1, 1, 0}, {1, -1, 0}, {-1, -1, 0}, {1, 0, 1}, {-1, 0, 1}, {1, 0, -1}, {-1, 0, -1}, {0, 1, 1}, {0, -1, 1}, {0, 1, -1}, {0, -1, -1}};

    /** Ruido de gradiente, -1..1 aprox. Se mira girado: sus bordes no siguen los ejes del modelo. */
    private static double gradient(double px, double py, double pz, double k) {
        double x = .36 * px + .48 * py - .8 * pz, y = -.8 * px + .6 * py, z = .48 * px + .64 * py + .6 * pz;
        double ix = Math.floor(x), iy = Math.floor(y), iz = Math.floor(z), fx = x - ix, fy = y - iy, fz = z - iz;
        double ex = quintic(fx), ey = quintic(fy), ez = quintic(fz), v = 0;
        for (int a = 0; a < 2; a++) for (int b = 0; b < 2; b++) for (int c = 0; c < 2; c++) {
            int[] g = GRADIENTS[(int) (hash((ix + a) * .5, (iy + b) * .5, (iz + c) * .5, k * .5) * 11.999)];
            v += (g[0] * (fx - a) + g[1] * (fy - b) + g[2] * (fz - c)) * (a == 1 ? ex : 1 - ex) * (b == 1 ? ey : 1 - ey) * (c == 1 ? ez : 1 - ez);
        }
        return v;
    }

    private static double quintic(double t) {
        return t * t * t * (t * (t * 6 - 15) + 10);
    }

    /** Rampa suave de 0 (en a) a 1 (en b). */
    private static double ramp(double a, double b, double v) {
        return ease(Math.max(0, Math.min(1, (v - a) / (b - a))));
    }

    /** Ondulacion suave de un borde, -1..1. */
    private double wave(int k, double size) {
        double x = Math.max(-4.5, Math.min(4.5, wx * 1.8));
        return Math.max(-1, Math.min(1, 1.7 * gradient(x / size, wy / size, wz / size, seed * 7.0 + k)));
    }

    private double wave(int k) {
        return wave(k, 3.2);
    }

    // --- Pelo -----------------------------------------------------------------------------------------

    /** Tono del pelo (0 oscuro, 6 claro): mechones, grano y volumen del cuerpo. */
    private int tone(Face f, boolean own) {
        double x = wx, y = wy, z = wz;
        double t = 3.1 + (smooth(x / 3.2, y / 3.2, z / 3.2, 1) - .5) * 3.6 + (hash(x, y, z, 2) - .5) * 1.3;
        if (z > -14) {
            t += (y - 15) * .09;
            if (y > 21.4 && Math.abs(x) < .8) t -= .9;                                            // linea del lomo
            if (f == Face.EAST || f == Face.WEST) {
                if (y > 11 && -5 < z && z < 4 && y < 19 && Math.floorMod((long) Math.floor(z), 3L) == 0) t -= .8;   // costillas
                if (6 < z && z < 11 && y > 19) t += 1;                                            // hueso de la cadera
                if (-8 < z && z < -6.4 && y > 11) t -= 1.1;                                       // detras de la paletilla
                if (5 < z && z < 7 && y < 18) t -= .6;                                            // ijar
            }
            if (f == Face.DOWN) t -= 1.2;
            if (y < 7.6 && y > 6.2) t -= .5;                                                      // rodilla
        }
        if (!shroom && color == Color.CAFE_CLARO) {
            if (y < 9) t -= 1.3;
            if (z < -15) t -= .9;
        }
        if (!shroom && color == Color.NEGRO) t -= .2;
        // Toro: cuello y cabeza mas oscuros, sin tocar lo blanco
        if (own && bulk > 0 && (shroom || color != Color.NEGRO && color != Color.CREMA)) {
            t -= 1.5 * Math.min(1, bulk) * Math.max(0, Math.min(1, (-z - 2) / 9));
        }
        return clamp((int) Math.rint(t), 0, 6);
    }

    /** Campo de manchas, continuo en todo el animal: mas de 0, blanco. Todo son rampas, nada corta en seco. */
    private double patch() {
        double y = wy, z = wz;
        if (plain) return -1;
        if (whiteFace) {
            return Math.max(.8 * ramp(13.5, 10, y + 1.6 * wave(12)) * ramp(-12, -6, z),
                    (-13.6 - z + 1.6 * wave(13)) * .12 - Math.max(0, y - 15.5) * .10) - .35;
        }
        double x = Math.max(-4.5, Math.min(4.5, wx * 1.8)), s = seed * 7.0;
        double px = x + gradient(x / 5, y / 5, z / 5, s + 3) * 3.6;
        double py = y + gradient(x / 5, y / 5, z / 5, s + 4) * 3.6;
        double pz = z + gradient(x / 5, y / 5, z / 5, s + 5) * 3.6;
        double v = gradient(px / scale, py / scale, pz / scale, s + 6)
                + .17 * gradient(px / scale * 2.3, py / scale * 2.1, pz / scale * 2.1, s + 8) + .085 * wave(9, 2.0);
        v += -.30 + .52 * amount;
        if (belly) v += .7 * ramp(14.5, 9.5, y + 2.2 * wave(12)) * ramp(-12, -6, z);
        return v - .75 * ramp(-15, -23, z + 3 * wave(13));
    }

    private int coat(Face f) {
        return coat(f, Double.NEGATIVE_INFINITY);
    }

    /** @param extra otro campo (cara, calcetin) que se suma como mancha */
    private int coat(Face f, double extra) {
        int t = tone(f, false);
        double v = Math.max(patch(), extra) + (hash(wx, wy, wz, 31) - .5) * .05;                  // pelos sueltos en el borde
        if (v > .02) return WHITE[clamp(t + 1, 1, 6)];
        if (v > -.018) return t > 2 ? WHITE[1] : WHITE[0];                                        // borde entrecano
        return coat[tone(f, true)];
    }

    private int leg(Face f, double x, double y, double z) {
        int k = (x > 0 ? 0 : 1) + (z < 0 ? 0 : 2);
        if (y < 1.2) {
            if (f == Face.NORTH && Math.abs(Math.abs(x) - 2.75) < .5) return HOOF[0];             // pezuna partida
            return hash(x, z, 4) < .7 ? HOOF[1] : HOOF[2];
        }
        return socks[k] ? coat(f, (sockTop[k] + 1.6 * wave(14, 2.4) - y) * .16) : coat(f);
    }

    /** Cara: 0 lisa, 1 lucero, 2 lista fina, 3 lista ancha, 4 cara blanca. */
    private int head(Face f, double x, double y, double z) {
        double o = wave(15, 2.6), v;
        switch (blaze) {
            case 0 -> v = -1;
            case 1 -> v = (2.0 - Math.hypot(x, Math.hypot((y - 21) * .8, (z + 21) * .6)) + .6 * o) * .2;
            case 2, 3 -> v = f != Face.NORTH && f != Face.UP ? -1
                    : ((blaze == 2 ? 1.15 : 1.75) + .55 * o - Math.abs(x + .35 * wave(16, 4))) * .2;
            default -> {
                double eye = Math.abs(x) > 2.4 ? Math.hypot((y - 21) / 1.9, (z + 19.6) / 2.0) - 1 - .25 * o : 1;
                v = Math.min((-18.6 - z + 2.2 * o - (y - 18.5) * .35) * .16, eye * .3);
            }
        }
        return coat(f, v);
    }

    private int nose(int r, int g, int b) {
        if (!pinkNose) return rgb(r, g, b);
        return rgb(Math.min(255, 196 * r / 92), Math.min(255, 142 * r / 92), Math.min(255, 132 * r / 92));
    }

    /** Morro, con los ollares y la boca segun lo que quepa. */
    private int pad(Face f, double x, double y, double z) {
        if (f == Face.DOWN) return MOUTH;
        if (f == Face.SOUTH) return coat[2];
        if (f == Face.NORTH) {
            boolean side = Math.abs(x) > (faceW > 3 ? 1.75 : 1.1), mid = Math.abs(x) > .5;
            int nostril = pinkNose ? rgb(92, 52, 50) : rgb(20, 16, 16);
            if (faceH < 3) {
                if (y > 19.5) return side ? nostril : nose(92, 85, 82);
                return side ? muzzle[3] : nose(74, 68, 66);
            }
            if (y > 20) return side ? muzzle[4] : nose(112, 104, 100);
            if (y > 19) return side ? nostril : mid ? nose(92, 85, 82) : nose(74, 68, 66);
            return side ? muzzle[3] : mid ? nose(80, 74, 71) : nose(60, 54, 53);
        }
        return hash(x, y, z, 6) < .75 ? muzzle[f == Face.UP ? 5 : z < -26 ? 4 : 3] : muzzle[3];
    }

    private int jaw(Face f, double x, double y, double z) {
        if (f == Face.UP || f == Face.SOUTH) return MOUTH;
        if (plain) return z < -23.4 ? muzzle[clamp(tone(f, false) + (shroom || color != Color.NEGRO ? 1 : 0), 1, 5)] : coat(f);
        return coat(f, (-22.9 - z + .9 * wave(17, 2)) * .2);
    }

    /** Cuerno: base oscura con anillos de crecimiento, centro color hueso y punta negra. */
    private static int horn(Face f, double x, double y, double z, int q, double t) {
        double d = q + Math.max(0, Math.min(.99, t)), g = hash(x * 4, y * 4, z * 4, 51);
        if (q == 0) return t < .55 ? HORN[0] : HORN[1];
        int c = d < 2.6 ? 3 : d < 3.3 ? 4 : d < 3.75 ? 5 : d < 4.3 ? 6 : 7;
        if (d < 2.6 && (int) Math.floor(d * 4) % 2 == 0) c--;
        if (d < 1.3) c = Math.min(c, 2);
        if (f == Face.DOWN && 1 < c && c < 6) c--;
        if (g < .12 && 1 < c && c < 7) c--;
        return HORN[c];
    }

    // --- Piezas ---------------------------------------------------------------------------------------

    private Bone bone(String name, Bone parent, double x, double y, double z, double rx, double ry, double rz) {
        Bone b = new Bone(name, parent, new double[]{x + offset[0], y + offset[1], z + offset[2]}, new double[]{rx, ry, rz});
        bones.put(name, b);
        return b;
    }

    private Bone bone(String name, Bone parent, double x, double y, double z) {
        return bone(name, parent, x, y, z, 0, 0, 0);
    }

    private void cube(Bone b, String name, double x0, double y0, double z0, double x1, double y1, double z1, Paint paint) {
        cube(b, name, x0, y0, z0, x1, y1, z1, 1, paint);
    }

    /** Coloca un cubo, le busca sitio en la textura y lo pinta. */
    private void cube(Bone b, String name, double x0, double y0, double z0, double x1, double y1, double z1, int density, Paint paint) {
        double[] from = {x0 + offset[0], y0 + offset[1], z0 + offset[2]}, to = {x1 + offset[0], y1 + offset[1], z1 + offset[2]};
        double[] sc = b.name.contains("horn") ? new double[]{1, 1, 1} : size(b.name, stage);
        int w = texels((to[0] - from[0]) * density * sc[0]), h = texels((to[1] - from[1]) * density * sc[1]), d = texels((to[2] - from[2]) * density * sc[2]);
        if (atlasX + 2 * (w + d) > SIZE) {
            atlasX = 0;
            atlasY += atlasRow;
            atlasRow = 0;
        }
        int u = atlasX, v = atlasY;
        atlasX += 2 * (w + d);
        atlasRow = Math.max(atlasRow, h + d);
        if (v + h + d > SIZE) throw new IllegalStateException("La textura de la vaca no cabe: " + key);
        Cube cube = new Cube(b, name, from, to);
        int[][] rects = {{u, v + d, d, h}, {u + d, v + d, w, h}, {u + d + w, v + d, d, h}, {u + 2 * d + w, v + d, w, h}, {u + d, v, w, d}, {u + d + w, v, w, d}};
        for (Face f : Face.values()) {
            int[] r = rects[f.ordinal()];
            cube.uv[f.ordinal()] = new double[]{r[0], r[1], r[2], r[3]};
            faceW = r[2];
            faceH = r[3];
            for (int i = 0; i < r[2]; i++) for (int j = 0; j < r[3]; j++) {
                double[] p = point(f, from, to, (i + .5) / r[2], (j + .5) / r[3]);
                world(b, p);
                pixels[(r[1] + j) * SIZE + r[0] + i] = paint.at(f, p[0] - offset[0], p[1] - offset[1], p[2] - offset[2]);
            }
        }
        cubes.add(cube);
    }

    private static int texels(double v) {
        return Math.max(1, (int) (v + .5));
    }

    private static double[] point(Face f, double[] a, double[] b, double s, double t) {
        return switch (f) {
            case EAST -> new double[]{b[0], lerp(a[1], b[1], 1 - t), lerp(a[2], b[2], 1 - s)};
            case WEST -> new double[]{a[0], lerp(a[1], b[1], 1 - t), lerp(a[2], b[2], s)};
            case NORTH -> new double[]{lerp(a[0], b[0], 1 - s), lerp(a[1], b[1], 1 - t), a[2]};
            case SOUTH -> new double[]{lerp(a[0], b[0], s), lerp(a[1], b[1], 1 - t), b[2]};
            case UP -> new double[]{lerp(a[0], b[0], 1 - s), b[1], lerp(a[2], b[2], 1 - t)};
            case DOWN -> new double[]{lerp(a[0], b[0], 1 - s), a[1], lerp(a[2], b[2], 1 - t)};
        };
    }

    /** Donde cae el punto con el animal de pie: el dibujo sigue de una pieza a otra aunque esten giradas. */
    private void world(Bone b, double[] p) {
        double y = p[1], z = p[2];
        for (Bone n = b; n != null; n = n.parent) {
            double a = Math.toRadians(n.rotation[0]), dy = y - n.rest[1], dz = z - n.rest[2];
            y = dy * Math.cos(a) - dz * Math.sin(a) + n.rest[1];
            z = dy * Math.sin(a) + dz * Math.cos(a) + n.rest[2];
        }
        wx = p[0];
        wy = y;
        wz = z;
    }

    private void build() {
        double g = bulk;
        Paint hair = (f, x, y, z) -> coat(f);
        Bone body = bone("body", null, 0, 17, 2);
        cube(body, "pecho", -4 - 1.1 * g, 10 - .7 * g, -13 - .7 * g, 4 + 1.1 * g, 22 + .8 * g, -7 + .6 * g, hair);
        cube(body, "barril", -5 - .25 * g, 10, -7, 5 + .25 * g, 22, 6, hair);
        if (g > .3) {
            cube(body, "morrillo", -1.6 - .7 * g, 22, -12 - .4 * g, 1.6 + .7 * g, 22.6 + 1.25 * g, -6.4 + .8 * g, hair);
            cube(body, "morrillo_atras", -1.2 - .6 * g, 22, -6.4 + .8 * g, 1.2 + .6 * g, 22.3 + .6 * g, -3.4 + 1.2 * g, hair);
        }
        cube(body, "cadera", -4.5, 12, 6, 4.5, 22, 12, hair);
        Bone udder = bone("udder", body, 0, 11, 8);
        if (!male) {
            cube(udder, "udder", -2.5, 9, 4, 2.5, 12, 9, (f, x, y, z) -> f == Face.DOWN ? PINK_DARK : y > 9.9 && hash(x, y, z) < .8 ? PINK : PINK_MID);
            for (int[] p : new int[][]{{-2, 5}, {1, 5}, {-2, 7}, {1, 7}}) {
                cube(udder, "pezon", p[0], 8, p[1], p[0] + 1, 9, p[1] + 1, (f, x, y, z) -> PINK_DARK);
            }
        }
        tail(body);
        for (int s = 1; s >= -1; s -= 2) legs(s, s > 0 ? "right" : "left", hair);
        head(body);
        if (shroom) mushrooms(body);
    }

    /** Cola de cinco tramos: la base la mueve el animal; del tercero a la punta cuelga ({@link TailPhysics}). */
    private void tail(Bone body) {
        Bone parent = bone("tail_root", body, 0, 21, 12);
        double[][] parts = {{3, .62}, {3, .54}, {3, .46}, {2.4, .8}, {2.4, 1.0}};
        Paint hair = (f, x, y, z) -> coat(f);
        int[] tuftTones = whiteTuft ? WHITE : coat;
        Paint tuft = (f, x, y, z) -> tuftTones[clamp(tone(f, false) - (whiteTuft ? 0 : 2) + (hash(x, z, 8) < .4 ? 1 : 0), 0, 6)];
        double y = 21.5;
        for (int q = 0; q < parts.length; q++) {
            double len = parts[q][0], w = parts[q][1];
            Bone b = bone(q == 0 ? "tail" : "tail" + (q + 1), parent, 0, y, 12.6, q == 0 ? -5 : 0, 0, 0);
            cube(b, "cola_" + (q + 1), -w, y - len - (q < 4 ? .3 : 0), 12.6 - w, w, y + (q > 0 ? .25 : 0), 12.6 + w, q < 3 ? hair : tuft);
            y -= len;
            parent = b;
        }
    }

    private void legs(int s, String side, Paint hair) {
        double g = bulk;
        Bone b = bone(side + "_front_leg", null, s * 3, 12, -9);
        sided(s, b, b.name, 1.25, 7, -11 - .4 * g, 4.25 + g, 15 + .6 * g, -7 + .4 * g, hair);
        Bone low = bone(side + "_front_leg_lower", b, s * 2.75, 7, -9);
        sided(s, low, low.name, 1.4, 0, -10.4, 4.1 + .45 * g, 7, -7.6, this::leg);
        b = bone(side + "_hind_leg", null, s * 3, 15.3, 8);
        sided(s, b, b.name, 1.75, 7, 6.5, 4.75 + .35 * g, 17, 11.5, hair);
        low = bone(side + "_hind_leg_lower", b, s * 3.25, 7, 9.8);
        sided(s, low, low.name, 1.9, 0, 8.4, 4.6, 7, 11.2, this::leg);
    }

    /** Un cubo de un lado: x se da hacia fuera y {@code s} dice a que lado va. */
    private void sided(int s, Bone b, String name, double in, double y0, double z0, double out, double y1, double z1, int density, Paint paint) {
        cube(b, name, Math.min(s * in, s * out), y0, z0, Math.max(s * in, s * out), y1, z1, density, paint);
    }

    private void sided(int s, Bone b, String name, double in, double y0, double z0, double out, double y1, double z1, Paint paint) {
        sided(s, b, name, in, y0, z0, out, y1, z1, 1, paint);
    }

    private void head(Bone body) {
        double g = bulk;
        Paint hair = (f, x, y, z) -> coat(f);
        Bone neck = bone("neck", null, 0, 17, -11.5, 22, 0, 0);
        cube(neck, "neck", -2.5 - 1.05 * g, 14 - .8 * g, -21 + .6 * g, 2.5 + 1.05 * g, 22 + g, -9, hair);
        cube(neck, "papada", -1 - .2 * g, 13 - 2.1 * g, -18, 1 + .2 * g, 14 - .8 * g, -9, hair);
        Bone head = bone("head", neck, 0, 18.5, -19, -52, 0, 0);
        offset[1] = -.5;
        offset[2] = -1.5;
        cube(head, "craneo", -3 - .4 * g, 16 - .3 * g, -21, 3 + .4 * g, 23, -15, this::head);
        Bone snout = bone("snout", head, 0, 18, -21);
        cube(snout, "cana", -2 - .4 * g, 18, -25, 2 + .4 * g, 22, -21, (f, x, y, z) -> f == Face.DOWN ? MOUTH : head(f, x, y, z));
        cube(snout, "morro", -2.5 - .35 * g, 18, -27, 2.5 + .35 * g, 21, -25, this::pad);
        Bone poll = bone("poll", head, 0, 23, -16.5);
        cube(poll, "testuz", -1.5 - .55 * g, g > 0 ? 22.6 : 23, -18 - .6 * g - (g > .3 ? .7 : 0), 1.5 + .55 * g, 24 + .35 * g, -15, this::poll);
        Bone jaw = bone("jaw", head, 0, 18, -21);
        cube(jaw, "jaw", -2 - .35 * g, 16 - .25 * g, -26, 2 + .35 * g, 18, -21, this::jaw);
        for (int s = 1; s >= -1; s -= 2) {
            String side = s > 0 ? "right" : "left";
            offset[0] = s * .4 * g;
            Bone eye = bone(side + "_eye", head, s * 3, 20.9, -19.8);
            sided(s, eye, "ojo", 2.5, 20, -20.8, 3.35, 21.5, -18.8, (f, x, y, z) -> f != Face.NORTH ? rgb(236, 234, 230) : rgb(20, 15, 15));
            Bone pupil = bone(side + "_pupil", eye, s * 3.35, 20.75, -20.2);
            sided(s, pupil, "pupila", 3.3, 20, -20.8, 3.4, 21.5, -19.6, (f, x, y, z) -> rgb(16, 12, 12));
            Bone lid = bone(side + "_eyelid", eye, s * 3, 22.2, -19.8);
            sided(s, lid, "parpado", 2.6, 21.2, -21, 3.6, 22.2, -18.6, (f, x, y, z) -> f == Face.DOWN ? rgb(34, 25, 20) : coat[5]);
            Bone ear = bone(side + "_ear", head, s * 3, 21.5, -16, 0, -s * 20, -s * 14);
            sided(s, ear, "oreja", 3, 20, -16.5, 7, 22.5, -15.5, (f, x, y, z) -> f == Face.NORTH && 3.6 < Math.abs(x) && Math.abs(x) < 6 && y < 21.6
                    ? y > 20.9 ? PINK_DARK : PINK_MID : coat[Math.max(0, tone(f, false) - (Math.abs(x) > 6 ? 1 : 0))]);
            horns(s, side, head);
        }
        offset[0] = 0;
    }

    private int poll(Face f, double x, double y, double z) {
        if (male && bulk > .3 && blaze < 4) {
            double r = 4 * hash(x * 2, y * 2, z * 2, 61);
            return coat[(int) (!shroom && color == Color.NEGRO ? 1 + r : 2 + r)];
        }
        if (blaze > 2 && f == Face.NORTH) return WHITE[4];
        return coat[Math.min(6, tone(f, false) + (hash(x, z, 5) < .5 ? 1 : 0))];
    }

    /** Cuerno: cadena de cinco tramos hacia fuera. Cada vaca cambia los giros y un tamano comun. */
    private void horns(int s, String side, Bone head) {
        double g = bulk, size = .8 + .42 * rnd(40), up = -6 + 26 * rnd(41), forward = -4 + 26 * rnd(42) + 8 * g;
        double c = -16 + 52 * Math.pow(rnd(43), .8), w = (rnd(44) - .5) * 2, f0 = -6 + 20 * rnd(45);
        if (Math.abs(w) < .35) w = 0;
        if (c > 0) c += 6 * g;
        double[] curve = {c * .7 + 16 * w, c + 10 * w, c - 22 * w, c * .9 - 30 * w}, front = {f0, f0 * .8, f0 * .4, -f0 * .3};
        int side10 = s > 0 ? 10 : 0;
        double e0 = (rnd(60 + side10) - .5) * 2, e1 = (rnd(61 + side10) - .5) * 2, e2 = (rnd(62 + side10) - .5) * 2;
        double[][] parts = {{.8, 1.8}, {1.4, 1.45}, {1.35, 1.2}, {1.3, .9}, {1.2, .6}};
        double x = 2.6, y = 22.7, z = -17.2;
        Bone parent = head;
        for (int q = 0; q < 5; q++) {
            double len = parts[q][0] * size * (1 - .10 * g), t = parts[q][1] * size * (1 + .42 * g), x0 = x;
            double turnUp = q == 0 ? up + 4 * e0 : curve[q - 1] + 2.5 * e2, turnFront = q == 0 ? forward + 3 * e1 : front[q - 1];
            Bone b = bone(side + "_horn" + (q == 0 ? "" : q + 1), parent, s * x, y, z, 0, s * turnFront, s * turnUp);
            int part = q;
            sided(s, b, "cuerno_" + (q + 1), x - (q > 0 ? .25 : .4), y - t / 2, z - t / 2, x + len, y + t / 2, z + t / 2, 2,
                    (f, px, py, pz) -> horn(f, Math.abs(px), py, pz, part, (Math.abs(px) - x0) / len));
            x += len;
            parent = b;
        }
    }

    // --- Setas ------------------------------------------------------------------------------------------

    /** Las setas de la champinaca, cada una en su hueso y distintas en cada animal. */
    private void mushrooms(Bone body) {
        int n = 3 + (int) (rnd(80) * 2.99), side = rnd(81) < .5 ? 1 : -1;
        double[] sizes = {1.12, .74, .92, .62, .82};
        for (int k = 0; k < n; k++) {
            double z = -9.5 + 19.0 * (k + .5 + .5 * (rnd(82 + k) - .5)) / n, x = side * (k % 2 == 1 ? 1 : -1) * (.8 + 2.0 * rnd(90 + k));
            double t = sizes[(k + (int) (rnd(97) * 4.99)) % 5];
            mushroom(k + 1, body, round2(x), top(x, z), round2(z), t, -10 + 20 * rnd(100 + k), -12 + 24 * rnd(110 + k));
        }
        mushroom(n + 1, bones.get("poll"), side * .5, 23.9 + .35 * bulk, -16.4, .66, 38, -8 * side);
    }

    /** Altura del lomo en ese punto. */
    private double top(double x, double z) {
        double y = 0;
        for (Cube c : cubes) {
            boolean back = c.name.equals("barril") || c.name.equals("cadera") || c.name.equals("pecho") || c.name.startsWith("morrillo");
            if (back && c.from[0] <= x && x <= c.to[0] && c.from[2] <= z && z <= c.to[2]) y = Math.max(y, c.to[1]);
        }
        return y;
    }

    private void mushroom(int k, Bone parent, double x, double y, double z, double t, double rx, double rz) {
        boolean red = key.kind() == Kind.RED_MOOSHROOM;
        Bone b = bone("mushroom" + k, parent, x, y, z, rx, 0, rz);
        double a = t, high = (red ? 2.2 : 2.8) * t, r = (red ? 2.5 : 3.0) * t, h1 = red ? 1.9 : 1.2, h2 = red ? 2.8 : 1.7, top = red ? .62 : .45;
        cube(b, "tallo", x - a, y - .8, z - a, x + a, y + high, z + a, (f, px, py, pz) -> py > y + .6 ? STEM[(int) (hash(px * 2, py * 2, pz * 2, 71 + k) * 2.99)] : STEM[0]);
        Paint cap = (f, px, py, pz) -> {
            if (f == Face.DOWN) return Math.floorMod((long) Math.floor(px) + (long) Math.floor(pz), 2L) == 1 ? rgb(188, 172, 148) : rgb(170, 153, 130);   // laminas
            double g = hash(px * 2, py * 2, pz * 2, 81 + k);
            if (red && g < .16) return rgb(238, 232, 222);                                        // motas
            int c = 1 + (int) (g * 2.99);
            if (f != Face.UP && py < y + high + .8 * t) c--;
            return (red ? RED_CAP : BROWN_CAP)[c];
        };
        cube(b, "sombrero", x - r, y + high, z - r, x + r, y + high + h1 * t, z + r, cap);
        cube(b, "copa", x - r * top, y + high + h1 * t, z - r * top, x + r * top, y + high + h2 * t, z + r * top, cap);
    }

    // --- Crecer -----------------------------------------------------------------------------------------

    private static double lerpAge(double e, double newborn, double power) {
        return newborn + (1 - newborn) * Math.pow(e, power);
    }

    /** Tamano de cada hueso a la edad e (x, y, z) respecto al de la adulta. No se hereda del padre. */
    private static double[] size(String n, double e) {
        if (n.contains("_leg")) return new double[]{lerpAge(e, .62, 1), lerpAge(e, .72, .85), lerpAge(e, .62, 1)};
        if (n.equals("body")) return new double[]{lerpAge(e, .52, 1.1), lerpAge(e, .48, 1.05), lerpAge(e, .50, 1)};
        if (n.equals("udder")) {
            double u = lerpAge(e, .22, 2.5);
            return new double[]{Math.min(u, lerpAge(e, .52, 1.1)), u * lerpAge(e, .48, 1.05), u * lerpAge(e, .5, 1)};
        }
        if (n.startsWith("tail")) return new double[]{lerpAge(e, .6, 1), lerpAge(e, .52, 1), lerpAge(e, .6, 1)};
        if (n.equals("neck")) return new double[]{lerpAge(e, .60, 1), lerpAge(e, .56, 1), lerpAge(e, .50, 1)};
        if (n.equals("head")) return new double[]{lerpAge(e, .74, .8), lerpAge(e, .68, .8), lerpAge(e, .76, .8)};
        if (n.equals("snout")) return new double[]{lerpAge(e, .66, 1), lerpAge(e, .64, 1), lerpAge(e, .42, 1.1)};
        if (n.equals("jaw")) return new double[]{lerpAge(e, .66, 1), lerpAge(e, .56, 1), lerpAge(e, .42, 1.1)};
        if (n.contains("eye") || n.contains("pupil")) return same(lerpAge(e, .88, .6));
        if (n.equals("poll")) return new double[]{lerpAge(e, .62, 1), lerpAge(e, .35, 1.3), lerpAge(e, .6, 1)};
        if (n.startsWith("mushroom")) return same(lerpAge(e, .30, 1.2));
        if (n.contains("horn")) return same(Math.max(Math.pow(Math.max(0, (e - .12) / .88), 1.1), .02));
        if (n.contains("ear")) return new double[]{lerpAge(e, .82, .7), lerpAge(e, .82, .7), lerpAge(e, .9, 1)};
        return same(1);
    }

    private static double[] same(double v) {
        return new double[]{v, v, v};
    }

    private void grow() {
        cubes.removeIf(c -> hidden(c.bone));
        if (age >= 1) return;
        double ly = lerpAge(age, .72, .85);
        double[] bodySize = size("body", age);
        for (Bone b : bones.values()) {
            double[] o = b.rest, q = b.pivot;
            if (b.parent != null) {
                double[] sc = size(b.parent.name, age);
                for (int k = 0; k < 3; k++) q[k] = b.parent.pivot[k] + (o[k] - b.parent.rest[k]) * sc[k];
                if (b.parent.name.equals("neck")) q[1] += .4 * (1 - age);
            } else {
                q[0] = o[0] * bodySize[0];
                q[1] = b.name.contains("_leg") ? o[1] * ly : 10 * ly + (o[1] - 10) * bodySize[1];   // tronco apoyado sobre las patas
                q[2] = o[2] * bodySize[2];
            }
        }
        for (Cube c : cubes) {
            double[] sc = size(c.bone.name, age);
            for (int k = 0; k < 3; k++) {
                c.from[k] = c.bone.pivot[k] + (c.from[k] - c.bone.rest[k]) * sc[k];
                c.to[k] = c.bone.pivot[k] + (c.to[k] - c.bone.rest[k]) * sc[k];
            }
            if (c.name.endsWith("_hind_leg")) {
                // El muslo de la cria acaba antes, para no asomar por el lomo
                double cut = 1.5 * (1 - age), u = cut / (c.to[1] - c.from[1]);
                c.to[1] -= cut;
                for (int f = 0; f < 4; f++) {
                    double h = c.uv[f][3];
                    c.uv[f][1] += u * h;
                    c.uv[f][3] = h * (1 - u);
                }
            }
        }
    }

    // --- Cuentas ------------------------------------------------------------------------------------------

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static double round2(double v) {
        return Math.rint(v * 100) / 100;
    }

    private static int rgb(int r, int g, int b) {
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    private static int[] dim(int[] tones, double by) {
        int[] out = new int[tones.length];
        for (int i = 0; i < out.length; i++) {
            int c = tones[i];
            out[i] = rgb((int) ((c >> 16 & 255) * by), (int) ((c >> 8 & 255) * by), (int) ((c & 255) * by));
        }
        return out;
    }
}
