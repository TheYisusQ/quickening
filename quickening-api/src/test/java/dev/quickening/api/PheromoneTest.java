package dev.quickening.api;

import dev.quickening.api.core.EcoRegistry;
import dev.quickening.api.pheromone.PheromoneField;
import dev.quickening.api.pheromone.PheromoneType;
import dev.quickening.api.pheromone.Pheromones;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PheromoneTest {

    private static PheromoneField field() {
        EcoRegistry<PheromoneType> r = new EcoRegistry<>("t");
        Pheromones.registerDefaults(r);
        r.freeze();
        return new PheromoneField(r);
    }

    @Test
    void evaporatesWithHalfLife() {
        PheromoneField f = field();
        BlockPos p = new BlockPos(0, 64, 0);
        f.deposit(p, Pheromones.ALARM, 4f, 0);
        assertEquals(4f, f.at(p, Pheromones.ALARM, 0), 1e-4);
        // La alarma tiene 10 s de vida media: 200 ticks.
        assertEquals(2f, f.at(p, Pheromones.ALARM, 200), 1e-3);
        assertEquals(0f, f.at(p, Pheromones.TRAIL, 0), "otro tipo no se mezcla");
        f.sweep(20 * 200);
        assertEquals(0, f.size(), "tras mucho tiempo se barre");
    }

    @Test
    void followsTrailUphill() {
        PheromoneField f = field();
        // Un rastro que se hace mas fuerte hacia +x.
        for (int x = 0; x <= 10; x++) f.deposit(new BlockPos(x, 64, 0), Pheromones.TRAIL, 0.2f + x * 0.2f, 0);
        BlockPos next = f.uphill(new BlockPos(2, 64, 0), Pheromones.TRAIL, 4, 0);
        assertNotNull(next);
        assertTrue(next.getX() > 2, "sube por el rastro hacia la comida: " + next);
    }

    @Test
    void territoryMarksHaveOwners() {
        PheromoneField f = field();
        BlockPos p = new BlockPos(0, 64, 0);
        f.deposit(p, Pheromones.MARK, 4f, 0, 7L);
        assertEquals(0f, f.smellForeign(p, Pheromones.MARK, 7L, 0), "la marca propia no molesta");
        assertTrue(f.smellForeign(new BlockPos(2, 64, 0), Pheromones.MARK, 9L, 0) > 1f, "un rival la huele cerca");
        // El rival marca encima con mas fuerza: el bloque pasa a ser suyo.
        f.deposit(p, Pheromones.MARK, 6f, 0, 9L);
        assertEquals(9L, f.ownerAt(p, Pheromones.MARK, 0));
        assertEquals(2f, f.at(p, Pheromones.MARK, 0), 1e-4);
        assertTrue(f.smellForeign(p, Pheromones.MARK, 7L, 0) > 0f);
    }
}
