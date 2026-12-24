package dev.quickening.wildlife.mixin;

import com.llamalad7.mixinextras.injector.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.quickening.api.world.VanillaSwitches;
import dev.quickening.wildlife.behavior.WildlifeSwitches;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Lo que el zorro decide fuera de su IA: despertarse, ponerse de pie y comerse lo que lleva en la boca. */
@Mixin(Fox.class)
public abstract class FoxMixin {
    /** Se despertaba solo con tormenta, en el agua o con objetivo: ahora solo lo despierta Wildlife. */
    @WrapWithCondition(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/animal/fox/Fox;wakeUp()V"))
    private boolean quickening$wake(Fox fox) {
        return VanillaSwitches.allows(fox, WildlifeSwitches.FOX_WAKE);
    }

    /** Sin objetivo de Minecraft lo ponia de pie en cada tick, pisando el acecho de Wildlife. */
    @WrapWithCondition(method = "aiStep", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/animal/fox/Fox;setIsCrouching(Z)V"))
    private boolean quickening$clearCrouch(Fox fox, boolean crouching) {
        return VanillaSwitches.allows(fox, WildlifeSwitches.FOX_CLEAR_CROUCH);
    }

    @WrapWithCondition(method = "aiStep", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/animal/fox/Fox;setIsInterested(Z)V"))
    private boolean quickening$clearInterest(Fox fox, boolean interested) {
        return VanillaSwitches.allows(fox, WildlifeSwitches.FOX_CLEAR_CROUCH);
    }

    /** Se comia al rato lo que llevaba en la boca. */
    @WrapOperation(method = "aiStep", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/animal/fox/Fox;canEat(Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean quickening$eatHeld(Fox fox, ItemStack stack, Operation<Boolean> original) {
        return VanillaSwitches.allows(fox, WildlifeSwitches.FOX_EAT_HELD) && original.call(fox, stack);
    }
}
