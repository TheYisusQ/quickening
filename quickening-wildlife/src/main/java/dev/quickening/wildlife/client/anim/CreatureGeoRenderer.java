package dev.quickening.wildlife.client.anim;

import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.state.BoneSnapshot;
import com.geckolib.animation.state.ControllerState;
import com.geckolib.cache.model.BakedGeoModel;
import com.geckolib.cache.model.GeoBone;
import com.geckolib.constant.DataTickets;
import com.geckolib.renderer.GeoReplacedEntityRenderer;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.RenderPassInfo;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.quickening.wildlife.anim.AnimSync;
import dev.quickening.wildlife.anim.AnimTracker;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;

import java.util.ArrayList;
import java.util.List;

/**
 * Renderizador GeckoLib de un animal animado (vaca, oveja, cerdo), en lugar del de Minecraft. La
 * adulta y la cria (que en 26.3 tienen otro modelo y otra textura) tienen cada una su modelo, sus
 * clips y su perfil: el renderizador que se registra es el de la adulta y pasa las crias a uno propio
 * ({@link #baby}). Las subclases dicen de donde sale la textura, la geometria de cada variante y las
 * capas extra (lana, montura).
 *
 * <p>Orden por fotograma: el estado del animal ({@link CreatureAnimState}) elige los clips; GeckoLib
 * los aplica; despues, en {@link #adjustModelBonesForRender} y {@link #adjustRenderPose}, se suman
 * los modificadores procedurales.
 *
 * <p>Los huesos de las capas extra ({@link #LAYER_PREFIXES}) no se dibujan en la pasada normal: los
 * dibuja aparte su capa ({@link PartLayer}) con su textura, en la pose del hueso.
 */
