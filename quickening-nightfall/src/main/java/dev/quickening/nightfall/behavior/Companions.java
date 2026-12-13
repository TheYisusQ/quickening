package dev.quickening.nightfall.behavior;

import dev.quickening.api.core.EcoId;
import dev.quickening.api.world.QuickeningWorld;
import dev.quickening.api.world.behavior.Behaviors;
import dev.quickening.api.world.behavior.VanillaRoutine;
import dev.quickening.nightfall.QuickeningNightfallMod;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.happyghast.HappyGhast;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * El ghast feliz y el allay (etapa 8), criaturas amigas. Lo que Minecraft hace con el jugador queda
 * entero en Minecraft ({@link VanillaRoutine}); Quickening decide el resto.
 *
 * <ul>
 *   <li><b>Ghast feliz</b>: el adulto salvaje flota por su cuenta con {@code Movement.FLOAT}. Si es una
 *       cria, lleva arnes, esta atado, lleva a alguien o se ha quedado quieto porque hay un jugador
 *       encima, o si alguien le tienta con bolas de nieve, manda Minecraft: montarlo, el arnes, criarlo
 *       y que siga a quien le alimenta funcionan como siempre.</li>
 *   <li><b>Allay</b>: sin objeto, vaga, descansa y duerme con Quickening. Con un objeto en la mano (se
 *       lo ha dado un jugador) manda su cerebro de Minecraft: recoge objetos iguales y se los lleva al
 *       jugador o al bloque musical que ha oido.</li>
 * </ul>
 */
public final class Companions {
    private Companions() {}

    public static final EcoId HAPPY_GHAST_TENDED = id("happy_ghast_tended");
    public static final EcoId ALLAY_FETCH = id("allay_fetch");
    /** 1 si el ghast feliz esta con jugadores (cria, arnes, atado, montado o quieto). */
    public static final String TENDED = QuickeningNightfallMod.MOD_ID + ":tended";

    private static EcoId id(String path) {
        return EcoId.of(QuickeningNightfallMod.MOD_ID, path);
    }

    public static void registerAll() {
        Behaviors.register(HAPPY_GHAST_TENDED, new VanillaRoutine());
        Behaviors.register(ALLAY_FETCH, new VanillaRoutine());
    }

    public static void onTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof HappyGhast ghast && ghast.tickCount % 5 == 0
                && ghast.level() instanceof ServerLevel && QuickeningWorld.brainOf(ghast).isPresent()) {
            ghast.getPersistentData().putFloat(TENDED, tended(ghast) ? 1f : 0f);
        }
    }

    static boolean tended(HappyGhast ghast) {
        return ghast.isBaby() || !ghast.getItemBySlot(EquipmentSlot.BODY).isEmpty() || ghast.isLeashed()
                || ghast.isVehicle() || ghast.isOnStillTimeout();
    }
}
