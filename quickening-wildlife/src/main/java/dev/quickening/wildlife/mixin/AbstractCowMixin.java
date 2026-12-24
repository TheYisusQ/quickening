package dev.quickening.wildlife.mixin;

import dev.quickening.wildlife.body.LongBody;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.cow.AbstractCow;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.entity.PartEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** La caja de una vaca son sus patas de delante; el resto del cuerpo lo lleva {@link LongBody}. */
@Mixin(AbstractCow.class)
public abstract class AbstractCowMixin extends Animal implements LongBody.Owner {
    @Unique
    private LongBody quickening$body;
    @Unique
    private PartEntity<?>[] quickening$parts;

    private AbstractCowMixin(EntityType<? extends Animal> type, Level level) {
        super(type, level);
    }

    /** Aqui, para que la grupa tenga el numero de entidad siguiente al del animal. */
    @Inject(method = "<init>", at = @At("TAIL"))
    private void quickening$create(EntityType<?> type, Level level, CallbackInfo info) {
        quickening$body = new LongBody(this, 8.5, 17);
        quickening$parts = new PartEntity<?>[] {quickening$body.rump};
    }

    @Override
    public LongBody quickening$longBody() {
        return quickening$body;
    }

    @Override
    protected void tickHeadTurn(float yBodyRot) {
        super.tickHeadTurn(yBodyRot);
        this.yBodyRot = quickening$body.tick();
    }

    @Override
    public void recreateFromPacket(ClientboundAddEntityPacket packet) {
        super.recreateFromPacket(packet);
        quickening$body.rump.setId(packet.getId() + 1);
    }

    @Override
    public boolean isMultipartEntity() {
        return true;
    }

    @Override
    public PartEntity<?>[] getParts() {
        return quickening$parts;
    }
}
