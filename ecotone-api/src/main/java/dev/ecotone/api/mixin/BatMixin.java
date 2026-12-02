package dev.ecotone.api.mixin;

import dev.ecotone.api.world.EcotoneControl;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ambient.Bat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Apaga el vuelo propio del murcielago cuando lo controla Ecotone (Ecotone lo hace volar). */
@Mixin(Bat.class)
public abstract class BatMixin {
    @Inject(method = "customServerAiStep", at = @At("HEAD"), cancellable = true)
    private void ecotone$skipBatAi(ServerLevel level, CallbackInfo ci) {
        if (EcotoneControl.isControlled((Bat) (Object) this)) ci.cancel();
    }
}
