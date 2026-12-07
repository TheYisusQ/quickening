package dev.ecotone.wildlife.client.anim;

import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.state.BoneSnapshot;
import com.geckolib.cache.model.BakedGeoModel;
import com.geckolib.cache.model.GeoBone;
import com.geckolib.constant.DataTickets;
import com.geckolib.renderer.GeoReplacedEntityRenderer;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.RenderPassInfo;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.ecotone.wildlife.anim.AnimSync;
import dev.ecotone.wildlife.anim.AnimTracker;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.CowRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.CowRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.animal.cow.Cow;

/**
 * Renderizador GeckoLib de la vaca adulta, en lugar del de Minecraft. Las crias (que en 26.3 tienen
 * otro modelo y otra textura) siguen con el renderizador de Minecraft.
 *
 * <p>Orden por fotograma: el estado del animal ({@link CreatureAnimState}) elige los clips; GeckoLib
 * los aplica; despues, en {@link #adjustModelBonesForRender} y {@link #adjustRenderPose}, se suman
 * los modificadores procedurales.
 */
public final class CowGeoRenderer extends GeoReplacedEntityRenderer<CowAnimatable, Cow, CowRenderState> {
    private final CowRenderer vanilla;
    /** x, z de cada pata (pixeles del modelo), en el orden de {@link AnimProfile#legs}. */
    private float[] feet;
    private BakedGeoModel feetModel;

    public CowGeoRenderer(EntityRendererProvider.Context context) {
        super(context, new CowGeoModel(), CowAnimatable.INSTANCE);
        this.vanilla = new CowRenderer(context);
        this.shadowRadius = 0.7f;
    }

    @Override
    public CowRenderState createRenderState(CowAnimatable animatable, Cow entity) {
        return new CowRenderState();
    }

    @Override
    public void extractRenderState(Cow entity, CowRenderState state, float partialTick) {
        if (entity.isBaby()) {
            vanilla.extractRenderState(entity, state, partialTick);
            return;
        }
        state.variant = entity.getVariant().value();
        super.extractRenderState(entity, state, partialTick);
        // El cuerpo se dibuja con su propio giro (suave, a pasos), no con el de Minecraft.
        CreatureAnimState st = state.getGeckolibData(CowAnimatable.STATE);
        if (st != null && !Float.isNaN(st.renderBody)) {
            state.bodyRot = st.renderBody;
            state.addGeckolibData(DataTickets.ENTITY_BODY_YAW, st.renderBody);
        }
    }

