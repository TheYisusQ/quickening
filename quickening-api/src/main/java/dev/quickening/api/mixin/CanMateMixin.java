package dev.quickening.api.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.quickening.api.world.Individuals;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.animal.equine.Donkey;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.entity.animal.equine.Llama;
import net.minecraft.world.entity.animal.wolf.Wolf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Dos animales del mismo sexo no crian. Estan todos los que deciden por su cuenta sin llamar a Animal. */
@Mixin({Animal.class, Camel.class, Donkey.class, Horse.class, Llama.class, Wolf.class})
public abstract class CanMateMixin {
    @ModifyReturnValue(method = "canMate", at = @At("RETURN"))
    private boolean quickening$oppositeSex(boolean original, Animal partner) {
        return original && Individuals.canPair((Animal) (Object) this, partner);
    }
}
