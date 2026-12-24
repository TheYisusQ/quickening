package dev.quickening.wildlife.mixin;

import dev.quickening.wildlife.body.LongBody;
import net.minecraft.client.renderer.debug.EntityHitboxDebugRenderer;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** F3+B ensena tambien la caja de la grupa. */
@Mixin(EntityHitboxDebugRenderer.class)
public abstract class HitboxMixin {
    @Inject(method = "showHitboxes", at = @At("TAIL"))
    private void quickening$rump(Entity entity, float partialTicks, boolean isServerEntity, CallbackInfo info) {
        LongBody body = entity instanceof LivingEntity living ? LongBody.of(living) : null;
        if (body == null) return;
        var offset = body.rump.getPosition(partialTicks).subtract(body.rump.position());
        Gizmos.cuboid(body.rump.getBoundingBox().move(offset), GizmoStyle.stroke(0xFF40FF00));
    }
}
