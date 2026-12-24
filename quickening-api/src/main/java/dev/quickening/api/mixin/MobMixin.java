package dev.quickening.api.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.WrapWithCondition;
import dev.quickening.api.world.QuickeningControl;
import dev.quickening.api.world.VanillaSwitches;
import dev.quickening.api.world.path.Navigator;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Apaga las ordenes (objetivos de IA) de Minecraft en los animales que controla Quickening (salvo
 * mientras una accion se las devuelva: {@link QuickeningControl#delegate}) y, cuando
 * siguen una ruta de Quickening, cambia el control de movimiento de Minecraft por el de Quickening.
 * Tambien los interruptores comunes a todos los mobs ({@link VanillaSwitches}).
 */
@Mixin(Mob.class)
public abstract class MobMixin {
    @WrapWithCondition(method = "serverAiStep", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/ai/goal/GoalSelector;tick()V"))
    private boolean quickening$skipGoals(GoalSelector selector) {
        return !QuickeningControl.isControlled((Mob) (Object) this) || QuickeningControl.isDelegated((Mob) (Object) this);
    }

    @WrapWithCondition(method = "serverAiStep", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/ai/goal/GoalSelector;tickRunningGoals(Z)V"))
    private boolean quickening$skipRunningGoals(GoalSelector selector, boolean forceTickAll) {
        return !QuickeningControl.isControlled((Mob) (Object) this) || QuickeningControl.isDelegated((Mob) (Object) this);
    }

    @WrapWithCondition(method = "serverAiStep", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/ai/control/MoveControl;tick()V"))
    private boolean quickening$moveControl(MoveControl control) {
        return !Navigator.tickControl((Mob) (Object) this);
    }

    @ModifyExpressionValue(method = "aiStep", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Mob;canPickUpLoot()Z"))
    private boolean quickening$pickUpLoot(boolean original) {
        return original && VanillaSwitches.allows((Mob) (Object) this, VanillaSwitches.PICK_UP_LOOT);
    }

    @WrapWithCondition(method = "baseTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Mob;playAmbientSound()V"))
    private boolean quickening$ambientSound(Mob mob) {
        return VanillaSwitches.allows(mob, VanillaSwitches.AMBIENT_SOUND);
    }
}
