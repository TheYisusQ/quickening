package dev.quickening.wildlife.cattle;

import java.util.ArrayList;
import java.util.List;

/**
 * La cola de una vaca: el animal mueve la base (musculos) y algo del segundo tramo; del tercero a la
 * punta es una cadena suelta con peso, aire e inercia, que choca con la grupa, las patas y el suelo.
 *
 * <p>Java puro. Unidades: pixeles del modelo (1/16 de bloque), segundos y radianes, con los ejes de
 * {@link CowShape} (+X derecha del animal, +Y arriba, -Z delante). Avanza a pasos de 1/240 s, asi que
 * da igual a cuantos fotogramas por segundo vaya el juego.
 */
public final class TailPhysics {
    /** Huesos de la cola, de la base a la punta. */
    public static final String[] BONES = {"tail", "tail2", "tail3", "tail4", "tail5"};
    /** Huesos con los que choca: hay que dar su pose en este orden. */
    public static final String[] SOLIDS = {"body", "right_hind_leg", "right_hind_leg_lower", "left_hind_leg", "left_hind_leg_lower"};
    /** Lo que dura un latigazo (s). */
    public static final double WHIP = 1.25;

    private static final int N = 5;
    private static final double RATE = 240, GRAVITY = 157;
    /** Velocidad a la que el aire iguala al peso: la borla, que es pelo, es la que mas vuela. */
    private static final double[] TERMINAL = {260, 240, 200, 130, 100};
    private static final double[] MASS = {1, .8, .62, .5, .45};
    private static final double TOTAL_MASS = 3.37;
    /** Rigidez y rozamiento de cada articulacion, cada vez mas blanda, y cuanto puede doblarse. */
    private static final double[] STIFF = {0, 300, 160, 80, 40}, DAMP = {0, 110, 70, 36, 18};
    private static final double[] BEND_COS = new double[N], BEND_SIN = new double[N];
    /** Medio grosor de cada tramo, con holgura porque tambien gira. */
    private static final double[] RADIUS = {.68, .62, .56, .95, 1.22};
    /** Hacia atras y arriba la base llega a 72 grados; mas alla solo por los lados. */
    private static final double TOP = Math.sin(Math.toRadians(72));

    static {
        double[] bend = {0, 34, 38, 45, 50};
        for (int i = 0; i < N; i++) {
            BEND_COS[i] = Math.cos(Math.toRadians(bend[i]));
            BEND_SIN[i] = Math.sin(Math.toRadians(bend[i]));
        }
    }

    /** Medidas de la cola y de lo que tiene alrededor, sacadas de la forma del animal. No cambia. */
    public static final class Rig {
        final double[] root, length = new double[N], radius = new double[N];
        final double scale;
        /** Cajas: hueso (indice en {@link #SOLIDS}), centro y medio tamano. */
        final int[] boxBone;
        final double[][] center, half;

        public Rig(CowShape shape) {
            root = shape.bones.get(BONES[0]).pivot;
            double end = 99, total = 0;
            for (CowShape.Cube c : shape.cubes) if (c.bone.name.equals(BONES[N - 1])) end = Math.min(end, c.from[1]);
            for (int i = 0; i < N; i++) {
                double next = i + 1 < N ? shape.bones.get(BONES[i + 1]).pivot[1] : end;
                length[i] = shape.bones.get(BONES[i]).pivot[1] - next;
                total += length[i];
            }
            scale = total / 13.8;
            for (int i = 0; i < N; i++) radius[i] = RADIUS[i] * Math.max(.6, scale);
            List<Integer> bones = new ArrayList<>();
            List<CowShape.Cube> cubes = new ArrayList<>();
            for (int s = 0; s < SOLIDS.length; s++) {
                for (CowShape.Cube c : shape.cubes) {
                    if (!c.bone.name.equals(SOLIDS[s]) || s == 0 && !c.name.equals("cadera") && !c.name.equals("barril")) continue;
                    bones.add(s);
                    cubes.add(c);
                }
            }
            int n = cubes.size();
            boxBone = new int[n];
            center = new double[n][3];
            half = new double[n][3];
            for (int b = 0; b < n; b++) {
                boxBone[b] = bones.get(b);
                for (int k = 0; k < 3; k++) {
                    center[b][k] = (cubes.get(b).from[k] + cubes.get(b).to[k]) / 2;
                    half[b][k] = (cubes.get(b).to[k] - cubes.get(b).from[k]) / 2;
                }
            }
        }
    }

