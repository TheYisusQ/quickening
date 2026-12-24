package dev.quickening.api.world.behavior;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.need.Needs;
import dev.quickening.api.perception.PerceptionMemory;
import dev.quickening.api.perception.StimulusKinds;
import dev.quickening.api.world.PackLogic;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Registro de comportamientos y los genericos que trae el motor. Los mods de contenido anaden los
 * suyos (comer hierba, cazar...) o sustituyen estos registrando otro con el mismo id.
 */
public final class Behaviors {
    private Behaviors() {}

    private static final Map<EcoId, ActionBehavior> BEHAVIORS = new ConcurrentHashMap<>();

    public static final EcoId IDLE = EcoId.of("idle");
    public static final EcoId WANDER = EcoId.of("wander");
    public static final EcoId FLEE = EcoId.of("flee");
    public static final EcoId REST = EcoId.of("rest");
    public static final EcoId SLEEP = EcoId.of("sleep");
    public static final EcoId SOCIALIZE = EcoId.of("socialize");
    public static final EcoId EXPLORE = EcoId.of("explore");
    public static final EcoId FOLLOW_LEADER = EcoId.of("follow_leader");
    public static final EcoId HUNT = EcoId.of("hunt");
    public static final EcoId DRINK = EcoId.of("drink");
    public static final EcoId INVESTIGATE = EcoId.of("investigate");
    /** Cuerpo a cuerpo con la presa mas facil y cercana que tiene localizada ({@link Combat.Melee}). */
    public static final EcoId MELEE = EcoId.of("melee");
    /** Combate a distancia de verdad ({@link Combat.Ranged}). */
    public static final EcoId RANGED = EcoId.of("ranged");
    /** Buscar sombra o refugio del sol ({@link SeekShade}). */
    public static final EcoId SEEK_SHADE = EcoId.of("seek_shade");
    /** Ir al ultimo sitio donde noto a la presa y buscar alrededor ({@link Search}). */
    public static final EcoId SEARCH = EcoId.of("search");
    /** Acercarse a la presa por donde no mira y quedarse quieto si le miran ({@link Stalking.Stalk}). */
    public static final EcoId STALK = EcoId.of("stalk");
    /** Esperar escondido a que la presa se acerque y saltar sobre ella ({@link Stalking.Ambush}). */
    public static final EcoId AMBUSH = EcoId.of("ambush");
    /** Seguir el rastro de sangre hasta su origen ({@link Stalking.FollowScent}). */
    public static final EcoId FOLLOW_SCENT = EcoId.of("follow_scent");
    /** De dia, a la sombra: para los seres vivos de noche, como las arañas ({@link SeekShade#fromDaylight}). */
    public static final EcoId SHELTER = EcoId.of("shelter");
    /** Coger un bloque y llevarlo a otro sitio ({@link Collect}; el enderman). */
    public static final EcoId COLLECT = EcoId.of("collect");

    /** Registra (o sustituye) el comportamiento de una accion. */
    public static void register(EcoId action, ActionBehavior behavior) {
        BEHAVIORS.put(action, behavior);
    }

    public static Optional<ActionBehavior> get(EcoId action) {
        return Optional.ofNullable(BEHAVIORS.get(action));
    }

    static {
        register(IDLE, new Stay(Needs.FATIGUE, 1f / 60f));
        register(REST, new Stay(Needs.FATIGUE, 1f / 30f));
        register(SLEEP, new Stay(Needs.SLEEP, 1f / 120f));
        register(WANDER, new Wander(10, 1.0));
        register(EXPLORE, new Wander(28, 1.15));
        register(FLEE, new Flee());
        register(SOCIALIZE, new Socialize());
        register(FOLLOW_LEADER, new FollowLeader());
        register(HUNT, new Hunt());
        register(DRINK, new Drink());
        register(INVESTIGATE, new Investigate());
        register(MELEE, Combat.Melee.DEFAULT);
        register(RANGED, Combat.Ranged.DEFAULT);
        register(SEEK_SHADE, new SeekShade(12, 1.2, true));
        register(SEARCH, new Search(StimulusKinds.PREY, 3f));
        register(STALK, new Stalking.Stalk(StimulusKinds.PREY, 1.0, 3f, 0.9, Combat.Preference.NONE));
        register(AMBUSH, new Stalking.Ambush(StimulusKinds.PREY, 4f, 20f, 8, Combat.Preference.NONE));
        register(FOLLOW_SCENT, new Stalking.FollowScent(dev.quickening.api.pheromone.Pheromones.BLOOD, 4, 1.0));
        register(SHELTER, SeekShade.fromDaylight(12, 1.0));
        register(COLLECT, Collect.ENDERMAN_DEFAULT);
        BasicBehaviors.registerAll();
    }

