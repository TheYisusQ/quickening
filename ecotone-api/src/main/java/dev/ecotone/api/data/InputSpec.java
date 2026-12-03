package dev.ecotone.api.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.ecotone.api.core.EcoId;
import dev.ecotone.api.decision.DecisionContext;
import dev.ecotone.api.decision.Input;
import dev.ecotone.api.decision.Inputs;
import dev.ecotone.api.personality.Trait;
import dev.ecotone.api.world.PackLogic;
import dev.ecotone.api.world.WorldDecisionContext;
import dev.ecotone.api.world.behavior.BasicBehaviors;

import java.util.Locale;
import java.util.Map;

/**
 * Entradas que se pueden escribir en JSON. Cada una tiene un {@code "type"} y sus campos:
 *
 * <pre>
 * {"type": "need", "need": "ecotone:hunger"}
 * {"type": "trait", "trait": "boldness"}
 * {"type": "stimulus", "kind": "ecotone:threat"}      confianza del recuerdo mas fuerte
 * {"type": "knows", "kind": "ecotone:prey"}           1 si recuerda alguno
 * {"type": "proximity", "kind": "ecotone:threat", "range": 16}
 * {"type": "night"} / {"type": "day_time"}
 * {"type": "constant", "value": 0.5}
 * {"type": "is_current", "action": "ecotone:hunt"}
 * {"type": "leader_far", "range": 16}                 lejos del lider de la manada (0 si es el lider)
 * {"type": "in_love"} / "tempted" / "is_baby" / "has_parent_nearby" / "hurt_recently" / "air_low"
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
     * {@code {"type": "pheromone", "pheromone": "ecotone:alarm"}}.
     */
    record Pheromone(EcoId pheromone) implements InputSpec {
        public String type() { return "pheromone"; }
        public float read(DecisionContext ctx) {
            if (!(ctx instanceof WorldDecisionContext w)
                    || !(w.mob().level() instanceof net.minecraft.server.level.ServerLevel server)) return 0f;
            var kind = dev.ecotone.api.EcotoneRegistries.PHEROMONES.get(pheromone).orElse(null);
            if (kind == null) return 0f;
            float v = dev.ecotone.api.pheromone.PheromoneWorld.smell(server, w.mob().blockPosition(), kind);
            return 1f - (float) Math.exp(-v);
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
                case "health_low" -> 1f - Math.max(0f, mob.getHealth() / mob.getMaxHealth());
                case "air_low" -> mob.getMaxAirSupply() <= 0 ? 0f
                        : 1f - Math.max(0f, (float) mob.getAirSupply() / mob.getMaxAirSupply());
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
                    EcoCodecs.ID.fieldOf("pheromone").forGetter(Pheromone::pheromone)).apply(i, Pheromone::new))),
            Map.entry("any", RecordCodecBuilder.<Any>mapCodec(i -> i.group(
                    Codec.lazyInitialized(() -> InputSpec.CODEC).listOf().fieldOf("inputs").forGetter(Any::inputs)).apply(i, Any::new))));

    Codec<InputSpec> CODEC = Codec.STRING
            .validate(t -> TYPES.containsKey(t) ? DataResult.success(t)
                    : DataResult.error(() -> "Tipo de entrada desconocido: " + t + ". Validos: " + TYPES.keySet()))
            .dispatch(InputSpec::type, TYPES::get);
}
