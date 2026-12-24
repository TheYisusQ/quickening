package dev.quickening.api;

import dev.quickening.api.path.ClimbEffort;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Lo que le cuesta a una cria subir un bloque. */
class ClimbEffortTest {
    /** Tics hasta el salto bueno y saltos fallidos, de media. */
    private static double[] climb(float effort) {
        Random random = new Random(3);
        double ticks = 0, fails = 0;
        for (int n = 0; n < 500; n++) {
            ClimbEffort climb = new ClimbEffort();
            int here = 0;
            for (long t = 0; ; t++) {
                assertTrue(t < 200, "no acaba de subir");
                climb.tick(t, effort, 64, true);
                ClimbEffort.Jump jump = climb.jump(t, false, random::nextDouble);
                if (climb.gathering(t)) assertEquals(0f, climb.limit(t));
                if (jump == ClimbEffort.Jump.SHORT) here++;
                if (jump == ClimbEffort.Jump.FULL) {
                    ticks += t;
                    break;
                }
            }
            assertTrue(here <= 2);
            fails += here;
        }
        return new double[] {ticks / 500, fails / 500};
    }

    @Test
    void itGetsEasierWithAge() {
        double[] born = climb(1f), half = climb(0.5f), almost = climb(0.1f), grown = climb(0f);
        assertTrue(born[0] > 25 && born[0] < 70, "recien nacida: " + born[0]);
        assertTrue(born[1] > 0.7, "fallos: " + born[1]);
        assertTrue(half[0] < born[0] / 2 && almost[0] < half[0] / 2, half[0] + " " + almost[0]);
        assertTrue(half[1] < born[1] / 2 && almost[1] < half[1]);
        assertEquals(0, grown[0]);
        assertEquals(0, grown[1]);
    }

    @Test
    void theHindLegsTakeAWhile() {
        ClimbEffort climb = new ClimbEffort();
        climb.tick(0, 1f, 64, true);
        assertEquals(1f, climb.limit(0));
        climb.tick(1, 1f, 65, true);
        assertTrue(climb.limit(2) < 0.5f);
        assertEquals(1f, climb.limit(30));
        climb.tick(40, 0f, 66, true);
        assertEquals(1f, climb.limit(41));
    }
}
