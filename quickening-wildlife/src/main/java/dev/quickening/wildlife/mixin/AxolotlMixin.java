package dev.quickening.wildlife.mixin;

import com.llamalad7.mixinextras.injector.WrapWithCondition;
import dev.quickening.api.world.VanillaSwitches;
import dev.quickening.wildlife.behavior.WildlifeSwitches;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Hacerse el muerto (ajolote): Minecraft lo pone con un golpe y lo quita su cerebro, que con Quickening
 * no corre, asi que se quedaba muerto para siempre; y en cada tick pisaba el de Wildlife.
 */
@Mixin(Axolotl.class)
public abstract class AxolotlMixin {
    @WrapWithCondition(method = "hurtServer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/ai/Brain;setMemory(Lnet/minecraft/world/entity/ai/memory/MemoryModuleType;Ljava/lang/Object;)V"))
    private boolean quickening$playDeadOnHit(Brain<?> brain, MemoryModuleType<?> type, Object value) {
        return VanillaSwitches.allows((Axolotl) (Object) this, WildlifeSwitches.AXOLOTL_PLAY_DEAD);
    }

    @WrapWithCondition(method = "customServerAiStep", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/animal/axolotl/Axolotl;setPlayingDead(Z)V"))
    private boolean quickening$playDeadFromBrain(Axolotl axolotl, boolean dead) {
        return VanillaSwitches.allows(axolotl, WildlifeSwitches.AXOLOTL_PLAY_DEAD);
    }
}
