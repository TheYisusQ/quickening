package dev.quickening.wildlife.cattle;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Lo que se dibuja de una vaca, listo para ir deprisa: solo los huesos que se mueven, cada uno con las
 * caras de sus piezas fijas (cuernos, hocico, setas...) ya colocadas y sin las que quedan tapadas dentro
 * del propio cuerpo. Java puro, como {@link CowShape}.
 */
public final class CowMesh {
    /** Los huesos que mueve alguien: los clips, la mirada, los parpados o la fisica de la cola. */
    private static final Set<String> MOVING = Set.of("body", "udder", "neck", "head", "jaw", "right_ear", "left_ear",
            "right_pupil", "left_pupil", "right_eyelid", "left_eyelid", "tail", "tail2", "tail3", "tail4", "tail5",
            "right_front_leg", "left_front_leg", "right_hind_leg", "left_hind_leg",
            "right_front_leg_lower", "left_front_leg_lower", "right_hind_leg_lower", "left_hind_leg_lower");
    /** Hasta este ancho (pixeles), un escalon entre dos piezas se ilumina como el lado al que da. */
    private static final double RIM = 1.5;
    private static final double E = 1e-4;

    /** Un hueso que se mueve y sus caras. */
    public static final class Part {
        public final String name;
        /** El hueso que lo lleva, o null. */
        public final Part parent;
        public final double[] pivot, rotation;
        /** Puntos (x, y, z), en bloques. */
        public float[] points = new float[0];
        /** Por cara: sus cuatro puntos. */
        public int[] corners = new int[0];
        /** Por cara: u, v (0-1 en la textura de {@link CowShape#SIZE}) de cada punto, y su normal. */
        public float[] uvs = new float[0], normals = new float[0];

        Part(CowShape.Bone bone, Part parent) {
            name = bone.name;
            this.parent = parent;
            pivot = bone.pivot;
            rotation = bone.rotation;
        }

        public int faces() {
            return corners.length / 4;
        }
    }

    /** Cada padre va antes que sus hijos. */
    public final List<Part> parts = new ArrayList<>();

    /** Una cara o un trozo: el de su textura va de (s0, t0) a (s1, t1). */
    private record Piece(CowShape.Cube cube, CowShape.Face face, double s0, double t0, double s1, double t1, int axis, int sign) {}

    public CowMesh(CowShape shape) {
        Map<CowShape.Bone, Part> made = new LinkedHashMap<>();
        for (CowShape.Bone b : shape.bones.values()) {
            if (!MOVING.contains(b.name)) continue;
            CowShape.Bone up = owner(b.parent);
            Part part = new Part(b, up == null ? null : made.get(up));
            made.put(b, part);
            parts.add(part);
        }
        for (var entry : made.entrySet()) {
            List<CowShape.Cube> own = new ArrayList<>();
            for (CowShape.Cube c : shape.cubes) if (owner(c.bone) == entry.getKey()) own.add(c);
            List<Piece> pieces = new ArrayList<>();
            for (CowShape.Cube c : own) {
                boolean leg = c.bone.name.endsWith("_leg");
                for (CowShape.Face f : CowShape.Face.values()) {
                    if (leg) leg(shape, c, f, pieces);
                    else face(c, f, own, pieces);
                }
            }
            fill(entry.getValue(), entry.getKey(), pieces);
        }
    }

    /** El hueso que mueve a este: el mismo o el primero de sus padres que se mueva. */
    private static CowShape.Bone owner(CowShape.Bone b) {
        while (b != null && !MOVING.contains(b.name)) b = b.parent;
        return b;
    }

    /** Si el hueso no esta girado respecto al que lo mueve. */
    private static boolean straight(CowShape.Bone b) {
        for (CowShape.Bone n = b; n != null && !MOVING.contains(n.name); n = n.parent) {
            if (n.rotation[0] != 0 || n.rotation[1] != 0 || n.rotation[2] != 0) return false;
        }
        return true;
    }

