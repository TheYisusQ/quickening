package dev.quickening.nightfall.behavior;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.world.QuickeningControl;
import dev.quickening.api.world.QuickeningWorld;
import dev.quickening.api.world.behavior.ActionBehavior;
import dev.quickening.api.world.behavior.Behaviors;
import dev.quickening.api.world.behavior.Combat;
import dev.quickening.nightfall.QuickeningNightfallMod;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.creaking.Creaking;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * El creaking: sus reglas de Minecraft se conservan tal cual. Se queda quieto mientras un jugador le
 * mira (para eso siguen funcionando los sentidos de su cerebro de Minecraft: {@code keepSensors}), se
 * despierta cuando le miran de cerca, no se aleja de su corazon (su ruta de Minecraft no pasa de 32
 * bloques de el) y muere si el corazon deja de protegerle. Quickening solo decide adonde va: vagar cerca
 * del corazon, acercarse a quien le ha despertado y buscarle si le pierde. Solo golpea si puede moverse.
 *
 * <p>Despierto lo dice la entrada {@code {"type": "data", "key": "quickening_nightfall:active"}}.
 */
public final class Creakings {
    private Creakings() {}

    public static final EcoId HUNT = EcoId.of(QuickeningNightfallMod.MOD_ID, "creaking_hunt");
    public static final EcoId WANDER = EcoId.of(QuickeningNightfallMod.MOD_ID, "creaking_wander");
    public static final String ACTIVE = QuickeningNightfallMod.MOD_ID + ":active";

    public static void registerAll() {
        QuickeningControl.keepSensors(EntityTypes.CREAKING);
        Behaviors.register(HUNT, new WhenFree(new Combat.Melee(1.0, 1.0, 0.0, 40, Combat.Preference.NONE,
                dev.quickening.api.perception.StimulusKinds.PREY, 0f, 0, dev.quickening.api.need.Needs.CRAVING, 0.05f, 0f)));
        // Vaga despacio, como en Minecraft (su ruta no se aleja mas de 32 bloques del corazon).
        Behaviors.register(WANDER, new WhenFree(new Behaviors.Wander(10, 0.3)));
    }

    public static void onTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof Creaking creaking && creaking.level() instanceof ServerLevel
                && creaking.tickCount % 5 == 0 && QuickeningWorld.brainOf(creaking).isPresent()) {
            creaking.getPersistentData().putFloat(ACTIVE, creaking.isActive() ? 1f : 0f);
        }
    }

    /** Lo de dentro solo mientras puede moverse (nadie le mira); si no, se queda como esta. */
    record WhenFree(ActionBehavior inner) implements ActionBehavior {
        @Override
        public void start(Mob mob, EcoBrain brain) {
            inner.start(mob, brain);
        }

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            if (mob instanceof Creaking c && !c.canMove()) return Status.RUNNING;
            return inner.tick(mob, brain, now, seconds);
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            inner.stop(mob, brain);
        }
    }
}