    @Override
    public void submit(CowRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.isBaby || !state.hasGeckolibData(com.geckolib.constant.DataTickets.ANIMATABLE_MANAGER)) vanilla.submit(state, poseStack, collector, camera);
        else super.submit(state, poseStack, collector, camera);
    }

    @Override
    public void addRenderData(CowAnimatable animatable, Cow cow, CowRenderState state, float partialTick) {
        if (cow == null) return;
        AnimProfile profile = animatable.profile();
        AnimatableManager<?> manager = state.getGeckolibData(DataTickets.ANIMATABLE_MANAGER);
        if (manager == null) return;
        CreatureAnimState st = manager.getAnimatableData(CowAnimatable.STATE);
        if (st == null) {
            st = new CreatureAnimState();
            manager.setAnimatableData(CowAnimatable.STATE, st);
        }
        AnimSync sync = cow.getExistingDataOrNull(AnimTracker.ANIM.get());
        st.update(cow, sync == null ? AnimSync.NONE : sync, state.bodyRot, state.yRot, state.xRot,
                state.distanceToCameraSq, partialTick, profile, feet(profile));
        state.addGeckolibData(CowAnimatable.STATE, st);
        if (state.variant != null) {
            Identifier source = state.variant.modelAndTexture().asset().texturePath();
            state.addGeckolibData(CowGeoModel.TEXTURE, CowTextures.INSTANCE.get(source));
        }
        if (st.triggerBase != null) manager.tryTriggerAnimation(CowAnimatable.BASE, st.triggerBase);
        if (st.triggerEars != null && st.lod != CreatureAnimState.LOD_CLIPS) manager.tryTriggerAnimation(CowAnimatable.EARS, st.triggerEars);
    }

    private float[] feet(AnimProfile profile) {
        BakedGeoModel model = getGeoModel().getBakedModel(getGeoModel().getModelResource(null));
        if (feet == null || model != feetModel) {
            float[] f = {4, -5, -4, -5, 4, 7, -4, 7};
            for (int i = 0; i < 4 && i < profile.legs.length; i++) {
                var bone = model.getBone(profile.legs[i]);
                if (bone.isPresent()) {
                    f[i * 2] = bone.get().pivotX();
                    f[i * 2 + 1] = bone.get().pivotZ();
                }
            }
            feet = f;
            feetModel = model;
        }
        return feet;
    }

    /** Cuerpo entero: cabeceo y alabeo por el terreno y la inercia, y bajada. */
    @Override
    public void adjustRenderPose(RenderPassInfo<CowRenderState> info) {
        super.adjustRenderPose(info);
        CreatureAnimState st = info.getGeckolibData(CowAnimatable.STATE);
        if (st == null || st.lod != CreatureAnimState.LOD_FULL) return;
        if (st.modelPitch == 0f && st.modelRoll == 0f && st.modelDrop == 0f) return;
        PoseStack pose = info.poseStack();
        float pivot = CowAnimatable.INSTANCE.profile().terrainPivotY / 16f;
        pose.translate(0f, st.modelDrop / 16f + pivot, 0f);
        pose.rotateDegrees(Axis.XP, st.modelPitch);
        pose.rotateDegrees(Axis.ZP, st.modelRoll);
        pose.translate(0f, -pivot, 0f);
    }

    /** Modificadores procedurales sobre la pose que dejan los clips. */
    @Override
    public void adjustModelBonesForRender(RenderPassInfo<CowRenderState> info, BoneSnapshots snapshots) {
        CreatureAnimState st = info.getGeckolibData(CowAnimatable.STATE);
        if (st == null || st.lod == CreatureAnimState.LOD_CLIPS) return;
        AnimProfile p = CowAnimatable.INSTANCE.profile();
        BakedGeoModel model = info.model();

        BoneSnapshot head = snap(model, snapshots, p.head);
        if (head != null) {
            head.setRotY(head.getRotY() + st.headYaw);
            head.setRotX(head.getRotX() + st.headPitch + st.flinch * p.flinchHead * net.minecraft.util.Mth.DEG_TO_RAD);
            head.setTranslateY(head.getTranslateY() - st.flinch * p.flinchDrop);
        }
        // Parpado: 1 pixel de alto con el pivote en su borde de arriba (el de arriba del ojo).
        // Abrir: el borde de abajo sube (lidOpen) y el de arriba sube raise. Cerrar (parpadeo, sueno):
        // el de arriba no se mueve y el de abajo baja hasta el fondo del ojo (2 pixeles).
        float raise = p.lidRaise * Math.max(0f, st.lidOpen);
        float top = 2f + raise;                         // borde de arriba, desde el fondo del ojo (2 px de alto)
        float bottom = 1f + st.lidOpen;                 // borde de abajo, desde el fondo del ojo
        bottom = Mth.lerp(st.blink, bottom, 0f);
        float height = Math.max(0.001f, top - bottom);
        for (String lid : p.eyelids) {
            BoneSnapshot s = snap(model, snapshots, lid);
            if (s == null) continue;
            s.setScaleY(s.getScaleY() * height);
            if (raise != 0f) s.setTranslateY(s.getTranslateY() + raise);
        }
        if (p.pupils.length >= 2) {
            // En el modelo las pupilas estan abajo, en la esquina de fuera del ojo; se centran en el
            // blanco y desde ahi miran. Derecha: hacia la nariz es -X; izquierda: +X.
            BoneSnapshot r = snap(model, snapshots, p.pupils[0]), l = snap(model, snapshots, p.pupils[1]);
            moveX(r, -p.pupilCenterX + st.pupilX);
            moveX(l, p.pupilCenterX + st.pupilX);
            if (st.pupilY != 0f) {
                if (r != null) r.setTranslateY(r.getTranslateY() + st.pupilY);
                if (l != null) l.setTranslateY(l.getTranslateY() + st.pupilY);
            }
        }
        if (p.ears.length >= 2) {
            BoneSnapshot r = snap(model, snapshots, p.ears[0]), l = snap(model, snapshots, p.ears[1]);
            if (r != null) { r.setRotY(r.getRotY() + st.earYaw); r.setRotZ(r.getRotZ() + st.earRight); }
            if (l != null) { l.setRotY(l.getRotY() + st.earYaw); l.setRotZ(l.getRotZ() + st.earLeft); }
        }
        if (st.lod != CreatureAnimState.LOD_FULL) return;
        BoneSnapshot body = snap(model, snapshots, p.body);
        if (body != null) {
            float b = 1f + st.breath;
            body.setScale(body.getScaleX() * b, body.getScaleY(), body.getScaleZ() * b);
            body.setTranslateY(body.getTranslateY() - st.flinch * p.flinchDrop);
        }
        for (int i = 0; i < 4 && i < p.legs.length; i++) {
            BoneSnapshot leg = snap(model, snapshots, p.legs[i]);
            if (leg == null) continue;
            // Zancada mas larga por fuera al girar en marcha
            if (st.strideScale[i] != 1f) leg.setRotX(leg.getRotX() * st.strideScale[i]);
            // Paso de giro: el pie se va de lado girando la pata desde la cadera (Z+ lo lleva a la derecha)
            if (st.footShift[i] != 0f) leg.setRotZ(leg.getRotZ() + (float) Math.atan2(st.footShift[i], p.legLength));
            float up = st.legOffset[i] + st.footLift[i];
            if (up != 0f) leg.setTranslateY(leg.getTranslateY() + up);
        }
    }

    private static BoneSnapshot snap(BakedGeoModel model, BoneSnapshots snapshots, String name) {
        if (name == null) return null;
        GeoBone bone = model.boneLookup().get().get(name);
        return bone == null ? null : snapshots.get(bone);
    }

    /** Mueve un hueso en X (pixeles, convenio interno: + es la derecha del animal). */
    private static void moveX(BoneSnapshot s, float dx) {
        // BoneSnapshot invierte X al trasladar
        if (s != null && dx != 0f) s.setTranslateX(s.getTranslateX() - dx);
    }
}
