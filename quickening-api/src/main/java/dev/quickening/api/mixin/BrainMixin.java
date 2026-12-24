package dev.quickening.api.mixin;

import dev.quickening.api.world.QuickeningControl;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.Brain;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Apaga el cerebro de Minecraft en los animales que controla Quickening, salvo mientras una accion se
 * lo devuelva ({@link QuickeningControl#delegate}). Los tipos que lo piden siguen con sus sentidos
 * ({@link QuickeningControl#keepSensors}).
 */
@Mixin(Brain.class)
public abstract class BrainMixin {
    @Shadow
    private void forgetOutdatedMemories() {}

    @Shadow
    private void tickSensors(ServerLevel level, LivingEntity body) {}

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void quickening$skipBrain(ServerLevel level, LivingEntity body, CallbackInfo ci) {
        if (!QuickeningControl.isControlled(body) || QuickeningControl.isDelegated(body)) return;
        // Las memorias que Minecraft pone desde fuera del cerebro (un golpe...) siguen caducando.
        forgetOutdatedMemories();
        if (QuickeningControl.keepsSensors(body)) tickSensors(level, body);
        ci.cancel();
    }
}