    /** Quedarse quieta y recuperar una necesidad poco a poco. */
    public record Stay(dev.quickening.api.need.NeedType recovers, float perSecond) implements ActionBehavior {
        @Override
        public Posture.Settle settles(Mob mob, EcoBrain brain) {
            return this == Behaviors.get(IDLE).orElse(null) ? Posture.Settle.STANDING : Posture.Settle.LYING;
        }

        @Override
        public void start(Mob mob, EcoBrain brain) {
            Movement.stop(mob);
        }

        @Override
        public Status tick(Mob mob, EcoBrain brain, long gameTime, float seconds) {
            brain.needs().satisfy(recovers, perSecond * seconds);
            return brain.needs().get(recovers) <= 0f && recovers != Needs.FATIGUE ? Status.SUCCESS : Status.RUNNING;
        }
    }

    /**
     * Pasear sin rumbo ({@code wander}) o recorrer el territorio buscando algo ({@code explore},
     * con distancias mas largas: un depredador con hambre que aun no ha visto presas).
     */
    public record Wander(int radius, double speed) implements ActionBehavior {
        @Override
        public Status tick(Mob mob, EcoBrain brain, long gameTime, float seconds) {
            brain.needs().add(Needs.FATIGUE, seconds / 400f);
            if (Movement.isDone(mob)) {
                Vec3 target = Movement.randomTarget(mob, radius);
                if (target == null) return Status.FAILURE;
                Movement.moveTo(mob, target.x, target.y, target.z, speed);
            }
            return Status.RUNNING;
        }
    }

    /**
     * Huir de la amenaza mas fuerte que recuerda. Con otro tipo de estimulo ({@link #Flee(EcoId)})
     * sirve para huir solo de algo concreto: un no muerto, que no teme a quien le pega, si huye del
     * golem de hierro.
     */
    public static final class Flee implements ActionBehavior {
        private final EcoId kind;

        public Flee() {
            this(StimulusKinds.THREAT);
        }

        /** Huir de lo que recuerde como {@code kind}. */
        public Flee(EcoId kind) {
            this.kind = kind;
        }

        @Override
        public Status tick(Mob mob, EcoBrain brain, long gameTime, float seconds) {
            Optional<PerceptionMemory.Memory> threat = brain.memory().strongest(kind, gameTime);
            if (threat.isEmpty()) return Status.SUCCESS;
            brain.needs().add(Needs.FATIGUE, seconds / 60f);
            PerceptionMemory.Memory t = threat.get();
            Vec3 from = new Vec3(t.x(), t.y(), t.z());
            // Ya esta lo bastante lejos: deja de huir aunque aun recuerde la amenaza.
            double safe = brain.species().perception().sightRange();
            if (mob.distanceToSqr(from) > safe * safe) return Status.SUCCESS;
            if (Movement.isDone(mob) || mob.distanceToSqr(from) < 36.0) {
                Vec3 away = Movement.awayFrom(mob, 16, from);
                if (away != null) {
                    // Cuanto mas cansada, mas despacio: asi un depredador puede alcanzarla.
                    double speed = 1.6 - 0.6 * brain.needs().get(Needs.FATIGUE);
                    Movement.moveTo(mob, away.x, away.y, away.z, speed);
                }
            }
            return Status.RUNNING;
        }
    }

    /** Acercarse a los suyos. */
    public static final class Socialize implements ActionBehavior {
        @Override
        public Posture.Settle settles(Mob mob, EcoBrain brain) {
            return Posture.Settle.STANDING;
        }

        @Override
        public Status tick(Mob mob, EcoBrain brain, long gameTime, float seconds) {
            Optional<PerceptionMemory.Memory> kin = brain.memory().strongest(StimulusKinds.KIN, gameTime);
            if (kin.isEmpty()) return Status.FAILURE;
            PerceptionMemory.Memory k = kin.get();
            double d2 = mob.distanceToSqr(k.x(), k.y(), k.z());
            if (d2 < 16.0) {
                Movement.stop(mob);
                brain.needs().satisfy(Needs.SOCIAL, seconds / 20f);
                return brain.needs().get(Needs.SOCIAL) <= 0f ? Status.SUCCESS : Status.RUNNING;
            }
            if (Movement.isDone(mob)) Movement.moveTo(mob, k.x(), k.y(), k.z(), 1.0);
            return Status.RUNNING;
        }
    }

