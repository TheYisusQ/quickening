package dev.quickening.wildlife.client.anim;

import dev.quickening.wildlife.anim.AnimalTextureEdit;
import net.minecraft.client.renderer.entity.CowRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.CowRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.animal.cow.Cow;

/** Vaca animada (modelos {@code cow} y {@code cow_baby}). Ver {@link CreatureGeoRenderer}. */
public final class CowGeoRenderer extends CreatureGeoRenderer<Cow, CowRenderState> {
    public CowGeoRenderer(EntityRendererProvider.Context context) {
        this(context, false);
    }

    private CowGeoRenderer(EntityRendererProvider.Context context, boolean baby) {
        super(context, "cow", baby, baby ? null : new CowRenderer(context));
    }

    @Override
    protected CreatureGeoRenderer<Cow, CowRenderState> createBaby(EntityRendererProvider.Context context) {
        return new CowGeoRenderer(context, true);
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
    protected Identifier texture(CowRenderState state) {
        if (state.variant == null) return null;
        Identifier source = isBaby ? state.variant.babyTexture().texturePath() : state.variant.modelAndTexture().asset().texturePath();
        return CreatureTextures.INSTANCE.get(source, isBaby ? AnimalTextureEdit.Kind.COW_BABY : AnimalTextureEdit.Kind.COW);
    }
}