    /**
     * Pose de los huesos de {@link #SOLIDS}: por cada uno, giro (3x3 por filas) y desplazamiento, que
     * llevan un punto del modelo en reposo a donde esta ahora.
     */
    public static final class Pose {
        public final double[][] turn = new double[SOLIDS.length][9], move = new double[SOLIDS.length][3];

        /**
         * Compone un hueso con su padre.
         *
         * @param parent indice del padre en {@link #SOLIDS}, o -1
         * @param shift  desplazamiento animado; {@code x, y, z} son los giros totales, en radianes
         */
        public void set(int bone, int parent, double[] pivot, double shiftX, double shiftY, double shiftZ, double x, double y, double z) {
            double[] m = turn[bone], t = move[bone];
            double ca = Math.cos(x), sa = Math.sin(x), cb = Math.cos(y), sb = Math.sin(y), cc = Math.cos(z), sc = Math.sin(z);
            // Rz * Ry * Rx
            m[0] = cc * cb; m[1] = cc * sb * sa - sc * ca; m[2] = cc * sb * ca + sc * sa;
            m[3] = sc * cb; m[4] = sc * sb * sa + cc * ca; m[5] = sc * sb * ca - cc * sa;
            m[6] = -sb;     m[7] = cb * sa;                m[8] = cb * ca;
            t[0] = pivot[0] + shiftX - (m[0] * pivot[0] + m[1] * pivot[1] + m[2] * pivot[2]);
            t[1] = pivot[1] + shiftY - (m[3] * pivot[0] + m[4] * pivot[1] + m[5] * pivot[2]);
            t[2] = pivot[2] + shiftZ - (m[6] * pivot[0] + m[7] * pivot[1] + m[8] * pivot[2]);
            if (parent < 0) return;
            double[] pm = turn[parent], pt = move[parent], r = new double[9];
            for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) {
                r[i * 3 + j] = pm[i * 3] * m[j] + pm[i * 3 + 1] * m[3 + j] + pm[i * 3 + 2] * m[6 + j];
            }
            double tx = t[0], ty = t[1], tz = t[2];
            for (int i = 0; i < 3; i++) t[i] = pm[i * 3] * tx + pm[i * 3 + 1] * ty + pm[i * 3 + 2] * tz + pt[i];
            System.arraycopy(r, 0, m, 0, 9);
        }

        void copy(Pose o) {
            for (int b = 0; b < turn.length; b++) {
                System.arraycopy(o.turn[b], 0, turn[b], 0, 9);
                System.arraycopy(o.move[b], 0, move[b], 0, 3);
            }
        }

