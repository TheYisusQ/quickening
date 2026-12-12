package dev.quickening.nightfall.behavior;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.perception.StimulusKinds;
import dev.quickening.api.world.behavior.ActionBehavior;
import dev.quickening.api.world.behavior.Behaviors;
import dev.quickening.api.world.behavior.Combat;
import dev.quickening.api.world.behavior.Stalking;
import dev.quickening.nightfall.QuickeningNightfallMod;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityStruckByLightningEvent;

/**
 * El creeper: un cazador al acecho. Lo mueve la curiosidad por los jugadores (el ansia del motor,
 * que sube despacio y no le debilita). Se acerca por la espalda, se queda quieto como una estatua
 * mientras le miran, solo se hincha cuando esta al lado (el siseo es el aviso justo) y, si te alejas
 * mientras se hincha, se desinfla y vuelve a acechar. Huye de gatos y ocelotes.
 *
 * <p>Cargado por un rayo es mas atrevido: no se para aunque le mires, se hincha desde un poco mas
 * lejos, no se desinfla tan pronto y ya no le asustan los gatos. Para las decisiones del JSON lo dice
 * la entrada {@code {"type": "data", "key": "quickening_nightfall:powered"}}.
 *
 * <p>La explosion es la de Minecraft: respeta {@code mobGriefing} y la dificultad.
 */
public final class Creepers {
    private Creepers() {}

    public static final EcoId STALK = EcoId.of(QuickeningNightfallMod.MOD_ID, "creeper_stalk");
    public static final EcoId SWELL = EcoId.of(QuickeningNightfallMod.MOD_ID, "swell");
    public static final String POWERED = QuickeningNightfallMod.MOD_ID + ":powered";

    /** El siseo: el creeper se hincha solo y explota en su propio tick al llenarse (30 ticks). */
    static final Combat.Charge HISS = new Combat.Charge() {
        @Override
        public boolean canCharge(Mob mob) {
            return mob instanceof Creeper;
        }

        @Override
        public void start(Mob mob, LivingEntity target) {
            ((Creeper) mob).setSwellDir(1);
        }

        @Override
        public void tick(Mob mob, LivingEntity target, int ticks) {
            ((Creeper) mob).setSwellDir(1);
        }

        @Override
        public void cancel(Mob mob) {
            if (mob instanceof Creeper c && !c.isIgnited()) c.setSwellDir(-1);
        }

        @Override
        public void release(Mob mob, LivingEntity target) {
            // Nada: si sigue vivo es que algo le paro; Minecraft explota por su cuenta al llenarse.
        }
    };

    private static final ActionBehavior STALK_NORMAL = new Stalking.Stalk(StimulusKinds.PREY, 1.0, 3f, 0.9, Combat.Preference.NONE);
    /** Cargado: no se para aunque le miren (un coseno de mas de 1 no se alcanza nunca). */
    private static final ActionBehavior STALK_POWERED = new Stalking.Stalk(StimulusKinds.PREY, 1.1, 4f, 2.0, Combat.Preference.NONE);
    private static final ActionBehavior SWELL_NORMAL = new Combat.Charged(1.0, 3f, 6f, 40, 40, HISS, Combat.Preference.NONE, StimulusKinds.PREY);
    private static final ActionBehavior SWELL_POWERED = new Combat.Charged(1.1, 4.5f, 8f, 40, 30, HISS, Combat.Preference.NONE, StimulusKinds.PREY);

    public static void registerAll() {
        Behaviors.register(STALK, new ByCharge(STALK_NORMAL, STALK_POWERED));
        Behaviors.register(SWELL, new ByCharge(SWELL_NORMAL, SWELL_POWERED));
    }

    static boolean powered(Mob mob) {
        return mob instanceof Creeper c && c.isPowered();
    }

    static void markPowered(Mob mob) {
        mob.getPersistentData().putFloat(POWERED, powered(mob) ? 1f : 0f);
    }

    public static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof Creeper c) markPowered(c);
    }

    /** El rayo lo carga despues de este evento: se marca como cargado ya. */
    public static void onLightning(EntityStruckByLightningEvent event) {
        if (!event.getEntity().level().isClientSide() && event.getEntity() instanceof Creeper c) {
            c.getPersistentData().putFloat(POWERED, 1f);
        }
    }

    /** Usa una u otra forma de actuar segun este cargado o no. */
    private record ByCharge(ActionBehavior normal, ActionBehavior charged) implements ActionBehavior {
        private ActionBehavior pick(Mob mob) {
            return powered(mob) ? charged : normal;
        }

        @Override
        public void start(Mob mob, EcoBrain brain) {
            markPowered(mob);
            pick(mob).start(mob, brain);
        }

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            return pick(mob).tick(mob, brain, now, seconds);
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            pick(mob).stop(mob, brain);
        }
    }
}
