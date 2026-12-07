package dev.quickening.api.world.path;

/**
 * Contadores de las rutas de Quickening, para medir lo que cuestan ({@code /quickening paths}).
 * Solo se usan desde el hilo del servidor.
 */
public final class PathStats {
    private PathStats() {}

    private static long plans, nodes, nanos, fallbacks, jumps, since = System.nanoTime();

    static void record(int expanded, long tookNanos) {
        plans++;
        nodes += expanded;
        nanos += tookNanos;
    }

    static void jump() {
        jumps++;
    }

    static void fallback() {
        fallbacks++;
    }

    /** Resumen desde la ultima vez que se puso a cero. */
    public static String summary() {
        double seconds = Math.max(1e-9, (System.nanoTime() - since) / 1e9);
        return String.format(java.util.Locale.ROOT,
                "%.0f s: %d rutas (%.1f/s), %d bloques explorados (%.0f por ruta), %.3f ms por ruta, %.2f ms/s en total, %d atascos pasados a Minecraft, %d saltos",
                seconds, plans, plans / seconds, nodes, plans == 0 ? 0.0 : (double) nodes / plans,
                plans == 0 ? 0.0 : nanos / 1e6 / plans, nanos / 1e6 / seconds, fallbacks, jumps);
    }

    public static void reset() {
        plans = nodes = nanos = fallbacks = jumps = 0;
        since = System.nanoTime();
    }
}
