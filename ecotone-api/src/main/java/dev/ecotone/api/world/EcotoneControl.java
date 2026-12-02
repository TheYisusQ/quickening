package dev.ecotone.api.world;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;

/**
 * El interruptor unico: si Ecotone controla a un animal, la IA de Minecraft queda apagada entera
 * (sus ordenes, su cerebro y el vuelo propio del murcielago) y Ecotone lo decide todo. No hay
 * excepciones por tipo de IA.
 */
public final class EcotoneControl {
    private EcotoneControl() {}

    /** Si Ecotone controla esta entidad (solo en el servidor). */
    public static boolean isControlled(Entity entity) {
        return entity instanceof Mob mob
                && !mob.level().isClientSide()
                && EcotoneSpecies.get(mob.getType()).isPresent();
    }
}
