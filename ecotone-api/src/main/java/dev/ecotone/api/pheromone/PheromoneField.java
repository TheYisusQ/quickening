package dev.ecotone.api.pheromone;

import dev.ecotone.api.core.EcoMath;
import dev.ecotone.api.core.EcoRegistry;
import net.minecraft.core.BlockPos;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * Las feromonas de una dimension: un mapa disperso de bloques con algo de senal. Solo guarda los
 * bloques donde alguien dejo algo, y cada valor se evapora solo con el tiempo (se calcula al leerlo,
 * sin recorrer el mapa en cada tick). De vez en cuando se barren las celdas que ya no huelen a nada.
 *
 * <p>No se guarda con el mundo: son senales de vida corta y al cargar el mundo empiezan de cero.
 * No es segura entre hilos: se usa desde el hilo del servidor.
 */
public final class PheromoneField {
    /** Por debajo de esto una senal ya no se nota. */
    public static final float EPSILON = 0.01f;
    /** Tope de senal en un bloque, para que no crezca sin limite. */
    public static final float MAX = 10f;
    private static final float TICKS_PER_SECOND = 20f;

    private final EcoRegistry<PheromoneType> types;
    private final Map<Long, Cell> cells = new HashMap<>();

    public PheromoneField(EcoRegistry<PheromoneType> types) {
        this.types = types;
    }

    private static final class Cell {
        final float[] values;
        final long[] times;

        Cell(int n) {
            values = new float[n];
            times = new long[n];
        }
    }

    /** Deja {@code amount} de una feromona en un bloque (se suma a lo que ya hubiera, hasta {@link #MAX}). */
    public void deposit(BlockPos pos, PheromoneType type, float amount, long now) {
        int t = types.indexOf(type);
        if (t < 0 || amount <= 0f) return;
        Cell cell = cells.computeIfAbsent(pos.asLong(), k -> new Cell(types.size()));
        float current = decayed(cell, t, now, type);
        cell.values[t] = Math.min(MAX, current + amount);
        cell.times[t] = now;
    }

    /** Fuerza de una feromona justo en un bloque, ya evaporada. */
    public float at(BlockPos pos, PheromoneType type, long now) {
        int t = types.indexOf(type);
        if (t < 0) return 0f;
        Cell cell = cells.get(pos.asLong());
        return cell == null ? 0f : decayed(cell, t, now, type);
    }

    /**
     * Lo que se huele en un punto: la senal del propio bloque mas la de los vecinos hasta el alcance
     * del tipo, mas debil cuanto mas lejos. Asi un rastro de bloques sueltos se percibe continuo.
     */
    public float smell(BlockPos pos, PheromoneType type, long now) {
        int r = type.spread();
        if (r == 0) return at(pos, type, now);
        float total = 0f;
        BlockPos.MutableBlockPos c = new BlockPos.MutableBlockPos();
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    float v = at(c.set(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz), type, now);
                    if (v > 0f) total += v / (1 + Math.abs(dx) + Math.abs(dy) + Math.abs(dz));
                }
            }
        }
        return total;
    }

    /**
     * Hacia donde huele mas fuerte: un punto cercano (a unos {@code radius} bloques) con mas senal que
     * el actual, o null si aqui ya es lo mas fuerte. Sirve para seguir un rastro.
     */
    public @Nullable BlockPos uphill(BlockPos from, PheromoneType type, int radius, long now) {
        float best = smell(from, type, now);
        BlockPos bestPos = null;
        int step = Math.max(1, radius / 2);
        BlockPos.MutableBlockPos c = new BlockPos.MutableBlockPos();
        for (int dx = -radius; dx <= radius; dx += step) {
            for (int dy = -step; dy <= step; dy += step) {
                for (int dz = -radius; dz <= radius; dz += step) {
                    if (dx == 0 && dy == 0 && dz == 0) continue;
                    c.set(from.getX() + dx, from.getY() + dy, from.getZ() + dz);
                    float v = smell(c, type, now);
                    if (v > best + EPSILON) {
                        best = v;
                        bestPos = c.immutable();
                    }
                }
            }
        }
        return bestPos;
    }

    /** Borra las celdas que ya no huelen a nada. Lo llama el motor de vez en cuando. */
    public void sweep(long now) {
        cells.values().removeIf(cell -> {
            for (int t = 0; t < cell.values.length && t < types.size(); t++) {
                if (decayed(cell, t, now, types.byIndex(t)) > 0f) return false;
            }
            return true;
        });
    }

    /** Cuantos bloques guardan alguna senal (para depurar). */
    public int size() {
        return cells.size();
    }

    private static float decayed(Cell cell, int t, long now, PheromoneType type) {
        float v = cell.values[t];
        if (v <= 0f) return 0f;
        float seconds = Math.max(0L, now - cell.times[t]) / TICKS_PER_SECOND;
        float d = v * EcoMath.halfLifeFactor(seconds, type.halfLifeSeconds());
        return d < EPSILON ? 0f : d;
    }
}
