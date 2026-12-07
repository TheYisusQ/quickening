package dev.quickening.api.path;

/**
 * El cuerpo que busca la ruta.
 *
 * @param footprint bloques que ocupa de lado (1 para casi todos, 2 para los anchos como el caballo),
 *                  como hace Minecraft: anchura + 1, redondeado hacia abajo
 * @param halfWidth media anchura real del cuerpo, para comprobar las lineas rectas
 * @param height    bloques de alto (redondeado hacia arriba)
 * @param stepUp    cuantos bloques puede subir de un salto (0 o 1)
 * @param maxDrop   cuantos bloques se deja caer sin hacerse dano
 * @param jumpHeight cuanto puede subir de un salto, medido de suelo a suelo (1,125 en Minecraft:
 *                   un bloque desde el suelo, pero no un bloque desde media losa)
 * @param bodyHeight altura real del cuerpo, para comprobar las lineas rectas en 3D
 */
public record PathAgent(int footprint, double halfWidth, int height, int stepUp, int maxDrop, double jumpHeight,
                        double bodyHeight) {

    public PathAgent {
        if (footprint < 1) footprint = 1;
        if (height < 1) height = 1;
    }

    /** Cuerpo a partir de las medidas de una entidad. */
    public static PathAgent of(double width, double height, boolean canJump, int maxDrop) {
        return new PathAgent((int) Math.floor(width + 1.0), width / 2.0, (int) Math.ceil(height), canJump ? 1 : 0, maxDrop, 1.125, height);
    }

    /** Centro del cuerpo cuando tiene los pies en el bloque {@code x} (o {@code z}). */
    public double center(int x) {
        return x + footprint * 0.5;
    }
}
