package dev.ecotone.api.data;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.ecotone.api.core.EcoId;
import dev.ecotone.api.decision.ActionDefinition;
import dev.ecotone.api.decision.Consideration;
import dev.ecotone.api.decision.ResponseCurve;
import dev.ecotone.api.species.PerceptionProfile;
import dev.ecotone.api.species.SocialMode;

import java.util.List;
import java.util.Locale;

/** Codecs para leer las piezas del motor desde JSON. */
public final class EcoCodecs {
    private EcoCodecs() {}

    public static final Codec<EcoId> ID = Codec.STRING.comapFlatMap(s -> {
        try {
            return DataResult.success(EcoId.parse(s));
        } catch (IllegalArgumentException e) {
            return DataResult.error(e::getMessage);
        }
    }, EcoId::toString);

    public static <E extends Enum<E>> Codec<E> lowerEnum(Class<E> type) {
        return Codec.STRING.comapFlatMap(s -> {
            try {
                return DataResult.success(Enum.valueOf(type, s.toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException e) {
                return DataResult.error(() -> "Valor desconocido '" + s + "' para " + type.getSimpleName());
            }
        }, e -> e.name().toLowerCase(Locale.ROOT));
    }

    private static final Codec<ResponseCurve> CURVE_OBJECT = RecordCodecBuilder.create(i -> i.group(
            lowerEnum(ResponseCurve.Type.class).fieldOf("type").forGetter(ResponseCurve::type),
            Codec.FLOAT.optionalFieldOf("slope", 1f).forGetter(ResponseCurve::slope),
            Codec.FLOAT.optionalFieldOf("exponent", 1f).forGetter(ResponseCurve::exponent),
            Codec.FLOAT.optionalFieldOf("x_shift", 0f).forGetter(ResponseCurve::xShift),
            Codec.FLOAT.optionalFieldOf("y_shift", 0f).forGetter(ResponseCurve::yShift)
    ).apply(i, ResponseCurve::new));

    /**
     * Curva: o un nombre ({@code "identity"}, {@code "inverse"}) o un objeto
     * {@code {"type": "logistic", "slope": 15, "x_shift": 0.35}}.
     */
    public static final Codec<ResponseCurve> CURVE = Codec.either(Codec.STRING, CURVE_OBJECT).comapFlatMap(
            either -> either.map(name -> switch (name) {
                case "identity" -> DataResult.success(ResponseCurve.IDENTITY);
                case "inverse" -> DataResult.success(ResponseCurve.INVERSE);
                default -> DataResult.error(() -> "Curva desconocida: " + name + " (usa identity, inverse o un objeto)");
            }, DataResult::success),
            Either::right);

    public static final Codec<Consideration> CONSIDERATION = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.optionalFieldOf("name", "").forGetter(Consideration::name),
            InputSpec.CODEC.fieldOf("input").forGetter(c -> (InputSpec) c.input()),
            CURVE.optionalFieldOf("curve", ResponseCurve.IDENTITY).forGetter(Consideration::curve)
    ).apply(i, (name, input, curve) -> new Consideration(name, input, curve)));

    public static final Codec<ActionDefinition> ACTION = RecordCodecBuilder.create(i -> i.group(
            ID.fieldOf("id").forGetter(ActionDefinition::id),
            Codec.FLOAT.optionalFieldOf("weight", 1f).forGetter(ActionDefinition::weight),
            CONSIDERATION.listOf().optionalFieldOf("considerations", List.of()).forGetter(ActionDefinition::considerations),
            Codec.FLOAT.optionalFieldOf("inertia", 0.15f).forGetter(ActionDefinition::inertia)
    ).apply(i, ActionDefinition::new));

    public static final Codec<PerceptionProfile> PERCEPTION = RecordCodecBuilder.create(i -> i.group(
            Codec.FLOAT.optionalFieldOf("sight", 16f).forGetter(PerceptionProfile::sightRange),
            Codec.FLOAT.optionalFieldOf("fov", 240f).forGetter(PerceptionProfile::fieldOfViewDegrees),
            Codec.FLOAT.optionalFieldOf("hearing", 12f).forGetter(PerceptionProfile::hearingRange),
            Codec.FLOAT.optionalFieldOf("smell", 8f).forGetter(PerceptionProfile::smellRange),
            Codec.INT.optionalFieldOf("memory", 12).forGetter(PerceptionProfile::memoryCapacity),
            Codec.FLOAT.optionalFieldOf("memory_half_life", 20f).forGetter(PerceptionProfile::memoryHalfLifeSeconds),
            Codec.FLOAT.optionalFieldOf("threat_half_life", -1f).forGetter(PerceptionProfile::threatHalfLifeSeconds)
    ).apply(i, (sight, fov, hearing, smell, memory, half, threat) ->
            new PerceptionProfile(sight, fov, hearing, smell, memory, half, threat < 0f ? half : threat)));

    public static final Codec<SocialMode> SOCIAL = lowerEnum(SocialMode.class);
}
