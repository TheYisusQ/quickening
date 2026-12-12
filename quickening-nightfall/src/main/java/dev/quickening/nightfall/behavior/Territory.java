package dev.quickening.nightfall.behavior;

/** Cuentas puras del territorio (casa de la bruja y del guardian), sin Minecraft: se prueban aparte. */
public final class Territory {
    private Territory() {}

    /** Lejos de casa, de 0 a 1 entre {@code near} y {@code near + 20} bloques. */
    public static float farFromHome(double distance, double near) {
        return (float) Math.max(0, Math.min(1, (distance - near) / 20));
    }

    /** Si la presa esta dentro del territorio (con 8 bloques de margen). */
    public static boolean inTerritory(double preyDistanceFromHome, int territory) {
        return preyDistanceFromHome <= territory + 8;
    }
}
