package dev.quickening.api.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.decision.DecisionContext;
import dev.quickening.api.decision.Input;
import dev.quickening.api.decision.Inputs;
import dev.quickening.api.personality.Trait;
import dev.quickening.api.world.PackLogic;
import dev.quickening.api.world.WorldDecisionContext;
import dev.quickening.api.world.behavior.BasicBehaviors;

import java.util.Locale;
import java.util.Map;

/**
 * Entradas que se pueden escribir en JSON. Cada una tiene un {@code "type"} y sus campos:
 *
 * <pre>
 * {"type": "need", "need": "quickening:hunger"}
 * {"type": "trait", "trait": "boldness"}
 * {"type": "stimulus", "kind": "quickening:threat"}      confianza del recuerdo mas fuerte
 * {"type": "knows", "kind": "quickening:prey"}           1 si recuerda alguno
 * {"type": "proximity", "kind": "quickening:threat", "range": 16}
 * {"type": "night"} / {"type": "day_time"}
 * {"type": "constant", "value": 0.5}
 * {"type": "is_current", "action": "quickening:hunt"}
 * {"type": "leader_far", "range": 16}                 lejos del lider de la manada (0 si es el lider)
 * {"type": "in_love"} / "tempted" / "is_baby" / "has_parent_nearby" / "hurt_recently" / "air_low"
 * {"type": "temperature"}                             calor del bioma (0 helado, 0,4 llanura, 1 desierto)
 * {"type": "pheromone", "pheromone": "quickening:mark", "foreign": true}
 * {"type": "cooldown", "action": "...", "seconds": 60}
 * {"type": "kin_doing", "action": "...", "range": 16}
 * {"type": "entity_near", "entity": "#minecraft:boat", "range": 24}
 * {"type": "data", "key": "mod:clave"}
 * {"type": "not", "input": {...}}                     1 - la otra entrada
 * {"type": "lost", "kind": "quickening:prey", "seconds": 3}   1 si lo recuerda pero hace rato que no lo nota
 * {"type": "target_in_water", "kind": "quickening:prey"}      1 si lo que mas recuerda de ese tipo esta en el agua
 * {"type": "dimension", "dimension": "minecraft:overworld"}
 * {"type": "difficulty"} / "moon_phase" / "light_level" / "daylight_burns" / "sun_exposed" / "on_fire"
 * {"type": "in_water"} / "holding_ranged"
 * {"type": "looked_at", "range": 24, "cone": 0.9}      1 si un jugador le esta mirando
 * {"type": "target_visibility", "kind": "quickening:prey"}   lo facil que es ver a esa presa (luz, sigilo)
 * </pre>
 */
public sealed interface InputSpec extends Input {
    String type();

    record Need(EcoId need) implements InputSpec {
        public String type() { return "need"; }
        public float read(DecisionContext ctx) { return ctx.needs().get(need); }
    }

    record TraitInput(Trait trait) implements InputSpec {
        public String type() { return "trait"; }
        public float read(DecisionContext ctx) { return ctx.personality().get(trait); }
    }

    record StimulusInput(EcoId kind) implements InputSpec {
        public String type() { return "stimulus"; }
        public float read(DecisionContext ctx) { return ctx.memory().strongestConfidence(kind, ctx.gameTime()); }
    }

    record Knows(EcoId kind) implements InputSpec {
        public String type() { return "knows"; }
        public float read(DecisionContext ctx) { return ctx.memory().strongestConfidence(kind, ctx.gameTime()) > 0f ? 1f : 0f; }
    }

    record Proximity(EcoId kind, float range) implements InputSpec {
        public String type() { return "proximity"; }
        public float read(DecisionContext ctx) { return Inputs.proximity(kind, range).read(ctx); }
    }

    record Night() implements InputSpec {
        public String type() { return "night"; }
        public float read(DecisionContext ctx) { return Inputs.night().read(ctx); }
    }

    record DayTime() implements InputSpec {
        public String type() { return "day_time"; }
        public float read(DecisionContext ctx) { return ctx.dayTime(); }
    }

    record Constant(float value) implements InputSpec {
        public String type() { return "constant"; }
        public float read(DecisionContext ctx) { return value; }
    }

