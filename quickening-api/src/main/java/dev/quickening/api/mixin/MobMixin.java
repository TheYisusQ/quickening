package dev.quickening.api.mixin;

import com.llamalad7.mixinextras.injector.WrapWithCondition;
import dev.quickening.api.world.QuickeningControl;
import dev.quickening.api.world.path.Navigator;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Apaga las ordenes (objetivos de IA) de Minecraft en los animales que controla Quickening y, cuando
 * siguen una ruta de Quickening, cambia el control de movimiento de Minecraft por el de Quickening.
 */
@Mixin(Mob.class)
public abstract class MobMixin {
    @WrapWithCondition(method = "serverAiStep", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/ai/goal/GoalSelector;tick()V"))
    private boolean quickening$skipGoals(GoalSelector selector) {
        return !QuickeningControl.isControlled((Mob) (Object) this);
    }

    @WrapWithCondition(method = "serverAiStep", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/ai/goal/GoalSelector;tickRunningGoals(Z)V"))
    private boolean quickening$skipRunningGoals(GoalSelector selector, boolean forceTickAll) {
        return !QuickeningControl.isControlled((Mob) (Object) this);
    }

    @WrapWithCondition(method = "serverAiStep", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/ai/control/MoveControl;tick()V"))
    private boolean quickening$moveControl(MoveControl control) {
        return !Navigator.tickControl((Mob) (Object) this);
    }
}
