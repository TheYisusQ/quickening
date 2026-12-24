package dev.quickening.wildlife.client.anim;

import dev.quickening.wildlife.cattle.CowShape;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MushroomCowRenderer;
import net.minecraft.client.renderer.entity.state.MushroomCowRenderState;
import net.minecraft.world.entity.animal.cow.MushroomCow;

/**
 * Champinaca: una vaca del color de su seta. Las setas son parte de su forma ({@link CowShape}), asi que
 * siguen al cuerpo y a la cabeza, son distintas en cada animal y crecen con la cria.
 */
public final class MooshroomGeoRenderer extends CattleGeoRenderer<MushroomCow, MushroomCowRenderState> {
    public MooshroomGeoRenderer(EntityRendererProvider.Context context) {
        super(context, new MushroomCowRenderer(context));
    }

    @Override
    protected MushroomCowRenderState newState() {
        return new MushroomCowRenderState();
    }

    @Override
    protected void extractSpecies(MushroomCow cow, MushroomCowRenderState state, float partialTick) {
        state.variant = cow.getVariant();
    }

    @Override
    protected CowShape.Kind kind(MushroomCow cow) {
        return cow.getVariant() == MushroomCow.Variant.BROWN ? CowShape.Kind.BROWN_MOOSHROOM : CowShape.Kind.RED_MOOSHROOM;
    }
}
