package dev.quickening.api.world;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * El interruptor unico: si Quickening controla a un animal, la IA de Minecraft queda apagada entera
 * (sus ordenes, su cerebro y el vuelo propio del murcielago) y Quickening lo decide todo.
 *
 * <p>Dos excepciones, para enemigos cuyo comportamiento de Minecraft se quiere conservar dentro del
 * sistema:
 * <ul>
 *   <li>{@link #delegate}: mientras una accion de Quickening lo pida, la IA de Minecraft (su
 *       cerebro o sus ordenes) vuelve a funcionar entera (el breeze pelea con sus saltos y disparos de
 *       siempre, el blaze con sus rafagas, contra quien Quickening ha elegido). Lo usa
 *       {@link dev.quickening.api.world.behavior.VanillaBrain}.</li>
 *   <li>{@link #keepSensors}: el cerebro de Minecraft sigue apagado pero sus sentidos siguen
 *       actualizando la memoria, porque el mob los usa para reglas propias (el creaking se queda
 *       quieto si un jugador le mira, y eso lo mira con los jugadores cercanos de su memoria).</li>
 * </ul>
 */
public final class QuickeningControl {
    private QuickeningControl() {}

    private static final Set<Mob> DELEGATED = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Set<EntityType<?>> KEEP_SENSORS = ConcurrentHashMap.newKeySet();

    /** Si Quickening controla esta entidad (solo en el servidor). */
    public static boolean isControlled(Entity entity) {
        return entity instanceof Mob mob
                && !mob.level().isClientSide()
                && QuickeningSpecies.get(mob.getType()).isPresent();
    }

    /** Devuelve (o quita) al cerebro de Minecraft el control de este mob mientras dure la accion. */
    public static void delegate(Mob mob, boolean on) {
        if (on) DELEGATED.add(mob);
        else DELEGATED.remove(mob);
    }

    /** Si ahora mismo manda el cerebro de Minecraft (ver {@link #delegate}). */
    public static boolean isDelegated(Entity entity) {
        return entity instanceof Mob mob && !DELEGATED.isEmpty() && DELEGATED.contains(mob);
    }

    /** Que los mobs de este tipo sigan usando los sentidos de su cerebro de Minecraft. */
    public static void keepSensors(EntityType<?> type) {
        KEEP_SENSORS.add(type);
    }

    public static boolean keepsSensors(Entity entity) {
        return KEEP_SENSORS.contains(entity.getType());
    }
}
