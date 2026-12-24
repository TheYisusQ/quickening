package dev.quickening.api.mixin;

import com.llamalad7.mixinextras.injector.WrapWithCondition;
import dev.quickening.api.world.QuickeningControl;
import dev.quickening.api.world.VanillaSwitches;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Lo que caballos, burros, llamas y camellos deciden fuera de su IA (ver {@link VanillaSwitches}). */
@Mixin(AbstractHorse.class)
public abstract class AbstractHorseMixin {
    @WrapWithCondition(method = "aiStep", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/animal/equine/AbstractHorse;setEating(Z)V"))
    private boolean quickening$graze(AbstractHorse horse, boolean eating) {
        return !eating || VanillaSwitches.allows(horse, VanillaSwitches.HORSE_GRAZE);
    }

    @WrapWithCondition(method = "hurtServer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/animal/equine/AbstractHorse;standIfPossible()V"))
    private boolean quickening$rearOnHit(AbstractHorse horse) {
        return VanillaSwitches.allows(horse, VanillaSwitches.REAR_ON_HIT);
    }

    /** El potro calcula una ruta hacia su madre que nadie usa: con Quickening sobra (va con follow_parent). */
    @WrapWithCondition(method = "aiStep", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/animal/equine/AbstractHorse;followMommy(Lnet/minecraft/server/level/ServerLevel;)V"))
    private boolean quickening$followMommy(AbstractHorse horse, ServerLevel level) {
        return !QuickeningControl.isControlled(horse);
    }
}