    private static int axis(CowShape.Face f) {
        return switch (f) {
            case EAST, WEST -> 0;
            case UP, DOWN -> 1;
            case NORTH, SOUTH -> 2;
        };
    }

    private static int sign(CowShape.Face f) {
        return f == CowShape.Face.EAST || f == CowShape.Face.UP || f == CowShape.Face.SOUTH ? 1 : -1;
    }

    /** Quita de la cara lo que tapan las otras piezas del mismo hueso. */
    private static void face(CowShape.Cube c, CowShape.Face f, List<CowShape.Cube> own, List<Piece> out) {
        int ax = axis(f), sg = sign(f);
        Piece whole = new Piece(c, f, 0, 0, 1, 1, ax, sg);
        if (!straight(c.bone)) {
            out.add(whole);
            return;
        }
        double[] o = c.point(f, 0, 0), ds = c.point(f, 1, 0), dt = c.point(f, 0, 1);
        int sa = 0, ta = 0;
        for (int k = 0; k < 3; k++) {
            ds[k] -= o[k];
            dt[k] -= o[k];
            if (ds[k] != 0) sa = k;
            if (dt[k] != 0) ta = k;
        }
        List<double[]> left = new ArrayList<>(List.of(new double[] {0, 0, 1, 1}));
        double front = o[ax] + sg * 2 * E;
        for (CowShape.Cube other : own) {
            if (other == c || !straight(other.bone) || other.from[ax] >= front || other.to[ax] <= front) continue;
            double a = (other.from[sa] - o[sa]) / ds[sa], b = (other.to[sa] - o[sa]) / ds[sa];
            double d = (other.from[ta] - o[ta]) / dt[ta], e = (other.to[ta] - o[ta]) / dt[ta];
            double s0 = Math.min(a, b), s1 = Math.max(a, b), t0 = Math.min(d, e), t1 = Math.max(d, e);
            List<double[]> next = new ArrayList<>();
            for (double[] r : left) {
                if (s0 >= r[2] - E || s1 <= r[0] + E || t0 >= r[3] - E || t1 <= r[1] + E) {
                    next.add(r);
                    continue;
                }
                double m0 = Math.max(s0, r[0]), m1 = Math.min(s1, r[2]);
                if (m0 > r[0] + E) next.add(new double[] {r[0], r[1], m0, r[3]});
                if (m1 < r[2] - E) next.add(new double[] {m1, r[1], r[2], r[3]});
                if (t0 > r[1] + E) next.add(new double[] {m0, r[1], m1, t0});
                if (t1 < r[3] - E) next.add(new double[] {m0, t1, m1, r[3]});
            }
            left = next;
        }
        if (left.size() > 4) {
            out.add(whole);
            return;
        }
        for (double[] r : left) {
            boolean cut = r[0] > 0 || r[1] > 0 || r[2] < 1 || r[3] < 1;
            int axis = ax, side = sg;
            double w = (r[2] - r[0]) * Math.abs(ds[sa]), h = (r[3] - r[1]) * Math.abs(dt[ta]);
            if (cut && Math.min(w, h) <= RIM) {
                // Un borde estrecho da a un lado de su propia pieza: con la luz de ese lado no se nota el escalon
                if (w <= h && (r[0] <= 0) != (r[2] >= 1)) {
                    axis = sa;
                    side = (r[2] >= 1) == ds[sa] > 0 ? 1 : -1;
                } else if (h < w && (r[1] <= 0) != (r[3] >= 1)) {
                    axis = ta;
                    side = (r[3] >= 1) == dt[ta] > 0 ? 1 : -1;
                }
            }
            out.add(new Piece(c, f, r[0], r[1], r[2], r[3], axis, side));
        }
    }

