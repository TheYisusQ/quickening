package dev.quickening.api.path;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * Busca rutas en cualquier angulo con Lazy Theta*, una variante de A*: al avanzar, si hay linea
 * recta libre desde el antecesor del bloque actual, se lo salta. Asi las rutas son tramos rectos en
 * cualquier direccion en vez del "recto, diagonal, recto" de la cuadricula.
 *
 * <p>Los cambios de altura (subir un bloque saltando o dejarse caer) solo se hacen entre bloques
 * vecinos y quedan como puntos fijos de la ruta.
 *
 * <p>Es Java puro y no guarda estado entre busquedas: se puede usar desde cualquier hilo con su
 * propio {@link Terrain}.
 */
public final class ThetaStar {
    private ThetaStar() {}

    /** Resultado: la ruta (desde el punto de salida) y si llega al destino o se queda lo mas cerca posible. */
    public record Result(List<PathPoint> points, boolean reachesGoal, int expanded) {
        public boolean isEmpty() {
            return points.size() < 2;
        }
    }

    private static final double SQRT2 = Math.sqrt(2.0);
    private static final double SAMPLE_STEP = 0.25;
    private static final int[][] DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

    private static final class Node {
        final int x, y, z;
        final float pen;
        double g = Double.MAX_VALUE, f;
        Node parent;
        /** Vecino desde el que se llego (para volver a el si no hay linea recta desde el antecesor). */
        Node via;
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
     * @param goalRadius  a que distancia en horizontal del destino se da por llegado
     */
    public static Result find(Terrain terrain, PathAgent agent, int sx, int sy, int sz,
                              double gx, double gy, double gz, int maxExpanded, double goalRadius) {
        Search s = new Search(terrain, agent, gx, gy, gz);
        return s.run(sx, sy, sz, maxExpanded, goalRadius);
    }

