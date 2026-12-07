package dev.quickening.wildlife.client.anim;

import com.geckolib.cache.model.GeoBone;
import com.geckolib.cache.model.cuboid.CuboidGeoBone;
import com.geckolib.cache.model.cuboid.GeoCube;
import com.geckolib.renderer.base.PerBoneRender;
import com.geckolib.renderer.base.RenderPassInfo;
import com.geckolib.renderer.layer.GeoRenderLayer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.world.entity.Mob;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Capa extra de un animal animado (lana, subcapa de lana, montura): dibuja los cubos de algunos
 * huesos del mismo modelo con otra textura y otro color, en la pose de cada hueso (asi la capa sigue
 * a la cabeza, al cuerpo y a las patas con todo lo procedural). Los cubos son los del modelo; la
 * textura debe tener el mismo tamano que declara el modelo (64x64), como las que compone
 * {@link CreatureTextures}.
 */
public final class PartLayer<E extends Mob, S extends LivingEntityRenderState> extends GeoRenderLayer<CreatureAnimatable, E, S> {
    /** Una pasada: textura (en su tipo de render), color ARGB y si lleva el rojo de dano. */
    public record Pass(RenderType type, int color, boolean hurtOverlay) {}

    private final Predicate<String> bones;
    private final Function<S, List<Pass>> passes;

    /**
     * @param bones  que huesos dibuja (por nombre); solo sus cubos, no los de sus hijos
     * @param passes las pasadas de este animal (lista vacia: nada)
     */
    public PartLayer(CreatureGeoRenderer<E, S> renderer, Predicate<String> bones, Function<S, List<Pass>> passes) {
        super(renderer);
        this.bones = bones;
        this.passes = passes;
    }

    @Override
    public void addPerBoneRender(RenderPassInfo<S> info, BiConsumer<GeoBone, PerBoneRender<S>> consumer) {
        if (!info.willRender() || info.renderState().isInvisible) return;
        List<Pass> list = passes.apply(info.renderState());
        if (list.isEmpty()) return;
        List<GeoBone> targets = new ArrayList<>();
        for (GeoBone bone : info.model().boneLookup().get().values()) {
            if (bone instanceof CuboidGeoBone && bones.test(bone.name())) targets.add(bone);
        }
        for (GeoBone bone : targets) consumer.accept(bone, (pass, b, tasks) -> render(pass, (CuboidGeoBone) b, tasks, list));
    }

    private void render(RenderPassInfo<S> info, CuboidGeoBone bone, SubmitNodeCollector tasks, List<Pass> list) {
        int light = info.packedLight();
        for (Pass p : list) {
            int overlay = p.hurtOverlay() ? info.packedOverlay() : net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY;
            // Despues del cuerpo (orden 1): la subcapa y la lana de la cria tienen la misma geometria
            tasks.order(1).submitCustomGeometry(info.poseStack(), p.type(), (pose, buffer) -> {
                PoseStack poseStack = info.poseStack();
                poseStack.pushPose();
                poseStack.last().set(pose);
                bone.translateAwayFromPivotPoint(poseStack);
                for (GeoCube cube : bone.cubes) {
                    poseStack.pushPose();
                    cube.render(poseStack, buffer, light, overlay, p.color());
                    poseStack.popPose();
                }
                poseStack.popPose();
            });
        }
    }

    /** Huesos de una capa extra: los que empiezan por {@code prefix}. */
    public static Predicate<String> prefixed(String prefix) {
        return name -> name.startsWith(prefix);
    }
}
