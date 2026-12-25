package dev.quickening.api.world;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.core.EcoMath;
import dev.quickening.api.decision.UtilityReasoner;
import dev.quickening.api.need.Needs;
import dev.quickening.api.perception.Sense;
import dev.quickening.api.perception.Stimulus;
import dev.quickening.api.perception.StimulusKinds;
import dev.quickening.api.schedule.ThinkScheduler;
import dev.quickening.api.species.PerceptionProfile;
import dev.quickening.api.world.behavior.ActionBehavior;
import dev.quickening.api.world.behavior.Behaviors;
import dev.quickening.api.world.behavior.Posture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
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
     * Solo para pruebas: con {@code -Dquickening.debug.alwaysThink=true} todas las criaturas piensan
     * como si hubiera un jugador al lado, aunque no haya ninguno conectado.
     */
    private static final boolean ALWAYS_THINK = Boolean.getBoolean("quickening.debug.alwaysThink");

    private static volatile ThinkScheduler scheduler = ThinkScheduler.DEFAULT;

    public static void setScheduler(ThinkScheduler newScheduler) {
        scheduler = newScheduler;
    }

    static void onEntityTick(EntityTickEvent.Post event) {
        Entity entity = event.getEntity();
        Level level = entity.level();
        if (level.isClientSide() || !(entity instanceof Mob mob) || !mob.isAlive()) return;
        // Sin especie (o con su interruptor apagado en la configuracion) se queda con la IA de Minecraft.
        SpeciesBinding species = QuickeningSpecies.get(mob.getType()).orElse(null);
        if (species == null) return;
        CreatureState state = mob.getData(QuickeningAttachments.CREATURE);
        EcoBrain brain = state.brain();
        if (brain == null) {
            // Se creo cuando su interruptor estaba apagado: ahora le toca cerebro.
            state.rebind(species.profile());
            brain = state.brain();
            if (brain == null) return;
        }

        // Reflejos de cada tick: no son decisiones, son el cuerpo (flotar, el vuelo del murcielago).
        Reflexes.tick(mob);

        long now = level.getGameTime();
        boolean urgent = state.consumeUrgent();
        if (!urgent) {
            Player nearest = level.getNearestPlayer(mob, PLAYER_SEARCH_RANGE);
            double distSq = ALWAYS_THINK ? 0.0 : nearest == null ? Double.MAX_VALUE : mob.distanceToSqr(nearest);
            if (!scheduler.shouldThink(mob.getId(), now, distSq)) return;
        }
        think(mob, state, brain, now);
    }

    private static void think(Mob mob, CreatureState state, EcoBrain current, long now) {
        SpeciesBinding binding = QuickeningSpecies.get(mob.getType()).orElse(null);
        if (binding == null) return;
        if (current.species() != binding.profile()) {
            // La especie cambio (por ejemplo, con /reload): se rehace el cerebro conservando lo importante.
            state.rebind(binding.profile());
        }
        final EcoBrain brain = state.brain();
        if (brain == null) return;
        Individuals.genesOf(mob); // si es nuevo, nace con los suyos
        applyHungerWeakness(mob, brain);
        perceive(mob, brain, binding, now);
        perceiveBlocks(mob, brain, binding.blocks(), now);
        if (binding.senses(SpeciesBinding.LIGHT)) WorldSenses.perceiveLights(mob, brain, now);
        updateSafety(brain, now);
        PackLogic.shareWithGroup(mob, brain, now);

        EcoId before = brain.currentActionId();
        float dayTime = dayTime(mob.level());
        UtilityReasoner.Decision decision = brain.think(new WorldDecisionContext(brain, mob, now, dayTime));
        EcoId after = decision == null ? null : decision.id();

        if (before != null && !before.equals(after)) {
            Behaviors.get(before).ifPresent(b -> b.stop(mob, brain));
        }
        if (after == null) {
            Posture.adjust(mob, Posture.Settle.STANDING, now);
            return;
        }
        Optional<ActionBehavior> behavior = Behaviors.get(after);
        if (behavior.isEmpty()) {
            Posture.adjust(mob, Posture.Settle.NO, now);
            return;
        }
        if (!after.equals(before)) {
            behavior.get().start(mob, brain);
            state.behaviorSeconds(now); // reinicia el reloj del comportamiento
        }
        // Lo primero es ponerse comodo: lo que iba a hacer ahi espera
        if (Posture.adjust(mob, behavior.get().settles(mob, brain), now)) return;
        ActionBehavior.Status status = behavior.get().tick(mob, brain, now, state.behaviorSeconds(now));
        if (status != ActionBehavior.Status.RUNNING) {
            behavior.get().stop(mob, brain);
            brain.finishCurrentAction(now);
        }
    }

    /** Cuantos sitios al azar mira en cada pensamiento buscando bloques que le interesen. */
    private static final int BLOCK_SAMPLES = 12;
    /** Radio de las miradas cercanas. */
    private static final int NEAR_BLOCK_RANGE = 6;
    /** Marca para distinguir bloques de entidades en la memoria. */
    private static final long BLOCK_KEY_FLAG = 1L << 63;
    /** Lugares del mismo tipo a menos de esta distancia se recuerdan como uno solo. */
    private static final float PLACE_MERGE_RADIUS = 8f;
    /** Vida media de los recuerdos de lugares, en segundos. */
    private static final float PLACE_HALF_LIFE = 300f;

    /** Clave de memoria de un bloque (nunca coincide con la de una entidad). */
    public static long blockKey(BlockPos pos) {
        return pos.asLong() | BLOCK_KEY_FLAG;
    }

    /**
     * Mira unos cuantos sitios al azar a su alrededor buscando bloques que le interesen (agua...).
     * De cada tipo solo recuerda el mas cercano que encuentre en cada pensamiento, para no llenar
     * la memoria de bloques. Con el tiempo, los sitios al azar cubren todo su alrededor.
     */
    private static void perceiveBlocks(Mob mob, EcoBrain brain, BlockClassifier blocks, long now) {
        if (blocks.isEmpty()) return;
        PerceptionProfile p = brain.species().perception();
        int range = (int) Math.max(4, p.sightRange());
        Level level = mob.level();
        BlockPos origin = mob.blockPosition();
        var random = mob.getRandom();
        java.util.Map<EcoId, BlockPos> nearest = new java.util.HashMap<>(2);
        java.util.Map<EcoId, Double> nearestDist = new java.util.HashMap<>(2);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int near = Math.min(range, NEAR_BLOCK_RANGE);
        for (int i = 0; i < BLOCK_SAMPLES; i++) {
            // La mitad de las miradas, cerca: lo que tiene al lado lo ve antes que lo lejano.
            int r = (i % 2 == 0) ? near : range;
            int dx = random.nextInt(r * 2 + 1) - r;
            int dz = random.nextInt(r * 2 + 1) - r;
            // Recorre una columna corta de arriba abajo alrededor de la altura de la criatura.
            for (int dy = 3; dy >= -5; dy--) {
                cursor.set(origin.getX() + dx, origin.getY() + dy, origin.getZ() + dz);
                if (!level.isLoaded(cursor)) break;
                EcoId kind = blocks.classify(level.getBlockState(cursor));
                if (kind == null) continue;
                double d = cursor.distSqr(origin);
                Double best = nearestDist.get(kind);
                if (best == null || d < best) {
                    nearestDist.put(kind, d);
                    nearest.put(kind, cursor.immutable());
                }
                break;
            }
        }
        nearest.forEach((kind, pos) -> {
            double dist = Math.sqrt(nearestDist.get(kind));
            float intensity = 0.7f * (1f - (float) (dist / (range * 1.75)));
            // Los lugares se recuerdan varios minutos y los cercanos entre si cuentan como uno solo.
            brain.memory().rememberPlace(new Stimulus(kind, blockKey(pos), Sense.SIGHT, pos.getX() + 0.5, pos.getY(),
                    pos.getZ() + 0.5, EcoMath.clamp01(Math.max(0.15f, intensity)), now), PLACE_MERGE_RADIUS, PLACE_HALF_LIFE);
        });
    }

    private static final Identifier HUNGER_SPEED = Identifier.fromNamespaceAndPath(dev.quickening.api.QuickeningApiMod.MOD_ID, "hunger_speed");
    private static final Identifier HUNGER_STRENGTH = Identifier.fromNamespaceAndPath(dev.quickening.api.QuickeningApiMod.MOD_ID, "hunger_strength");
    /** A partir de esta hambre el animal empieza a debilitarse. */
    private static final float WEAKNESS_START = 0.6f;
    /** Con hambre maxima: 30 % mas lento y 40 % menos fuerza al morder o golpear. */
    private static final double MAX_SLOWDOWN = 0.3, MAX_WEAKNESS = 0.4;

    /** Cuanta mas hambre, mas lento y mas debil. Se recalcula al pensar, en pasos de un 10 %. */
    static void applyHungerWeakness(Mob mob, EcoBrain brain) {
        float hunger = brain.needs().get(Needs.HUNGER);
        double w = Math.round(EcoMath.clamp01((hunger - WEAKNESS_START) / (1f - WEAKNESS_START)) * 10) / 10.0;
        setModifier(mob.getAttribute(Attributes.MOVEMENT_SPEED), HUNGER_SPEED, -MAX_SLOWDOWN * w);
        setModifier(mob.getAttribute(Attributes.ATTACK_DAMAGE), HUNGER_STRENGTH, -MAX_WEAKNESS * w);
    }

    private static void setModifier(AttributeInstance attribute, Identifier id, double amount) {
        if (attribute == null) return;
        if (amount == 0.0) {
            attribute.removeModifier(id);
            return;
        }
        AttributeModifier current = attribute.getModifier(id);
        if (current == null || current.amount() != amount) {
            attribute.addOrUpdateTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    /** Mira alrededor y anota lo que ve, oye y huele. */
    private static void perceive(Mob mob, EcoBrain brain, SpeciesBinding binding, long now) {
        PerceptionProfile p = brain.species().perception();
        EcoId doing = brain.currentActionId();
        float factor = doing == null ? 1f : Behaviors.get(doing).map(ActionBehavior::perceptionFactor).orElse(1f);
        double range = p.maxRange() * factor;
        AABB box = mob.getBoundingBox().inflate(range);
        // Por clase: asi las partes de otros animales se descartan sin mirar donde estan
        List<LivingEntity> nearby = mob.level().getEntitiesOfClass(LivingEntity.class, box, e -> e != mob && e.isAlive());
        int processed = 0;
        for (Entity other : nearby) {
            if (processed >= MAX_PERCEIVED) break;
            EcoId kind = binding.classifier().classify(mob, other);
            if (kind == null) continue;
            double dist = Math.sqrt(mob.distanceToSqr(other));
            Sense sense;
            float intensity;
            WorldVision.Seen seen = WorldVision.Seen.NO;
            if (dist <= p.sightRange() * factor && mob.getSensing().hasLineOfSight(other)) {
                seen = WorldVision.look(mob, binding, p, other, kind, dist, p.sightRange() * factor, now);
            }
            if (seen != WorldVision.Seen.NO) {
                sense = Sense.SIGHT;
                intensity = 1f - 0.7f * (float) (dist / Math.max(1f, p.sightRange() * factor));
                if (seen == WorldVision.Seen.UNKNOWN) {
                    // Lo ve, pero no sabe que es.
                    brain.perceive(new Stimulus(StimulusKinds.UNKNOWN, other.getId(), sense, other.getX(), other.getY(),
                            other.getZ(), EcoMath.clamp01(intensity * 0.8f), now));
                    processed++;
                    continue;
                }
                brain.memory().forget(StimulusKinds.UNKNOWN, other.getId());
            } else if (dist <= p.hearingRange() * factor && !other.isSteppingCarefully()) {
                sense = Sense.HEARING;
                intensity = 0.6f * (1f - (float) (dist / Math.max(1f, p.hearingRange() * factor)));
            } else if (dist <= p.smellRange() * factor) {
                sense = Sense.SMELL;
                intensity = 0.4f * (1f - (float) (dist / Math.max(1f, p.smellRange() * factor)));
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
        if (!(event.getEntity() instanceof Mob mob) || mob.level().isClientSide()) return;
        if (!mob.hasData(QuickeningAttachments.CREATURE)) return;
        CreatureState state = mob.getData(QuickeningAttachments.CREATURE);
        EcoBrain brain = state.brain();
        if (brain == null) return;
        Entity attacker = event.getSource().getEntity();
        long now = mob.level().getGameTime();
        if (attacker != null) {
            brain.perceive(new Stimulus(StimulusKinds.THREAT, attacker.getId(), Sense.TOUCH,
                    attacker.getX(), attacker.getY(), attacker.getZ(), 1f, now));
        }
        brain.needs().set(Needs.SAFETY, 1f);
        PackLogic.shareWithGroup(mob, brain, now);
        state.markUrgent();
    }

    /**
     * Cuanta hambre quita una presa, segun su tamano comparado con el del cazador: un conejo apenas
     * es un bocado para un oso, y una oveja llena a un lobo. Entre 0,15 y 1.
     */
    static float mealSize(Entity hunter, Entity prey) {
        double ratio = volume(prey) / Math.max(0.01, volume(hunter));
        return EcoMath.clamp((float) (0.15 + 0.75 * ratio), 0.15f, 1f);
    }

    private static double volume(Entity e) {
        return e.getBbWidth() * e.getBbWidth() * e.getBbHeight();
    }

    /** Cuando una criatura de Quickening mata a una de sus presas, come; su manada cercana tambien. */
    static void onDeath(LivingDeathEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        if (!(event.getSource().getEntity() instanceof Mob killer)) return;
        EcoBrain brain = QuickeningWorld.brainOf(killer).orElse(null);
        SpeciesBinding binding = QuickeningSpecies.get(killer.getType()).orElse(null);
        if (brain == null || binding == null) return;
        if (!StimulusKinds.PREY.equals(binding.classifier().classify(killer, event.getEntity()))) return;
        long now = killer.level().getGameTime();
        float meal = mealSize(killer, event.getEntity());
        brain.needs().satisfy(Needs.HUNGER, meal);
        brain.needs().satisfy(Needs.CRAVING, meal);
        brain.memory().forgetSource(event.getEntity().getId());
        // Solo se reparte una presa grande (mas que el cazador): un conejo se lo come uno solo.
        if (volume(event.getEntity()) < volume(killer)) return;
        float shared = meal * 0.6f;
        for (Entity kin : PackLogic.kinInMemory(killer, brain, now)) {
            if (kin.distanceToSqr(killer) > 16 * 16) continue;
            QuickeningWorld.brainOf(kin).ifPresent(b -> {
                b.needs().satisfy(Needs.HUNGER, shared);
                b.memory().forgetSource(event.getEntity().getId());
            });
        }
    }

    /** Hora del dia de 0 a 1 (0 amanecer, 0.25 mediodia). */
    static float dayTime(Level level) {
        return (Math.floorMod(level.getDefaultClockTime(), 24000L)) / 24000f;
    }
}
