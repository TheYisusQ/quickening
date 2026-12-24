package dev.quickening.wildlife.client.anim;

import com.geckolib.animation.state.BoneSnapshot;
import com.geckolib.cache.model.BakedGeoModel;
import com.geckolib.renderer.base.BoneSnapshots;
import dev.quickening.wildlife.cattle.TailPhysics;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/**
 * La cola de una vaca en pantalla: decide lo que el animal hace con la base segun lo que este haciendo
 * y deja el resto a {@link TailPhysics}. Se calcula al final, con el cuerpo y las patas ya en su sitio.
 */
final class CowTail {
    private static final int[] PARENTS = {-1, -1, 1, -1, 3};
    private static final double SHIVER = 0.45;

    private final TailPhysics physics = new TailPhysics();
    private final TailPhysics.Pose pose = new TailPhysics.Pose();
    private final RandomSource random = RandomSource.create();
    private final double[] turns = new double[TailPhysics.BONES.length * 2], whip = new double[3];
    private final double phase = random.nextDouble() * 100;
    /** Lo que pide el animal, suavizado: grados arriba, grados a su derecha y firmeza. */
    private double lift, side, tension;
    private double nextWhip = 1 + random.nextDouble() * 6, whipTime = -1, whipSide = 1, shiver;
    private boolean ready;
    /** El calculo encargado en el fotograma anterior, o null. */
    private CowTails.Batch job;
    private double wantLift, wantSide, wantTension, wind, push, dt, turn;
    private TailPhysics.Rig rig;

    /** Lejos no se calcula: la cola queda como la ponga el clip. */
    void sleep(CreatureAnimState st) {
        if (job != null) {
            if (!job.started()) return;
            job.join();
            job = null;
        }
        physics.reset();
        ready = false;
        whipTime = -1;
        st.shiver = 0f;
        st.pendingTime = st.pendingTurn = 0f;
    }

    /**
     * Coloca la cola como quedo en el ultimo calculo y encarga el siguiente con la pose de ahora. Se hace en
     * otro hilo mientras se dibuja lo demas: la cola va un fotograma por detras del cuerpo.
     */
    void apply(CowLooks.Look look, BakedGeoModel model, BoneSnapshots snapshots, CreatureAnimState st) {
        // Encargado y aun sin empezar: es otra pasada del mismo fotograma
        boolean again = job != null && !job.started(), first = !ready;
        if (!again) {
            if (job != null) job.join();
            job = null;
            for (int i = 0; i < TailPhysics.SOLIDS.length; i++) {
                BoneSnapshot s = CreatureGeoRenderer.snap(model, snapshots, TailPhysics.SOLIDS[i]);
                if (s == null) return;
                var bone = s.getBone();
                pose.set(i, PARENTS[i], look.solids[i], -s.getTranslateX(), s.getTranslateY(), s.getTranslateZ(),
                        bone.baseRotX() + s.getRotX(), bone.baseRotY() + s.getRotY(), bone.baseRotZ() + s.getRotZ());
            }
            dt = Math.min(st.pendingTime, 0.1);
            turn = Math.toRadians(st.pendingTurn);
            st.pendingTime = st.pendingTurn = 0f;
            want(st, dt);
            wantLift = lift;
            wantSide = side;
            wantTension = tension;
            wind = Mth.clamp(st.forwardSpeed(), -3f, 14f) * 16;
            push = Mth.clamp(st.acceleration(), -3f, 3f) * 16;
            rig = look.tail;
            if (first) run();
        }
        for (int i = 0; i < TailPhysics.BONES.length; i++) {
            BoneSnapshot s = CreatureGeoRenderer.snap(model, snapshots, TailPhysics.BONES[i]);
            if (s == null) return;
            s.setRotation((float) turns[i * 2] - s.getBone().baseRotX(), 0f, (float) turns[i * 2 + 1] - s.getBone().baseRotZ());
            s.setTranslation(0f, 0f, 0f);
        }
        if (!again && !first && dt > 0) job = CowTails.add(this);
    }

    /** El calculo; mientras corre en otro hilo, nadie mas toca lo que usa. */
    void run() {
        physics.step(rig, pose, dt, wantLift, wantSide, wantTension, wind, push, turn);
        physics.rotations(turns);
    }

    /** Lo que decide el animal: nada de esto toca del tercer tramo a la punta. */
    private void want(CreatureAnimState st, double dt) {
        double a = 3, b = 0, c = 0, time = st.time() + phase, steps = st.gaitPhase() * 2 * Math.PI;
        boolean flies = false;
        switch (st.baseRole) {
            case "walk" -> {
                // La grupa se balancea a cada paso y arrastra la base
                a = 5 + Math.sin(2 * steps + .7);
                b = 8 * Math.sin(steps) + 2 * Math.sin(1.95 * time);
                c = .1;
                flies = true;
            }
            case "trot" -> {
                a = 14 + 3 * Math.sin(2 * steps + .7);
                b = 11 * Math.sin(steps) + 2 * Math.sin(1.95 * time);
                c = .35;
            }
            case "gallop" -> {
                a = 48 + 9 * Math.sin(steps + .7);
                b = 7 * Math.sin(steps) + 2 * Math.sin(1.95 * time);
                c = .8;
            }
            case "alert" -> {
                a = 16;
                c = .5;
                flies = true;
            }
            case "lie", "sleep", "fall_asleep", "wake" -> {
                a = 30;
                b = 24;
                c = .3;
            }
            case "lie_down" -> {
                a = 30;
                b = 14;
                c = .4;
            }
            case "get_up" -> {
                a = 26;
                b = 8;
                c = .3;
            }
            default -> {
                b = 3 * Math.sin(1.38 * time);
                flies = true;
            }
        }
        // Con un susto la levanta aunque aun no haya echado a correr
        if (st.alarmed() && a < 42 && !st.lyingNow()) {
            a = 42;
            c = .9;
            flies = false;
        }
        AnimProfile p = st.profile;
        if (whipTime < 0) {
            if (flies) nextWhip -= dt * ("graze".equals(st.baseRole) ? 1.4 : "walk".equals(st.baseRole) ? .5 : 1);
            if (nextWhip <= 0) {
                whipTime = 0;
                whipSide = random.nextBoolean() ? 1 : -1;
                // De un latigazo al siguiente siempre pasa un rato: la cola tiene que volver a colgar
                nextWhip = Math.max(1.5, Mth.lerp(random.nextFloat(), p.tailSwatMin, p.tailSwatMax));
                if (random.nextFloat() < p.tailShiverChance) shiver = SHIVER;
            }
        }
        boolean striking = whipTime >= 0;
        if (striking) {
            whipTime += dt;
            TailPhysics.whip(whipTime, whip);
            a += whip[0];
            b = b * (1 - Math.min(1, 4 * whipTime)) + whipSide * whip[1];
            c = Math.max(c, whip[2]);
            // Si echa a correr a medias, la suelta
            if (whipTime >= TailPhysics.WHIP || !flies) whipTime = -1;
        }
        a = Math.min(a, 62);
        double k = !ready || striking ? 1 : 1 - Math.exp(-9 * dt), kt = !ready || striking ? 1 : 1 - Math.exp(-6 * dt);
        lift += (a - lift) * k;
        side += (b - side) * k;
        tension += (c - tension) * kt;
        ready = true;
        // La piel del lomo tiembla con algunos latigazos
        shiver = Math.max(0, shiver - dt);
        st.shiver = (float) (0.012 * shiver / SHIVER * Math.sin(st.time() * 75));
    }
}
