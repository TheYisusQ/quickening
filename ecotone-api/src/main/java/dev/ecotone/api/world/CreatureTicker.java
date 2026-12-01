package dev.ecotone.api.world;

import dev.ecotone.api.brain.EcoBrain;
import dev.ecotone.api.core.EcoId;
import dev.ecotone.api.core.EcoMath;
import dev.ecotone.api.decision.UtilityReasoner;
import dev.ecotone.api.need.Needs;
import dev.ecotone.api.perception.Sense;
import dev.ecotone.api.perception.Stimulus;
import dev.ecotone.api.perception.StimulusKinds;
import dev.ecotone.api.schedule.ThinkScheduler;
import dev.ecotone.api.species.PerceptionProfile;
import dev.ecotone.api.world.behavior.ActionBehavior;
import dev.ecotone.api.world.behavior.Behaviors;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.List;
import java.util.Optional;

/**
 * Hace funcionar el motor en el mundo: en cada tick decide que criaturas piensan, les pasa lo que
 * perciben, elige accion y ejecuta su comportamiento.
 */
public final class CreatureTicker {
    private CreatureTicker() {}

    /** Mas alla de esta distancia a cualquier jugador la criatura no piensa. */
    private static final double PLAYER_SEARCH_RANGE = 160.0;
    /** Maximo de entidades que se miran en cada pensamiento, para acotar el coste. */
    private static final int MAX_PERCEIVED = 24;

    /**
     * Solo para pruebas: con {@code -Decotone.debug.alwaysThink=true} todas las criaturas piensan
     * como si hubiera un jugador al lado, aunque no haya ninguno conectado.
     */
    private static final boolean ALWAYS_THINK = Boolean.getBoolean("ecotone.debug.alwaysThink");

    private static volatile ThinkScheduler scheduler = ThinkScheduler.DEFAULT;

    public static void setScheduler(ThinkScheduler newScheduler) {
        scheduler = newScheduler;
    }

