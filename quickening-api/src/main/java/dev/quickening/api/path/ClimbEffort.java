package dev.quickening.api.path;

import java.util.function.DoubleSupplier;

/**
 * Lo que le cuesta a una cria subir y bajar escalones ({@link Locomotion#youngClimb}). Ante un bloque se
 * para a coger impulso, a veces se queda corta y vuelve a intentarlo, y una vez arriba avanza despacio
 * mientras sube las patas de atras. En medio bloque solo va mas despacio. Todo escala con el esfuerzo, que
 * va de 0 (nada) a 1 (recien nacida).
 */
public final class ClimbEffort {
    public enum Jump {
        /** Todavia no: esta cogiendo impulso. */
        WAIT,
        /** Salta, pero se queda corta. */
        SHORT,
        FULL
    }

    /** Por debajo de esto sube como una adulta. */
    static final float NONE = 0.02f;
    /** Tics sin saltar tras los que un escalon cuenta como nuevo. */
    static final int FORGET = 60;
    static final int MAX_FAILS = 2;
    private static final int SHORT_JUMP = 12;
    /** Tics que se queda clavada una recien nacida al caer. */
    private static final int LANDING = 9;

    private long ready = -1, last = Long.MIN_VALUE / 2, trying = Long.MIN_VALUE / 2, hauling = Long.MIN_VALUE / 2, landed = Long.MIN_VALUE / 2;
    private int fails;
    private float effort;
    private double y = Double.NaN;

    /** Cada tic, antes de moverse: cuanto le cuesta ahora y a que altura esta. */
    public void tick(long now, float effort, double y, boolean onGround) {
        this.effort = effort;
        if (now - last > FORGET) {
            ready = -1;
            fails = 0;
        }
        if (!onGround) return;
        double rise = Double.isNaN(this.y) ? 0 : y - this.y;
        this.y = y;
        // Ha caido de un bloque: se queda un momento donde ha caido
        if (rise < -0.7) landed = now + Math.round(LANDING * effort);
        // Las patas de delante ya estan arriba: ahora, las de atras
        if (rise > 0.2 && rise < 1.6 && effort > NONE) hauling = now + Math.round((rise > 0.7 ? 18 : 7) * effort);
        if (rise > 0.7) {
            ready = -1;
            fails = 0;
        }
    }

    /** Quiere saltar un bloque, o bajarlo si {@code down} (entonces no falla). */
    public Jump jump(long now, boolean down, DoubleSupplier random) {
        if (effort <= NONE) return Jump.FULL;
        last = now;
        if (now < trying) return Jump.WAIT;
        if (ready < 0) ready = now + Math.round((down ? 11 + 10 * random.getAsDouble() : 9 + 13 * random.getAsDouble()) * effort);
        if (now < ready) return Jump.WAIT;
        ready = -1;
        trying = now + SHORT_JUMP;
        if (!down && fails < MAX_FAILS && random.getAsDouble() < 0.6 * effort) {
            fails++;
            return Jump.SHORT;
        }
        return Jump.FULL;
    }

    /** Lo que le cuesta ahora; 0 si sube como una adulta. */
    public float effort() {
        return effort <= NONE ? 0f : effort;
    }

    /** Si esta parada cogiendo impulso. */
    public boolean gathering(long now) {
        return ready >= 0 && now < ready;
    }

    /** Si esta en ello: cogiendo impulso o en el aire de un intento. */
    public boolean busy(long now) {
        return ready >= 0 || now < trying;
    }

    /** Lo mas deprisa que puede ir ahora, como fraccion de lo que pide. */
    public float limit(long now) {
        if (gathering(now) || now < landed) return 0f;
        return now < hauling ? 1f - 0.65f * effort : 1f;
    }
}
