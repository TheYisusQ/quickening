package dev.quickening.wildlife.behavior;

import dev.quickening.api.world.QuickeningWorld;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Caballos, burros, mulas, llamas y camellos que controla Quickening (0.41.0): fuera dos costumbres
 * de Minecraft que los dejan clavados en el sitio ({@code AbstractHorse.isImmobile}).
 * <ul>
 *   <li>Comer por su cuenta: Minecraft les pone a comer al azar sobre la hierba (hasta 2,5 s sin poder
 *   moverse). Pastan con la accion de Wildlife, que se corta en cuanto hace falta huir.</li>
 *   <li>Encabritarse al recibir un golpe (1 s quieto): el que huye del golpe sale corriendo ya.</li>
 * </ul>
 * Los que lleva un jinete no se tocan.
 */
public final class Equinos {
    private Equinos() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(Equinos::tick);
    }

    private static void tick(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof AbstractHorse horse) || horse.level().isClientSide() || horse.isVehicle()) return;
        if (!horse.isEating() && !horse.isStanding()) return;
        if (QuickeningWorld.brainOf(horse).isEmpty()) return;
        if (horse.isEating()) horse.setEating(false);
        if (horse.isStanding()) {
            Fright.State f = Fright.get(horse);
            if (f != null && f.running()) horse.clearStanding();
        }
    }
}
