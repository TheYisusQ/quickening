package dev.quickening.api.spatial;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Cuadricula espacial en el plano X/Z para encontrar rapido que hay cerca de un punto.
 *
 * <p>En vez de comparar cada criatura con todas las demas (coste que crece al cuadrado), cada una
 * se guarda en una celda y una consulta solo mira las celdas que tocan el radio pedido.
 *
 * <p>No es segura entre hilos: se usa desde el hilo del servidor.
 */
public final class SpatialGrid<T> {
    private final int cellSize;
    private final Map<Long, ArrayList<Slot<T>>> cells = new HashMap<>();
    private final Map<T, Slot<T>> slots = new HashMap<>();

    /** @param cellSize lado de cada celda en bloques; conviene que sea parecido al radio tipico de consulta */
    public SpatialGrid(int cellSize) {
        if (cellSize <= 0) throw new IllegalArgumentException("cellSize debe ser mayor que 0");
        this.cellSize = cellSize;
    }

    /** Anade un elemento o lo mueve si ya estaba. */
    public void put(T element, double x, double y, double z) {
        Slot<T> slot = slots.get(element);
        long key = key(x, z);
        if (slot == null) {
            slot = new Slot<>(element);
            slots.put(element, slot);
            slot.cellKey = key;
            cell(key).add(slot);
        } else if (slot.cellKey != key) {
            removeFromCell(slot);
            slot.cellKey = key;
            cell(key).add(slot);
        }
        slot.x = x;
        slot.y = y;
        slot.z = z;
    }

    public boolean remove(T element) {
        Slot<T> slot = slots.remove(element);
        if (slot == null) return false;
        removeFromCell(slot);
        return true;
    }

    public boolean contains(T element) {
        return slots.containsKey(element);
    }

    public int size() {
        return slots.size();
    }

    public void clear() {
        cells.clear();
        slots.clear();
    }

    /** Llama a {@code action} con cada elemento a {@code radius} bloques o menos del punto (distancia 3D). */
    public void forEachInRadius(double x, double y, double z, double radius, Consumer<T> action) {
        double r2 = radius * radius;
        int minCx = cellCoord(x - radius), maxCx = cellCoord(x + radius);
        int minCz = cellCoord(z - radius), maxCz = cellCoord(z + radius);
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                ArrayList<Slot<T>> cell = cells.get(pack(cx, cz));
                if (cell == null) continue;
                for (int i = 0, n = cell.size(); i < n; i++) {
                    Slot<T> s = cell.get(i);
                    double dx = s.x - x, dy = s.y - y, dz = s.z - z;
                    if (dx * dx + dy * dy + dz * dz <= r2) action.accept(s.element);
                }
            }
        }
    }

    /** Cuenta los elementos dentro del radio. */
    public int countInRadius(double x, double y, double z, double radius) {
        int[] n = {0};
        forEachInRadius(x, y, z, radius, e -> n[0]++);
        return n[0];
    }

    private ArrayList<Slot<T>> cell(long key) {
        return cells.computeIfAbsent(key, k -> new ArrayList<>(4));
    }

    private void removeFromCell(Slot<T> slot) {
        ArrayList<Slot<T>> cell = cells.get(slot.cellKey);
        if (cell == null) return;
        // Quitar cambiando por el ultimo: O(1) y el orden no importa.
        int i = cell.indexOf(slot);
        if (i >= 0) {
            int last = cell.size() - 1;
            cell.set(i, cell.get(last));
            cell.remove(last);
        }
        if (cell.isEmpty()) cells.remove(slot.cellKey);
    }

    private int cellCoord(double v) {
        return Math.floorDiv((int) Math.floor(v), cellSize);
    }

    private long key(double x, double z) {
        return pack(cellCoord(x), cellCoord(z));
    }

    private static long pack(int cx, int cz) {
        return ((long) cx << 32) | (cz & 0xFFFFFFFFL);
    }

    private static final class Slot<T> {
        final T element;
        long cellKey;
        double x, y, z;

        Slot(T element) {
            this.element = element;
        }
    }
}
