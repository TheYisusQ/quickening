package dev.quickening.wildlife.client.anim;

import com.geckolib.animatable.GeoReplacedEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.animation.object.PlayState;
import com.geckolib.animation.state.AnimationTest;
import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.util.GeckoLibUtil;
import dev.quickening.wildlife.anim.AnimSync;

import java.util.Map;

/**
 * Lo que GeckoLib anima en lugar de un animal de Minecraft (vaca, oveja o cerdo: la entidad sigue
 * siendo la de siempre y su IA la de Quickening). Hay una instancia por modelo animado ({@code cow},
 * {@code cow_baby}, {@code sheep}...), cada una con sus clips y su perfil, compartida por todos los
 * animales de ese modelo; el estado de cada animal va en su {@link CreatureAnimState}.
 *
 * <p>Capas: "base" (locomocion o accion, con respingo y sacudida como disparos), "mouth" (rumiar,
 * aditiva) y "ears" (mover una oreja, aditiva). Lo procedural va despues, en el renderizador.
 */
public final class CreatureAnimatable implements GeoReplacedEntity {
    private static final Map<String, CreatureAnimatable> BY_NAME = new java.util.concurrent.ConcurrentHashMap<>();
    public static final DataTicket<CreatureAnimState> STATE = DataTicket.create("quickening_wildlife_anim_state", CreatureAnimState.class);

    public static final String BASE = "base", MOUTH = "mouth";
    /** Clips que se encadenan con otro al terminar. */
    private static final Map<String, String> THEN = Map.of("lie_down", "lie", "get_up", "idle",
            "fall_asleep", "sleep", "wake", "lie", "hop_land", "idle");
    /** Tics que tarda en pasar de un clip a otro, y al salto de una cria, que dura poco. */
    private static final int BLEND = 5, BLEND_HOP = 1;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private volatile AnimProfile profile = new AnimProfile();

    private final String name;

    private CreatureAnimatable(String name) {
        this.name = name;
    }

    /** La instancia del modelo {@code name} (la misma para todos sus animales). */
    public static CreatureAnimatable of(String name) {
        return BY_NAME.computeIfAbsent(name, CreatureAnimatable::new);
    }

    /** Nombre del modelo, de sus clips y de su perfil. */
    public String name() {
        return name;
    }

    public AnimProfile profile() {
        return profile;
    }

    public void setProfile(AnimProfile profile) {
        this.profile = profile;
    }

    private static RawAnimation anim(AnimProfile p, String role) {
        RawAnimation a = p.raw.get(role);
        if (a == null) {
            String then = THEN.get(role);
            a = role.equals("hop_down") ? RawAnimation.begin().thenPlayAndHold(p.clip(role))
                    : then == null ? RawAnimation.begin().thenLoop(p.clip(role))
                    : RawAnimation.begin().thenPlay(p.clip(role)).thenLoop(p.clip(then));
            p.raw.put(role, a);
        }
        return a;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        AnimationController<CreatureAnimatable> base = new AnimationController<CreatureAnimatable>(BASE, BLEND, this::base).receiveTriggeredAnimations();
        for (AnimProfile p : profile.variants()) {
            for (String role : new String[] {"startle", "shake"}) {
                base.triggerableAnim(p.trigger(role), RawAnimation.begin().thenPlay(p.clip(role)));
            }
        }
        controllers.add(base);
        controllers.add(new AnimationController<CreatureAnimatable>(MOUTH, 6, this::mouth).additiveAnimations());
    }

    private PlayState base(AnimationTest<CreatureAnimatable> test) {
        // Respingo y sacudida se disparan encima. Mientras suenan, se dejan sonar; al acabar hay
        // que soltarlos a mano: GeckoLib no vuelve solo al clip de antes y el controlador se
        // quedaba parado (la vaca, tiesa) tras el respingo de un golpe.
        AnimationController<CreatureAnimatable> controller = test.controller();
        CreatureAnimState st = test.getData(STATE);
        // Recien disparada aun no consta como sonando: pararla aqui la mataria antes de empezar.
        boolean fired = st != null && st.triggerBase != null;
        if (fired || controller.isPlayingTriggeredAnimation()) {
            test.setControllerSpeed(1f);
            return PlayState.CONTINUE;
        }
        controller.stopTriggeredAnimation();
        if (st == null) return test.setAndContinue(anim(profile.at(AnimSync.GROWN, false), "idle"));
        test.setControllerSpeed(st.baseRate);
        controller.setTransitionTicks(st.baseRole.equals("hop_down") || st.baseRole.equals("hop_land") ? BLEND_HOP : BLEND);
        return test.setAndContinue(anim(st.profile, st.baseRole));
    }

    private PlayState mouth(AnimationTest<CreatureAnimatable> test) {
        CreatureAnimState st = test.getData(STATE);
        if (st == null || !st.chewing || st.lod == CreatureAnimState.LOD_CLIPS) return PlayState.STOP;
        return test.setAndContinue(anim(st.profile, "chew"));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
