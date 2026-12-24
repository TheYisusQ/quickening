package dev.quickening.wildlife.cattle;

import dev.quickening.wildlife.cattle.CowCoat.Color;
import dev.quickening.wildlife.cattle.CowCoat.Pattern;
import dev.quickening.wildlife.cattle.CowShape.Key;
import dev.quickening.wildlife.cattle.CowShape.Kind;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

class CowShapeTest {
    private static CowShape cow(int seed, int growth, int build) {
        return new CowShape(new Key(seed, growth, Kind.COW, Color.NEGRO, Pattern.MANCHAS, true, build));
    }

    /** Cualquier vaca cabe en su textura, pisa el suelo y tiene pintadas todas sus caras. */
    @Test
    void todas() {
        for (int growth = 0; growth <= CowShape.GROWN; growth++) {
            for (Kind kind : Kind.values()) for (int build : new int[] {0, 5, 10, 15}) for (Pattern pattern : Pattern.values()) {
                int seed = CowShape.seed(growth * 977L + build * 31L + pattern.ordinal());
                Color color = Color.values()[(growth + build) % Color.values().length];
                CowShape shape = new CowShape(new Key(seed, growth, kind, color, pattern, true, build));
                double lowest = 99;
                for (CowShape.Cube c : shape.cubes) {
                    lowest = Math.min(lowest, c.from[1]);
                    for (double[] uv : c.uv) {
                        assertTrue(uv[0] >= 0 && uv[1] >= 0 && uv[0] + uv[2] <= CowShape.SIZE && uv[1] + uv[3] <= CowShape.SIZE);
                        assertEquals(0xFF, shape.pixels[(int) uv[1] * CowShape.SIZE + (int) uv[0]] >>> 24, c.name);
                    }
                }
                assertEquals(0, lowest, 1e-6);
            }
        }
    }

    @Test
    void siempreIgual() {
        assertArrayEquals(cow(7, 15, 0).pixels, cow(7, 15, 0).pixels);
        assertFalse(Arrays.equals(cow(7, 15, 0).pixels, cow(8, 15, 0).pixels));
    }

    /** Solo las hembras tienen ubre y los cuernos no asoman al nacer. */
    @Test
    void sexoYEdad() {
        assertTrue(has(cow(7, 15, 0), "udder"));
        assertFalse(has(cow(7, 15, 10), "udder"));
        assertTrue(has(cow(7, 15, 0), "cuerno_1"));
        assertFalse(has(cow(7, 0, 0), "cuerno_1"));
    }

    private static boolean has(CowShape shape, String cube) {
        return shape.cubes.stream().anyMatch(c -> c.name.equals(cube));
    }

    /** Tras un latigazo, la cola acaba colgando casi recta y sin temblar. */
    @Test
    void colaCuelga() {
        CowShape shape = cow(7, 15, 0);
        TailPhysics tail = new TailPhysics();
        TailPhysics.Rig rig = new TailPhysics.Rig(shape);
        TailPhysics.Pose pose = new TailPhysics.Pose();
        int[] parents = {-1, -1, 1, -1, 3};
        for (int i = 0; i < parents.length; i++) pose.set(i, parents[i], shape.bones.get(TailPhysics.SOLIDS[i]).pivot, 0, 0, 0, 0, 0, 0);
        double[] a = new double[10], b = new double[10];
        double[] whip = new double[3];
        for (double t = 0; t < 25; t += 1 / 60.0) {
            TailPhysics.whip(t, whip);
            tail.step(rig, pose, 1 / 60.0, 3 + whip[0], whip[1], whip[2], 0, 0, 0);
        }
        tail.rotations(a);
        tail.step(rig, pose, 1 / 60.0, 3, 0, 0, 0, 0, 0);
        tail.rotations(b);
        for (int i = 0; i < 10; i++) {
            assertEquals(a[i], b[i], 1e-3);
            assertTrue(Math.abs(b[i]) < Math.toRadians(20), "giro " + i + ": " + Math.toDegrees(b[i]));
        }
    }
}
