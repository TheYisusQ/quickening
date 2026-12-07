package dev.quickening.api.path;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * Rutas en 3D para los que nadan o vuelan, con Lazy Theta*: tramos rectos en cualquier direccion
 * del espacio. Desde cada bloque se puede ir a sus 26 vecinos sin recortar esquinas, y se salta al
 * antecesor si hay linea recta libre para todo el cuerpo.
 *
 * <p>Los puntos de la ruta son el centro de la base del cuerpo (como los pies en tierra): x y z en el
 * centro del bloque, y en la parte de abajo.
 */
public final class ThetaStar3D {
    private ThetaStar3D() {}

    private static final double SAMPLE_STEP = 0.25;
    /**
     * Peso de la distancia que falta: en 3D, con 1.0 se exploran capas enteras de agua o aire delante
     * de cada pared. Un poco mas va directo a rodearla; la ruta sale algo menos perfecta, y los tramos
     * rectos de Theta* lo arreglan casi todo.
     */
    private static final double HEURISTIC_WEIGHT = 2.0;
    private static final int[][] DIRS;

    static {
        List<int[]> d = new ArrayList<>();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx != 0 || dy != 0 || dz != 0) d.add(new int[]{dx, dy, dz});
                }
            }
        }
        DIRS = d.toArray(new int[0][]);
    }

    private static final class Node {
        final int x, y, z;
        final float pen;
        double g = Double.MAX_VALUE;
        Node parent, via;
        double viaG = Double.MAX_VALUE;
        boolean closed;
        long queuedVersion;

        Node(int x, int y, int z, float pen) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.pen = pen;
        }
    }

    private record Entry(Node node, double f, long version) {}

    /**
     * @param maxExpanded tope de bloques a explorar; si se pasa, devuelve la ruta hasta el bloque mas
     *                    cercano al destino que haya visto
     * @param goalRadius  a que distancia (en 3D) del destino se da por llegado
     */
    public static ThetaStar.Result find(Volume volume, PathAgent agent, int sx, int sy, int sz,
                                        double gx, double gy, double gz, int maxExpanded, double goalRadius) {
        return new Search(volume, agent, gx, gy, gz).run(sx, sy, sz, maxExpanded, goalRadius);
    }

    /** Si el cuerpo cabe en linea recta entre dos puntos cualesquiera (base del cuerpo). */
    public static boolean clearLine(Volume volume, PathAgent agent, double ax, double ay, double az,
                                    double bx, double by, double bz) {
        return !Double.isNaN(lineCost(volume::cost, agent, ax, ay, az, bx, by, bz));
    }

    interface CellCost {
        float cost(int x, int y, int z);
    }

    /** Coste de la linea recta (largo mas el coste de los bloques que cruza el centro), o NaN. */
    static double lineCost(CellCost cells, PathAgent agent, double ax, double ay, double az,
                           double bx, double by, double bz) {
        double dx = bx - ax, dy = by - ay, dz = bz - az;
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        int steps = Math.max(1, (int) Math.ceil(len / SAMPLE_STEP));
        double hw = agent.halfWidth() - 1e-3;
        double h = Math.max(0.1, agent.bodyHeight()) - 1e-3;
        double pen = 0;
        long lastBox = Long.MIN_VALUE, lastCell = Long.MIN_VALUE;
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            double px = ax + dx * t, py = ay + dy * t, pz = az + dz * t;
            int x0 = (int) Math.floor(px - hw), x1 = (int) Math.floor(px + hw);
            int y0 = (int) Math.floor(py + 1e-3), y1 = (int) Math.floor(py + h);
            int z0 = (int) Math.floor(pz - hw), z1 = (int) Math.floor(pz + hw);
            long box = ThetaStar.key(x0, y0, z0) * 31 + ThetaStar.key(x1, y1, z1);
            if (box != lastBox) {
                lastBox = box;
                for (int x = x0; x <= x1; x++) {
                    for (int y = y0; y <= y1; y++) {
                        for (int z = z0; z <= z1; z++) {
                            if (cells.cost(x, y, z) < 0f) return Double.NaN;
                        }
                    }
                }
            }
            int cx = (int) Math.floor(px), cy = (int) Math.floor(py + h * 0.5), cz = (int) Math.floor(pz);
            long c = ThetaStar.key(cx, cy, cz);
            if (c != lastCell) {
                lastCell = c;
                pen += Math.max(0f, cells.cost(cx, cy, cz));
            }
        }
        return len + pen;
    }

    private static final class Search {
        final Volume volume;
        final PathAgent agent;
        final double gx, gy, gz;
        final Map<Long, Node> nodes = new HashMap<>();
        final LongFloatMap cellCache = new LongFloatMap();
        final LongFloatMap bodyCache = new LongFloatMap();
        final PriorityQueue<Entry> open = new PriorityQueue<>((a, b) -> Double.compare(a.f, b.f));
        long version;

        Search(Volume volume, PathAgent agent, double gx, double gy, double gz) {
            this.volume = volume;
            this.agent = agent;
            this.gx = gx;
            this.gy = gy;
            this.gz = gz;
        }

        ThetaStar.Result run(int sx, int sy, int sz, int maxExpanded, double goalRadius) {
            Node start = new Node(sx, sy, sz, Math.max(0f, body(sx, sy, sz)));
            nodes.put(ThetaStar.key(sx, sy, sz), start);
            start.g = 0;
            start.parent = start;
            push(start, HEURISTIC_WEIGHT * h(start));
            Node best = start;
            double bestH = h(start);
            int expanded = 0;
            while (!open.isEmpty()) {
                Entry e = open.poll();
                Node n = e.node;
                if (n.closed || e.version != n.queuedVersion) continue;
                if (n.parent != n && n.parent != null && n.parent != n.via) {
                    double los = line(n.parent, n);
                    double lineG = Double.isNaN(los) ? Double.MAX_VALUE : n.parent.g + los;
                    double oldG = n.g;
                    if (lineG <= n.viaG) {
                        n.g = lineG;
                    } else {
                        n.parent = n.via;
                        n.g = n.viaG;
                    }
                    if (n.g > oldG + 1e-6) {
                        push(n, n.g + HEURISTIC_WEIGHT * h(n));
                        continue;
                    }
                }
                n.closed = true;
                expanded++;
                double hn = h(n);
                if (hn <= goalRadius) return new ThetaStar.Result(build(n), true, expanded);
                if (hn < bestH) {
                    bestH = hn;
                    best = n;
                }
                if (expanded >= maxExpanded) break;
                expand(n);
            }
            return new ThetaStar.Result(best == start ? List.of() : build(best), false, expanded);
        }

        void expand(Node n) {
            for (int[] d : DIRS) {
                int nx = n.x + d[0], ny = n.y + d[1], nz = n.z + d[2];
                float pen = body(nx, ny, nz);
                if (pen < 0f) continue;
                // Sin recortar esquinas: en diagonal, los pasos por cada eje tambien libres.
                if (!cornersFree(n, d)) continue;
                long k = ThetaStar.key(nx, ny, nz);
                Node m = nodes.get(k);
                if (m == null) {
                    m = new Node(nx, ny, nz, pen);
                    nodes.put(k, m);
                }
                if (m.closed) continue;
                double step = Math.sqrt(d[0] * d[0] + d[1] * d[1] + d[2] * d[2]) + m.pen;
                double viaG = n.g + step;
                if (viaG < m.viaG) {
                    m.via = n;
                    m.viaG = viaG;
                }
                double g = viaG;
                Node parent = n;
                Node p = n.parent;
                if (p != null && p != n) {
                    double guess = p.g + dist(p, m) + m.pen;
                    if (guess <= g + 1e-9) {
                        g = guess;
                        parent = p;
                    }
                }
                if (g < m.g) {
                    m.g = g;
                    m.parent = parent;
                    push(m, g + HEURISTIC_WEIGHT * h(m));
                }
            }
        }

        boolean cornersFree(Node n, int[] d) {
            int axes = (d[0] != 0 ? 1 : 0) + (d[1] != 0 ? 1 : 0) + (d[2] != 0 ? 1 : 0);
            if (axes < 2) return true;
            for (int mask = 1; mask < 7; mask++) {
                int mx = (mask & 1) != 0 ? d[0] : 0, my = (mask & 2) != 0 ? d[1] : 0, mz = (mask & 4) != 0 ? d[2] : 0;
                if ((mx == d[0] && my == d[1] && mz == d[2]) || (mx == 0 && my == 0 && mz == 0)) continue;
                if (body(n.x + mx, n.y + my, n.z + mz) < 0f) return false;
            }
            return true;
        }

        /** Coste de tener el cuerpo con la base en este bloque (todos los bloques que ocupa), o negativo. */
        float body(int x, int y, int z) {
            long k = ThetaStar.key(x, y, z);
            float c = bodyCache.get(k);
            if (!Float.isNaN(c)) return c;
            float worst = 0f;
            int f = agent.footprint(), hgt = agent.height();
            outer:
            for (int i = 0; i < f; i++) {
                for (int j = 0; j < hgt; j++) {
                    for (int l = 0; l < f; l++) {
                        float v = cell(x + i, y + j, z + l);
                        if (v < 0f) {
                            worst = Volume.BLOCKED;
                            break outer;
                        }
                        worst = Math.max(worst, v);
                    }
                }
            }
            bodyCache.put(k, worst);
            return worst;
        }

        float cell(int x, int y, int z) {
            long k = ThetaStar.key(x, y, z);
            float c = cellCache.get(k);
            if (Float.isNaN(c)) {
                c = volume.cost(x, y, z);
                cellCache.put(k, c);
            }
            return c;
        }

        double line(Node a, Node b) {
            return lineCost(this::cell, agent, agent.center(a.x), a.y, agent.center(a.z),
                    agent.center(b.x), b.y, agent.center(b.z));
        }

        double dist(Node a, Node b) {
            double dx = a.x - b.x, dy = a.y - b.y, dz = a.z - b.z;
            return Math.sqrt(dx * dx + dy * dy + dz * dz);
        }

        double h(Node n) {
            double dx = agent.center(n.x) - gx, dy = n.y - gy, dz = agent.center(n.z) - gz;
            return Math.sqrt(dx * dx + dy * dy + dz * dz);
        }

        void push(Node n, double f) {
            n.queuedVersion = ++version;
            open.add(new Entry(n, f, n.queuedVersion));
        }

        List<PathPoint> build(Node end) {
            List<Node> chain = new ArrayList<>();
            for (Node n = end; ; n = n.parent) {
                chain.add(n);
                if (n.parent == n || n.parent == null) break;
            }
            Collections.reverse(chain);
            List<PathPoint> out = new ArrayList<>(chain.size());
            for (Node n : chain) out.add(new PathPoint(agent.center(n.x), n.y, agent.center(n.z), false));
            return out;
        }
    }

    /** Tabla long -> float sin cajas (NaN = no esta). */
    static final class LongFloatMap {
        private long[] keys = new long[1024];
        private float[] values = new float[1024];
        private boolean[] used = new boolean[1024];
        private int size;

        float get(long k) {
            int mask = keys.length - 1;
            for (int i = mix(k) & mask; used[i]; i = (i + 1) & mask) {
                if (keys[i] == k) return values[i];
            }
            return Float.NaN;
        }

        void put(long k, float v) {
            if ((size + 1) * 2 > keys.length) grow();
            int mask = keys.length - 1;
            int i = mix(k) & mask;
            while (used[i]) {
                if (keys[i] == k) {
                    values[i] = v;
                    return;
                }
                i = (i + 1) & mask;
            }
            used[i] = true;
            keys[i] = k;
            values[i] = v;
            size++;
        }

        private void grow() {
            long[] ok = keys;
            float[] ov = values;
            boolean[] ou = used;
            keys = new long[ok.length * 2];
            values = new float[ok.length * 2];
            used = new boolean[ok.length * 2];
            size = 0;
            for (int i = 0; i < ok.length; i++) if (ou[i]) put(ok[i], ov[i]);
        }

        private static int mix(long k) {
            long h = k * 0x9E3779B97F4A7C15L;
            return (int) (h ^ (h >>> 32));
        }
    }
}
