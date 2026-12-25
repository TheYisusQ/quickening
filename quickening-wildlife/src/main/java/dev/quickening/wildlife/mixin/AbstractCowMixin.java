package dev.quickening.wildlife.mixin;

import dev.quickening.wildlife.body.LongBody;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.world.entity.Entity;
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
        // Los numeros los reparte un contador que tambien usan los hilos que generan el mundo: pueden no salir seguidos
        for (int i = 0; i < 16 && !level.isClientSide() && quickening$body.rump.getId() != getId() + 1; i++) {
            setId(quickening$body.rump.getId());
            quickening$body.rump.setId(level.getNextEntityId());
        }
    }

    @Override
    public LongBody quickening$longBody() {
        return quickening$body;
    }

    @Override
    public boolean canBeCollidedWith(Entity other) {
        return LongBody.solidFor(this, this, other) || super.canBeCollidedWith(other);
    }

    @Override
    public boolean canCollideWith(Entity other) {
        return LongBody.blocks(this, other) || super.canCollideWith(other);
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
