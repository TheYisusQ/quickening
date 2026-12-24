package dev.quickening.wildlife.mixin;

import com.llamalad7.mixinextras.injector.WrapWithCondition;
import dev.quickening.api.world.VanillaSwitches;
import dev.quickening.wildlife.behavior.WildlifeSwitches;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.animal.feline.Ocelot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Agacharse o correr segun la velocidad pedida al control de movimiento: la postura la pone Wildlife. */
@Mixin(Ocelot.class)
public abstract class OcelotMixin {
    @WrapWithCondition(method = "customServerAiStep", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/animal/feline/Ocelot;setPose(Lnet/minecraft/world/entity/Pose;)V"))
    private boolean quickening$speedPose(Ocelot cat, Pose pose) {
        return VanillaSwitches.allows(cat, WildlifeSwitches.FELINE_SPEED_POSE);
    }

    @WrapWithCondition(method = "customServerAiStep", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/animal/feline/Ocelot;setSprinting(Z)V"))
    private boolean quickening$speedSprint(Ocelot cat, boolean sprinting) {
        return VanillaSwitches.allows(cat, WildlifeSwitches.FELINE_SPEED_POSE);
    }
}
