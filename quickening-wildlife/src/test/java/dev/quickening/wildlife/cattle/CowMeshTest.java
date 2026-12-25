package dev.quickening.wildlife.cattle;

import dev.quickening.wildlife.cattle.CowCoat.Color;
import dev.quickening.wildlife.cattle.CowCoat.Pattern;
import dev.quickening.wildlife.cattle.CowShape.Key;
import dev.quickening.wildlife.cattle.CowShape.Kind;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class CowMeshTest {
    /** Vista desde fuera, la malla que se dibuja es la misma vaca: solo faltan caras que nadie ve. */
    @Test
    void seVeIgualQueSusCubos() {
        Random random = new Random(3);
        for (int i = 0; i < 24; i++) {
            Kind kind = Kind.values()[i % 3];
            CowShape shape = new CowShape(new Key(i * 7919, i % 4 == 0 ? i % 16 : 15, kind, Color.ROJO, Pattern.MANCHAS, true, i % 2 * 10));
            CowMesh mesh = new CowMesh(shape);
            for (CowMesh.Part part : mesh.parts) {
                CowShape.Bone bone = shape.bones.get(part.name);
                for (int k = 0; k < 60; k++) {
                    // Un rayo hacia el centro de alguna pieza del hueso, contra sus cajas y contra la malla
                    var own = shape.cubes.stream().filter(c -> c.bone == bone).toList();
                    if (own.isEmpty()) continue;
                    CowShape.Cube aim = own.get(random.nextInt(own.size()));
                    double[] from = new double[3], way = new double[3];
                    for (int a = 0; a < 3; a++) {
                        from[a] = (random.nextDouble() + .4) * (random.nextBoolean() ? 80 : -80);
                        way[a] = aim.from[a] + (aim.to[a] - aim.from[a]) * (.1 + .8 * random.nextDouble()) - from[a];
                    }
                    double boxes = 9;
                    for (CowShape.Cube c : own) boxes = Math.min(boxes, box(c, from, way));
                    assertTrue(mesh(part, from, way) <= boxes + 1e-3, shape.key + " " + part.name);
                }
            }
        }
    }

    private static double box(CowShape.Cube c, double[] o, double[] d) {
        double in = 0, out = 9;
        for (int a = 0; a < 3; a++) {
            double x = (c.from[a] - o[a]) / d[a], y = (c.to[a] - o[a]) / d[a];
            in = Math.max(in, Math.min(x, y));
            out = Math.min(out, Math.max(x, y));
        }
        return in < out ? in : 9;
    }

    private static double mesh(CowMesh.Part part, double[] o, double[] d) {
        double best = 9;
        for (int q = 0; q < part.faces(); q++) {
            double[][] p = new double[4][3];
            for (int i = 0; i < 4; i++) for (int a = 0; a < 3; a++) p[i][a] = part.points[part.corners[q * 4 + i] * 3 + a] * 16.0;
            double[] u = less(p[1], p[0]), v = less(p[3], p[0]);
            double[] n = {u[1] * v[2] - u[2] * v[1], u[2] * v[0] - u[0] * v[2], u[0] * v[1] - u[1] * v[0]};
            double t = dot(n, less(p[0], o)) / dot(n, d);
            double[] at = {o[0] + d[0] * t - p[0][0], o[1] + d[1] * t - p[0][1], o[2] + d[2] * t - p[0][2]};
            double s = dot(at, u) / dot(u, u), r = dot(at, v) / dot(v, v);
            if (t > 0 && s > -1e-4 && s < 1.0001 && r > -1e-4 && r < 1.0001) best = Math.min(best, t);
        }
        return best;
    }

    private static double[] less(double[] a, double[] b) {
        return new double[] {a[0] - b[0], a[1] - b[1], a[2] - b[2]};
    }

    private static double dot(double[] a, double[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }
}