    record IsCurrent(EcoId action) implements InputSpec {
        public String type() { return "is_current"; }
        public float read(DecisionContext ctx) { return action.equals(ctx.brain().currentActionId()) ? 1f : 0f; }
    }

    /** La mayor de varias entradas: "le han atacado O hay alguien cerca", por ejemplo. */
    record Any(java.util.List<InputSpec> inputs) implements InputSpec {
        public String type() { return "any"; }
        public float read(DecisionContext ctx) {
            float best = 0f;
            for (InputSpec i : inputs) best = Math.max(best, i.read(ctx));
            return best;
        }
    }

    /**
     * Cuanto huele a una feromona donde esta el animal, de 0 a 1:
     * {@code {"type": "pheromone", "pheromone": "quickening:alarm"}}.
     */
    record Pheromone(EcoId pheromone, boolean foreign) implements InputSpec {
        public String type() { return "pheromone"; }
        public float read(DecisionContext ctx) {
            if (!(ctx instanceof WorldDecisionContext w)
                    || !(w.mob().level() instanceof net.minecraft.server.level.ServerLevel server)) return 0f;
            var kind = dev.quickening.api.QuickeningRegistries.PHEROMONES.get(pheromone).orElse(null);
            if (kind == null) return 0f;
            var pos = w.mob().blockPosition();
            float v = foreign
                    ? dev.quickening.api.pheromone.PheromoneWorld.smellForeign(server, pos, kind,
                            PackLogic.groupKey(w.mob(), w.brain(), w.gameTime()))
                    : dev.quickening.api.pheromone.PheromoneWorld.smell(server, pos, kind);
            return 1f - (float) Math.exp(-v);
        }
    }

    /**
     * Si ya paso el descanso de una accion: 0 justo al terminarla, sube hasta 1 en {@code seconds}
     * segundos (1 tambien mientras la hace y si nunca la hizo). Para que algo no se repita sin parar:
     * {@code {"type": "cooldown", "action": "quickening_wildlife:howl", "seconds": 90}}.
     */
    record Cooldown(EcoId action, float seconds) implements InputSpec {
        public String type() { return "cooldown"; }
        public float read(DecisionContext ctx) {
            if (action.equals(ctx.brain().currentActionId())) return 1f;
            float since = ctx.brain().secondsSince(action, ctx.gameTime());
            return seconds <= 0f ? 1f : Math.min(1f, since / seconds);
        }
    }

    /**
     * 1 si alguno de los suyos que recuerda, a menos de {@code range} bloques, esta haciendo esa
     * accion: {@code {"type": "kin_doing", "action": "quickening_wildlife:watch", "range": 16}}.
     */
    record KinDoing(EcoId action, float range) implements InputSpec {
        public String type() { return "kin_doing"; }
        public float read(DecisionContext ctx) {
            if (!(ctx instanceof WorldDecisionContext w)) return 0f;
            for (var kin : PackLogic.kinInMemory(w.mob(), w.brain(), w.gameTime())) {
                if (kin.distanceToSqr(w.mob()) > range * range) continue;
                var other = dev.quickening.api.world.QuickeningWorld.brainOf(kin).orElse(null);
                if (other != null && action.equals(other.currentActionId())) return 1f;
            }
            return 0f;
        }
    }

    /**
     * Cercania a la entidad mas proxima de un tipo o etiqueta, de 0 (fuera de alcance) a 1 (encima):
     * {@code {"type": "entity_near", "entity": "#minecraft:boat", "range": 24}}.
     */
    record EntityNear(String entity, float range) implements InputSpec {
        public String type() { return "entity_near"; }
        public float read(DecisionContext ctx) {
            if (!(ctx instanceof WorldDecisionContext w)) return 0f;
            var mob = w.mob();
            java.util.function.Predicate<net.minecraft.world.entity.EntityType<?>> match = matcher(entity);
            double best = Double.MAX_VALUE;
            for (var e : mob.level().getEntities(mob, mob.getBoundingBox().inflate(range), e -> match.test(e.getType()))) {
                best = Math.min(best, e.distanceToSqr(mob));
            }
            return best == Double.MAX_VALUE ? 0f : (float) Math.max(0.0, 1.0 - Math.sqrt(best) / range);
        }

