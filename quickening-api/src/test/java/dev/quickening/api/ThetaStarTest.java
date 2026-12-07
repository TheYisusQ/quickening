package dev.quickening.api;

import dev.quickening.api.path.PathAgent;
import dev.quickening.api.path.PathPoint;
import dev.quickening.api.path.Terrain;
import dev.quickening.api.path.ThetaStar;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ThetaStarTest {

    /** Mapa inventado: suelo plano en y=0 salvo los bloques solidos y alturas que se pongan. */
    static final class Grid implements Terrain {
        final Set<Long> solid = new HashSet<>();
        final Map<Long, Float> cost = new HashMap<>();
        /** Altura del suelo por columna (por defecto 0: se esta con los pies en y=0). */
        final Map<Long, Integer> ground = new HashMap<>();
        final int size;

        Grid(int size) {
            this.size = size;
        }

        static long k(int x, int z) {
            return ((long) x << 32) ^ (z & 0xFFFFFFFFL);
        }

        Grid wall(int x, int z) {
            solid.add(k(x, z));
            return this;
        }

        Grid height(int x, int z, int y) {
            ground.put(k(x, z), y);
            return this;
        }

        boolean inside(int x, int z) {
            return x >= 0 && z >= 0 && x < size && z < size;
        }

        int groundAt(int x, int z) {
            return ground.getOrDefault(k(x, z), 0);
        }

        @Override
        public float standCost(int x, int y, int z) {
            if (!inside(x, z) || solid.contains(k(x, z))) return BLOCKED;
            if (y != groundAt(x, z)) return BLOCKED;
            return cost.getOrDefault(k(x, z), 0f);
        }

        @Override
        public boolean clear(int x, int y, int z) {
            if (!inside(x, z)) return false;
            if (solid.contains(k(x, z))) return false;
            return y >= groundAt(x, z);
        }
    }

    static final PathAgent SMALL = PathAgent.of(0.6, 1.8, true, 3);

    @Test
    void openFieldIsOneStraightSegment() {
        Grid g = new Grid(20);
        ThetaStar.Result r = ThetaStar.find(g, SMALL, 2, 0, 2, 8.5, 0, 3.5, 2000, 0.5);
        assertTrue(r.reachesGoal());
        assertEquals(2, r.points().size(), () -> "ruta: " + r.points());
    }

    @Test
    void goesAroundAWallCorner() {
        Grid g = new Grid(20);
        for (int z = 0; z <= 8; z++) g.wall(5, z);
        ThetaStar.Result r = ThetaStar.find(g, SMALL, 2, 0, 2, 8.5, 0, 2.5, 5000, 0.5);
        assertTrue(r.reachesGoal());
        assertTrue(r.points().size() <= 4, () -> "ruta: " + r.points());
        for (PathPoint p : r.points()) assertFalse((int) Math.floor(p.x()) == 5 && p.z() < 9, () -> "atraviesa el muro: " + p);
        // La longitud debe acercarse a la optima (rodear la esquina en z=9)
        assertTrue(length(r.points()) < 17.0, () -> "demasiado larga: " + length(r.points()));
    }

    @Test
    void wideBodyDoesNotFitOneWideGap() {
        Grid g = new Grid(20);
        for (int z = 0; z < 20; z++) if (z != 10) g.wall(10, z);
        PathAgent small = SMALL;
        PathAgent wide = PathAgent.of(1.4, 1.6, true, 3);
        assertTrue(ThetaStar.find(g, small, 2, 0, 10, 15.5, 0, 10.5, 5000, 0.6).reachesGoal());
        assertFalse(ThetaStar.find(g, wide, 2, 0, 10, 15.5, 0, 10.5, 5000, 0.6).reachesGoal());
    }

    @Test
    void corridorIsFollowed() {
        Grid g = new Grid(20);
        for (int x = 0; x < 20; x++) {
            for (int z = 0; z < 20; z++) {
                if (z != 5 && !(x == 15 && z >= 5)) g.wall(x, z);
            }
        }
        ThetaStar.Result r = ThetaStar.find(g, SMALL, 1, 0, 5, 15.5, 0, 15.5, 5000, 0.5);
        assertTrue(r.reachesGoal(), () -> "ruta: " + r.points());
        assertEquals(3, r.points().size(), () -> "ruta: " + r.points());
    }

    @Test
    void stepsUpAndDropsAreFixedPoints() {
        Grid g = new Grid(20);
        for (int z = 0; z < 20; z++) {
            g.height(6, z, 1);
            g.height(7, z, 1);
            for (int x = 8; x < 20; x++) g.height(x, z, -2);
        }
        ThetaStar.Result r = ThetaStar.find(g, SMALL, 2, 0, 4, 12.5, -2, 4.5, 5000, 0.5);
        assertTrue(r.reachesGoal(), () -> "ruta: " + r.points());
        long fixed = r.points().stream().filter(PathPoint::fixed).count();
        assertTrue(fixed >= 4, () -> "ruta: " + r.points());
    }

    @Test
    void tooHighCliffBlocks() {
        Grid g = new Grid(20);
        for (int z = 0; z < 20; z++) for (int x = 8; x < 20; x++) g.height(x, z, 2);
        ThetaStar.Result r = ThetaStar.find(g, SMALL, 2, 0, 4, 12.5, 2, 4.5, 3000, 0.5);
        assertFalse(r.reachesGoal());
        // Se queda lo mas cerca posible, al pie del escalon
        PathPoint last = r.points().get(r.points().size() - 1);
        assertEquals(7.5, last.x(), 0.01);
    }

    @Test
    void costlyGroundIsAvoided() {
        Grid g = new Grid(20);
        for (int x = 4; x <= 12; x++) for (int z = 0; z <= 8; z++) g.cost.put(Grid.k(x, z), 8f);
        ThetaStar.Result r = ThetaStar.find(g, SMALL, 2, 0, 4, 15.5, 0, 4.5, 5000, 0.5);
        assertTrue(r.reachesGoal());
        assertTrue(r.points().stream().anyMatch(p -> p.z() > 8.5), () -> "no rodea: " + r.points());
    }

    static double length(List<PathPoint> pts) {
        double l = 0;
        for (int i = 1; i < pts.size(); i++) {
            PathPoint a = pts.get(i - 1), b = pts.get(i);
            l += Math.hypot(a.x() - b.x(), a.z() - b.z());
        }
        return l;
    }
}
