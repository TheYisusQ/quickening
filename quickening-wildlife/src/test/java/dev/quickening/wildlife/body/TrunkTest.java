package dev.quickening.wildlife.body;

import org.junit.jupiter.api.Test;

import java.util.function.BiPredicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Como sigue el cuerpo a las patas de delante. */
class TrunkTest {
    private static final double LENGTH = 17 / 16.0;

    /** Un animal que anda por un mundo plano con paredes. */
    private static final class Walker {
        final Trunk trunk = new Trunk();
        final BiPredicate<Double, Double> wall;
        double x, z;
        int inside;
        float biggest;

        Walker(BiPredicate<Double, Double> wall, double x, double z, float yaw) {
            this.wall = wall;
            this.x = x;
            this.z = z;
            trunk.reset(yaw, this::fits);
        }

        boolean fits(float yaw) {
            double rad = Math.toRadians(yaw), sx = Math.sin(rad), sz = -Math.cos(rad);
            return clear(x + sx * LENGTH, z + sz * LENGTH, 0.4) && clear(x + sx * LENGTH / 2, z + sz * LENGTH / 2, 0.3);
        }

        boolean clear(double cx, double cz, double r) {
            for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) if (wall.test(cx + i * r, cz + j * r)) return false;
            return true;
        }

        void go(float yaw, double speed, int ticks) {
            double dx = -Math.sin(Math.toRadians(yaw)) * speed, dz = Math.cos(Math.toRadians(yaw)) * speed;
            for (int t = 0; t < ticks; t++) {
                x += dx;
                z += dz;
                float was = trunk.yaw();
                float now = trunk.tick(dx, dz, yaw, yaw, LENGTH, false, this::fits);
                biggest = Math.max(biggest, Math.abs(wrap(now - was)));
                if (!fits(now)) inside++;
            }
        }
    }

    private static float wrap(float a) {
        a %= 360f;
        return a >= 180f ? a - 360f : a < -180f ? a + 360f : a;
    }

    @Test
    void theRumpFollows() {
        Walker w = new Walker((x, z) -> false, 0, 0, 0);
        w.go(0, 0.1, 40);
        assertEquals(0, w.trunk.yaw(), 0.01);
        w.go(90, 0.1, 5);
        assertTrue(w.trunk.yaw() > 20 && w.trunk.yaw() < 80, "a medio girar: " + w.trunk.yaw());
        w.go(90, 0.1, 60);
        assertEquals(90, w.trunk.yaw(), 2);
        assertTrue(w.biggest <= Trunk.MAX_TURN + 0.01);
    }

    @Test
    void itTurnsByItselfWhenStanding() {
        Walker w = new Walker((x, z) -> false, 0, 0, 0);
        w.go(20, 0, 60);
        assertEquals(0, w.trunk.yaw(), 0.01, "por poco no se mueve");
        w.go(-120, 0, 60);
        assertEquals(-120, w.trunk.yaw(), Trunk.TURN_TO);
        assertTrue(w.biggest <= Trunk.TURN + 0.01);
    }

    /** Al doblar una esquina pegada a la pared, la grupa no la corta. */
    @Test
    void itDoesNotCutCorners() {
        // Pasillo de dos bloques que gira a la derecha del animal
        BiPredicate<Double, Double> walls = (x, z) -> !(x > -1 && x < 1 && z < 6 || z > 4 && z < 6 && x < 1);
        Walker w = new Walker(walls, 0, 0, 0);
        w.go(0, 0.1, 47);
        w.go(90, 0.1, 60);
        assertTrue(w.inside <= 2, "tics dentro de la pared: " + w.inside);
        assertEquals(90, w.trunk.yaw(), 8);
    }

    /** Con una pared a un lado, girar parado no la atraviesa. */
    @Test
    void itStopsAtTheWall() {
        Walker w = new Walker((x, z) -> x > 0.6, 0, 0, 0);
        w.go(100, 0, 100);
        assertEquals(0, w.inside);
    }

    /** Un escalon cruzado de frente no la tuerce, aunque se pare con la grupa en el borde. */
    @Test
    void itCrossesSteps() {
        Trunk trunk = new Trunk();
        double[] z = {0};
        Trunk.Room room = new Trunk.Room() {
            @Override
            public boolean fits(float yaw) {
                double back = z[0] - Math.cos(Math.toRadians(yaw)) * LENGTH;
                return back + 0.4 < 3 || back - 0.4 > 3;
            }

            @Override
            public boolean overSteps(float yaw) {
                return true;
            }
        };
        trunk.reset(0, room);
        for (int t = 0; t < 60; t++) {
            boolean stop = t > 40;
            if (!stop) z[0] += 0.1;
            assertEquals(0, trunk.tick(0, stop ? 0 : 0.1, 0, 0, LENGTH, false, room), 0.01);
        }
    }

    /** Si le ponen un bloque encima, se aparta poco a poco. */
    @Test
    void itMakesRoom() {
        boolean[] placed = {false};
        Walker w = new Walker((x, z) -> placed[0] && x > 0.1 && x < 1.1 && z > -1.6 && z < -0.6, 0, 0, 0);
        placed[0] = true;
        w.go(0, 0, 60);
        assertTrue(w.fits(w.trunk.yaw()));
        assertTrue(w.biggest <= Trunk.MAX_TURN + 0.01);
    }
}