    /**
     * Si el cuerpo cabe en linea recta entre dos puntos cualesquiera (no solo centros de bloque)
     * con los pies a la altura {@code y}. Para el seguimiento: saber si puede ir directo.
     */
    public static boolean clearLine(Terrain terrain, PathAgent agent, double ax, double az, double bx, double bz, int y) {
        double len = Math.hypot(bx - ax, bz - az);
        int steps = Math.max(1, (int) Math.ceil(len / SAMPLE_STEP));
        double hw = agent.halfWidth() - 1e-3;
        long last = Long.MIN_VALUE;
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            double px = ax + (bx - ax) * t, pz = az + (bz - az) * t;
            int x0 = (int) Math.floor(px - hw), x1 = (int) Math.floor(px + hw);
            int z0 = (int) Math.floor(pz - hw), z1 = (int) Math.floor(pz + hw);
            long box = key(x0, 0, z0) * 31 + key(x1, 0, z1);
            if (box == last) continue;
            last = box;
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    if (terrain.standCost(x, y, z) < 0f) return false;
                }
            }
        }
        return true;
    }

    private static final class Search {
        final Terrain terrain;
        final PathAgent agent;
        final double gx, gy, gz;
        final Map<Long, Node> nodes = new HashMap<>();
        final Map<Long, Float> standCache = new HashMap<>();
        final PriorityQueue<Entry> open = new PriorityQueue<>((a, b) -> Double.compare(a.f, b.f));
        long version;

        Search(Terrain terrain, PathAgent agent, double gx, double gy, double gz) {
            this.terrain = terrain;
            this.agent = agent;
            this.gx = gx;
            this.gy = gy;
            this.gz = gz;
        }

        Result run(int sx, int sy, int sz, int maxExpanded, double goalRadius) {
            float startPen = valid(sx, sy, sz);
            Node start = new Node(sx, sy, sz, Math.max(0f, startPen));
            nodes.put(key(sx, sy, sz), start);
            start.g = 0;
            start.parent = start;
            push(start, h(start));
            Node best = start;
            double bestH = h(start);
            int expanded = 0;
            while (!open.isEmpty()) {
                Entry e = open.poll();
                Node n = e.node;
                if (n.closed || e.version != n.queuedVersion) continue;
                // Lazy Theta*: se comprueba ahora si de verdad hay linea recta desde el antecesor.
                // Si la linea sale mas cara de lo supuesto (terreno costoso), se vuelve a poner en cola.
                if (n.parent != n && n.parent != null && n.parent != n.via) {
                    double los = lineCost(n.parent, n);
                    double lineG = Double.isNaN(los) ? Double.MAX_VALUE : n.parent.g + los;
                    double oldG = n.g;
                    if (lineG <= n.viaG) {
                        n.g = lineG;
                    } else {
                        n.parent = n.via;
                        n.g = n.viaG;
                    }
                    if (n.g > oldG + 1e-6) {
                        push(n, n.g + h(n));
                        continue;
                    }
                }
                n.closed = true;
                expanded++;
                double hn = h(n);
                if (horizontalToGoal(n) <= goalRadius && Math.abs(n.y - gy) <= 1.5) {
                    return new Result(build(n), true, expanded);
                }
                if (hn < bestH) {
                    bestH = hn;
                    best = n;
                }
                if (expanded >= maxExpanded) break;
                expand(n);
            }
            return new Result(best == start ? List.of() : build(best), false, expanded);
        }

        void expand(Node n) {
            for (int[] d : DIRS) {
                int nx = n.x + d[0], nz = n.z + d[1];
                boolean diagonal = d[0] != 0 && d[1] != 0;
                int ny;
                if (valid(nx, n.y, nz) >= 0f) {
                    ny = n.y;
                    // En diagonal no se recortan esquinas: los dos lados tienen que estar libres.
                    if (diagonal && (valid(n.x + d[0], n.y, n.z) < 0f || valid(n.x, n.y, n.z + d[1]) < 0f)) continue;
                } else if (diagonal) {
                    continue;
                } else {
                    ny = findLanding(n, nx, nz);
                    if (ny == Integer.MIN_VALUE) continue;
                }
                long k = key(nx, ny, nz);
                Node m = nodes.get(k);
                if (m == null) {
                    m = new Node(nx, ny, nz, valid(nx, ny, nz));
                    nodes.put(k, m);
                }
                if (m.closed) continue;
                // Lazy Theta*: se supone linea recta desde el antecesor de n (si estan a la misma altura).
                Node p = n.parent;
                double step = stepCost(n, m);
                double viaG = n.g + step;
                if (viaG < m.viaG) {
                    m.via = n;
                    m.viaG = viaG;
                }
                double g = viaG;
                Node parent = n;
                if (p != null && p != n && p.y == ny && n.y == ny) {
                    double guess = p.g + dist(p, m) + m.pen;
                    if (guess <= g + 1e-9) {
                        g = guess;
                        parent = p;
                    }
                }
                if (g < m.g) {
                    m.g = g;
                    m.parent = parent;
                    push(m, g + h(m));
                }
            }
        }

        /** Altura a la que se llega a la columna vecina subiendo un bloque o dejandose caer. */
        int findLanding(Node n, int nx, int nz) {
            for (int up = 1; up <= agent.stepUp(); up++) {
                if (valid(nx, n.y + up, nz) >= 0f && headroom(n.x, n.y + agent.height(), n.z, up)
                        && terrain.floor(nx, n.y + up, nz) - terrain.floor(n.x, n.y, n.z) <= agent.jumpHeight()) return n.y + up;
            }
            for (int down = 1; down <= agent.maxDrop(); down++) {
                int ly = n.y - down;
                if (valid(nx, ly, nz) >= 0f) {
                    for (int yy = ly + agent.height(); yy <= n.y + agent.height() - 1; yy++) {
                        if (!columnClear(nx, yy, nz)) return Integer.MIN_VALUE;
                    }
                    return ly;
                }
                if (!columnClear(nx, ly + agent.height(), nz)) return Integer.MIN_VALUE;
            }
            return Integer.MIN_VALUE;
        }

        boolean headroom(int x, int y, int z, int rows) {
            for (int r = 0; r < rows; r++) if (!columnClear(x, y + r, z)) return false;
            return true;
        }

        boolean columnClear(int x, int y, int z) {
            int f = agent.footprint();
            for (int i = 0; i < f; i++) {
                for (int j = 0; j < f; j++) {
                    if (!terrain.clear(x + i, y, z + j)) return false;
                }
            }
            return true;
        }

        /** Coste de ir de un bloque al vecino, o NaN si no se puede. */
        double stepCost(Node a, Node b) {
            int dx = Math.abs(a.x - b.x), dz = Math.abs(a.z - b.z);
            if (dx > 1 || dz > 1) return Double.NaN;
            double c = (dx + dz == 2 ? SQRT2 : 1.0) + b.pen;
            int dy = b.y - a.y;
            if (dy > 0) c += 0.5 * dy;
            if (dy < 0) c += 0.25 * -dy;
            return c;
        }

        /**
         * Coste de la linea recta entre dos bloques a la misma altura (distancia mas el coste de los
         * bloques que pisa el centro), o NaN si el cuerpo no cabe por algun sitio del camino.
         */
        double lineCost(Node a, Node b) {
            if (a.y != b.y) return Double.NaN;
            double ax = agent.center(a.x), az = agent.center(a.z);
            double bx = agent.center(b.x), bz = agent.center(b.z);
            double len = Math.hypot(bx - ax, bz - az);
            int steps = Math.max(1, (int) Math.ceil(len / SAMPLE_STEP));
            double hw = agent.halfWidth() - 1e-3;
            double pen = 0;
            long lastCell = Long.MIN_VALUE;
            for (int i = 0; i <= steps; i++) {
                double t = (double) i / steps;
                double px = ax + (bx - ax) * t, pz = az + (bz - az) * t;
                int x0 = (int) Math.floor(px - hw), x1 = (int) Math.floor(px + hw);
                int z0 = (int) Math.floor(pz - hw), z1 = (int) Math.floor(pz + hw);
                for (int x = x0; x <= x1; x++) {
                    for (int z = z0; z <= z1; z++) {
                        if (cell(x, a.y, z) < 0f) return Double.NaN;
                    }
                }
                long c = key((int) Math.floor(px), a.y, (int) Math.floor(pz));
                if (c != lastCell) {
                    lastCell = c;
                    pen += Math.max(0f, cell((int) Math.floor(px), a.y, (int) Math.floor(pz)));
                }
            }
            return len + pen;
        }

        /** Coste de estar en un bloque con todo el cuerpo (los bloques que ocupa), o negativo. */
        float valid(int x, int y, int z) {
            int f = agent.footprint();
            float worst = 0f;
            for (int i = 0; i < f; i++) {
                for (int j = 0; j < f; j++) {
                    float c = cell(x + i, y, z + j);
                    if (c < 0f) return Terrain.BLOCKED;
                    worst = Math.max(worst, c);
                }
            }
            return worst;
        }

        float cell(int x, int y, int z) {
            long k = key(x, y, z);
            Float c = standCache.get(k);
            if (c == null) {
                c = terrain.standCost(x, y, z);
                standCache.put(k, c);
            }
            return c;
        }

        double dist(Node a, Node b) {
            return Math.hypot(a.x - b.x, a.z - b.z);
        }

        double h(Node n) {
            double dx = agent.center(n.x) - gx, dz = agent.center(n.z) - gz, dy = n.y - gy;
            return Math.sqrt(dx * dx + dy * dy + dz * dz);
        }

        double horizontalToGoal(Node n) {
            return Math.hypot(agent.center(n.x) - gx, agent.center(n.z) - gz);
        }

        void push(Node n, double f) {
            n.f = f;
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
            for (int i = 0; i < chain.size(); i++) {
                Node n = chain.get(i);
                boolean fixed = (i > 0 && chain.get(i - 1).y != n.y) || (i + 1 < chain.size() && chain.get(i + 1).y != n.y);
                out.add(new PathPoint(agent.center(n.x), n.y, agent.center(n.z), fixed));
            }
            return out;
        }
    }

    static long key(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFFL);
    }
}
