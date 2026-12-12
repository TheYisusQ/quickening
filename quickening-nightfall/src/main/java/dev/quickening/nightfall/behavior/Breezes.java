package dev.quickening.nightfall.behavior;

import dev.quickening.api.core.EcoId;
import dev.quickening.api.perception.StimulusKinds;
import dev.quickening.api.world.behavior.Behaviors;
import dev.quickening.api.world.behavior.Combat;
import dev.quickening.api.world.behavior.VanillaBrain;
import dev.quickening.nightfall.QuickeningNightfallMod;

/**
 * El breeze: su combate de Minecraft ya es muy suyo (saltos largos, cargas de viento, deslizarse) y se
 * conserva dentro del sistema. Quickening decide cuando pelea y contra quien (el jugador y el golem;
 * prefiere al que tenga mas cerca), cuando busca a quien ha perdido y cuando vaga; durante la pelea
 * manda su cerebro de Minecraft ({@link VanillaBrain}). Devolver los proyectiles es de Minecraft y
 * siempre funciona.
 */
public final class Breezes {
    private Breezes() {}

    public static final EcoId FIGHT = EcoId.of(QuickeningNightfallMod.MOD_ID, "breeze_fight");

    public static void registerAll() {
        Behaviors.register(FIGHT, new VanillaBrain(StimulusKinds.PREY, Combat.Preference.NONE));
    }
}
