package dev.quickening.api;

import dev.quickening.api.path.PathAgent;
import dev.quickening.api.path.PathPoint;
import dev.quickening.api.path.ThetaStar;
import dev.quickening.api.path.ThetaStar3D;
import dev.quickening.api.path.Volume;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ThetaStar3DTest {

    /** Un cubo de agua (o de aire) de lado {@code size}, con bloques solidos donde se pongan. */
    static final class Tank implements Volume {
        final int size;
        final Set<Long> solid = new HashSet<>();

        Tank(int size) {
            this.size = size;
        }

        static long k(int x, int y, int z) {
            return ((long) x << 40) ^ ((long) y << 20) ^ z;
        }

        Tank wall(int x, int y, int z) {
            solid.add(k(x, y, z));
            return this;
        }

        @Override
        public float cost(int x, int y, int z) {
            if (x < 0 || y < 0 || z < 0 || x >= size || y >= size || z >= size) return BLOCKED;
            return solid.contains(k(x, y, z)) ? BLOCKED : 0f;
        }
    }

    static final PathAgent FISH = PathAgent.of(0.5, 0.4, false, 0);

    @Test
    void openWaterIsOneStraightLineInAnyDirection() {
        Tank t = new Tank(20);
        ThetaStar.Result r = ThetaStar3D.find(t, FISH, 2, 3, 2, 12.5, 9, 6.5, 3000, 0.5);
        assertTrue(r.reachesGoal());
        assertEquals(2, r.points().size(), () -> "ruta: " + r.points());
    }

    @Test
    void goesOverAWall() {
        Tank t = new Tank(20);
        // Pared en x=10 que llega hasta y=12; hay que pasar por encima.
        for (int y = 0; y <= 12; y++) for (int z = 0; z < 20; z++) t.wall(10, y, z);
        ThetaStar.Result r = ThetaStar3D.find(t, FISH, 3, 2, 10, 16.5, 2, 10.5, 20000, 0.5);
        assertTrue(r.reachesGoal(), () -> "ruta: " + r.points());
        assertTrue(r.points().stream().anyMatch(p -> p.y() >= 13), () -> "no pasa por encima: " + r.points());
        assertTrue(r.points().size() <= 5, () -> "ruta: " + r.points());
        for (int i = 1; i < r.points().size(); i++) {
            PathPoint a = r.points().get(i - 1), b = r.points().get(i);
            assertTrue(ThetaStar3D.clearLine(t, FISH, a.x(), a.y(), a.z(), b.x(), b.y(), b.z()), "tramo bloqueado");
        }
    }

    @Test
    void wideBodyDoesNotFitSmallHole() {
        Tank t = new Tank(20);
        for (int y = 0; y < 20; y++) for (int z = 0; z < 20; z++) if (!(y == 10 && z == 10)) t.wall(10, y, z);
        assertTrue(ThetaStar3D.find(t, FISH, 3, 10, 10, 16.5, 10, 10.5, 20000, 0.5).reachesGoal());
        PathAgent dolphin = PathAgent.of(1.2, 0.6, false, 0);
        assertFalse(ThetaStar3D.find(t, dolphin, 3, 10, 10, 16.5, 10, 10.5, 20000, 0.6).reachesGoal());
    }

    @Test
    void unreachableGivesClosestPartial() {
        Tank t = new Tank(20);
        for (int y = 0; y < 20; y++) for (int z = 0; z < 20; z++) t.wall(10, y, z);
        ThetaStar.Result r = ThetaStar3D.find(t, FISH, 3, 10, 10, 16.5, 10, 10.5, 20000, 0.5);
        assertFalse(r.reachesGoal());
        List<PathPoint> p = r.points();
        assertEquals(9.5, p.get(p.size() - 1).x(), 0.01);
    }
}
