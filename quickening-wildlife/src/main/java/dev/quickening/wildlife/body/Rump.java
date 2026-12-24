package dev.quickening.wildlife.body;

import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import org.jspecify.annotations.Nullable;

/** La caja de la grupa: recibe golpes y clics por el animal, empuja y no deja construir dentro. */
public final class Rump extends PartEntity<Mob> {
    private EntityDimensions size = EntityDimensions.scalable(0.9f, 1.4f);

    public Rump(Mob parent) {
        super(parent);
        blocksBuilding = true;
        refreshDimensions();
    }

    void place(double x, double y, double z, float width, float height) {
        if (Math.abs(size.width() - width) > 0.01f || Math.abs(size.height() - height) > 0.01f) {
            size = EntityDimensions.scalable(width, height);
            refreshDimensions();
        }
        boolean first = position().equals(Vec3.ZERO);
        xo = xOld = first ? x : getX();
        yo = yOld = first ? y : getY();
        zo = zOld = first ? z : getZ();
        setPos(x, y, z);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder entityData) {}

    @Override
    protected void readAdditionalSaveData(ValueInput input) {}

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {}

    @Override
    public boolean isPickable() {
        return getParent().isPickable();
    }

    @Override
    public boolean isPushable() {
        return getParent().isPushable();
    }

    /** Empuja, pero no se deja empujar: la lleva el cuerpo. */
    @Override
    public void push(double x, double y, double z) {}

    /** Firme para los jugadores. */
    @Override
    public boolean canBeCollidedWith(@Nullable Entity other) {
        return LongBody.solidFor(getParent(), other);
    }

    /** Asi no cuenta como otro animal mas para el limite de animales apretados. */
    @Override
    public boolean isPassenger() {
        return true;
    }

    @Override
    public @Nullable ItemStack getPickResult() {
        return getParent().getPickResult();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return !isInvulnerableToBase(source) && getParent().hurtServer(level, source, damage);
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        return player.interactOn(getParent(), hand, location);
    }

    @Override
    public boolean is(Entity other) {
        return this == other || getParent() == other;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return size;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }
}
