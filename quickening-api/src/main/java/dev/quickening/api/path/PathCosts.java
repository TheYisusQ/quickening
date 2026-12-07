package dev.quickening.api.path;

import java.util.Map;

/**
 * Preferencias de camino de una especie: el bloque {@code "path_costs"} del JSON. Se suman a los
 * costes de Minecraft (agua, fuego, peligro...). Todos los valores son 0 o mas: un coste de 1 hace
 * que prefiera dar un rodeo de un bloque antes que pisar ese sitio.
 *
 * <pre>
 * "path_costs": {
 *   "blocks": {"minecraft:grass_block": 0, "#minecraft:sand": 1.5},
 *   "default": 0.5,
 *   "open_sky": 1,
 *   "threats": 6
 * }
 * </pre>
 *
 * @param blocks      coste por bloque que pisa (id o {@code #etiqueta}); el primero que encaje
 * @param defaultCost coste de los bloques que no estan en la lista (para preferir unos: ponerles
 *                    0 y un default mayor)
 * @param openSky     coste de estar a cielo abierto (las presas prefieren ir a cubierto)
 * @param threats     coste junto a una amenaza que recuerda: este valor al lado, bajando hasta 0 a
 *                    {@link #THREAT_RADIUS} bloques
 */
public record PathCosts(Map<String, Float> blocks, float defaultCost, float openSky, float threats) {

    public static final PathCosts NONE = new PathCosts(Map.of(), 0f, 0f, 0f);
    public static final double THREAT_RADIUS = 8.0;

    public PathCosts {
        blocks = Map.copyOf(blocks);
        defaultCost = Math.max(0f, defaultCost);
        openSky = Math.max(0f, openSky);
        threats = Math.max(0f, threats);
    }

    public boolean isEmpty() {
        return blocks.isEmpty() && defaultCost == 0f && openSky == 0f && threats == 0f;
    }

    /** Coste por amenaza a {@code distance} bloques. */
    public float threatCost(double distance) {
        if (threats <= 0f || distance >= THREAT_RADIUS) return 0f;
        return (float) (threats * (1.0 - distance / THREAT_RADIUS));
    }
}
