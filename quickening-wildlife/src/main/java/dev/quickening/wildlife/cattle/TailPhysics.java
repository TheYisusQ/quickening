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
    /** Puntos seguidos (x, y, z): el arranque y despues la punta de cada tramo; y la velocidad de cada punta. */
    private final double[] p = new double[3 * N + 3], v = new double[3 * N];
    private final Pose last = new Pose(), now = new Pose();
    private double lastLift, lastSide;
    private boolean started;
    // Memoria de trabajo de cada paso
    private final double[] force = new double[3 * N], before = new double[3 * N], touch = new double[3 * N];
    private final double[] end = new double[3], begin = new double[3], rootSpeed = new double[3], second = new double[3];
    private final boolean[] touching = new boolean[N];
    /** Por caja y punto: por que cara esta fuera, y donde esta en los ejes de la caja. */
    private int[] face = new int[0];
    private double[] local = new double[0];
    /** Por caja, que puntos de la cola (un bit cada uno) estan a menos de {@link #NEAR}: los demas no llegan a chocar en este paso. */
    private int[] near = new int[0];
    /** Los diez puntos que chocan: el centro de cada tramo y su punta. */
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
            place(p, pose, rig.root);
            double down = 0;
            double[] m = pose.turn[0];
            for (int i = 0; i < N; i++) {
                down += rig.length[i];
                for (int k = 0; k < 3; k++) {
                    p[i * 3 + 3 + k] = p[k] - m[k * 3 + 1] * down + m[k * 3 + 2] * .02 * i;
                    v[i * 3 + k] = 0;
                }
            }
            last.copy(pose);
            lastLift = lift;
            lastSide = side;
            started = true;
        }
        this.rig = rig;
        if (near.length != rig.boxBone.length) {
            near = new int[rig.boxBone.length];
            face = new int[near.length * 2 * N];
            local = new double[near.length * 6 * N];
        }
        if (dt <= 0) return;
        int steps = Math.max(1, (int) Math.ceil(dt * RATE - 1e-9));
        double h = dt / steps;
        place(end, pose, rig.root);
        for (int k = 0; k < 3; k++) {
            begin[k] = p[k];
            rootSpeed[k] = (end[k] - p[k]) / dt;
        }
        double c = Math.cos(turn / steps), s = Math.sin(turn / steps);
        for (int u = 1; u <= steps; u++) {
            double w = u / (double) steps;
            now.mix(last, pose, w);
            for (int k = 0; k < 3; k++) p[k] = begin[k] + (end[k] - begin[k]) * w;
            if (turn != 0) for (int i = 0; i < N; i++) {
                spin(p, i * 3 + 3, c, s);
                spin(v, i * 3, c, s);
            }
            substep(h, Math.toRadians(lastLift + (lift - lastLift) * w), Math.toRadians(lastSide + (side - lastSide) * w), tension, wind, push);
        }
        last.copy(pose);
        lastLift = lift;
        lastSide = side;
        for (int i = 3; i < p.length; i++) if (!(Math.abs(p[i]) < 1e4)) {
            started = false;
            return;
        }
    }

    /** Mundo quieto y animal girando: visto desde el animal, la cola gira al reves. */
    private static void spin(double[] q, int at, double c, double s) {
        double x = q[at], z = q[at + 2];
        q[at] = x * c + z * s;
        q[at + 2] = z * c - x * s;
    }

    private static void place(double[] out, Pose pose, double[] point) {
        double[] m = pose.turn[0], t = pose.move[0];
        for (int k = 0; k < 3; k++) out[k] = m[k * 3] * point[0] + m[k * 3 + 1] * point[1] + m[k * 3 + 2] * point[2] + t[k];
    }

    private void substep(double h, double lift, double side, double tension, double wind, double push) {
        double[] len = rig.length, m = now.turn[0], p = this.p, v = this.v, force = this.force;
        double lx = Math.cos(lift) * Math.sin(side), ly = -Math.cos(lift) * Math.cos(side), lz = Math.sin(lift);
        double wx = m[0] * lx + m[1] * ly + m[2] * lz, wy = m[3] * lx + m[4] * ly + m[5] * lz, wz = m[6] * lx + m[7] * ly + m[8] * lz;
        for (int i = 0, a = 0; i < N; i++, a += 3) {
            double ax = v[a], ay = v[a + 1], az = v[a + 2] - wind;
            double drag = MASS[i] * GRAVITY * Math.sqrt(ax * ax + ay * ay + az * az) / (TERMINAL[i] * TERMINAL[i]);
            force[a] = -drag * ax;
            force[a + 1] = -drag * ay - GRAVITY * MASS[i];
            force[a + 2] = -drag * az + push * MASS[i];
        }
        // Musculos: la base, firme pero no rigida; el segundo tramo solo acompana. El resto, nada.
        double om = 12 + 13 * tension, mass = TOTAL_MASS * .8, t1 = Math.min(1, tension), along = .6 + .35 * t1;
        double sx = wx * along, sy = wy * along - (.4 - .35 * t1), sz = wz * along, unit = 1 / (Math.sqrt(sx * sx + sy * sy + sz * sz) + 1e-9);
        second[0] = sx * unit;
        second[1] = sy * unit;
        second[2] = sz * unit;
        double pull = (1.2 + 6 * tension) * .45 * om * .45 * om * len[1];
        for (int k = 0; k < 3; k++) {
            double want = k == 0 ? wx : k == 1 ? wy : wz;
            force[k] += mass * (om * om * (p[k] + want * len[0] - p[3 + k]) - 2 * om * (v[k] - rootSpeed[k]));
            double f = pull * (second[k] - (p[6 + k] - p[3 + k]) / len[1]);
            force[3 + k] += f;
            force[k] -= f;
        }
        force[1] += GRAVITY * TOTAL_MASS * Math.max(0, wy + 1) * .9;
        // Articulaciones: accion y reaccion, para que no aparezca energia de la nada
        double size = rig.scale * rig.scale;
        for (int i = 1; i < N; i++) {
            double l0 = 1 / len[i - 1], l1 = 1 / len[i], stiff = STIFF[i] * size, damp = DAMP[i] * size;
            for (int k = 0; k < 3; k++) {
                int a = i * 3 + k;
                // p va un punto por delante de v: empieza en el arranque
                double bend = (p[a] - p[a - 3]) * l0 - (p[a + 3] - p[a]) * l1;
                double rate = (v[a - 3] - (i > 1 ? v[a - 6] : rootSpeed[k])) * l0 - (v[a] - v[a - 3]) * l1;
                double f = stiff * bend + damp * rate;
                force[a] += f * l1;
                force[a - 3] -= f * l1 + f * l0;
                if (i > 1) force[a - 6] += f * l0;
            }
        }
        sides();
        for (int i = 0; i < N; i++) {
            touching[i] = false;
            for (int a = i * 3; a < i * 3 + 3; a++) {
                v[a] += force[a] * h / MASS[i];
                before[a] = p[a + 3];
                p[a + 3] += v[a] * h;
            }
        }
        for (int pass = 0; pass < 4; pass++) {
            base();
            for (int i = 1; i < N; i++) link(i);
            collide(pass == 0);
        }
        // Echada en el suelo se recoloca despacio
        double limit = 900, lowest = 99;
        boolean floor = false;
        for (int i = 0; i < N; i++) {
            lowest = Math.min(lowest, p[i * 3 + 4]);
            floor |= touching[i] && touch[i * 3 + 1] > .99;
        }
        if (floor && lowest < rig.radius[N - 1] + .1) limit = 60;
        for (int i = 0, a = 0; i < N; i++, a += 3) {
            double x = (p[a + 3] - before[a]) / h, y = (p[a + 4] - before[a + 1]) / h, z = (p[a + 5] - before[a + 2]) / h;
            double f = Math.min(1, limit / Math.max(Math.sqrt(x * x + y * y + z * z), 1e-6));
            x *= f;
            y *= f;
            z *= f;
            if (touching[i]) {
                // Al tocar no rebota y resbala con rozamiento
                double nx = touch[a], ny = touch[a + 1], nz = touch[a + 2], vn = x * nx + y * ny + z * nz;
                double out = Math.min(Math.max(vn, 0), 25), slide = 1 - 8 * h;
                x = (x - vn * nx) * slide + nx * out;
                y = (y - vn * ny) * slide + ny * out;
                z = (z - vn * nz) * slide + nz * out;
            }
            v[a] = x;
            v[a + 1] = y;
            v[a + 2] = z;
        }
    }

    /** Mantiene el largo del primer tramo y no lo deja subir de {@link #TOP}. */
    private void base() {
        double[] m = now.turn[0], p = this.p;
        double dx = p[3] - p[0], dy = p[4] - p[1], dz = p[5] - p[2], len = rig.length[0];
        double x = m[0] * dx + m[3] * dy + m[6] * dz, y = m[1] * dx + m[4] * dy + m[7] * dz, z = m[2] * dx + m[5] * dy + m[8] * dz;
        double n = Math.sqrt(x * x + y * y + z * z) + 1e-9;
        z = Math.min(z / n, TOP);
        double flat = Math.sqrt(Math.max(0, 1 - z * z)) / (Math.sqrt(x * x + y * y) / n + 1e-9);
        x = x / n * flat;
        y = y / n * flat;
        for (int k = 0; k < 3; k++) p[3 + k] = p[k] + (m[k * 3] * x + m[k * 3 + 1] * y + m[k * 3 + 2] * z) * len;
    }

    /** Mantiene el largo de un tramo y no deja que su articulacion se doble de mas. */
    private void link(int i) {
        double[] p = this.p;
        int a0 = i * 3 - 3, a = i * 3, b = i * 3 + 3;
        double len = rig.length[i], wi = 1 / MASS[i], wa = 1 / MASS[i - 1], sum = wi + wa;
        double ax = p[a], ay = p[a + 1], az = p[a + 2], bx = p[b], by = p[b + 1], bz = p[b + 2];
        double x = bx - ax, y = by - ay, z = bz - az, fix = (1 - len / (Math.sqrt(x * x + y * y + z * z) + 1e-9)) / sum;
        x *= fix;
        y *= fix;
        z *= fix;
        bx -= wi * x;
        by -= wi * y;
        bz -= wi * z;
        ax += wa * x;
        ay += wa * y;
        az += wa * z;
        double px = ax - p[a0], py = ay - p[a0 + 1], pz = az - p[a0 + 2], n = 1 / (Math.sqrt(px * px + py * py + pz * pz) + 1e-9);
        px *= n;
        py *= n;
        pz *= n;
        double ex = bx - ax, ey = by - ay, ez = bz - az;
        n = 1 / (Math.sqrt(ex * ex + ey * ey + ez * ez) + 1e-9);
        ex *= n;
        ey *= n;
        ez *= n;
        double cos = Math.max(-1, Math.min(1, ex * px + ey * py + ez * pz));
        if (cos < BEND_COS[i]) {
            ex -= px * cos;
            ey -= py * cos;
            ez -= pz * cos;
            n = 1 / (Math.sqrt(ex * ex + ey * ey + ez * ez) + 1e-9);
            double c = BEND_COS[i], s = BEND_SIN[i] * n;
            x = (ax + (px * c + ex * s) * len - bx) / sum;
            y = (ay + (py * c + ey * s) * len - by) / sum;
            z = (az + (pz * c + ez * s) * len - bz) / sum;
            bx += wi * x;
            by += wi * y;
            bz += wi * z;
            ax -= wa * x;
            ay -= wa * y;
            az -= wa * z;
        }
        p[a] = ax;
        p[a + 1] = ay;
        p[a + 2] = az;
        p[b] = bx;
        p[b + 1] = by;
        p[b + 2] = bz;
    }

    /** Pone cada punto en los ejes de cada caja: todos, y apunta cuales pueden chocar, o ({@code !all}) solo esos. */
    private void locate(boolean all) {
        double[] q = points, p = this.p, local = this.local;
        for (int i = 0; i < N * 3; i++) {
            q[i] = (p[i] + p[i + 3]) / 2;
            q[N * 3 + i] = p[i + 3];
        }
        for (int b = 0; b < near.length; b++) {
            int mask = all ? (1 << 2 * N) - 1 : near[b], found = 0;
            if (mask == 0) continue;
            double[] m = now.turn[rig.boxBone[b]], t = now.move[rig.boxBone[b]], ce = rig.center[b], me = rig.half[b];
            double m0 = m[0], m1 = m[1], m2 = m[2], m3 = m[3], m4 = m[4], m5 = m[5], m6 = m[6], m7 = m[7], m8 = m[8];
            double tx = t[0], ty = t[1], tz = t[2], hx = me[0] + NEAR, hy = me[1] + NEAR, hz = me[2] + NEAR;
            for (int j = 0; j < 2 * N; j++) {
                if ((mask >> j & 1) == 0) continue;
                double x = q[j * 3] - tx, y = q[j * 3 + 1] - ty, z = q[j * 3 + 2] - tz;
                double a = m0 * x + m3 * y + m6 * z - ce[0], c = m1 * x + m4 * y + m7 * z - ce[1], d = m2 * x + m5 * y + m8 * z - ce[2];
                int at = (b * 2 * N + j) * 3;
                local[at] = a;
                local[at + 1] = c;
                local[at + 2] = d;
                if (Math.abs(a) < hx && Math.abs(c) < hy && Math.abs(d) < hz) found |= 1 << j;
            }
            if (all) near[b] = found;
        }
    }

    /** Por que cara esta fuera cada punto de cada caja: se recuerda para no salir por el lado contrario. */
    private void sides() {
        locate(true);
        for (int b = 0; b < near.length; b++) {
            double[] me = rig.half[b];
            for (int j = 0; j < 2 * N; j++) {
                int at = (b * 2 * N + j) * 3, axis = 0;
                double most = Math.abs(local[at]) - me[0];
                for (int k = 1; k < 3; k++) {
                    double out = Math.abs(local[at + k]) - me[k];
                    if (out <= most) continue;
                    axis = k;
                    most = out;
                }
                face[b * 2 * N + j] = local[at + axis] >= 0 ? axis + 1 : -axis - 1;
            }
        }
    }

    /** Saca la cola del cuerpo, las patas y el suelo, por la cara por la que venia. */
    private void collide(boolean first) {
        locate(first);
        for (int b = 0; b < near.length; b++) {
            if (near[b] == 0) continue;
            double[] me = rig.half[b], m = now.turn[rig.boxBone[b]];
            for (int j = 1; j < 2 * N; j++) {
                // El arranque de la cola sale del propio cuerpo
                if ((near[b] >> j & 1) == 0 || j == N && rig.boxBone[b] == 0) continue;
                int i = j % N, at = (b * 2 * N + j) * 3;
                double x = local[at], y = local[at + 1], z = local[at + 2], r = rig.radius[i];
                if (Math.abs(x) >= me[0] + r || Math.abs(y) >= me[1] + r || Math.abs(z) >= me[2] + r) continue;
                double dx = x - Math.max(-me[0], Math.min(me[0], x)), dy = y - Math.max(-me[1], Math.min(me[1], y)), dz = z - Math.max(-me[2], Math.min(me[2], z));
                double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
                if (dist > r) continue;
                if (dist > 1e-6) {
                    double f = (r - dist) / dist;
                    dx *= f;
                    dy *= f;
                    dz *= f;
                } else {
                    int f = face[b * 2 * N + j], axis = Math.abs(f) - 1;
                    double out = (me[axis] + r) * Math.signum(f) - local[at + axis];
                    dx = axis == 0 ? out : 0;
                    dy = axis == 1 ? out : 0;
                    dz = axis == 2 ? out : 0;
                }
                x = m[0] * dx + m[1] * dy + m[2] * dz;
                y = m[3] * dx + m[4] * dy + m[5] * dz;
                z = m[6] * dx + m[7] * dy + m[8] * dz;
                double n = Math.sqrt(x * x + y * y + z * z) + 1e-9;
                hit(i, x / n, y / n, z / n);
                move(i, x, y, z, 1);
                if (j < N) move(i - 1, x, y, z, i > 1 ? 1 : .3);
            }
        }
        for (int i = 0; i < N; i++) {
            if (p[i * 3 + 4] >= rig.radius[i]) continue;
            p[i * 3 + 4] = rig.radius[i];
            hit(i, 0, 1, 0);
        }
    }

    private void hit(int i, double x, double y, double z) {
        touching[i] = true;
        touch[i * 3] = x;
        touch[i * 3 + 1] = y;
        touch[i * 3 + 2] = z;
    }

    private void move(int i, double x, double y, double z, double f) {
        p[i * 3 + 3] += x * f;
        p[i * 3 + 4] += y * f;
        p[i * 3 + 5] += z * f;
    }

    /** Giros totales (X y Z, radianes) de cada hueso de la cola: {x0, z0, x1, z1...}. */
    public void rotations(double[] out) {
        double[] a = last.turn[0].clone(), d = new double[3], next = new double[9];
        for (int i = 0; i < N; i++) {
            for (int k = 0; k < 3; k++) d[k] = (p[i * 3 + 3 + k] - p[i * 3 + k]) / rig.length[i];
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
}
