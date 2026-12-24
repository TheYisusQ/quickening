package dev.quickening.wildlife.body;

import dev.quickening.api.world.behavior.Posture;
import org.junit.jupiter.api.Test;

import java.util.function.DoubleBinaryOperator;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Que posturas le resultan comodas a una vaca. Con giro 0 mira hacia +z. */
class ComfortTest {
    private static final double ADULT = 17 / 16.0, CALF = 8.5 / 16;

    /** Un suelo con alturas y, si se quiere, una pared en z > wall. */
    private static double at(DoubleBinaryOperator ground, double wall, double x, double z, float yaw, boolean adult) {
        double size = adult ? 1 : 0.5;
        Comfort.Place place = new Comfort.Place() {
            @Override
            public double floor(double px, double y, double pz) {
                double h = ground.applyAsDouble(px, pz);
                return h > y + 1.05 || h < y - 1.3 ? Double.NaN : h;
            }

            @Override
            public boolean body(double px, double y, double pz, float body) {
                return pz + Math.cos(Math.toRadians(body)) * -(adult ? ADULT : CALF) + 0.4 * size < wall;
            }

            @Override
            public boolean neck(double px, double y, double pz, float body, float aside) {
                var from = LongBody.throat(px, y, pz, body, size);
                for (int s = -1; s <= 1; s += 2) if (from.add(LongBody.muzzle(body - 0.6f * aside, body - aside, s, size)).z > wall) return false;
                return true;
            }
        };
        return Comfort.of(place, x, ground.applyAsDouble(x, z), z, yaw, size, adult ? ADULT : CALF);
    }

    private static void good(double v) {
        assertTrue(v < Posture.UNCOMFORTABLE, "incomoda: " + v);
    }

    private static void bad(double v) {
        assertTrue(v >= Posture.UNCOMFORTABLE, "comoda: " + v);
    }

    @Test
    void flatGroundIsFine() {
        for (float yaw = 0; yaw < 360; yaw += 30) good(at((x, z) -> 0, 1e9, 0, 0, yaw, true));
    }

    @Test
    void backToTheEdgeOfABlock() {
        DoubleBinaryOperator edge = (x, z) -> z > 0 ? 1 : 0;
        bad(at(edge, 1e9, 0, 0.3, 0, true));
        bad(at(edge, 1e9, 0, 0.3, 0, false));
        good(at(edge, 1e9, 0, 1.6, 0, true));
        good(at(edge, 1e9, 0, 0.3, 180, false));
    }

    @Test
    void aSlabTiresACalfButNotACow() {
        DoubleBinaryOperator slab = (x, z) -> z > 0 ? 0.5 : 0;
        good(at(slab, 1e9, 0, 0.4, 0, true));
        bad(at(slab, 1e9, 0, 0.2, 0, false));
    }

    @Test
    void sidewaysOnAStep() {
        DoubleBinaryOperator step = (x, z) -> x > 0 ? 0.5 : 0;
        bad(at(step, 1e9, 0.05, 0, 0, true));
        bad(at(step, 1e9, 0.05, 0, 0, false));
        good(at(step, 1e9, 0.6, 0, 0, true));
    }

    @Test
    void aWallThatBendsTheNeck() {
        DoubleBinaryOperator flat = (x, z) -> 0;
        bad(at(flat, 0.6, 0, 0, 0, true));
        good(at(flat, 0.6, 0, 0, 90, true));
        good(at(flat, 1.4, 0, 0, 0, true));
        good(at(flat, 0.6, 0, 0, 0, false));
        bad(at(flat, 0.4, 0, 0, 0, false));
    }
}
