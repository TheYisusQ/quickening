package dev.quickening.nightfall;

import dev.quickening.nightfall.behavior.Territory;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Las partes puras de la etapa 6 (territorio del guardian, lejos de casa). */
class Etapa6Test {
    @Test
    void farFromHomeRampsOverTwentyBlocks() {
        assertEquals(0f, Territory.farFromHome(5, 16), 1e-6);
        assertEquals(0.5f, Territory.farFromHome(26, 16), 1e-6);
        assertEquals(1f, Territory.farFromHome(60, 16), 1e-6);
    }

    @Test
    void guardianOnlyDefendsItsTerritory() {
        assertTrue(Territory.inTerritory(10, 16));
        assertTrue(Territory.inTerritory(24, 16), "con margen");
        assertFalse(Territory.inTerritory(30, 16), "fuera, no persigue");
        assertTrue(Territory.inTerritory(38, 32), "en un monumento el territorio es mayor");
    }
}
