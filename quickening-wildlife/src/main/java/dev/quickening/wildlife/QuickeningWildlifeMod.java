package dev.quickening.wildlife;

import com.mojang.logging.LogUtils;
import dev.quickening.api.world.behavior.Behaviors;
import dev.quickening.wildlife.behavior.Browse;
import dev.quickening.wildlife.behavior.Forage;
import dev.quickening.wildlife.behavior.Graze;
import dev.quickening.wildlife.behavior.Grazers;
import dev.quickening.wildlife.behavior.Roost;
import dev.quickening.wildlife.behavior.Bees;
import dev.quickening.wildlife.behavior.Calls;
import dev.quickening.wildlife.behavior.Cover;
import dev.quickening.wildlife.behavior.Escape;
import dev.quickening.wildlife.behavior.Leisure;
import dev.quickening.wildlife.behavior.Nether;
import dev.quickening.wildlife.behavior.Pace;
import dev.quickening.wildlife.behavior.Silverfish;
import dev.quickening.wildlife.behavior.Wary;
import dev.quickening.wildlife.behavior.Territory;
import dev.quickening.wildlife.behavior.Specials;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/**
 * Quickening: Wildlife. Aplica el motor Quickening API a las criaturas de Minecraft.
 * Las especies estan en data/quickening_wildlife/quickening/species/.
 */
@Mod(QuickeningWildlifeMod.MOD_ID)
public final class QuickeningWildlifeMod {
    public static final String MOD_ID = "quickening_wildlife";
    public static final Logger LOGGER = LogUtils.getLogger();

    public QuickeningWildlifeMod(IEventBus modBus, ModContainer container) {
        Behaviors.register(Graze.ID, new Graze(true));
        Behaviors.register(Graze.NIBBLE_ID, new Graze(false));
        Behaviors.register(Graze.GENTLE_ID, new Graze(true, false));
        Behaviors.register(Roost.ID, new Roost());
        dev.quickening.wildlife.behavior.WildlifeSwitches.register();
        Specials.registerAll();
        Bees.registerAll();
        NeoForge.EVENT_BUS.addListener(Bees::onDamage);
        Calls.registerAll();
        Territory.registerAll();
        Leisure.registerAll();
        // Antes que el motor (que le da de comer): asi se sabe cuanto le sobra al zorro.
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGH, Territory::onDeath);
        WildlifeSounds.register(modBus);
        Behaviors.register(Forage.ID, new Forage());
        Wary.registerAll();
        Escape.registerAll();
        dev.quickening.wildlife.behavior.Fright.register(modBus);
        dev.quickening.wildlife.behavior.Support.register();
        dev.quickening.wildlife.body.Comfort.register();
        dev.quickening.wildlife.behavior.Sprint.register(modBus);
        dev.quickening.wildlife.behavior.Individuo.register();
        dev.quickening.wildlife.cattle.Cattle.register(modBus);
        dev.quickening.wildlife.behavior.Posturas.register();
        dev.quickening.wildlife.behavior.Llamas.register();
        Pace.registerAll();
        Grazers.registerAll();
        // Los animales animados (AnimTracker.ANIMATED) suben los escalones de un bloque andando, sin
        // saltar (como el caballo de Minecraft); el cliente reparte la subida en una zancada
        // (CreatureAnimState.climbStep).
        modBus.addListener((net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent e) -> {
            for (var type : dev.quickening.wildlife.anim.AnimTracker.ANIMATED) {
                @SuppressWarnings("unchecked")
                var living = (net.minecraft.world.entity.EntityType<? extends net.minecraft.world.entity.LivingEntity>) type;
                e.add(living, net.minecraft.world.entity.ai.attributes.Attributes.STEP_HEIGHT, 1.0);
            }
        });
        Cover.registerAll();
        Nether.registerAll();
        NeoForge.EVENT_BUS.addListener(Nether::onTick);
        Silverfish.registerAll();
        NeoForge.EVENT_BUS.addListener(Silverfish::onDamage);
        Behaviors.register(Browse.ID, new Browse());
        // Sin montura (provisional, configurable) hasta el sistema de monta universal.
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.SYNCED, WildlifeConfig.SPEC);
        dev.quickening.wildlife.ride.NoRiding.register();
        // Animaciones: el servidor resume el cerebro para el cliente.
        dev.quickening.wildlife.anim.AnimTracker.register(modBus);
        // La domesticacion se configura por animal en Quickening API (ver TamingRules y QuickeningConfig).
        // Las especies (oveja, lobo...) estan en data/quickening_wildlife/quickening/species/*.json
        LOGGER.info("Quickening: Wildlife loaded");
    }
}