public abstract class CreatureGeoRenderer<E extends Mob, S extends LivingEntityRenderState>
        extends GeoReplacedEntityRenderer<CreatureAnimatable, E, S> {
    /** Prefijos de los huesos de capas extra (hijos del hueso al que siguen). */
    public static final String[] LAYER_PREFIXES = {"wool_", "saddle_", "armor_", "decor_"};

    protected final CreatureAnimatable anim;
    protected final boolean isBaby;
    private final EntityRenderer<? super E, S> vanilla;
    /** Renderizador de las crias (null en el propio de las crias). */
    private final CreatureGeoRenderer<E, S> baby;
    /** x, z de cada pata (pixeles del modelo), en el orden de {@link AnimProfile#legs}. */
    private float[] feet;
    private BakedGeoModel feetModel;
    private BakedGeoModel layerModel;
    private List<GeoBone> layerBones = List.of();

    /**
     * @param name    modelo de la adulta ({@code cow}); el de la cria es {@code <name>_baby}
     * @param vanilla renderizador de Minecraft, para cuando GeckoLib no tiene al animal (null en la cria)
     */
    protected CreatureGeoRenderer(EntityRendererProvider.Context context, String name, boolean isBaby,
                                  EntityRenderer<? super E, S> vanilla) {
        this(context, name, isBaby, vanilla, new CreatureGeoModel(isBaby ? name + "_baby" : name));
    }

    /** Con otro origen de la geometria ({@code model}). */
    protected CreatureGeoRenderer(EntityRendererProvider.Context context, String name, boolean isBaby,
                                  EntityRenderer<? super E, S> vanilla, CreatureGeoModel model) {
        super(context, model, CreatureAnimatable.of(isBaby ? name + "_baby" : name));
        this.anim = CreatureAnimatable.of(isBaby ? name + "_baby" : name);
        this.isBaby = isBaby;
        this.vanilla = vanilla;
        this.baby = isBaby ? null : createBaby(context);
        this.shadowRadius = isBaby ? 0.35f : 0.7f;
    }

    /** El renderizador de las crias de esta especie, o null si las dibuja este mismo. */
    protected abstract CreatureGeoRenderer<E, S> createBaby(EntityRendererProvider.Context context);

    protected abstract S newState();

    /** Rellena lo propio de la especie (variante, color de la lana, montura...). */
    protected abstract void extractSpecies(E entity, S state, float partialTick);

    /** Textura editada del cuerpo para este animal (null: sin textura todavia). */
    protected abstract Identifier texture(S state);

    /**
     * Antes de cada fotograma: lo que la especie fija desde la entidad de Minecraft (sentarse,
     * comer, encabritarse...) en {@code st.forceLie}, {@code st.forceRole} y {@code st.forceRate}.
     */
    protected void beforeUpdate(E entity, CreatureAnimState st) {}

    /** Ultimo retoque de los huesos (cuernos que faltan, embestida...); se llama en todos los LOD. */
    protected void speciesBones(S state, BakedGeoModel model, BoneSnapshots snapshots, CreatureAnimState st) {}

    /** El perfil de este animal en este fotograma. */
    protected AnimProfile profile(E entity, AnimSync sync, CreatureAnimState st) {
        return anim.profile();
    }

    /**
     * Medidas de las patas para apoyar los cascos con exactitud, en el orden de {@link AnimProfile#legs}, o
     * null: pivote de la pata, pivote del tramo de abajo y bordes de la suela (x0, x1, y, z0, z1).
     */
    protected float[][] hooves(CreatureAnimState st) {
        return null;
    }

    /** Otra geometria con los mismos huesos para esta variante, o null para la de siempre. */
    protected Identifier modelFor(S state) {
        return null;
    }

    @Override
    public S createRenderState(CreatureAnimatable animatable, E entity) {
        return newState();
    }

    @Override
    public void extractRenderState(E entity, S state, float partialTick) {
        if (baby != null && entity.isBaby()) {
            baby.extractRenderState(entity, state, partialTick);
            return;
        }
        extractSpecies(entity, state, partialTick);
        super.extractRenderState(entity, state, partialTick);
        // El cuerpo se dibuja con su propio giro (suave, a pasos), no con el de Minecraft.
        CreatureAnimState st = state.getGeckolibData(CreatureAnimatable.STATE);
        if (st != null && !Float.isNaN(st.renderBody)) {
            state.bodyRot = st.renderBody;
            state.addGeckolibData(DataTickets.ENTITY_BODY_YAW, st.renderBody);
        }
    }

    @Override
    public void submit(S state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (baby != null && state.isBaby) baby.submit(state, poseStack, collector, camera);
        else if (vanilla != null && !state.hasGeckolibData(DataTickets.ANIMATABLE_MANAGER)) vanilla.submit(state, poseStack, collector, camera);
        else super.submit(state, poseStack, collector, camera);
    }

    @Override
    public void addRenderData(CreatureAnimatable animatable, E entity, S state, float partialTick) {
        if (entity == null) return;
        AnimatableManager<?> manager = state.getGeckolibData(DataTickets.ANIMATABLE_MANAGER);
        if (manager == null) return;
        CreatureAnimState st = manager.getAnimatableData(CreatureAnimatable.STATE);
        if (st == null) {
            st = new CreatureAnimState();
            manager.setAnimatableData(CreatureAnimatable.STATE, st);
        }
        AnimSync sync = entity.getExistingDataOrNull(AnimTracker.ANIM.get());
        if (sync == null) sync = AnimSync.NONE;
        AnimProfile profile = profile(entity, sync, st);
        st.profile = profile;
        try {
            st.forceLie = false;
            st.forceRole = null;
            st.forceRate = 1f;
            st.rear = 0f;
            beforeUpdate(entity, st);
            int vocal = Vocal.take(entity);
            if (vocal != 0) st.vocal(vocal);
            float[][] hooves = hooves(st);
            if (hooves != null && !st.planted) {
                st.planted = true;
                for (int i = 0; i < 4; i++) {
                    st.hoofAt[i * 2] = hooves[i][0];
                    st.hoofAt[i * 2 + 1] = hooves[i][2];
                }
            }
            st.update(entity, sync, state.bodyRot, state.yRot, state.xRot,
                    state.distanceToCameraSq, partialTick, profile, feet(profile, st));
        } catch (RuntimeException e) {
            // Un fallo de la capa procedural no puede parar los clips: se queda sin ella.
            st.fail(e);
        }
        state.addGeckolibData(CreatureAnimatable.STATE, st);
        Identifier model = modelFor(state);
        if (model != null) state.addGeckolibData(CreatureGeoModel.MODEL, model);
        Identifier texture = texture(state);
        if (texture != null) state.addGeckolibData(CreatureGeoModel.TEXTURE, texture);
        if (st.triggerBase != null) manager.tryTriggerAnimation(CreatureAnimatable.BASE, profile.trigger(st.triggerBase));
    }

    /** x, z de cada pata (pixeles del modelo), en el orden de {@link AnimProfile#legs}. */
    protected float[] feet(AnimProfile profile, CreatureAnimState st) {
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

    /** Huesos de capas extra del modelo (se calculan una vez por modelo). */
    List<GeoBone> layerBones(BakedGeoModel model) {
        if (model != layerModel) {
            List<GeoBone> out = new ArrayList<>();
            for (GeoBone bone : model.boneLookup().get().values()) {
                for (String prefix : LAYER_PREFIXES) {
                    if (bone.name().startsWith(prefix)) out.add(bone);
                }
            }
            layerBones = out;
            layerModel = model;
        }
        return layerBones;
    }

    /** Cuerpo entero: cabeceo y alabeo por el terreno y la inercia, y bajada. */
    @Override
    public void adjustRenderPose(RenderPassInfo<S> info) {
        super.adjustRenderPose(info);
        CreatureAnimState st = info.getGeckolibData(CreatureAnimatable.STATE);
        lean(info, st);
        if (st != null && st.shift != 0f) info.poseStack().translate(0f, 0f, st.shift / 16f);
    }

    private void lean(RenderPassInfo<S> info, CreatureAnimState st) {
        AnimProfile p = st == null || st.profile == null ? anim.profile() : st.profile;
        float scale = p.modelScale;
        if (scale != 1f) info.poseStack().scale(scale, scale, scale);
        if (st != null && st.rear > 0f && p.rearAngle != 0f && feet != null) {
            // Encabritarse: gira todo sobre la linea de las patas de atras
            PoseStack pose = info.poseStack();
            float z = (feet[5] + feet[7]) / 2f / 16f;
            pose.translate(0f, 0f, z);
            pose.rotateDegrees(Axis.XP, p.rearAngle * st.rear);
            pose.translate(0f, 0f, -z);
        }
        if (st == null || st.lod != CreatureAnimState.LOD_FULL) return;
        if (st.modelPitch == 0f && st.modelRoll == 0f && st.modelDrop == 0f) return;
        PoseStack pose = info.poseStack();
        float pivot = p.terrainPivotY / 16f;
        pose.translate(0f, st.modelDrop / 16f + pivot, 0f);
        pose.rotateDegrees(Axis.XP, st.modelPitch);
        pose.rotateDegrees(Axis.ZP, st.modelRoll);
        pose.translate(0f, -pivot, 0f);
    }

    /** Las cuentas de GeckoLib, mas deprisa. */
    @Override
    public void applyAnimationControllers(RenderPassInfo<S> info, BoneSnapshots snapshots) {
        ControllerState[] states = info.getGeckolibData(DataTickets.ANIMATION_CONTROLLER_STATES);
        if (states == null) return;
        try {
            ClipSampler.apply(states, info.model(), snapshots);
        } catch (RuntimeException e) {
            CreatureAnimState st = info.getGeckolibData(CreatureAnimatable.STATE);
            if (st != null) st.fail(e);
        }
    }

    /** Modificadores procedurales sobre la pose que dejan los clips. */
    @Override
    public void adjustModelBonesForRender(RenderPassInfo<S> info, BoneSnapshots snapshots) {
        // Las capas extra se dibujan aparte (PartLayer)
        for (GeoBone bone : layerBones(info.model())) {
            BoneSnapshot s = snapshots.get(bone);
            if (s != null) s.skipRender(true);
        }
        CreatureAnimState st = info.getGeckolibData(CreatureAnimatable.STATE);
        if (st == null) return;
        try {
            if (st.lod != CreatureAnimState.LOD_CLIPS) applyProcedural(info, snapshots, st);
            speciesBones(info.renderState(), info.model(), snapshots, st);
        } catch (RuntimeException e) {
            st.fail(e);
        }
    }

    private void applyProcedural(RenderPassInfo<S> info, BoneSnapshots snapshots, CreatureAnimState st) {
        AnimProfile p = st.profile;
        BakedGeoModel model = info.model();

        BoneSnapshot head = snap(model, snapshots, p.head), neck = snap(model, snapshots, p.neck);
        // El cuello, si lo hay, hace una parte del giro y es el que baja con el cuerpo
        float share = neck == null ? 0f : st.neckShare;
        if (neck != null) {
            neck.setRotY(neck.getRotY() + st.headYaw * share);
            neck.setRotX(neck.getRotX() + st.headPitch * share);
            // Con el torso inclinado, la cabeza sigue casi derecha
            if (st.shift != 0f) neck.setRotX(neck.getRotX() - 0.6f * st.modelPitch * Mth.DEG_TO_RAD);
            if (st.wallYaw != 0f) neck.setRotY(neck.getRotY() + 0.6f * st.wallYaw);
            if (st.wallPull != 0f) neck.setTranslateZ(neck.getTranslateZ() + st.wallPull);
            neck.setTranslateY(neck.getTranslateY() - st.flinch * p.flinchDrop);
        }
        if (head != null) {
            head.setRotY(head.getRotY() + st.headYaw * (1f - share));
            head.setRotX(head.getRotX() + st.headPitch * (1f - share) + st.noseUp + st.flinch * p.flinchHead * Mth.DEG_TO_RAD);
            if (neck != null && st.wallYaw != 0f) head.setRotY(head.getRotY() + 0.4f * st.wallYaw);
            if (neck == null) head.setTranslateY(head.getTranslateY() - st.flinch * p.flinchDrop);
        }
        // Mandibula: clip + sonido, con limites duros para que nunca atraviese la cabeza. En el convenio
        // interno X negativa baja la punta (abre); cerrada del todo es 0.
        BoneSnapshot jaw = snap(model, snapshots, "jaw");
        if (jaw != null) {
            float max = p.jawMaxOpen * Mth.DEG_TO_RAD, side = p.jawMaxSide * Mth.DEG_TO_RAD;
            jaw.setRotX(Mth.clamp(jaw.getRotX() - st.jawVocal, -max, 0f));
            jaw.setRotY(Mth.clamp(jaw.getRotY(), -side, side));
            jaw.setRotZ(Mth.clamp(jaw.getRotZ(), -side, side));
        }
        // Parpado: 1 pixel de alto con el pivote en su borde de arriba (el de arriba del ojo), que se
        // estira hasta cubrir lo que toque. Medidas desde el fondo del ojo (eyeHeight pixeles de alto):
        // en reposo tapa lidRest pixeles; abrir (lidOpen) sube el borde de abajo y el de arriba sube
        // raise; cerrar (parpadeo, sueno) baja el de abajo hasta el fondo del ojo.
        float raise = p.lidRaise * Math.max(0f, st.lidOpen);
        float top = p.eyeHeight + raise;
        float bottom = p.eyeHeight - p.lidRest + st.lidOpen;
        bottom = Mth.lerp(st.blink, bottom, 0f);
        float height = Math.max(0.001f, top - bottom);
        for (String lid : p.eyelids) {
            BoneSnapshot s = snap(model, snapshots, lid);
            if (s == null) continue;
            s.setScaleY(s.getScaleY() * height);
            if (raise != 0f) s.setTranslateY(s.getTranslateY() + raise);
        }
        if (p.pupils.length >= 2) {
            // En el modelo las pupilas estan en la columna de fuera del ojo; se centran en el blanco
            // y desde ahi miran. Derecha: hacia la nariz es -X; izquierda: +X.
            BoneSnapshot r = snap(model, snapshots, p.pupils[0]), l = snap(model, snapshots, p.pupils[1]);
            if (p.pupilSide) {
                // Ojos a los lados (caballos): la pupila esta en el borde de detras del ojo y va hacia
                // delante (-Z) a centrarse; mirar a la derecha la lleva atras en el ojo derecho y
                // adelante en el izquierdo.
                if (r != null) r.setTranslateZ(r.getTranslateZ() + Mth.clamp(-p.pupilCenterX + st.pupilX, p.pupilMin, p.pupilMax));
                if (l != null) l.setTranslateZ(l.getTranslateZ() + Mth.clamp(-p.pupilCenterX - st.pupilX, p.pupilMin, p.pupilMax));
            } else {
                moveX(r, -p.pupilCenterX + st.pupilX);
                moveX(l, p.pupilCenterX + st.pupilX);
            }
            if (st.pupilY != 0f) {
                if (r != null) r.setTranslateY(r.getTranslateY() + st.pupilY);
                if (l != null) l.setTranslateY(l.getTranslateY() + st.pupilY);
            }
        }
        if (p.ears.length >= 2) {
            BoneSnapshot r = snap(model, snapshots, p.ears[0]), l = snap(model, snapshots, p.ears[1]);
            if (r != null) { r.setRotY(r.getRotY() + st.earYaw); r.setRotZ(r.getRotZ() + st.earRight); limitEar(r, p, 1); }
            if (l != null) { l.setRotY(l.getRotY() + st.earYaw); l.setRotZ(l.getRotZ() + st.earLeft); limitEar(l, p, -1); }
            // Orejas pegadas atras (llama): despues del limite, que solo deja moverlas un poco hacia la cabeza.
            if (st.earPin != 0f) { if (r != null) r.setRotX(r.getRotX() + st.earPin); if (l != null) l.setRotX(l.getRotX() + st.earPin); }
        }
        if (st.lod != CreatureAnimState.LOD_FULL) return;
        BoneSnapshot body = snap(model, snapshots, p.body);
        if (body != null) {
            float b = 1f + st.breath;
            body.setScale(body.getScaleX() * b, body.getScaleY(), body.getScaleZ() * b);
            body.setTranslateY(body.getTranslateY() - st.flinch * p.flinchDrop);
            if (st.shiver != 0f) body.setRotZ(body.getRotZ() + st.shiver);
        }
        tail(model, snapshots, st, p);
        float maneMax = p.maneSideLimit * Mth.DEG_TO_RAD;
        for (int i = 0; i < Math.min(p.maneBones.length, st.maneSide.length); i++) {
            BoneSnapshot s = snap(model, snapshots, p.maneBones[i]);
            if (s != null) s.setRotY(Mth.clamp(s.getRotY() + st.maneSide[i], -maneMax, maneMax));
        }
        float[][] hooves = hooves(st);
        for (int i = 0; i < 4 && i < p.legs.length; i++) {
            BoneSnapshot leg = snap(model, snapshots, p.legs[i]);
            if (leg == null) continue;
            // Zancada mas larga por fuera al girar en marcha (y, en las crias, irregular)
            // Recular (swingX negativo: el ciclo va al reves) o de lado (el vaiven pasa a Z)
            float stride = st.strideScale[i] * st.strideJitter[i];
            float swing = leg.getRotX() * stride;
            BoneSnapshot low = snap(model, snapshots, p.legsLower[i]);
            if (hooves != null && low != null) {
                plant(leg, low, st, p, i, swing, hooves[i]);
                continue;
            }
            leg.setRotX(swing * st.swingX + st.legSwing[i]);
            // Paso de giro: el pie se va de lado girando la pata desde la cadera (Z+ lo lleva a la derecha);
            // las crias, ademas, abren las patas
            float side = st.legSplay[i] + swing * st.swingZ;
            if (st.footShift[i] != 0f) side += (float) Math.atan2(st.footShift[i], p.legLength);
            if (side != 0f) leg.setRotZ(leg.getRotZ() + side);
            // Reculando o de lado el clip levanta menos el pie (liftScale)
            float up = st.legOffset[i] + st.footLift[i];
            if (low == null) {
                if (up != 0f || st.liftScale != 1f) leg.setTranslateY(leg.getTranslateY() * st.liftScale + up);
                continue;
            }
            // Con rodilla: subir el pie dobla la rodilla (IK de dos huesos) en vez de meter la pata en el cuerpo;
            // solo lo que haya que bajar (alcanzar un suelo mas hondo) se sigue haciendo estirando hacia abajo.
            float total = leg.getTranslateY() * st.liftScale + up;
            leg.setTranslateY(Math.min(0f, total));
            low.setRotX(low.getRotX() * st.liftScale);
            float a = Math.max(1f, (float) Math.floor(p.legLength / 2f + 0.5f)); // la mitad redondeada hacia arriba (como lo corta tools/rodillas.py)
            knee(leg, low, p, i, Math.max(0f, total), a, Math.max(1f, p.legLength - a), 0.6f * p.legLength);
        }
    }

    /** Lo que una pata sube o baja metiendo la cadera en el cuerpo, sin doblar la rodilla (pixeles). */
    private static final float HIP_PLAY = 2.5f;

    /**
     * Pata con medidas ({@link #hooves}): gira lo mismo que las demas y despues sube o baja el casco hasta
     * dejarlo a la altura que le da el clip sobre el suelo que tiene debajo, contando con lo inclinado y lo
     * bajo que este el cuerpo en ese momento. Lo que sube lo hace doblando la rodilla y, un poco, metiendo
     * la cadera, que va tapada.
     */
    private static void plant(BoneSnapshot leg, BoneSnapshot low, CreatureAnimState st, AnimProfile p, int i, float swing, float[] m) {
        float lift = Math.max(0f, hoofHeight(leg, low, m, null, null, 0)) * st.liftScale + st.extraLift[i] + st.footLift[i] + st.jump;
        // La coz de una cabriola (patas de atras) si levanta el casco
        boolean kick = i >= 2;
        // A remolque el torso se inclina con la cuesta y las patas siguen a plomo
        float plumb = st.shift == 0f ? 0f : -st.modelPitch * Mth.DEG_TO_RAD;
        if (kick && st.hang > 0f) {
            // Al subir un bloque cuelgan rectas o hacia atras: hacia delante se meterian en la piedra
            swing = Mth.lerp(st.hang, swing, Math.min(swing, 0f) * 0.5f - 0.3f);
            low.setRotX(low.getRotX() * (1f - 0.8f * st.hang));
        }
        leg.setRotX(swing * st.swingX + plumb + (kick ? 0f : st.legSwing[i]));
        float side = st.legSplay[i] + swing * st.swingZ;
        if (st.footShift[i] != 0f) side += (float) Math.atan2(st.footShift[i], p.legLength);
        leg.setRotZ(leg.getRotZ() + side);
        low.setRotX(low.getRotX() * st.liftScale);
        float a = m[1] - m[4], b = m[4] - m[8], max = 0.6f * (a + b);
        float upright = Mth.cos(st.modelPitch * Mth.DEG_TO_RAD) * Mth.cos(st.modelRoll * Mth.DEG_TO_RAD);
        float goal = st.hoofGround[i] + lift;
        // A remolque, lo primero lo pone la cadera y la rodilla solo lo que pase de ahi
        // Una cria con el torso inclinado en un bloque entero casi no puede: el muslo asomaria por encima del lomo
        float play = st.clumsy > 0f ? HIP_PLAY * (1f - st.steep * Mth.clamp((Math.abs(st.modelPitch) - 8f) / 14f, 0f, 0.8f)) : HIP_PLAY;
        float hip = st.shift == 0f ? 0f : play, down = st.shift == 0f ? p.legDown : 2f * p.legDown;
        float now = hoofHeight(leg, low, m, st, p, i), need = (goal - now) / upright;
        need = need > 0f ? Math.min(need, max) : Math.max(need * st.standOn, -down);
        float base = leg.getTranslateY();
        // Lo poco se arregla con la cadera. La flexion crece con la raiz de lo que sube el pie: con el cubo,
        // la rodilla empieza a doblarse despacio y no tiembla con decimas de pixel. Va con algo de inercia, y
        // la cadera pone lo que falte: la suela no se mueve de su sitio
        float bend = Math.max(0f, need - hip);
        float raise = st.kneeRaise[i] += (st.standOn * bend * bend * bend / (bend * bend + 1f) - st.kneeRaise[i]) * st.kneeFollow;
        if (need > 0f || raise > 0.001f) knee(leg, low, p, i, raise, a, b, max);
        if (need != 0f || raise > 0.001f) {
            float rest = ((need > 0f ? goal : now + need * upright) - hoofHeight(leg, low, m, st, p, i)) / upright;
            // A una cria, lo que no alcance la rodilla no se lo da la cadera: la pata saldria por encima del lomo
            leg.setTranslateY(base + Mth.clamp(rest, -down, st.clumsy > 0f && st.shift != 0f ? play + 1f - 0.5f * st.steep : max));
        }
        if (kick) leg.setRotX(leg.getRotX() + st.legSwing[i]);
    }

    /**
     * Altura de lo mas bajo de la suela en esta pose: en el modelo sin inclinar o, con {@code st}, tal como
     * se va a dibujar (y apunta en {@link CreatureAnimState#hoofAt} donde queda el casco {@code i}).
     */
    private static float hoofHeight(BoneSnapshot leg, BoneSnapshot low, float[] m, CreatureAnimState st, AnimProfile p, int i) {
        float lx = low.getRotX(), sl = Mth.sin(lx), cl = Mth.cos(lx);
        float x = leg.getRotX(), y = leg.getRotY(), z = leg.getRotZ();
        float ca = Mth.cos(x), sa = Mth.sin(x), cb = Mth.cos(y), sb = Mth.sin(y), cc = Mth.cos(z), sc = Mth.sin(z);
        float sp = 0f, cp = 1f, sr = 0f, cr = 1f, pivot = 0f, drop = 0f;
        if (st != null) {
            float pitch = st.modelPitch * Mth.DEG_TO_RAD, roll = st.modelRoll * Mth.DEG_TO_RAD;
            sp = Mth.sin(pitch);
            cp = Mth.cos(pitch);
            sr = Mth.sin(roll);
            cr = Mth.cos(roll);
            pivot = p.terrainPivotY;
            drop = st.modelDrop;
        }
        float best = Float.MAX_VALUE, midX = 0f, midZ = 0f;
        for (int corner = 0; corner < 4; corner++) {
            float px = m[6 + (corner & 1)] - m[0], dy = m[8] - m[4], dz = m[9 + (corner >> 1)] - m[5];
            float py = m[4] + dy * cl - dz * sl + low.getTranslateY() - m[1], pz = m[5] + dy * sl + dz * cl + low.getTranslateZ() - m[2];
            float ox = cc * cb * px + (cc * sb * sa - sc * ca) * py + (cc * sb * ca + sc * sa) * pz + m[0];
            float oy = sc * cb * px + (sc * sb * sa + cc * ca) * py + (sc * sb * ca - cc * sa) * pz + m[1] + leg.getTranslateY();
            float oz = -sb * px + cb * sa * py + cb * ca * pz + m[2] + leg.getTranslateZ();
            best = Math.min(best, (ox * sr + (oy - pivot) * cr) * cp - oz * sp + pivot + drop);
            midX += ox / 4f;
            midZ += ((ox * sr + (oy - pivot) * cr) * sp + oz * cp) / 4f;
        }
        if (st != null) {
            st.hoofAt[i * 2] = midX;
            st.hoofAt[i * 2 + 1] = midZ;
        }
        return best;
    }

    /**
     * Rodilla (0.31.0): sube el pie {@code raise} pixeles doblando la pata en dos tramos y deja el pie
     * debajo de la cadera, y luego aplica los limites duros de la articulacion. Delante es el carpo
     * (apunta adelante: el tramo de abajo lleva el pie hacia atras); detras, el corvejon (apunta atras:
     * el tramo de abajo lleva el pie hacia delante). Convenio interno: X positiva lleva el pie adelante.
     *
     * @param a   largo del tramo de arriba
     * @param b   largo del de abajo
     * @param max lo mas que puede subir el pie
     */
    private static void knee(BoneSnapshot leg, BoneSnapshot low, AnimProfile p, int i, float raise, float a, float b, float max) {
        boolean front = i < 2;
        float sign = front ? -1f : 1f;
        if (raise > 1e-4f) {
            float dist = Math.max(Math.abs(a - b) + 0.5f, Math.min(a + b, a + b - Math.min(raise, max)));
            float cosInside = Mth.clamp((a * a + b * b - dist * dist) / (2f * a * b), -1f, 1f);
            float flex = (float) (Math.PI - Math.acos(cosInside));
            float alpha = (float) Math.atan2(b * Math.sin(flex), a + b * Math.cos(flex));
            low.setRotX(low.getRotX() + sign * flex);
            leg.setRotX(leg.getRotX() - sign * alpha);
        }
        float maxFlex = p.kneeMaxFlex * Mth.DEG_TO_RAD, over = p.kneeMaxOver * Mth.DEG_TO_RAD;
        float bend = sign * low.getRotX();
        low.setRotX(sign * Mth.clamp(bend, -over, maxFlex));
    }

    /** Cola: suma lo procedural y la deja dentro de sus limites duros (nunca atraviesa el cuerpo ni las patas). */
    private static void tail(BakedGeoModel model, BoneSnapshots snapshots, CreatureAnimState st, AnimProfile p) {
        int n = Math.min(p.tailBones.length, st.tailLift.length);
        float lo = p.tailLiftMin * Mth.DEG_TO_RAD, hi = p.tailLiftMax * Mth.DEG_TO_RAD, side = p.tailSideLimit * Mth.DEG_TO_RAD;
        for (int i = 0; i < n; i++) {
            BoneSnapshot s = snap(model, snapshots, p.tailBones[i]);
            if (s == null) continue;
            // Desde la 0.40.0 los clips solo mueven la base (lo que un animal controla de su cola); el
            // resto lo lleva la fisica. Tumbado, el clip coloca la cola entera.
            boolean clip = i == 0 || st.lyingNow();
            float lift = Mth.clamp((clip ? p.tailLiftSign * s.getRotX() : 0f) + st.tailLift[i], lo, hi);
            s.setRotX(p.tailLiftSign * lift);
            float sd = (clip ? (p.tailSideY ? s.getRotY() : s.getRotZ()) : 0f) + st.tailSide[i];
            if (p.tailSideY) s.setRotY(Mth.clamp(sd, -side, side));
            else s.setRotZ(Mth.clamp(sd, -side, side));
        }
    }

    static BoneSnapshot snap(BakedGeoModel model, BoneSnapshots snapshots, String name) {
        if (name == null) return null;
        GeoBone bone = model.boneLookup().get().get(name);
        return bone == null ? null : snapshots.get(bone);
    }

    /** Mueve un hueso en X (pixeles, convenio interno: + es la derecha del animal). */
    private static void moveX(BoneSnapshot s, float dx) {
        // BoneSnapshot invierte X al trasladar
        if (s != null && dx != 0f) s.setTranslateX(s.getTranslateX() - dx);
    }

    /**
     * Limite duro de una oreja (side 1 derecha, -1 izquierda): la rotacion sumada a la de reposo no
     * pasa de {@code earMaxOut} grados hacia fuera, atras o adelante ni de {@code earMaxIn} hacia la
     * cabeza. Sentidos medidos en el modelo (arte/herramientas/orejas_dentro.py): en los dos lados X
     * positiva mete la punta; Z negativa mete la derecha y positiva la izquierda; en Y, positiva
     * mete la derecha y negativa la izquierda. Todas las orejas tienen la misma rotacion de reposo.
     */
    private static void limitEar(BoneSnapshot b, AnimProfile p, int side) {
        float out = p.earMaxOut * Mth.DEG_TO_RAD, in = p.earMaxIn * Mth.DEG_TO_RAD;
        b.setRotX(Mth.clamp(b.getRotX(), -out, in));
        b.setRotY(side > 0 ? Mth.clamp(b.getRotY(), -out, in) : Mth.clamp(b.getRotY(), -in, out));
        b.setRotZ(side > 0 ? Mth.clamp(b.getRotZ(), -in, out) : Mth.clamp(b.getRotZ(), -out, in));
    }
}
