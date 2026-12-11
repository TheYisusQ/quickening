package dev.quickening.wildlife.client.anim;

import com.geckolib.cache.model.GeoBone;
import com.geckolib.renderer.base.PerBoneRender;
import com.geckolib.renderer.base.RenderPassInfo;
import com.geckolib.renderer.layer.GeoRenderLayer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.quickening.wildlife.anim.AnimalTextureEdit;
import java.util.function.BiConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MushroomCowRenderer;
import net.minecraft.client.renderer.entity.state.MushroomCowRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.animal.cow.MushroomCow;

/**
 * Champinaca animada: el mismo modelo, clips y perfil que la vaca ({@code cow} y {@code cow_baby}),
 * con su textura y sus setas. Ver {@link CreatureGeoRenderer}.
 *
 * <p>Las setas son el modelo del bloque, como en Minecraft y en los mismos sitios, pero pegadas a los
 * huesos: las dos del lomo siguen al cuerpo (respiracion, terreno, tumbarse) y la de la cabeza a la
 * cabeza. Las crias no llevan setas (como en Minecraft).
 */
public final class MooshroomGeoRenderer extends CreatureGeoRenderer<MushroomCow, MushroomCowRenderState> {
    private final BlockModelResolver blocks;

    public MooshroomGeoRenderer(EntityRendererProvider.Context context) {
        this(context, false);
    }

    private MooshroomGeoRenderer(EntityRendererProvider.Context context, boolean baby) {
        super(context, "cow", baby, baby ? null : new MushroomCowRenderer(context));
        this.blocks = context.getBlockModelResolver();
        if (!baby) withRenderLayer(new Mushrooms(this));
    }

    @Override
    protected CreatureGeoRenderer<MushroomCow, MushroomCowRenderState> createBaby(EntityRendererProvider.Context context) {
        return new MooshroomGeoRenderer(context, true);
    }

    @Override
    protected MushroomCowRenderState newState() {
        return new MushroomCowRenderState();
    }

    @Override
    protected void extractSpecies(MushroomCow cow, MushroomCowRenderState state, float partialTick) {
        state.variant = cow.getVariant();
        if (!isBaby) blocks.update(state.mushroomModel, state.variant.getBlockState(), MushroomCowRenderer.BLOCK_DISPLAY_CONTEXT);
    }

    @Override
    protected Identifier texture(MushroomCowRenderState state) {
        boolean red = state.variant != MushroomCow.Variant.BROWN;
        Identifier source = Identifier.withDefaultNamespace("textures/entity/cow/mooshroom_" + (red ? "red" : "brown")
                + (isBaby ? "_baby" : "") + ".png");
        return CreatureTextures.INSTANCE.get(source, isBaby ? AnimalTextureEdit.Kind.COW_BABY : AnimalTextureEdit.Kind.MOOSHROOM);
    }

    /** Las setas, en los huesos {@code body} y {@code head}. */
    private static final class Mushrooms extends GeoRenderLayer<CreatureAnimatable, MushroomCow, MushroomCowRenderState> {
        Mushrooms(MooshroomGeoRenderer renderer) {
            super(renderer);
        }

        @Override
        public void addPerBoneRender(RenderPassInfo<MushroomCowRenderState> info,
                                     BiConsumer<GeoBone, PerBoneRender<MushroomCowRenderState>> consumer) {
            MushroomCowRenderState state = info.renderState();
            if (!info.willRender() || state.isBaby || state.mushroomModel.isEmpty()) return;
            boolean outlineOnly = state.appearsGlowing() && state.isInvisible;
            if (state.isInvisible && !outlineOnly) return;
            var bones = info.model().boneLookup().get();
            GeoBone body = bones.get("body"), head = bones.get("head");
            if (body != null) consumer.accept(body, (pass, bone, tasks) -> {
                PoseStack pose = toVanilla(pass, bone);
                pose.pushPose();
                pose.translate(0.2f, -0.35f, 0.5f);
                pose.rotateDegrees(Axis.YP, -48f);
                submit(pass, pose, tasks, outlineOnly);
                pose.popPose();
                pose.pushPose();
                pose.translate(0.2f, -0.35f, 0.5f);
                pose.rotateDegrees(Axis.YP, 42f);
                pose.translate(0.1f, 0f, -0.6f);
                pose.rotateDegrees(Axis.YP, -48f);
                submit(pass, pose, tasks, outlineOnly);
                pose.popPose();
                pose.popPose();
            });
            if (head != null) consumer.accept(head, (pass, bone, tasks) -> {
                PoseStack pose = toVanilla(pass, bone);
                // Pivote de la cabeza de CowModel (0, 4, -8)
                pose.translate(0f, 4f / 16f, -8f / 16f);
                pose.translate(0f, -0.7f, -0.2f);
                pose.rotateDegrees(Axis.YP, -78f);
                submit(pass, pose, tasks, outlineOnly);
                pose.popPose();
            });
        }

        /**
         * Lleva la pose del hueso (en su pivote) al espacio del modelo de Minecraft: GeckoLib dibuja la
         * geometria ya volteada en X e Y; Minecraft voltea la pose (scale -1, -1, 1) y baja 1.501.
         * Vale para cualquier animal animado con huesos en los sitios de Minecraft.
         * Deja un push que hay que cerrar.
         */
        private static PoseStack toVanilla(RenderPassInfo<MushroomCowRenderState> pass, GeoBone bone) {
            PoseStack pose = pass.poseStack();
            pose.pushPose();
            // Sin el giro de reposo del hueso (el cuerpo esta girado 90 en el modelo): solo lo animado
            if (bone.baseRotX() != 0f) pose.rotateDegrees(Axis.XP, (float) Math.toDegrees(-bone.baseRotX()));
            if (bone.baseRotY() != 0f) pose.rotateDegrees(Axis.YP, (float) Math.toDegrees(-bone.baseRotY()));
            if (bone.baseRotZ() != 0f) pose.rotateDegrees(Axis.ZP, (float) Math.toDegrees(-bone.baseRotZ()));
            bone.translateAwayFromPivotPoint(pose);
            pose.scale(-1f, -1f, 1f);
            pose.translate(0f, -1.501f, 0f);
            return pose;
        }

        private static void submit(RenderPassInfo<MushroomCowRenderState> pass, PoseStack pose, SubmitNodeCollector tasks,
                                   boolean outlineOnly) {
            MushroomCowRenderState state = pass.renderState();
            pose.pushPose();
            pose.scale(-1f, -1f, 1f);
            pose.translate(-0.5f, -0.5f, -0.5f);
            int overlay = LivingEntityRenderer.getOverlayCoords(state, 0f);
            if (outlineOnly) state.mushroomModel.submitOnlyOutline(pose, tasks, pass.packedLight(), overlay, state.outlineColor);
            else state.mushroomModel.submit(pose, tasks, pass.packedLight(), overlay, state.outlineColor);
            pose.popPose();
        }
    }
}
