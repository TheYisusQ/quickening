package dev.quickening.wildlife.body;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.entity.PartEntity;

/** Las partes de un mundo repartidas en una cuadricula que se rehace una vez por tic, para encontrar las cercanas. */
public final class PartGrid {
    /** Con menos, sale mejor mirarlas todas. */
    private static final int FEW = 12;
    private static final int CELL = 8;
    /** Lo que una parte puede moverse sin que la cuadricula deje de encontrarla. */
    private static final double SLACK = 1;

    private final Long2ObjectOpenHashMap<List<PartEntity<?>>> cells = new Long2ObjectOpenHashMap<>();
    private long time = Long.MIN_VALUE;
    private int size;

    /** Las partes que tocan una caja. */
    public Collection<? extends PartEntity<?>> near(Collection<? extends PartEntity<?>> parts, AABB box, long now) {
        if (parts.isEmpty()) return parts;
        List<PartEntity<?>> near = new ArrayList<>(4);
        int x0 = cell(box.minX), x1 = cell(box.maxX), z0 = cell(box.minZ), z1 = cell(box.maxZ);
        if (parts.size() < FEW || (long) (x1 - x0 + 1) * (z1 - z0 + 1) > 16) {
            add(near, parts, box, false);
            return near;
        }
        if (now != time || parts.size() != size) fill(parts, now);
        boolean several = x0 != x1 || z0 != z1;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                List<PartEntity<?>> cell = cells.get(key(x, z));
                if (cell != null) add(near, cell, box, several);
            }
        }
        return near;
    }

    private static void add(List<PartEntity<?>> near, Collection<? extends PartEntity<?>> parts, AABB box, boolean several) {
        for (PartEntity<?> part : parts) {
            if (box.intersects(part.getBoundingBox()) && !(several && near.contains(part))) near.add(part);
        }
    }

    private void fill(Collection<? extends PartEntity<?>> parts, long now) {
        time = now;
        size = parts.size();
        cells.clear();
        for (PartEntity<?> part : parts) {
            AABB box = part.getBoundingBox();
            for (int x = cell(box.minX - SLACK); x <= cell(box.maxX + SLACK); x++) {
                for (int z = cell(box.minZ - SLACK); z <= cell(box.maxZ + SLACK); z++) {
                    cells.computeIfAbsent(key(x, z), k -> new ArrayList<>()).add(part);
                }
            }
        }
    }

    private static int cell(double at) {
        return Mth.floor(at / CELL);
    }

    private static long key(int x, int z) {
        return (long) x << 32 | z & 0xFFFFFFFFL;
    }
}
