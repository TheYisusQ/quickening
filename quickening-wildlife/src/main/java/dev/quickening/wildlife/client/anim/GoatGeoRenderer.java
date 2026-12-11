package dev.quickening.wildlife.client.anim;

import com.geckolib.animation.state.BoneSnapshot;
import com.geckolib.cache.model.BakedGeoModel;
import com.geckolib.renderer.base.BoneSnapshots;
import dev.quickening.wildlife.anim.AnimalTextureEdit;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.GoatRenderer;
import net.minecraft.client.renderer.entity.state.GoatRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.animal.goat.Goat;

/**
 * Cabra animada (modelos {@code goat} y {@code goat_baby}). Ver {@link CreatureGeoRenderer}.
 *
 * <p>Como en Minecraft: los cuernos que ha perdido no se dibujan y, al preparar la embestida, baja
 * la cabeza (el angulo de Minecraft, encima de lo demas).
 */
public final class GoatGeoRenderer extends CreatureGeoRenderer<Goat, GoatRenderState> {
    private static final Identifier SKIN = Identifier.withDefaultNamespace("textures/entity/goat/goat.png");
    private static final Identifier SKIN_BABY = Identifier.withDefaultNamespace("textures/entity/goat/goat_baby.png");

    public GoatGeoRenderer(EntityRendererProvider.Context context) {
        this(context, false);
    }

    private GoatGeoRenderer(EntityRendererProvider.Context context, boolean baby) {
        super(context, "goat", baby, baby ? null : new GoatRenderer(context));
    }

    @Override
    protected CreatureGeoRenderer<Goat, GoatRenderState> createBaby(EntityRendererProvider.Context context) {
        return new GoatGeoRenderer(context, true);
    }

    @Override
    protected GoatRenderState newState() {
        return new GoatRenderState();
    }

    @Override
    protected void extractSpecies(Goat goat, GoatRenderState state, float partialTick) {
        state.hasLeftHorn = goat.hasLeftHorn();
        state.hasRightHorn = goat.hasRightHorn();
        state.rammingXHeadRot = goat.getRammingXHeadRot();
    }

    @Override
    protected Identifier texture(GoatRenderState state) {
        return CreatureTextures.INSTANCE.get(isBaby ? SKIN_BABY : SKIN, isBaby ? AnimalTextureEdit.Kind.GOAT_BABY : AnimalTextureEdit.Kind.GOAT);
    }

    @Override
    protected void speciesBones(GoatRenderState state, BakedGeoModel model, BoneSnapshots snapshots, CreatureAnimState st) {
        BoneSnapshot left = snap(model, snapshots, "left_horn"), right = snap(model, snapshots, "right_horn");
        if (left != null && !state.hasLeftHorn) left.skipRender(true);
        if (right != null && !state.hasRightHorn) right.skipRender(true);
        if (state.rammingXHeadRot != 0f) {
            // En Minecraft fija el giro de la cabeza (positivo: el hocico abajo); aqui se suma
            BoneSnapshot head = snap(model, snapshots, anim.profile().head);
            if (head != null) head.setRotX(head.getRotX() - state.rammingXHeadRot);
        }
    }
}
