package dev.quickening.wildlife.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.quickening.wildlife.body.LongBody;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * El jugador ve a los animales donde estaban hace unos tics. Si el servidor comprobara su paso con el sitio de
 * ahora, lo devolveria atras cada vez que roza a uno que anda.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class PlayerMoveMixin {
    @WrapOperation(
            method = "isEntityCollidingWithAnythingNew",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/LevelReader;getPreMoveCollisions(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;Lnet/minecraft/world/phys/Vec3;)Ljava/lang/Iterable;"))
    private Iterable<VoxelShape> quickening$skipBodies(LevelReader level, Entity entity, AABB box, Vec3 from, Operation<Iterable<VoxelShape>> original) {
        return LongBody.withoutBodies(() -> original.call(level, entity, box, from));
    }
}
