package dev.quickening.nightfall;

import com.mojang.logging.LogUtils;
import dev.quickening.nightfall.behavior.Breezes;
import dev.quickening.nightfall.behavior.Companions;
import dev.quickening.nightfall.behavior.Golems;
import dev.quickening.nightfall.behavior.Creakings;
import dev.quickening.nightfall.behavior.Creepers;
import dev.quickening.nightfall.behavior.Cubes;
import dev.quickening.nightfall.behavior.Endermen;
import dev.quickening.nightfall.behavior.Guardians;
import dev.quickening.nightfall.behavior.Nether;
import dev.quickening.nightfall.behavior.Phantoms;
import dev.quickening.nightfall.behavior.Skeletons;
import dev.quickening.nightfall.behavior.Spiders;
import dev.quickening.nightfall.behavior.Tides;
import dev.quickening.nightfall.behavior.Undead;
import dev.quickening.nightfall.behavior.Witches;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/**
 * Quickening: Nightfall. Los enemigos de las tres dimensiones y los golems, con el motor Quickening API.
 *
 * <p>Las especies estan en data/quickening_nightfall/quickening/species/ y los comportamientos propios
 * en el paquete {@code dev.quickening.nightfall.behavior}. El plan esta en docs/nightfall.md.
 * No necesita Quickening: Wildlife: lo que relaciona a enemigos y animales va en los JSON con ids y
 * etiquetas de entidad.
 */
@Mod(QuickeningNightfallMod.MOD_ID)
public final class QuickeningNightfallMod {
    public static final String MOD_ID = "quickening_nightfall";
    public static final Logger LOGGER = LogUtils.getLogger();

    public QuickeningNightfallMod(IEventBus modBus, ModContainer container) {
        Undead.registerAll();
        NeoForge.EVENT_BUS.addListener(Undead::onJoin);
        NeoForge.EVENT_BUS.addListener(Undead::onDamage);
        Tides.registerAll();
        NeoForge.EVENT_BUS.addListener(Tides::listen);
        Skeletons.registerAll();
        Creepers.registerAll();
        NeoForge.EVENT_BUS.addListener(Creepers::onJoin);
        NeoForge.EVENT_BUS.addListener(Creepers::onLightning);
        Spiders.registerAll();
        NeoForge.EVENT_BUS.addListener(Spiders::onLevelTick);
        Endermen.registerAll();
        NeoForge.EVENT_BUS.addListener(Endermen::onTick);
        Witches.registerAll();
        NeoForge.EVENT_BUS.addListener(Witches::onTick);
        Cubes.registerAll();
        NeoForge.EVENT_BUS.addListener(Cubes::onTick);
        NeoForge.EVENT_BUS.addListener(Cubes::onDamage);
        Phantoms.registerAll();
        NeoForge.EVENT_BUS.addListener(Phantoms::onTick);
        Guardians.registerAll();
        NeoForge.EVENT_BUS.addListener(Guardians::onTick);
        Breezes.registerAll();
        Creakings.registerAll();
        NeoForge.EVENT_BUS.addListener(Creakings::onTick);
        Nether.registerAll();
        NeoForge.EVENT_BUS.addListener(Nether::onTick);
        Golems.registerAll();
        NeoForge.EVENT_BUS.addListener(Golems::onJoin);
        Companions.registerAll();
        NeoForge.EVENT_BUS.addListener(Companions::onTick);
        LOGGER.info("Quickening: Nightfall loaded");
    }
}
