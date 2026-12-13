package dev.quickening.api.world.behavior;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.world.QuickeningControl;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;

/**
 * Pelear como en Minecraft, contra quien elige Quickening. Mientras dura la accion, la IA de Minecraft
 * del mob (su cerebro o sus ordenes) vuelve a funcionar ({@link QuickeningControl#delegate}) con el
 * objetivo que le pone Quickening; al acabar, Quickening recupera el control, se paran sus ordenes y
 * se borra el objetivo.
 *
 * <p>Para enemigos cuyo combate de Minecraft ya es bueno y muy suyo (el breeze: saltos largos,
 * disparos de viento, deslizarse; el blaze: rafagas de tres bolas de fuego y su vuelo a la altura del
 * objetivo). Quickening decide cuando pelea, contra quien, cuando huye o busca.
 *
 * @param kind       a quien ataca
 * @param preference a quien prefiere
 */
public record VanillaBrain(EcoId kind, Combat.Preference preference) implements ActionBehavior {
    @Override
    public void start(Mob mob, EcoBrain brain) {
        Movement.stop(mob);
        QuickeningControl.delegate(mob, true);
    }

    @Override
    public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
        LivingEntity target = Combat.pickTarget(mob, brain, now, kind, preference, Combat.LOST_SECONDS);
        if (target == null) return Status.FAILURE;
        QuickeningControl.delegate(mob, true);
        var memories = mob.getBrain();
        if (memories.checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.REGISTERED)) {
            memories.setMemory(MemoryModuleType.ATTACK_TARGET, target);
        }
        Combat.markTarget(mob, target);
        return Status.RUNNING;
    }

    @Override
    public void stop(Mob mob, EcoBrain brain) {
        QuickeningControl.delegate(mob, false);
        var memories = mob.getBrain();
        for (var type : java.util.List.of(MemoryModuleType.ATTACK_TARGET, MemoryModuleType.WALK_TARGET, MemoryModuleType.LOOK_TARGET)) {
            if (memories.checkMemory(type, MemoryStatus.REGISTERED)) memories.eraseMemory(type);
        }
        if (mob.getPose() != Pose.STANDING && mob.getPose() != Pose.DYING) mob.setPose(Pose.STANDING);
        // Las ordenes que quedaron a medias se paran (el blaze deja de estar "cargado").
        mob.goalSelector.getAvailableGoals().forEach(g -> {
            if (g.isRunning()) g.stop();
        });
        mob.targetSelector.getAvailableGoals().forEach(g -> {
            if (g.isRunning()) g.stop();
        });
        Combat.clearTarget(mob);
        mob.getNavigation().stop();
    }
}
