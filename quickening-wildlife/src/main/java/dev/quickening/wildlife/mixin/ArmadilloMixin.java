package dev.quickening.wildlife.mixin;

import com.llamalad7.mixinextras.injector.WrapWithCondition;
import dev.quickening.api.world.VanillaSwitches;
import dev.quickening.wildlife.behavior.WildlifeSwitches;
import net.minecraft.world.entity.animal.armadillo.Armadillo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Enrollarse o desenrollarse con un golpe: lo decide Wildlife (Specials), no Minecraft. */
@Mixin(Armadillo.class)
public abstract class ArmadilloMixin {
    @WrapWithCondition(method = "actuallyHurt", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/animal/armadillo/Armadillo;rollUp()V"))
    private boolean quickening$rollUp(Armadillo armadillo) {
        return VanillaSwitches.allows(armadillo, WildlifeSwitches.ARMADILLO_ROLL_ON_HIT);
    }

    @WrapWithCondition(method = "actuallyHurt", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/animal/armadillo/Armadillo;rollOut()V"))
    private boolean quickening$rollOut(Armadillo armadillo) {
        return VanillaSwitches.allows(armadillo, WildlifeSwitches.ARMADILLO_ROLL_ON_HIT);
    }
}
