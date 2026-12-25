package dev.quickening.wildlife.behavior;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.need.Needs;
import dev.quickening.api.perception.PerceptionMemory;
import dev.quickening.api.perception.Sense;
import dev.quickening.api.perception.StimulusKinds;
import dev.quickening.api.world.Signals;
import dev.quickening.api.world.behavior.ActionBehavior;
import dev.quickening.api.world.behavior.Behaviors;
import dev.quickening.api.world.behavior.Movement;
import dev.quickening.api.world.behavior.Posture;
import dev.quickening.wildlife.QuickeningWildlifeMod;
import dev.quickening.wildlife.WildlifeSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Optional;

/**
 * Llamadas: el aullido del lobo para reunir a la manada, el centinela que vigila mientras su rebano
 * pasta y el golpe en el suelo del conejo para avisar a los demas.
 */
public final class Calls {
    private Calls() {}

    public static final EcoId HOWL = EcoId.of(QuickeningWildlifeMod.MOD_ID, "howl");
    public static final EcoId WATCH = EcoId.of(QuickeningWildlifeMod.MOD_ID, "watch");
    public static final EcoId THUMP = EcoId.of(QuickeningWildlifeMod.MOD_ID, "thump");

    public static void registerAll() {
        Behaviors.register(HOWL, new Howl());
        Behaviors.register(WATCH, new Watch());
        Behaviors.register(THUMP, new Thump());
    }

    /** La amenaza mas fuerte que recuerda, si sigue en el mundo. */
    static Entity threat(Mob mob, EcoBrain brain, long now) {
        Optional<PerceptionMemory.Memory> m = brain.memory().strongest(StimulusKinds.THREAT, now);
        return m.map(mem -> mob.level().getEntity((int) mem.sourceKey())).orElse(null);
    }

    /**
     * Aullar: se para, levanta la cabeza y aulla. Lo oyen los lobos a 64 bloques, que recuerdan donde
     * esta y pueden ir hacia el o contestar (se oye el coro). Calma la soledad.
     */
    public static final class Howl implements ActionBehavior {
        private static final double RANGE = 64;

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            Movement.stop(mob);
            mob.getLookControl().setLookAt(mob.getX() + mob.getLookAngle().x, mob.getEyeY() + 3, mob.getZ() + mob.getLookAngle().z);
            long t = brain.actionTimer();
            if (t == 0L) {
                mob.playSound(WildlifeSounds.WOLF_HOWL.get(), 4f, 0.9f + mob.getRandom().nextFloat() * 0.2f);
                Signals.call(mob, RANGE);
                brain.setActionTimer(now + 60);
                return Status.RUNNING;
            }
            if (now < t) return Status.RUNNING;
            brain.needs().satisfy(Needs.SOCIAL, 0.4f);
            return Status.SUCCESS;
        }
    }

    /**
     * Vigilar: el centinela se queda con la cabeza alta mirando alrededor (percibe mas que pastando).
     * Si ve una amenaza da la voz de alarma a todo su rebano y termina. Se turnan: quien acaba de
     * vigilar descansa un rato y otro toma el relevo.
     */
    public static final class Watch implements ActionBehavior {
        /** La ultima figura sin reconocer de la que avisó cada centinela. */
        private static final java.util.Map<Mob, Integer> WARNED = new java.util.WeakHashMap<>();
        private static final long DURATION = 240;
        private static final double ALARM_RANGE = 24;

        /** Se pone comodo antes de vigilar, salvo que ya haya visto algo. */
        @Override
        public Posture.Settle settles(Mob mob, EcoBrain brain) {
            long now = mob.level().getGameTime();
            return brain.memory().strongest(StimulusKinds.THREAT, now).isPresent() || brain.memory().strongest(StimulusKinds.UNKNOWN, now).isPresent()
                    ? Posture.Settle.NO : Posture.Settle.STANDING;
        }

        @Override
        public float perceptionFactor() {
            return 1.5f;
        }

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            Movement.stop(mob);
            if (brain.actionTimer() == 0L) brain.setActionTimer(now + DURATION);
            Optional<PerceptionMemory.Memory> seen = brain.memory().strongest(StimulusKinds.THREAT, now);
            if (seen.isPresent() && seen.get().lastTime() == now && seen.get().sense() == Sense.SIGHT) {
                Entity threat = mob.level().getEntity((int) seen.get().sourceKey());
                mob.playAmbientSound();
                Signals.alarm(mob, threat, ALARM_RANGE);
                return Status.SUCCESS;
            }
            // Una figura que no reconoce: no da la alarma, pero avisa al rebano para que se pongan
            // alerta (una vez por figura) y la sigue mirando.
            Optional<PerceptionMemory.Memory> figure = brain.memory().strongest(StimulusKinds.UNKNOWN, now);
            if (figure.isPresent() && figure.get().sense() == Sense.SIGHT) {
                PerceptionMemory.Memory f = figure.get();
                mob.getLookControl().setLookAt(f.x(), f.y() + 1.0, f.z());
                Entity what = mob.level().getEntity((int) f.sourceKey());
                Integer last = WARNED.get(mob);
                if (what != null && (last == null || last != what.getId())) {
                    WARNED.put(mob, what.getId());
                    Signals.share(mob, StimulusKinds.UNKNOWN, what, ALARM_RANGE, m -> m.getType() == mob.getType());
                }
            } else if (mob.getRandom().nextInt(2) == 0) {
                double a = mob.getRandom().nextDouble() * Math.PI * 2;
                mob.getLookControl().setLookAt(mob.getX() + Math.cos(a) * 8, mob.getEyeY() + 0.5, mob.getZ() + Math.sin(a) * 8);
            }
            return now < brain.actionTimer() ? Status.RUNNING : Status.SUCCESS;
        }
    }

    /**
     * Golpear el suelo: el conejo se para, da dos golpes con las patas traseras y todos los conejos
     * cercanos se enteran del peligro. Despues huye.
     */
    public static final class Thump implements ActionBehavior {
        private static final double RANGE = 16;

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            Movement.stop(mob);
            Entity threat = threat(mob, brain, now);
            if (threat != null) mob.getLookControl().setLookAt(threat, 30f, 30f);
            long t = brain.actionTimer();
            if (t == 0L) {
                thump(mob);
                Signals.alarm(mob, threat, RANGE);
                brain.setActionTimer(now + 10);
                return Status.RUNNING;
            }
            if (now < t) return Status.RUNNING;
            thump(mob);
            return Status.SUCCESS;
        }

        private static void thump(Mob mob) {
            mob.playSound(WildlifeSounds.RABBIT_THUMP.get(), 1.2f, 1f);
            if (mob.level() instanceof ServerLevel server) {
                BlockPos below = mob.blockPosition().below();
                BlockState ground = server.getBlockState(below);
                if (!ground.isAir()) {
                    server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground),
                            mob.getX(), mob.getY() + 0.05, mob.getZ(), 6, 0.15, 0.0, 0.15, 0.05);
                }
            }
        }
    }
}
