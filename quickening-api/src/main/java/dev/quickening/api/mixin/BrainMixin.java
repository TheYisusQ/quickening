package dev.quickening.api.mixin;

import dev.quickening.api.world.QuickeningControl;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.Brain;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Apaga el cerebro de Minecraft en los animales que controla Quickening. */
@Mixin(Brain.class)
public abstract class BrainMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void quickening$skipBrain(ServerLevel level, LivingEntity body, CallbackInfo ci) {
        if (QuickeningControl.isControlled(body)) ci.cancel();
    }
}
