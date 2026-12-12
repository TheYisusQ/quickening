package dev.quickening.wildlife.behavior;

import dev.quickening.wildlife.QuickeningWildlifeMod;
import net.minecraft.world.entity.Mob;

/**
 * Cuentas para medir comportamientos en las pruebas: solo en desarrollo
 * ({@code -Dquickening.debug.commands=true}), una linea en el registro por suceso.
 */
public final class Medir {
    private static final boolean ON = Boolean.getBoolean("quickening.debug.commands");

    private Medir() {}

    public static void anotar(String que, Mob mob) {
        if (ON) QuickeningWildlifeMod.LOGGER.info("[medir] {} {} {}", que, net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getPath(), mob.getId());
    }
}