        void mix(Pose a, Pose b, double w) {
            for (int i = 0; i < turn.length; i++) {
                for (int k = 0; k < 9; k++) turn[i][k] = a.turn[i][k] + (b.turn[i][k] - a.turn[i][k]) * w;
                for (int k = 0; k < 3; k++) move[i][k] = a.move[i][k] + (b.move[i][k] - a.move[i][k]) * w;
            }
        }
    }

    private Rig rig;
    /** Punta de cada tramo y su velocidad. */
    private final double[][] p = new double[N][3], v = new double[N][3];
    private final double[] root = new double[3];
    private final Pose last = new Pose(), now = new Pose();
    private double lastLift, lastSide;
    private boolean started;
    // Memoria de trabajo de cada paso
    private final double[][] force = new double[N][3], before = new double[N][3], touch = new double[N][3];
    private final boolean[] touching = new boolean[N];
    private int[][] face = new int[0][];
    private double[][][] local = new double[0][][];
    /** Por caja, que puntos de la cola (un bit cada uno) estan a menos de {@link #NEAR}: los demas no llegan a chocar en este paso. */
    private int[] near = new int[0];
    private final double[] points = new double[6 * N];
    private static final double NEAR = 3;

    /** Vuelve a colgar recta la proxima vez (el animal ha estado lejos o acaba de aparecer). */
    public void reset() {
        started = false;
    }

    /**
     * Avanza {@code dt} segundos hasta la pose {@code pose}.
     *
     * @param lift    grados que pide el animal a la base hacia atras y arriba
     * @param side    grados hacia su derecha
     * @param tension 0 suelta, 1 firme
     * @param wind    velocidad de la marcha (px/s): el aire que le llega de delante
     * @param push    lo que acelera hacia delante (px/s2): la cola se queda atras
     * @param turn    lo que ha girado el cuerpo en este tiempo (radianes, + hacia su derecha)
     */
    public void step(Rig rig, Pose pose, double dt, double lift, double side, double tension, double wind, double push, double turn) {
        if (!started || this.rig == null) {
            place(root, pose, rig.root);
            double down = 0;
            double[] m = pose.turn[0];
            for (int i = 0; i < N; i++) {
                down += rig.length[i];
                for (int k = 0; k < 3; k++) {
                    p[i][k] = root[k] - m[k * 3 + 1] * down + m[k * 3 + 2] * .02 * i;
                    v[i][k] = 0;
                }
            }
            last.copy(pose);
            lastLift = lift;
            lastSide = side;
            started = true;
        }
        this.rig = rig;
        if (face.length != rig.boxBone.length) {
            face = new int[rig.boxBone.length][2 * N];
            local = new double[rig.boxBone.length][2 * N][3];
            near = new int[rig.boxBone.length];
        }
        if (dt <= 0) return;
        int steps = Math.max(1, (int) Math.ceil(dt * RATE - 1e-9));
        double h = dt / steps, r0x = root[0], r0y = root[1], r0z = root[2];
        double[] r1 = new double[3];
        place(r1, pose, rig.root);
        double[] rootSpeed = {(r1[0] - r0x) / dt, (r1[1] - r0y) / dt, (r1[2] - r0z) / dt};
        double c = Math.cos(turn / steps), s = Math.sin(turn / steps);
        for (int u = 1; u <= steps; u++) {
            double w = u / (double) steps;
            now.mix(last, pose, w);
            root[0] = r0x + (r1[0] - r0x) * w;
            root[1] = r0y + (r1[1] - r0y) * w;
            root[2] = r0z + (r1[2] - r0z) * w;
            if (turn != 0) for (int i = 0; i < N; i++) {
                spin(p[i], c, s);
                spin(v[i], c, s);
            }
            substep(h, Math.toRadians(lastLift + (lift - lastLift) * w), Math.toRadians(lastSide + (side - lastSide) * w), tension, wind, push, rootSpeed);
        }
        last.copy(pose);
        lastLift = lift;
        lastSide = side;
        for (double[] q : p) if (!(Math.abs(q[0]) + Math.abs(q[1]) + Math.abs(q[2]) < 1e4)) {
            started = false;
            return;
        }
    }

    /** Mundo quieto y animal girando: visto desde el animal, la cola gira al reves. */
    private static void spin(double[] q, double c, double s) {
        double x = q[0], z = q[2];
        q[0] = x * c + z * s;
        q[2] = z * c - x * s;
    }

    private static void place(double[] out, Pose pose, double[] point) {
        double[] m = pose.turn[0], t = pose.move[0];
        for (int k = 0; k < 3; k++) out[k] = m[k * 3] * point[0] + m[k * 3 + 1] * point[1] + m[k * 3 + 2] * point[2] + t[k];
    }

    private double[] joint(int i) {
        return i < 0 ? root : p[i];
    }

    private void substep(double h, double lift, double side, double tension, double wind, double push, double[] rootSpeed) {
        double[] len = rig.length, m = now.turn[0];
        double lx = Math.cos(lift) * Math.sin(side), ly = -Math.cos(lift) * Math.cos(side), lz = Math.sin(lift);
        double[] want = {m[0] * lx + m[1] * ly + m[2] * lz, m[3] * lx + m[4] * ly + m[5] * lz, m[6] * lx + m[7] * ly + m[8] * lz};
        for (int i = 0; i < N; i++) {
            double ax = v[i][0], ay = v[i][1], az = v[i][2] - wind;
            double drag = MASS[i] * GRAVITY * Math.sqrt(ax * ax + ay * ay + az * az) / (TERMINAL[i] * TERMINAL[i]);
            force[i][0] = -drag * ax;
            force[i][1] = -drag * ay - GRAVITY * MASS[i];
            force[i][2] = -drag * az + push * MASS[i];
        }
        // Musculos: la base, firme pero no rigida; el segundo tramo solo acompana. El resto, nada.
        double om = 12 + 13 * tension, mass = TOTAL_MASS * .8, t1 = Math.min(1, tension);
        double[] second = {want[0] * (.6 + .35 * t1), want[1] * (.6 + .35 * t1) - (.4 - .35 * t1), want[2] * (.6 + .35 * t1)};
        normalize(second);
        double pull = (1.2 + 6 * tension) * .45 * om * .45 * om * len[1];
        for (int k = 0; k < 3; k++) {
            force[0][k] += mass * (om * om * (root[k] + want[k] * len[0] - p[0][k]) - 2 * om * (v[0][k] - rootSpeed[k]));
            double f = pull * (second[k] - (p[1][k] - p[0][k]) / len[1]);
            force[1][k] += f;
            force[0][k] -= f;
        }
        force[0][1] += GRAVITY * TOTAL_MASS * Math.max(0, want[1] + 1) * .9;
        // Articulaciones: accion y reaccion, para que no aparezca energia de la nada
        double size = rig.scale * rig.scale;
        for (int i = 1; i < N; i++) {
            double[] a0 = joint(i - 2), a = p[i - 1], b = p[i], v0 = i > 1 ? v[i - 2] : rootSpeed;
            for (int k = 0; k < 3; k++) {
                double bend = (a[k] - a0[k]) / len[i - 1] - (b[k] - a[k]) / len[i];
                double rate = (v[i - 1][k] - v0[k]) / len[i - 1] - (v[i][k] - v[i - 1][k]) / len[i];
                double f = (STIFF[i] * bend + DAMP[i] * rate) * size;
                force[i][k] += f / len[i];
                force[i - 1][k] -= f / len[i] + f / len[i - 1];
                if (i > 1) force[i - 2][k] += f / len[i - 1];
            }
        }
        sides();
        for (int i = 0; i < N; i++) {
            touching[i] = false;
            for (int k = 0; k < 3; k++) {
                v[i][k] += force[i][k] * h / MASS[i];
                before[i][k] = p[i][k];
                p[i][k] += v[i][k] * h;
            }
        }
        for (int pass = 0; pass < 6; pass++) {
            for (int i = 0; i < N; i++) link(i);
            collide(pass == 0);
        }
        // Echada en el suelo se recoloca despacio
        double limit = 900, lowest = 99;
        boolean floor = false;
        for (int i = 0; i < N; i++) {
            lowest = Math.min(lowest, p[i][1]);
            floor |= touching[i] && touch[i][1] > .99;
        }
        if (floor && lowest < rig.radius[N - 1] + .1) limit = 60;
        for (int i = 0; i < N; i++) {
            for (int k = 0; k < 3; k++) v[i][k] = (p[i][k] - before[i][k]) / h;
            double f = Math.min(1, limit / Math.max(length(v[i]), 1e-6));
            for (int k = 0; k < 3; k++) v[i][k] *= f;
            if (!touching[i]) continue;
            // Al tocar no rebota y resbala con rozamiento
            double[] n = touch[i];
            double vn = v[i][0] * n[0] + v[i][1] * n[1] + v[i][2] * n[2], out = Math.min(Math.max(vn, 0), 25);
            for (int k = 0; k < 3; k++) v[i][k] = (v[i][k] - vn * n[k]) * (1 - 8 * h) + n[k] * out;
        }
    }

    /** Mantiene el largo de un tramo y no deja que su articulacion se doble de mas. */
    private void link(int i) {
        double len = rig.length[i];
        if (i == 0) {
            double[] m = now.turn[0], d = {p[0][0] - root[0], p[0][1] - root[1], p[0][2] - root[2]};
            double x = m[0] * d[0] + m[3] * d[1] + m[6] * d[2], y = m[1] * d[0] + m[4] * d[1] + m[7] * d[2], z = m[2] * d[0] + m[5] * d[1] + m[8] * d[2];
            double n = Math.sqrt(x * x + y * y + z * z) + 1e-9;
            z = Math.min(z / n, TOP);
            double flat = Math.sqrt(Math.max(0, 1 - z * z)) / (Math.sqrt(x * x + y * y) / n + 1e-9);
            x = x / n * flat;
            y = y / n * flat;
            for (int k = 0; k < 3; k++) p[0][k] = root[k] + (m[k * 3] * x + m[k * 3 + 1] * y + m[k * 3 + 2] * z) * len;
            return;
        }
        double[] a = p[i - 1], b = p[i], a0 = joint(i - 2);
        double wi = 1 / MASS[i], wa = 1 / MASS[i - 1], dist = 0;
        for (int k = 0; k < 3; k++) dist += (b[k] - a[k]) * (b[k] - a[k]);
        dist = Math.sqrt(dist) + 1e-9;
        double fix = (1 - len / dist) / (wi + wa);
        double[] e = new double[3], prev = new double[3];
        for (int k = 0; k < 3; k++) {
            double x = (b[k] - a[k]) * fix;
            b[k] -= wi * x;
            a[k] += wa * x;
        }
        for (int k = 0; k < 3; k++) {
            prev[k] = a[k] - a0[k];
            e[k] = b[k] - a[k];
        }
        normalize(prev);
        normalize(e);
        double cos = Math.max(-1, Math.min(1, e[0] * prev[0] + e[1] * prev[1] + e[2] * prev[2]));
        if (cos >= BEND_COS[i]) return;
        for (int k = 0; k < 3; k++) e[k] -= prev[k] * cos;
        normalize(e);
        for (int k = 0; k < 3; k++) {
            double x = (a[k] + (prev[k] * BEND_COS[i] + e[k] * BEND_SIN[i]) * len - b[k]) / (wi + wa);
            b[k] += wi * x;
            a[k] -= wa * x;
        }
    }

    /** Los diez puntos que chocan: el centro de cada tramo y su punta. */
    private double point(int j, int k) {
        return j < N ? (joint(j - 1)[k] + p[j][k]) / 2 : p[j - N][k];
    }

    /** Pone cada punto en los ejes de cada caja: todos y apunta cuales pueden chocar, o ({@code !all}) solo esos. */
    private void locate(boolean all) {
        if (all) for (int j = 0; j < 2 * N; j++) for (int k = 0; k < 3; k++) points[j * 3 + k] = point(j, k);
        for (int b = 0; b < rig.boxBone.length; b++) {
            int mask = near[b], found = 0;
            if (!all && mask == 0) continue;
            double[] m = now.turn[rig.boxBone[b]], t = now.move[rig.boxBone[b]], ce = rig.center[b], me = rig.half[b];
            double m0 = m[0], m1 = m[1], m2 = m[2], m3 = m[3], m4 = m[4], m5 = m[5], m6 = m[6], m7 = m[7], m8 = m[8];
            double tx = t[0], ty = t[1], tz = t[2], hx = me[0] + NEAR, hy = me[1] + NEAR, hz = me[2] + NEAR;
            double[][] own = local[b];
            for (int j = 0; j < 2 * N; j++) {
                if (!all && (mask >> j & 1) == 0) continue;
                double[] out = own[j];
                double x, y, z;
                if (all) {
                    x = points[j * 3] - tx;
                    y = points[j * 3 + 1] - ty;
                    z = points[j * 3 + 2] - tz;
                } else {
                    x = point(j, 0) - tx;
                    y = point(j, 1) - ty;
                    z = point(j, 2) - tz;
                }
                double a = out[0] = m0 * x + m3 * y + m6 * z - ce[0], c = out[1] = m1 * x + m4 * y + m7 * z - ce[1], d = out[2] = m2 * x + m5 * y + m8 * z - ce[2];
                if (all && Math.abs(a) < hx && Math.abs(c) < hy && Math.abs(d) < hz) found |= 1 << j;
            }
            if (all) near[b] = found;
        }
    }

    /** Por que cara esta fuera cada punto de cada caja: se recuerda para no salir por el lado contrario. */
    private void sides() {
        locate(true);
        for (int b = 0; b < rig.boxBone.length; b++) for (int j = 0; j < 2 * N; j++) {
            double[] q = local[b][j], me = rig.half[b];
            int axis = 0;
            for (int k = 1; k < 3; k++) if (Math.abs(q[k]) - me[k] > Math.abs(q[axis]) - me[axis]) axis = k;
            face[b][j] = q[axis] >= 0 ? axis + 1 : -axis - 1;
        }
    }

    /** Saca la cola del cuerpo, las patas y el suelo, por la cara por la que venia. */
    private void collide(boolean first) {
        locate(first);
        for (int b = 0; b < rig.boxBone.length; b++) {
            if (near[b] == 0) continue;
            double[] me = rig.half[b], m = now.turn[rig.boxBone[b]];
            for (int j = 1; j < 2 * N; j++) {
                // El arranque de la cola sale del propio cuerpo
                if ((near[b] >> j & 1) == 0 || j == N && rig.boxBone[b] == 0) continue;
                int i = j % N;
                double[] q = local[b][j];
                double r = rig.radius[i];
                if (Math.abs(q[0]) >= me[0] + r || Math.abs(q[1]) >= me[1] + r || Math.abs(q[2]) >= me[2] + r) continue;
                double[] d = new double[3];
                for (int k = 0; k < 3; k++) d[k] = q[k] - Math.max(-me[k], Math.min(me[k], q[k]));
                double dist = length(d);
                if (dist > r) continue;
                if (dist > 1e-6) {
                    for (int k = 0; k < 3; k++) d[k] *= (r - dist) / dist;
                } else {
                    int axis = Math.abs(face[b][j]) - 1;
                    d[0] = d[1] = d[2] = 0;
                    d[axis] = (me[axis] + r) * Math.signum(face[b][j]) - q[axis];
                }
                double x = m[0] * d[0] + m[1] * d[1] + m[2] * d[2], y = m[3] * d[0] + m[4] * d[1] + m[5] * d[2], z = m[6] * d[0] + m[7] * d[1] + m[8] * d[2];
                double n = Math.sqrt(x * x + y * y + z * z) + 1e-9;
                hit(i, x / n, y / n, z / n);
                move(i, x, y, z, 1);
                if (j < N) move(i - 1, x, y, z, i > 1 ? 1 : .3);
            }
        }
        for (int i = 0; i < N; i++) {
            if (p[i][1] >= rig.radius[i]) continue;
            p[i][1] = rig.radius[i];
            hit(i, 0, 1, 0);
        }
    }

    private void hit(int i, double x, double y, double z) {
        touching[i] = true;
        touch[i][0] = x;
        touch[i][1] = y;
        touch[i][2] = z;
    }

    private void move(int i, double x, double y, double z, double f) {
        p[i][0] += x * f;
        p[i][1] += y * f;
        p[i][2] += z * f;
    }

    /** Giros totales (X y Z, radianes) de cada hueso de la cola: {x0, z0, x1, z1...}. */
    public void rotations(double[] out) {
        double[] a = last.turn[0].clone(), d = new double[3], next = new double[9];
        for (int i = 0; i < N; i++) {
            double[] from = joint(i - 1);
            for (int k = 0; k < 3; k++) d[k] = (p[i][k] - from[k]) / rig.length[i];
            double x = a[0] * d[0] + a[3] * d[1] + a[6] * d[2], y = a[1] * d[0] + a[4] * d[1] + a[7] * d[2], z = a[2] * d[0] + a[5] * d[1] + a[8] * d[2];
            double rx = Math.asin(Math.max(-1, Math.min(1, -z))), rz = Math.atan2(x, -y);
            out[i * 2] = rx;
            out[i * 2 + 1] = rz;
            double cx = Math.cos(rx), sx = Math.sin(rx), cz = Math.cos(rz), sz = Math.sin(rz);
            double[] m = {cz, -sz * cx, sz * sx, sz, cz * cx, -cz * sx, 0, sx, cx};
            for (int r = 0; r < 3; r++) for (int c = 0; c < 3; c++) next[r * 3 + c] = a[r * 3] * m[c] + a[r * 3 + 1] * m[3 + c] + a[r * 3 + 2] * m[6 + c];
            System.arraycopy(next, 0, a, 0, 9);
        }
    }

    // --- Lo que decide el animal --------------------------------------------------------------------

    /** Momento, grados arriba, grados hacia el lado y firmeza. */
    private static final double[][] WHIP_KEYS = {{0, 0, 0, .2}, {.16, 18, -26, .9}, {.36, 42, 118, 1.5}, {.50, -38, 158, 1.5}, {.66, -48, 150, .8},
            {.80, -25, 140, .35}, {.98, 38, 95, .6}, {1.12, 28, 25, .5}, {WHIP, 4, 0, .15}};

    /**
     * Espantar moscas: carga la cola al lado contrario, la lanza por el costado hacia arriba y la
     * suelta hacia delante sobre el lomo; la afloja para que caiga encima y la retira.
     *
     * @param t   segundos desde que empezo
     * @param out sube, lado (hay que darle el signo) y firmeza
     */
    public static void whip(double t, double[] out) {
        out[0] = out[1] = out[2] = 0;
        for (int i = 1; i < WHIP_KEYS.length; i++) {
            double[] a = WHIP_KEYS[i - 1], b = WHIP_KEYS[i];
            if (t > b[0]) continue;
            double w = (t - a[0]) / (b[0] - a[0]);
            w = w * w * (3 - 2 * w);
            for (int k = 0; k < 3; k++) out[k] = a[k + 1] + (b[k + 1] - a[k + 1]) * w;
            return;
        }
    }

    private static double length(double[] q) {
        return Math.sqrt(q[0] * q[0] + q[1] * q[1] + q[2] * q[2]);
    }

    private static void normalize(double[] q) {
        double n = length(q) + 1e-9;
        for (int k = 0; k < 3; k++) q[k] /= n;
    }
}