    /** El tramo de arriba de una pata: lo que queda a la altura del tronco solo asoma por fuera, como un borde. */
    private static void leg(CowShape shape, CowShape.Cube c, CowShape.Face f, List<Piece> out) {
        int side = c.from[0] + c.to[0] > 0 ? 1 : -1;
        if (f == CowShape.Face.UP) out.add(new Piece(c, f, 0, 0, 1, 1, 0, side));
        else if (f == CowShape.Face.NORTH || f == CowShape.Face.SOUTH) {
            String trunk = c.bone.name.contains("front") ? "pecho" : "cadera";
            double low = c.to[1];
            for (CowShape.Cube b : shape.cubes) if (b.name.equals(trunk)) low = b.from[1];
            double t = Math.max(0, Math.min(1, (c.to[1] - low) / (c.to[1] - c.from[1])));
            if (t > E) out.add(new Piece(c, f, 0, 0, 1, t, 0, side));
            if (t < 1 - E) out.add(new Piece(c, f, 0, t, 1, 1, 2, sign(f)));
        } else out.add(new Piece(c, f, 0, 0, 1, 1, axis(f), sign(f)));
    }

    private static void fill(Part part, CowShape.Bone bone, List<Piece> pieces) {
        part.corners = new int[pieces.size() * 4];
        part.uvs = new float[pieces.size() * 8];
        part.normals = new float[pieces.size() * 3];
        Map<List<Float>, Integer> seen = new LinkedHashMap<>();
        for (int q = 0; q < pieces.size(); q++) {
            Piece p = pieces.get(q);
            double[] uv = p.cube.uv[p.face.ordinal()];
            // El mismo sentido que GeckoLib: de el se saca que lado de la cara es el de fuera
            for (int i = 0; i < 4; i++) {
                double s = i == 0 || i == 3 ? p.s1 : p.s0, t = i >= 2 != (p.face == CowShape.Face.DOWN) ? p.t1 : p.t0;
                double[] at = p.cube.point(p.face, s, t);
                turn(at, p.cube.bone, bone, true);
                List<Float> key = List.of((float) (at[0] / 16), (float) (at[1] / 16), (float) (at[2] / 16));
                part.corners[q * 4 + i] = seen.computeIfAbsent(key, k -> seen.size());
                part.uvs[q * 8 + i * 2] = (float) ((uv[0] + s * uv[2]) / CowShape.SIZE);
                part.uvs[q * 8 + i * 2 + 1] = (float) ((uv[1] + t * uv[3]) / CowShape.SIZE);
            }
            double[] normal = new double[3];
            normal[p.axis] = p.sign;
            turn(normal, p.cube.bone, bone, false);
            for (int k = 0; k < 3; k++) part.normals[q * 3 + k] = (float) normal[k];
        }
        part.points = new float[seen.size() * 3];
        int n = 0;
        for (List<Float> at : seen.keySet()) for (float v : at) part.points[n++] = v;
    }

    /** Lleva un punto (o una direccion) de una pieza fija al hueso que la mueve. */
    private static void turn(double[] p, CowShape.Bone from, CowShape.Bone to, boolean point) {
        for (CowShape.Bone b = from; b != to; b = b.parent) {
            if (b.rotation[0] == 0 && b.rotation[1] == 0 && b.rotation[2] == 0) continue;
            double x = p[0] - (point ? b.pivot[0] : 0), y = p[1] - (point ? b.pivot[1] : 0), z = p[2] - (point ? b.pivot[2] : 0);
            double ax = Math.toRadians(b.rotation[0]), ay = Math.toRadians(b.rotation[1]), az = Math.toRadians(b.rotation[2]);
            double y1 = y * Math.cos(ax) - z * Math.sin(ax), z1 = y * Math.sin(ax) + z * Math.cos(ax);
            double x2 = x * Math.cos(ay) + z1 * Math.sin(ay), z2 = -x * Math.sin(ay) + z1 * Math.cos(ay);
            p[0] = x2 * Math.cos(az) - y1 * Math.sin(az) + (point ? b.pivot[0] : 0);
            p[1] = x2 * Math.sin(az) + y1 * Math.cos(az) + (point ? b.pivot[1] : 0);
            p[2] = z2 + (point ? b.pivot[2] : 0);
        }
    }
}
