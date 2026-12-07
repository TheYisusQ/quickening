package dev.quickening.api.path;

/**
 * Un punto de la ruta. Entre dos puntos seguidos se puede ir en linea recta.
 *
 * @param fixed si hay que pasar justo por aqui (un salto, una caida o un cambio de altura): el
 *              seguimiento no puede recortarlo
 */
public record PathPoint(double x, double y, double z, boolean fixed) {

    public double horizontalDistance(double ox, double oz) {
        double dx = x - ox, dz = z - oz;
        return Math.sqrt(dx * dx + dz * dz);
    }
}
