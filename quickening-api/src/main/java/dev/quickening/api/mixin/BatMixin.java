package dev.quickening.api.mixin;

import dev.quickening.api.world.QuickeningControl;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ambient.Bat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Apaga el vuelo propio del murcielago cuando lo controla Quickening (Quickening lo hace volar). */
@Mixin(Bat.class)
public abstract class BatMixin {
    @Inject(method = "customServerAiStep", at = @At("HEAD"), cancellable = true)
    private void quickening$skipBatAi(ServerLevel level, CallbackInfo ci) {
        if (QuickeningControl.isControlled((Bat) (Object) this)) ci.cancel();
    }
}