        public static java.util.function.Predicate<net.minecraft.world.entity.EntityType<?>> matcher(String entity) {
            if (entity.startsWith("#")) {
                var tag = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE,
                        net.minecraft.resources.Identifier.parse(entity.substring(1)));
                return t -> t.builtInRegistryHolder().is(tag);
            }
            var id = net.minecraft.resources.Identifier.parse(entity);
            return t -> id.equals(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(t));
        }
    }

    /**
     * Un numero guardado en los datos de la entidad, de 0 a 1. Para que los mods de contenido pasen
     * estados propios a las decisiones: {@code {"type": "data", "key": "quickening_wildlife:cache"}}.
     */
    record Data(String key) implements InputSpec {
        public String type() { return "data"; }
        public float read(DecisionContext ctx) {
            if (!(ctx instanceof WorldDecisionContext w)) return 0f;
            return Math.max(0f, Math.min(1f, w.mob().getPersistentData().getFloatOr(key, 0f)));
        }
    }

    /** Lo contrario de otra entrada: {@code {"type": "not", "input": {"type": "raining"}}}. */
    record Not(InputSpec input) implements InputSpec {
        public String type() { return "not"; }
        public float read(DecisionContext ctx) { return 1f - Math.max(0f, Math.min(1f, input.read(ctx))); }
    }

    /**
     * 1 si recuerda algo de ese tipo pero no lo ha notado (ni visto, ni oido, ni olido) en los
     * ultimos {@code seconds} segundos: le ha perdido el rastro. Para buscarlo donde lo noto por
     * ultima vez: {@code {"type": "lost", "kind": "quickening:prey", "seconds": 3}}.
     */
    record Lost(EcoId kind, float seconds) implements InputSpec {
        public String type() { return "lost"; }
        public float read(DecisionContext ctx) {
            return ctx.memory().strongest(kind, ctx.gameTime())
                    .map(m -> (ctx.gameTime() - m.lastTime()) / 20f >= seconds ? 1f : 0f)
                    .orElse(0f);
        }
    }

    /** 1 si lo que mas recuerda de ese tipo esta ahora en el agua (la presa que nada, para un ahogado). */
    record TargetInWater(EcoId kind) implements InputSpec {
        public String type() { return "target_in_water"; }
        public float read(DecisionContext ctx) {
            if (!(ctx instanceof WorldDecisionContext w)) return 0f;
            return ctx.memory().strongest(kind, ctx.gameTime())
                    .filter(m -> m.sourceKey() >= 0 && m.sourceKey() <= Integer.MAX_VALUE)
                    .map(m -> w.mob().level().getEntity((int) m.sourceKey()))
                    .map(e -> e.isInWater() ? 1f : 0f)
                    .orElse(0f);
        }
    }

    /** 1 si esta en esa dimension: {@code {"type": "dimension", "dimension": "minecraft:the_nether"}}. */
    record DimensionIs(String dimension) implements InputSpec {
        public String type() { return "dimension"; }
        public float read(DecisionContext ctx) {
            if (!(ctx instanceof WorldDecisionContext w)) return 0f;
            return w.mob().level().dimension().identifier().toString().equals(dimension) ? 1f : 0f;
        }
    }

    /**
     * 1 si algun jugador le esta mirando (cerca del centro de su vista y sin nada en medio):
     * {@code {"type": "looked_at", "range": 24, "cone": 0.9}}.
     */
    record LookedAt(float range, float cone) implements InputSpec {
        public String type() { return "looked_at"; }
        public float read(DecisionContext ctx) {
            if (!(ctx instanceof WorldDecisionContext w)) return 0f;
            return dev.quickening.api.world.WorldEnvironment.lookedAt(w.mob(), range, cone) ? 1f : 0f;
        }
    }

    /**
     * Lo facil que es ver ahora a lo que mas recuerda de ese tipo, de 0 a 1: luz donde esta, si se mueve,
     * si va agachado, invisibilidad y armadura ({@code {"type": "target_visibility", "kind": "quickening:prey"}}).
     * 0 si no recuerda nada.
     */
    record TargetVisibility(EcoId kind) implements InputSpec {
        public String type() { return "target_visibility"; }
        public float read(DecisionContext ctx) {
            if (!(ctx instanceof WorldDecisionContext w)) return 0f;
            return ctx.memory().strongest(kind, ctx.gameTime())
                    .filter(m -> m.sourceKey() >= 0 && m.sourceKey() <= Integer.MAX_VALUE)
                    .map(m -> w.mob().level().getEntity((int) m.sourceKey()))
                    .map(e -> dev.quickening.api.world.WorldVision.visibility(w.mob(),
                            dev.quickening.api.world.QuickeningSpecies.get(w.mob().getType())
                                    .map(b -> b.vision().nightVisionOrDefault()).orElse(0.3f), e))
                    .orElse(0f);
        }
    }

    record LeaderFar(float range) implements InputSpec {
        public String type() { return "leader_far"; }
        public float read(DecisionContext ctx) {
            if (!(ctx instanceof WorldDecisionContext w)) return 0f;
            return PackLogic.leaderDistance(w.mob(), w.brain(), w.gameTime())
                    .map(d -> (float) Math.min(1.0, Math.max(0.0, (d - 6.0) / range)))
                    .orElse(0f);
        }
    }

    /**
     * Entradas que miran el mundo: {@code in_love} (enamorada y con pareja cerca), {@code tempted}
     * (un jugador cerca con su comida en la mano, segun lo cerca que este), {@code is_baby},
     * {@code hurt_recently} (le han atacado hace unos segundos) y {@code air_low} (se esta
     * quedando sin aire).
     */
    record World(String name) implements InputSpec {
        public String type() { return name; }
        public float read(DecisionContext ctx) {
            if (!(ctx instanceof WorldDecisionContext w)) return 0f;
            var mob = w.mob();
            return switch (name) {
                case "in_love" -> BasicBehaviors.findMate(mob, 8) != null ? 1f : 0f;
                case "tempted" -> {
                    var player = BasicBehaviors.findTempter(mob, 10);
                    yield player == null ? 0f : (float) Math.max(0.0, 1.0 - Math.sqrt(mob.distanceToSqr(player)) / 10.0);
                }
                case "is_baby" -> mob.isBaby() ? 1f : 0f;
                case "has_parent_nearby" -> BasicBehaviors.findParent(mob, 12) != null ? 1f : 0f;
                case "hurt_recently" -> BasicBehaviors.recentAttacker(mob) != null ? 1f : 0f;
                case "has_nectar" -> mob instanceof net.minecraft.world.entity.animal.bee.Bee b && b.hasNectar() ? 1f : 0f;
                case "raining" -> mob.level().isRainingAt(mob.blockPosition()) ? 1f : 0f;
                case "has_egg" -> mob instanceof net.minecraft.world.entity.animal.turtle.Turtle t && t.hasEgg() ? 1f : 0f;
                case "holding_item" -> mob.getMainHandItem().isEmpty() ? 0f : 1f;
                case "in_sunlight" -> mob.level().isBrightOutside() && !mob.level().isRainingAt(mob.blockPosition())
                        && mob.level().canSeeSky(net.minecraft.core.BlockPos.containing(mob.getX(), mob.getEyeY(), mob.getZ())) ? 1f : 0f;
                case "temperature" -> Math.max(0f, Math.min(1f,
                        mob.level().getBiome(mob.blockPosition()).value().getBaseTemperature() / 2f));
                case "health_low" -> 1f - Math.max(0f, mob.getHealth() / mob.getMaxHealth());
                case "air_low" -> mob.getMaxAirSupply() <= 0 ? 0f
                        : 1f - Math.max(0f, (float) mob.getAirSupply() / mob.getMaxAirSupply());
                case "difficulty" -> dev.quickening.api.world.WorldEnvironment.difficulty(mob.level().getDifficulty());
                case "moon_phase" -> dev.quickening.api.world.WorldEnvironment.moonFullness(mob.level());
                case "light_level" -> dev.quickening.api.world.WorldEnvironment.lightLevel(mob);
                case "daylight_burns" -> dev.quickening.api.world.WorldEnvironment.daylightBurns(mob) ? 1f : 0f;
                case "sun_exposed" -> dev.quickening.api.world.WorldEnvironment.sunExposed(mob) ? 1f : 0f;
                case "on_fire" -> mob.isOnFire() ? 1f : 0f;
                case "in_water" -> mob.isInWater() ? 1f : 0f;
                case "holding_ranged" -> dev.quickening.api.world.behavior.Combat.holdsRangedWeapon(mob) ? 1f : 0f;
                default -> 0f;
            };
        }
    }

    Codec<Trait> TRAIT_CODEC = Codec.STRING.xmap(s -> Trait.valueOf(s.toUpperCase(Locale.ROOT)),
            t -> t.name().toLowerCase(Locale.ROOT));

    Map<String, MapCodec<? extends InputSpec>> TYPES = Map.ofEntries(
            Map.entry("need", RecordCodecBuilder.<Need>mapCodec(i -> i.group(EcoCodecs.ID.fieldOf("need").forGetter(Need::need)).apply(i, Need::new))),
            Map.entry("trait", RecordCodecBuilder.<TraitInput>mapCodec(i -> i.group(TRAIT_CODEC.fieldOf("trait").forGetter(TraitInput::trait)).apply(i, TraitInput::new))),
            Map.entry("stimulus", RecordCodecBuilder.<StimulusInput>mapCodec(i -> i.group(EcoCodecs.ID.fieldOf("kind").forGetter(StimulusInput::kind)).apply(i, StimulusInput::new))),
            Map.entry("knows", RecordCodecBuilder.<Knows>mapCodec(i -> i.group(EcoCodecs.ID.fieldOf("kind").forGetter(Knows::kind)).apply(i, Knows::new))),
            Map.entry("proximity", RecordCodecBuilder.<Proximity>mapCodec(i -> i.group(
                    EcoCodecs.ID.fieldOf("kind").forGetter(Proximity::kind),
                    Codec.FLOAT.optionalFieldOf("range", 16f).forGetter(Proximity::range)).apply(i, Proximity::new))),
            Map.entry("night", MapCodec.unit(new Night())),
            Map.entry("day_time", MapCodec.unit(new DayTime())),
            Map.entry("constant", RecordCodecBuilder.<Constant>mapCodec(i -> i.group(Codec.FLOAT.fieldOf("value").forGetter(Constant::value)).apply(i, Constant::new))),
            Map.entry("is_current", RecordCodecBuilder.<IsCurrent>mapCodec(i -> i.group(EcoCodecs.ID.fieldOf("action").forGetter(IsCurrent::action)).apply(i, IsCurrent::new))),
            Map.entry("leader_far", RecordCodecBuilder.<LeaderFar>mapCodec(i -> i.group(Codec.FLOAT.optionalFieldOf("range", 16f).forGetter(LeaderFar::range)).apply(i, LeaderFar::new))),
            Map.entry("in_love", MapCodec.unit(new World("in_love"))),
            Map.entry("tempted", MapCodec.unit(new World("tempted"))),
            Map.entry("is_baby", MapCodec.unit(new World("is_baby"))),
            Map.entry("has_parent_nearby", MapCodec.unit(new World("has_parent_nearby"))),
            Map.entry("hurt_recently", MapCodec.unit(new World("hurt_recently"))),
            Map.entry("air_low", MapCodec.unit(new World("air_low"))),
            Map.entry("health_low", MapCodec.unit(new World("health_low"))),
            Map.entry("has_egg", MapCodec.unit(new World("has_egg"))),
            Map.entry("has_nectar", MapCodec.unit(new World("has_nectar"))),
            Map.entry("raining", MapCodec.unit(new World("raining"))),
            Map.entry("holding_item", MapCodec.unit(new World("holding_item"))),
            Map.entry("pheromone", RecordCodecBuilder.<Pheromone>mapCodec(i -> i.group(
                    EcoCodecs.ID.fieldOf("pheromone").forGetter(Pheromone::pheromone),
                    Codec.BOOL.optionalFieldOf("foreign", false).forGetter(Pheromone::foreign)).apply(i, Pheromone::new))),
            Map.entry("cooldown", RecordCodecBuilder.<Cooldown>mapCodec(i -> i.group(
                    EcoCodecs.ID.fieldOf("action").forGetter(Cooldown::action),
                    Codec.FLOAT.fieldOf("seconds").forGetter(Cooldown::seconds)).apply(i, Cooldown::new))),
            Map.entry("kin_doing", RecordCodecBuilder.<KinDoing>mapCodec(i -> i.group(
                    EcoCodecs.ID.fieldOf("action").forGetter(KinDoing::action),
                    Codec.FLOAT.optionalFieldOf("range", 16f).forGetter(KinDoing::range)).apply(i, KinDoing::new))),
            Map.entry("entity_near", RecordCodecBuilder.<EntityNear>mapCodec(i -> i.group(
                    Codec.STRING.fieldOf("entity").forGetter(EntityNear::entity),
                    Codec.FLOAT.optionalFieldOf("range", 16f).forGetter(EntityNear::range)).apply(i, EntityNear::new))),
            Map.entry("data", RecordCodecBuilder.<Data>mapCodec(i -> i.group(
                    Codec.STRING.fieldOf("key").forGetter(Data::key)).apply(i, Data::new))),
            Map.entry("temperature", MapCodec.unit(new World("temperature"))),
            Map.entry("in_sunlight", MapCodec.unit(new World("in_sunlight"))),
            Map.entry("difficulty", MapCodec.unit(new World("difficulty"))),
            Map.entry("moon_phase", MapCodec.unit(new World("moon_phase"))),
            Map.entry("light_level", MapCodec.unit(new World("light_level"))),
            Map.entry("daylight_burns", MapCodec.unit(new World("daylight_burns"))),
            Map.entry("sun_exposed", MapCodec.unit(new World("sun_exposed"))),
            Map.entry("on_fire", MapCodec.unit(new World("on_fire"))),
            Map.entry("in_water", MapCodec.unit(new World("in_water"))),
            Map.entry("holding_ranged", MapCodec.unit(new World("holding_ranged"))),
            Map.entry("not", RecordCodecBuilder.<Not>mapCodec(i -> i.group(
                    Codec.lazyInitialized(() -> InputSpec.CODEC).fieldOf("input").forGetter(Not::input)).apply(i, Not::new))),
            Map.entry("lost", RecordCodecBuilder.<Lost>mapCodec(i -> i.group(
                    EcoCodecs.ID.fieldOf("kind").forGetter(Lost::kind),
                    Codec.FLOAT.optionalFieldOf("seconds", 3f).forGetter(Lost::seconds)).apply(i, Lost::new))),
            Map.entry("target_in_water", RecordCodecBuilder.<TargetInWater>mapCodec(i -> i.group(
                    EcoCodecs.ID.fieldOf("kind").forGetter(TargetInWater::kind)).apply(i, TargetInWater::new))),
            Map.entry("dimension", RecordCodecBuilder.<DimensionIs>mapCodec(i -> i.group(
                    Codec.STRING.fieldOf("dimension").forGetter(DimensionIs::dimension)).apply(i, DimensionIs::new))),
            Map.entry("looked_at", RecordCodecBuilder.<LookedAt>mapCodec(i -> i.group(
                    Codec.FLOAT.optionalFieldOf("range", 24f).forGetter(LookedAt::range),
                    Codec.FLOAT.optionalFieldOf("cone", 0.9f).forGetter(LookedAt::cone)).apply(i, LookedAt::new))),
            Map.entry("target_visibility", RecordCodecBuilder.<TargetVisibility>mapCodec(i -> i.group(
                    EcoCodecs.ID.fieldOf("kind").forGetter(TargetVisibility::kind)).apply(i, TargetVisibility::new))),
            Map.entry("any", RecordCodecBuilder.<Any>mapCodec(i -> i.group(
                    Codec.lazyInitialized(() -> InputSpec.CODEC).listOf().fieldOf("inputs").forGetter(Any::inputs)).apply(i, Any::new))));

    Codec<InputSpec> CODEC = Codec.STRING
            .validate(t -> TYPES.containsKey(t) ? DataResult.success(t)
                    : DataResult.error(() -> "Tipo de entrada desconocido: " + t + ". Validos: " + TYPES.keySet()))
            .dispatch(InputSpec::type, TYPES::get);
}
