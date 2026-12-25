package dev.quickening.wildlife.mixin;

import net.minecraft.world.entity.animal.fish.Pufferfish;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Los contadores de hincharse del pez globo, que solo ponia a cero su objetivo de Minecraft. */
@Mixin(Pufferfish.class)
public interface PufferfishAccessor {
    @Accessor("inflateCounter")
    void quickening$setInflateCounter(int value);

    @Accessor("deflateTimer")
    void quickening$setDeflateTimer(int value);
}
