package dev.quickening.api.schedule;

import java.util.Arrays;

/**
 * Decide cuando piensa cada criatura (nivel de detalle de la IA).
 *
 * <p>Cuanto mas lejos esta del jugador mas cercano, menos a menudo piensa. Ademas cada criatura
 * tiene un desfase propio segun su id, asi que no piensan todas en el mismo tick: el trabajo se
 * reparte solo y no hay picos.
 *
 * <p>Ejemplo con los valores por defecto: a menos de 24 bloques piensa cada 4 ticks (5 veces por
 * segundo); a 64 bloques, cada 20; a mas de 128 no piensa.
 */
public final class ThinkScheduler {
    /** Valores por defecto. */
    public static final ThinkScheduler DEFAULT = new ThinkScheduler(
            new double[]{24, 48, 80, 128},
            new int[]{4, 10, 20, 40});

    private final double[] maxDistanceSq;
    private final int[] intervals;

    /**
     * @param maxDistances distancias limite en bloques, de menor a mayor
     * @param intervals    cada cuantos ticks piensa dentro de cada limite; fuera del ultimo, no piensa
     */
    public ThinkScheduler(double[] maxDistances, int[] intervals) {
        if (maxDistances.length != intervals.length || maxDistances.length == 0) {
            throw new IllegalArgumentException("Hacen falta tantas distancias como intervalos, y al menos una");
        }
        double[] sq = new double[maxDistances.length];
        for (int i = 0; i < sq.length; i++) {
            if (i > 0 && maxDistances[i] <= maxDistances[i - 1]) {
                throw new IllegalArgumentException("Las distancias deben ir de menor a mayor");
            }
            if (intervals[i] <= 0) throw new IllegalArgumentException("Los intervalos deben ser mayores que 0");
            sq[i] = maxDistances[i] * maxDistances[i];
        }
        this.maxDistanceSq = sq;
        this.intervals = Arrays.copyOf(intervals, intervals.length);
    }

    /** Cada cuantos ticks debe pensar a esa distancia (al cuadrado) del jugador, o 0 si no debe pensar. */
    public int intervalFor(double distanceSqToNearestPlayer) {
        for (int i = 0; i < maxDistanceSq.length; i++) {
            if (distanceSqToNearestPlayer <= maxDistanceSq[i]) return intervals[i];
        }
        return 0;
    }

    /** Si le toca pensar a la criatura {@code entityKey} en este tick. */
    public boolean shouldThink(long entityKey, long gameTime, double distanceSqToNearestPlayer) {
        int interval = intervalFor(distanceSqToNearestPlayer);
        if (interval == 0) return false;
        if (interval == 1) return true;
        return Math.floorMod(gameTime + offset(entityKey), interval) == 0;
    }

    /** Desfase estable por criatura, bien repartido aunque los ids sean consecutivos. */
    static long offset(long key) {
        long z = key + 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return (z ^ (z >>> 31)) & Long.MAX_VALUE;
    }
}
