package dev.quickening.wildlife.client.anim;

import dev.quickening.wildlife.cattle.CowShape;
import net.minecraft.client.renderer.entity.CowRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.CowRenderState;
import net.minecraft.world.entity.animal.cow.Cow;

/** Vaca, toro y ternero. Ver {@link CattleGeoRenderer}. */
public final class CowGeoRenderer extends CattleGeoRenderer<Cow, CowRenderState> {
    public CowGeoRenderer(EntityRendererProvider.Context context) {
        super(context, new CowRenderer(context));
    }

    @Override
    protected CowRenderState newState() {
        return new CowRenderState();
    }

    @Override
    protected void extractSpecies(Cow cow, CowRenderState state, float partialTick) {
        state.variant = cow.getVariant().value();
    }

    @Override
    protected CowShape.Kind kind(Cow cow) {
        return CowShape.Kind.COW;
    }
}
