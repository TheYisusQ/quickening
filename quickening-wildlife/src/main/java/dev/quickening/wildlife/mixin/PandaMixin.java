package dev.quickening.wildlife.mixin;

import com.llamalad7.mixinextras.injector.WrapWithCondition;
import dev.quickening.api.world.VanillaSwitches;
import dev.quickening.wildlife.behavior.WildlifeSwitches;
import net.minecraft.world.entity.animal.panda.Panda;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Lo que el panda decide fuera de su IA: sentarse con tormenta y ponerse a comer lo que tiene. Panda.tick
 * corre tambien en el cliente y alli cambiaba la postura por su cuenta (un panda sentado que andaba): en
 * el cliente no se deja nunca; la postura llega del servidor.
 */
@Mixin(Panda.class)
public abstract class PandaMixin {
    /** El preocupado se sentaba solo con tormenta y se levantaba al pasar (Panda.tick). */
    @WrapWithCondition(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/animal/panda/Panda;sit(Z)V"))
    private boolean quickening$worriedSit(Panda panda, boolean sit) {
        return !panda.level().isClientSide() && VanillaSwitches.allows(panda, WildlifeSwitches.PANDA_WORRIED_SIT);
    }

    /** Sentado y con comida en la pata se ponia a comer al azar (Panda.handleEating). */
    @WrapWithCondition(method = "handleEating", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/animal/panda/Panda;eat(Z)V"))
    private boolean quickening$eatHeld(Panda panda, boolean eat) {
        return !eat || !panda.level().isClientSide() && VanillaSwitches.allows(panda, WildlifeSwitches.PANDA_EAT_HELD);
    }
}
