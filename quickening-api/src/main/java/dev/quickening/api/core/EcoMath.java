package dev.quickening.api.core;

/** Utilidades numericas pequenas que usa todo el motor. */
public final class EcoMath {
    private EcoMath() {}

    public static float clamp01(float v) {
        return v < 0f ? 0f : (v > 1f ? 1f : v);
    }

    public static float clamp(float v, float min, float max) {
        return v < min ? min : (v > max ? max : v);
    }

    public static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    /** Factor de decaimiento exponencial tras {@code elapsed} con la vida media dada (misma unidad). */
    public static float halfLifeFactor(float elapsed, float halfLife) {
        if (halfLife <= 0f) return 0f;
        return (float) Math.pow(0.5, elapsed / halfLife);
    }
}
