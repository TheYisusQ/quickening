package dev.quickening.wildlife.client.anim;

import com.geckolib.cache.model.BakedGeoModel;
import com.geckolib.cache.model.GeoBone;
import com.geckolib.cache.model.ModelProperties;
import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import org.joml.Matrix4f;

import java.util.Map;

/** Geometria de una vaca. Vista desde la camara del jugador, se ahorra las caras que miran al otro lado. */
final class CowModel extends BakedGeoModel {
    /** Si esta vaca se dibuja desde la camara del jugador, y no en un menu ni para la sombra de un shader. */
    static final DataTicket<Boolean> SEEN = DataTicket.create("quickening_cow_seen", Boolean.class);
    private static Boolean shaders;

    CowModel(GeoBone[] top, ModelProperties properties) {
        super(top, Map.of(), properties);
    }

    @Override
    public <R extends GeoRenderState> void render(RenderPassInfo<R> info, VertexConsumer out, int light, int overlay, int color) {
        CowBone.cull = info.getOrDefaultGeckolibData(SEEN, false);
        super.render(info, out, light, overlay, color);
        CowBone.cull = false;
    }

    /** En el mundo, el animal se coloca respecto a la camara sin girar ni escalar nada: asi se reconoce. */
    static boolean seen(EntityRenderState state, PoseStack pose, CameraRenderState camera) {
        if (shaders == null) shaders = ModList.get().isLoaded("iris") || ModList.get().isLoaded("oculus");
        if (shaders) return false;
        Matrix4f m = pose.last().pose();
        Vec3 eye = camera.pos;
        return Math.abs(m.m00() - 1) + Math.abs(m.m11() - 1) + Math.abs(m.m22() - 1) < 1e-3
                && Math.abs(m.m30() - (state.x - eye.x)) + Math.abs(m.m31() - (state.y - eye.y)) + Math.abs(m.m32() - (state.z - eye.z)) < 0.3;
    }
}
