package dev.quickening.wildlife.client.anim;

import com.geckolib.animation.AnimationProcessor;
import com.geckolib.animation.object.EasingType;
import com.geckolib.animation.state.AnimationPoint;
import com.geckolib.animation.state.BoneSnapshot;
import com.geckolib.animation.state.ControllerState;
import com.geckolib.cache.animation.BoneAnimation;
import com.geckolib.cache.animation.Keyframe;
import com.geckolib.cache.animation.KeyframeStack;
import com.geckolib.cache.model.BakedGeoModel;
import com.geckolib.cache.model.GeoBone;
import com.geckolib.renderer.base.BoneSnapshots;
import com.google.common.collect.MapMaker;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import net.minecraft.util.Mth;

import java.util.Map;

/**
 * Pone la pose de un clip en los huesos con las mismas cuentas que GeckoLib, pero sin crear objetos por
 * cada eje de cada hueso. Las transiciones y las curvas que no son rectas se las deja a GeckoLib.
 */
final class ClipSampler {
    private ClipSampler() {}

    /** Los huesos que mueve cada clip en cada modelo, para no buscarlos por su nombre en cada fotograma. */
    private static final Map<BakedGeoModel, Map<BoneAnimation[], GeoBone[]>> FOUND = new MapMaker().weakKeys().makeMap();

    static void apply(ControllerState[] states, BakedGeoModel model, BoneSnapshots snapshots) {
        Map<BoneAnimation[], GeoBone[]> found = FOUND.get(model);
        if (found == null) FOUND.put(model, found = new Reference2ObjectOpenHashMap<>());
        for (ControllerState state : states) apply(state, model, found, snapshots);
    }

    private static GeoBone[] find(BoneAnimation[] animations, BakedGeoModel model) {
        Map<String, GeoBone> bones = model.boneLookup().get();
        GeoBone[] out = new GeoBone[animations.length];
        for (int i = 0; i < out.length; i++) out[i] = bones.get(animations[i].boneName());
        return out;
    }

    private static void apply(ControllerState state, BakedGeoModel model, Map<BoneAnimation[], GeoBone[]> found, BoneSnapshots snapshots) {
        if (state.transitionTime() >= 0 || state.easingOverride() != null && state.easingOverride() != EasingType.LINEAR) {
            AnimationProcessor.createBoneSnapshots(state, snapshots);
            return;
        }
        AnimationPoint at = state.animationPoint();
        BoneAnimation[] animations = at.animation().boneAnimations();
        GeoBone[] bones = found.get(animations);
        if (bones == null) found.put(animations, bones = find(animations, model));
        boolean additive = state.additive();
        for (int i = 0; i < animations.length; i++) {
            GeoBone bone = bones[i];
            if (bone == null) continue;
            BoneSnapshot s = snapshots.get(bone);
            KeyframeStack scale = animations[i].scaleKeyFrames(), turn = animations[i].rotationKeyFrames(), move = animations[i].positionKeyFrames();
            int[][] points = at.keyFramePoints()[i];
            int[] p = points[AnimationPoint.Transform.SCALE.index];
            float x = value(state, at, scale.xKeyframes(), p[0], 1f), y = value(state, at, scale.yKeyframes(), p[1], 1f), z = value(state, at, scale.zKeyframes(), p[2], 1f);
            if (additive) s.setScale(x * s.getScaleX(), y * s.getScaleY(), z * s.getScaleZ());
            else s.setScale(x, y, z);
            p = points[AnimationPoint.Transform.ROTATION.index];
            x = value(state, at, turn.xKeyframes(), p[0], 0f);
            y = value(state, at, turn.yKeyframes(), p[1], 0f);
            z = value(state, at, turn.zKeyframes(), p[2], 0f);
            if (additive) s.setRotation(x + (s.getRotX() - bone.baseRotX()), y + (s.getRotY() - bone.baseRotY()), z + (s.getRotZ() - bone.baseRotZ()));
            else s.setRotation(x, y, z);
            p = points[AnimationPoint.Transform.TRANSLATION.index];
            x = value(state, at, move.xKeyframes(), p[0], 0f);
            y = value(state, at, move.yKeyframes(), p[1], 0f);
            z = value(state, at, move.zKeyframes(), p[2], 0f);
            if (additive) s.setTranslation(x + s.getTranslateX(), y + s.getTranslateY(), z + s.getTranslateZ());
            else s.setTranslation(x, y, z);
        }
    }

    private static float value(ControllerState state, AnimationPoint at, Keyframe[] keys, int point, float rest) {
        if (keys.length == 0 || point == AnimationPoint.NO_KEYFRAME) return rest;
        int last = keys.length - 1, index = Mth.clamp(point, 0, last);
        Keyframe from = keys[index], to = keys[Math.min(index + 1, last)];
        double a = from.endValue().get(state), b = to.endValue().get(state);
        double delta = to.length() == 0 ? 0 : (at.animTime() - from.startTime()) / to.length();
        if (state.easingOverride() == null && to.easingType() != EasingType.LINEAR) {
            return (float) new com.geckolib.animation.state.EasingState(to.easingType(), to.easingArgs(), delta, a, b).interpolate(state);
        }
        return (float) Mth.lerp(delta, a, b);
    }
}
