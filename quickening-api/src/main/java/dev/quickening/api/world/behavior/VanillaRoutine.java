package dev.quickening.api.world.behavior;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.world.QuickeningControl;
import net.minecraft.world.entity.Mob;

/**
 * Dejar hacer a Minecraft: mientras dura la accion, la IA de Minecraft del mob (su cerebro o sus
 * ordenes) funciona entera, sin objetivo puesto por Quickening. Para lo que Minecraft ya hace bien y
 * es muy suyo: el allay llevando objetos al jugador o al bloque musical, el golem de cobre ordenando
 * cofres, el ghast feliz con jinete o siguiendo a quien lleva bolas de nieve. Quickening decide cuando
 * (y hace lo demas: huir, vagar, descansar).
 */
public record VanillaRoutine() implements ActionBehavior {
    @Override
    public void start(Mob mob, EcoBrain brain) {
        Movement.stop(mob);
        QuickeningControl.delegate(mob, true);
    }

    @Override
    public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
        QuickeningControl.delegate(mob, true);
        return Status.RUNNING;
    }

    @Override
    public void stop(Mob mob, EcoBrain brain) {
        QuickeningControl.delegate(mob, false);
        mob.goalSelector.getAvailableGoals().forEach(g -> {
            if (g.isRunning()) g.stop();
        });
        mob.getNavigation().stop();
    }
}