    static void onJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof PathfinderMob mob)) return;
        Optional<SpeciesBinding> binding = EcotoneSpecies.get(mob.getType());
        if (binding.isEmpty()) return;
        CreatureState state = mob.getData(EcotoneAttachments.CREATURE);
        if (!state.vanillaAiRemoved()) {
            mob.goalSelector.removeAllGoals(binding.get().keepVanillaGoal().negate());
            state.setVanillaAiRemoved();
        }
    }

    static void onEntityTick(EntityTickEvent.Post event) {
        Entity entity = event.getEntity();
        Level level = entity.level();
        if (level.isClientSide() || !(entity instanceof PathfinderMob mob) || !mob.isAlive()) return;
        if (!mob.hasData(EcotoneAttachments.CREATURE)) {
            // Primera vez que la vemos (por ejemplo, entidades que ya existian antes de instalar el mod).
            if (EcotoneSpecies.get(mob.getType()).isEmpty()) return;
        }
        CreatureState state = mob.getData(EcotoneAttachments.CREATURE);
        EcoBrain brain = state.brain();
        if (brain == null) return;

        long now = level.getGameTime();
        boolean urgent = state.consumeUrgent();
        if (!urgent) {
            Player nearest = level.getNearestPlayer(mob, PLAYER_SEARCH_RANGE);
            double distSq = ALWAYS_THINK ? 0.0 : nearest == null ? Double.MAX_VALUE : mob.distanceToSqr(nearest);
            if (!scheduler.shouldThink(mob.getId(), now, distSq)) return;
        }
        think(mob, state, brain, now);
    }

    private static void think(PathfinderMob mob, CreatureState state, EcoBrain brain, long now) {
        SpeciesBinding binding = EcotoneSpecies.get(mob.getType()).orElse(null);
        if (binding == null) return;
        perceive(mob, brain, binding, now);
        updateSafety(brain, now);

        EcoId before = brain.currentActionId();
        float dayTime = dayTime(mob.level());
        UtilityReasoner.Decision decision = brain.think(new WorldDecisionContext(brain, mob, now, dayTime));
        EcoId after = decision == null ? null : decision.id();

        if (before != null && !before.equals(after)) {
            Behaviors.get(before).ifPresent(b -> b.stop(mob, brain));
        }
        if (after == null) return;
        Optional<ActionBehavior> behavior = Behaviors.get(after);
        if (behavior.isEmpty()) return;
        if (!after.equals(before)) {
            behavior.get().start(mob, brain);
            state.behaviorSeconds(now); // reinicia el reloj del comportamiento
        }
        ActionBehavior.Status status = behavior.get().tick(mob, brain, now, state.behaviorSeconds(now));
        if (status != ActionBehavior.Status.RUNNING) {
            behavior.get().stop(mob, brain);
            brain.finishCurrentAction(now);
        }
    }

    /** Mira alrededor y anota lo que ve, oye y huele. */
    private static void perceive(PathfinderMob mob, EcoBrain brain, SpeciesBinding binding, long now) {
        PerceptionProfile p = brain.species().perception();
        double range = p.maxRange();
        AABB box = mob.getBoundingBox().inflate(range);
        List<Entity> nearby = mob.level().getEntities(mob, box, e -> e instanceof LivingEntity && e.isAlive());
        int processed = 0;
        for (Entity other : nearby) {
            if (processed >= MAX_PERCEIVED) break;
            EcoId kind = binding.classifier().classify(mob, other);
            if (kind == null) continue;
            double dist = Math.sqrt(mob.distanceToSqr(other));
            Sense sense;
            float intensity;
            if (dist <= p.sightRange() && mob.getSensing().hasLineOfSight(other)) {
                sense = Sense.SIGHT;
                intensity = 1f - 0.7f * (float) (dist / Math.max(1f, p.sightRange()));
            } else if (dist <= p.hearingRange() && !other.isSteppingCarefully()) {
                sense = Sense.HEARING;
                intensity = 0.6f * (1f - (float) (dist / Math.max(1f, p.hearingRange())));
            } else if (dist <= p.smellRange()) {
                sense = Sense.SMELL;
                intensity = 0.4f * (1f - (float) (dist / Math.max(1f, p.smellRange())));
            } else {
                continue;
            }
            brain.perceive(new Stimulus(kind, other.getId(), sense, other.getX(), other.getY(), other.getZ(),
                    EcoMath.clamp01(intensity), now));
            processed++;
        }
    }

    /** La inseguridad sigue a la amenaza mas fuerte que recuerda y baja despacio cuando no hay ninguna. */
    private static void updateSafety(EcoBrain brain, long now) {
        float threat = brain.memory().strongestConfidence(StimulusKinds.THREAT, now);
        float current = brain.needs().get(Needs.SAFETY);
        brain.needs().set(Needs.SAFETY, Math.max(threat, current - 0.02f));
    }

    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof PathfinderMob mob) || mob.level().isClientSide()) return;
        if (!mob.hasData(EcotoneAttachments.CREATURE)) return;
        CreatureState state = mob.getData(EcotoneAttachments.CREATURE);
        EcoBrain brain = state.brain();
        if (brain == null) return;
        Entity attacker = event.getSource().getEntity();
        long now = mob.level().getGameTime();
        if (attacker != null) {
            brain.perceive(new Stimulus(StimulusKinds.THREAT, attacker.getId(), Sense.TOUCH,
                    attacker.getX(), attacker.getY(), attacker.getZ(), 1f, now));
        }
        brain.needs().set(Needs.SAFETY, 1f);
        state.markUrgent();
    }

    /** Hora del dia de 0 a 1 (0 amanecer, 0.25 mediodia). */
    static float dayTime(Level level) {
        return (Math.floorMod(level.getDefaultClockTime(), 24000L)) / 24000f;
    }
}
