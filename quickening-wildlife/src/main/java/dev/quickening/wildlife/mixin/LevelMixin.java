package dev.quickening.wildlife.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.quickening.wildlife.body.PartGrid;
import java.util.Collection;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.entity.PartEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Al buscar entidades, NeoForge hace a todas las partes del mundo la pregunta de la busqueda antes de mirar si
 * estan cerca. Con muchas vacas juntas salia caro: aqui solo pasan las que tocan la caja.
 */
@Mixin(Level.class)
public abstract class LevelMixin {
    @Unique
    private final PartGrid quickening$grid = new PartGrid();

    @ModifyExpressionValue(
            method = "getEntities(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;dragonParts()Ljava/util/Collection;"))
    private Collection<? extends PartEntity<?>> quickening$near(Collection<? extends PartEntity<?>> parts, @Local(argsOnly = true) AABB box) {
        return quickening$grid.near(parts, box, ((Level) (Object) this).getGameTime());
    }
}
