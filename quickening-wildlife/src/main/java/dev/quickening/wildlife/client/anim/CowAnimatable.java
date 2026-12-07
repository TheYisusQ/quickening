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

import java.util.HashMap;
import java.util.Map;

/**
 * Lo que GeckoLib anima en lugar de la vaca de Minecraft (la entidad sigue siendo la de siempre y
 * su IA la de Quickening). Hay una instancia para todas las vacas adultas y otra para las crias (cada
 * una con su modelo y su perfil); el estado de cada vaca va en su {@link CreatureAnimState}.
 *
 * <p>Capas: "base" (locomocion o accion, con respingo y sacudida como disparos), "mouth" (rumiar,
 * aditiva) y "ears" (mover una oreja, aditiva). Lo procedural va despues, en el renderizador.
 */
public final class CowAnimatable implements GeoReplacedEntity {
    public static final CowAnimatable ADULT = new CowAnimatable(), BABY = new CowAnimatable();
    public static final DataTicket<CreatureAnimState> STATE = DataTicket.create("quickening_wildlife_anim_state", CreatureAnimState.class);

    public static final String BASE = "base", MOUTH = "mouth";
    /** Clips que se encadenan con otro al terminar. */
    private static final Map<String, String> THEN = Map.of("lie_down", "lie", "get_up", "idle");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private volatile AnimProfile profile = new AnimProfile();
    private volatile Map<String, RawAnimation> raw = new HashMap<>();

    private CowAnimatable() {}

    public AnimProfile profile() {
        return profile;
    }

    public void setProfile(AnimProfile profile) {
        this.profile = profile;
        this.raw = new HashMap<>();
    }

    private RawAnimation anim(String role) {
        Map<String, RawAnimation> map = raw;
        RawAnimation a = map.get(role);
        if (a == null) {
            AnimProfile p = profile;
            String then = THEN.get(role);
            a = then == null ? RawAnimation.begin().thenLoop(p.clip(role))
                    : RawAnimation.begin().thenPlay(p.clip(role)).thenLoop(p.clip(then));
            map.put(role, a);
        }
        return a;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        AnimProfile p = profile;
        controllers.add(new AnimationController<CowAnimatable>(BASE, 5, this::base).receiveTriggeredAnimations()
                .triggerableAnim("startle", RawAnimation.begin().thenPlay(p.clip("startle")))
                .triggerableAnim("shake", RawAnimation.begin().thenPlay(p.clip("shake"))));
        controllers.add(new AnimationController<CowAnimatable>(MOUTH, 6, this::mouth).additiveAnimations());
    }

    private PlayState base(AnimationTest<CowAnimatable> test) {
        // Respingo y sacudida se disparan encima. Mientras suenan, se dejan sonar; al acabar hay
        // que soltarlos a mano: GeckoLib no vuelve solo al clip de antes y el controlador se
        // quedaba parado (la vaca, tiesa) tras el respingo de un golpe.
        AnimationController<CowAnimatable> controller = test.controller();
        if (controller.isPlayingTriggeredAnimation()) {
            test.setControllerSpeed(1f);
            return PlayState.CONTINUE;
        }
        controller.stopTriggeredAnimation();
        CreatureAnimState st = test.getData(STATE);
        if (st == null) return test.setAndContinue(anim("idle"));
        test.setControllerSpeed(st.baseRate);
        return test.setAndContinue(anim(st.baseRole));
    }

    private PlayState mouth(AnimationTest<CowAnimatable> test) {
        CreatureAnimState st = test.getData(STATE);
        if (st == null || !st.chewing || st.lod == CreatureAnimState.LOD_CLIPS) return PlayState.STOP;
        return test.setAndContinue(anim("chew"));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
