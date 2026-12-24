package dev.quickening.wildlife.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.quickening.wildlife.body.Rump;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Al contar los animales apretados, Minecraft se salta a los pasajeros; las grupas tampoco cuentan. */
@Mixin(LivingEntity.class)
public abstract class CrammingMixin {
    @WrapOperation(method = "pushEntities", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;isPassenger()Z"))
    private boolean quickening$skipRumps(Entity entity, Operation<Boolean> original) {
        return entity instanceof Rump || original.call(entity);
    }
}
