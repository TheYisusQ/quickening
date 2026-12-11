package dev.quickening.api.world.behavior;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.need.Needs;
import dev.quickening.api.perception.PerceptionMemory;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

/**
 * Perder el rastro y buscar: si hace rato que no nota a su presa, va al ultimo sitio donde la noto,
 * mira alrededor, da unas vueltas por la zona y, si no la encuentra, la olvida y vuelve a lo suyo.
 * Sustituye al "te sigue para siempre" de Minecraft y hace que esconderse funcione.
 *
 * <p>En el JSON se elige con la entrada {@code lost}:
 * {@code {"type": "lost", "kind": "quickening:prey", "seconds": 3}}.
 */
public final class Search implements ActionBehavior {
    /** Vueltas por la zona antes de rendirse. */
    private static final int ROUNDS = 3;
    private static final long LOOK_TICKS = 40;

    private final EcoId kind;
    private final float lostSeconds;
    private final Map<Mob, State> states = new WeakHashMap<>();

    private static final class State {
        long source;
        Vec3 spot;
        int phase;
        int rounds;
        long until;
    }

    /**
     * @param kind        que busca (normalmente {@code quickening:prey})
     * @param lostSeconds segundos sin notarlo para darlo por perdido
     */
    public Search(EcoId kind, float lostSeconds) {
        this.kind = kind;
        this.lostSeconds = lostSeconds;
    }

    @Override
    public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
        Optional<PerceptionMemory.Memory> lost = brain.memory().strongest(kind, now);
        if (lost.isEmpty()) return Status.FAILURE;
        PerceptionMemory.Memory m = lost.get();
        // Lo vuelve a notar: que lo cace otra accion.
        if ((now - m.lastTime()) / 20f < lostSeconds) return Status.FAILURE;
        State st = states.computeIfAbsent(mob, x -> new State());
        if (st.spot == null || st.source != m.sourceKey()) {
            st.source = m.sourceKey();
            st.spot = new Vec3(m.x(), m.y(), m.z());
            st.phase = 0;
            st.rounds = 0;
        }
        brain.needs().add(Needs.FATIGUE, seconds / 200f);
        switch (st.phase) {
            case 0 -> {
                // Al ultimo sitio donde lo noto.
                if (mob.position().distanceToSqr(st.spot) < 4.0) {
                    lookAround(mob, st, now);
                } else if (Movement.isDone(mob) && !Movement.moveTo(mob, st.spot.x, st.spot.y, st.spot.z, 1.0)) {
                    lookAround(mob, st, now);
                }
            }
            case 1 -> {
                // Mira a los lados.
                if (mob.getRandom().nextInt(2) == 0) {
                    double a = mob.getRandom().nextDouble() * Math.PI * 2;
                    mob.getLookControl().setLookAt(mob.getX() + Math.cos(a) * 6, mob.getEyeY(), mob.getZ() + Math.sin(a) * 6);
                }
                if (now < st.until) return Status.RUNNING;
                if (st.rounds >= ROUNDS) {
                    brain.memory().forgetSource(st.source);
                    states.remove(mob);
                    return Status.SUCCESS;
                }
                st.rounds++;
                Vec3 next = Movement.randomTarget(mob, 6);
                if (next == null || next.distanceToSqr(st.spot) > 100.0
                        || !Movement.moveTo(mob, next.x, next.y, next.z, 0.9)) {
                    st.until = now + LOOK_TICKS / 2;
                } else {
                    st.phase = 2;
                }
            }
            default -> {
                // Una vuelta por la zona.
                if (Movement.isDone(mob)) lookAround(mob, st, now);
            }
        }
        return Status.RUNNING;
    }

    private static void lookAround(Mob mob, State st, long now) {
        Movement.stop(mob);
        st.phase = 1;
        st.until = now + LOOK_TICKS;
    }

    @Override
    public void stop(Mob mob, EcoBrain brain) {
        states.remove(mob);
        Movement.stop(mob);
    }
}
