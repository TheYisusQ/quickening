package dev.quickening.nightfall.behavior;

import dev.quickening.api.core.EcoId;
import dev.quickening.api.perception.StimulusKinds;
import dev.quickening.api.world.QuickeningWorld;
import dev.quickening.api.world.behavior.Behaviors;
import dev.quickening.api.world.behavior.Combat;
import dev.quickening.nightfall.QuickeningNightfallMod;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.monster.Witch;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * La bruja: vive cerca de su casa (donde aparecio; su cabaña si nacio alli) y no se aleja mucho. A la
 * presa le lanza pociones desde una distancia comoda, retrocede si se le acercan y elige la pocion
 * segun la situacion (como en Minecraft: lentitud si esta lejos, veneno si esta sana, daño, debilidad
 * de cerca). Ella misma bebe curacion, velocidad, resistencia al fuego o respiracion cuando le hace
 * falta (eso es de Minecraft y sigue igual). Malherida se retira.
 *
 * <p>Lejos de casa lo dice la entrada {@code {"type": "data", "key": "quickening_nightfall:far_from_home"}}
 * (0 cerca, 1 a mas de 32 bloques).
 */
public final class Witches {
    private Witches() {}

    public static final EcoId POTIONS = EcoId.of(QuickeningNightfallMod.MOD_ID, "witch_potions");
    public static final EcoId GO_HOME = EcoId.of(QuickeningNightfallMod.MOD_ID, "go_home");
    public static final EcoId RETREAT = EcoId.of(QuickeningNightfallMod.MOD_ID, "witch_retreat");

    public static void registerAll() {
        Behaviors.register(POTIONS, new Combat.Ranged(4f, 8f, 12f, 20, m -> 60, Combat.Shooter.THROW, 1.0,
                Combat.Preference.NONE, StimulusKinds.PREY));
        Behaviors.register(GO_HOME, new Homes.GoHome(8));
        Behaviors.register(RETREAT, new Behaviors.Flee(StimulusKinds.PREY));
    }

    public static void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Witch witch) || !(witch.level() instanceof ServerLevel)
                || witch.tickCount % 20 != 0 || QuickeningWorld.brainOf(witch).isEmpty()) return;
        Homes.update(witch, 12);
    }
}
