package dev.ecotone.wildlife;

import com.mojang.logging.LogUtils;
import dev.ecotone.api.world.behavior.Behaviors;
import dev.ecotone.wildlife.behavior.Browse;
import dev.ecotone.wildlife.behavior.Forage;
import dev.ecotone.wildlife.behavior.Graze;
import dev.ecotone.wildlife.behavior.Grazers;
import dev.ecotone.wildlife.behavior.Roost;
import dev.ecotone.wildlife.behavior.Bees;
import dev.ecotone.wildlife.behavior.Calls;
import dev.ecotone.wildlife.behavior.Cover;
import dev.ecotone.wildlife.behavior.Escape;
import dev.ecotone.wildlife.behavior.Hostiles;
import dev.ecotone.wildlife.behavior.Leisure;
import dev.ecotone.wildlife.behavior.Nether;
import dev.ecotone.wildlife.behavior.Pace;
import dev.ecotone.wildlife.behavior.Silverfish;
import dev.ecotone.wildlife.behavior.Wary;
import dev.ecotone.wildlife.behavior.Territory;
import dev.ecotone.wildlife.behavior.Specials;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/**
 * Ecotone: Wildlife. Aplica el motor Ecotone API a las criaturas de Minecraft.
 * Las especies estan en data/ecotone_wildlife/ecotone/species/.
 */
@Mod(EcotoneWildlifeMod.MOD_ID)
public final class EcotoneWildlifeMod {
    public static final String MOD_ID = "ecotone_wildlife";
    public static final Logger LOGGER = LogUtils.getLogger();

    public EcotoneWildlifeMod(IEventBus modBus, ModContainer container) {
        Behaviors.register(Graze.ID, new Graze(true));
        Behaviors.register(Graze.NIBBLE_ID, new Graze(false));
        Behaviors.register(Graze.GENTLE_ID, new Graze(true, false));
        Behaviors.register(Roost.ID, new Roost());
        Specials.registerAll();
        NeoForge.EVENT_BUS.addListener(Specials.Stalk::holdCrouch);
        Bees.registerAll();
        NeoForge.EVENT_BUS.addListener(Bees::onDamage);
        Calls.registerAll();
        Territory.registerAll();
        Leisure.registerAll();
        // Antes que el motor (que le da de comer): asi se sabe cuanto le sobra al zorro.
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGH, Territory::onDeath);
        WildlifeSounds.register(modBus);
        Hostiles.registerAll();
        NeoForge.EVENT_BUS.addListener(Hostiles::onJoin);
        Behaviors.register(Forage.ID, new Forage());
        Wary.registerAll();
        Escape.registerAll();
        Pace.registerAll();
        Grazers.registerAll();
        // La vaca animada sube los escalones de un bloque andando, sin saltar (como el caballo de
        // Minecraft); el cliente reparte la subida en una zancada (CreatureAnimState.climbStep).
        modBus.addListener((net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent e) ->
                e.add(net.minecraft.world.entity.EntityTypes.COW, net.minecraft.world.entity.ai.attributes.Attributes.STEP_HEIGHT, 1.0));
        Cover.registerAll();
        Nether.registerAll();
        NeoForge.EVENT_BUS.addListener(Nether::onTick);
        Silverfish.registerAll();
        NeoForge.EVENT_BUS.addListener(Silverfish::onDamage);
        Behaviors.register(Browse.ID, new Browse());
        // Animaciones: el servidor resume el cerebro para el cliente (ver docs/animaciones.md).
        dev.ecotone.wildlife.anim.AnimTracker.register(modBus);
        // La domesticacion se configura por animal en Ecotone API (ver TamingRules y EcotoneConfig).
        // Las especies (oveja, lobo...) estan en data/ecotone_wildlife/ecotone/species/*.json
        LOGGER.info("Ecotone: Wildlife cargado");
    }
}
