package dev.ecotone.api.mixin;

import com.llamalad7.mixinextras.injector.WrapWithCondition;
import dev.ecotone.api.world.EcotoneControl;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Apaga las ordenes (objetivos de IA) de Minecraft en los animales que controla Ecotone. */
@Mixin(Mob.class)
public abstract class MobMixin {
    @WrapWithCondition(method = "serverAiStep", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/ai/goal/GoalSelector;tick()V"))
    private boolean ecotone$skipGoals(GoalSelector selector) {
        return !EcotoneControl.isControlled((Mob) (Object) this);
    }

    @WrapWithCondition(method = "serverAiStep", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/ai/goal/GoalSelector;tickRunningGoals(Z)V"))
    private boolean ecotone$skipRunningGoals(GoalSelector selector, boolean forceTickAll) {
        return !EcotoneControl.isControlled((Mob) (Object) this);
    }
}