    /** Ir detras del lider de la manada (ver {@link PackLogic}). */
    public static final class FollowLeader implements ActionBehavior {
        @Override
        public Posture.Settle settles(Mob mob, EcoBrain brain) {
            return Posture.Settle.STANDING;
        }

        @Override
        public Status tick(Mob mob, EcoBrain brain, long gameTime, float seconds) {
            Entity leader = PackLogic.findLeader(mob, brain, gameTime);
            if (leader == null) return Status.FAILURE;
            if (mob.distanceToSqr(leader) < 36.0) {
                Movement.stop(mob);
                brain.needs().satisfy(Needs.SOCIAL, seconds / 30f);
                return Status.SUCCESS;
            }
            if (Movement.isDone(mob)) Movement.follow(mob, leader, 1.1);
            return Status.RUNNING;
        }
    }

    /**
     * Cazar la presa mas fuerte que recuerda: perseguirla a la carrera y morderla cuando esta a su
     * alcance. Al matarla se alimenta (ver {@code CreatureTicker}). No depende de la IA original,
     * asi que sirve para cualquier especie que pueda atacar.
     */
    public static final class Hunt implements ActionBehavior {
        /** Ticks entre mordiscos. */
        private static final long ATTACK_COOLDOWN = 20L;
        private static final double CHASE_SPEED = 1.4;
        private static final double SPRINT_SPEED = 1.8;
        private static final double SPRINT_DISTANCE = 6.0;

        @Override
        public Status tick(Mob mob, EcoBrain brain, long gameTime, float seconds) {
            Optional<PerceptionMemory.Memory> prey = brain.memory().strongest(StimulusKinds.PREY, gameTime);
            if (prey.isEmpty()) return Status.FAILURE;
            Entity target = mob.level().getEntity((int) prey.get().sourceKey());
            if (!(target instanceof LivingEntity living) || !living.isAlive()) {
                brain.memory().forgetSource(prey.get().sourceKey());
                return Status.FAILURE;
            }
            brain.needs().add(Needs.FATIGUE, seconds / 90f);
            mob.getLookControl().setLookAt(living, 30f, 30f);
            if (mob.isWithinMeleeAttackRange(living)) {
                if (gameTime >= brain.actionTimer() && mob.level() instanceof ServerLevel server) {
                    mob.swingForAttack(InteractionHand.MAIN_HAND);
                    if (mob.doHurtTarget(server, living)) brain.needs().satisfy(Needs.CRAVING, 0.05f);
                    brain.setActionTimer(gameTime + ATTACK_COOLDOWN);
                }
            } else {
                // Acecha a ritmo normal y esprinta en los ultimos metros.
                double speed = mob.distanceToSqr(living) < SPRINT_DISTANCE * SPRINT_DISTANCE ? SPRINT_SPEED : CHASE_SPEED;
                Movement.follow(mob, living, speed);
            }
            return Status.RUNNING;
        }
    }

    /** Ir hasta el agua que recuerda y beber. */
    public static final class Drink implements ActionBehavior {
        private static final long DRINK_TICKS = 40L;
        /** Cuanta sed quita un trago. */
        private static final float SIP = 0.6f;

        @Override
        public Status tick(Mob mob, EcoBrain brain, long gameTime, float seconds) {
            long drinkUntil = brain.actionTimer();
            if (drinkUntil > 0L) {
                if (gameTime < drinkUntil) return Status.RUNNING;
                brain.needs().satisfy(Needs.THIRST, SIP);
                return Status.SUCCESS;
            }
            Optional<PerceptionMemory.Memory> water = brain.memory().strongest(StimulusKinds.WATER, gameTime);
            if (water.isEmpty()) return Status.FAILURE;
            PerceptionMemory.Memory w = water.get();
            double dx = mob.getX() - w.x(), dz = mob.getZ() - w.z();
            boolean close = dx * dx + dz * dz < 2.5 * 2.5 && Math.abs(mob.getY() - w.y()) < 2.5;
            if (close) {
                Movement.stop(mob);
                mob.getLookControl().setLookAt(w.x(), w.y(), w.z());
                brain.setActionTimer(gameTime + DRINK_TICKS);
                return Status.RUNNING;
            }
            if (Movement.isDone(mob)
                    && !Movement.moveTo(mob, w.x(), w.y() + 1, w.z(), 1.0)) {
                // No hay camino: se olvida de esa agua y buscara otra.
                brain.memory().forgetSource(w.sourceKey());
                return Status.FAILURE;
            }
            return Status.RUNNING;
        }
    }
}
