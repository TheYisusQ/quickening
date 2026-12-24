package dev.quickening.api.data;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.decision.ActionDefinition;
import dev.quickening.api.decision.Consideration;
import dev.quickening.api.decision.ResponseCurve;
import dev.quickening.api.genetics.Alleles;
import dev.quickening.api.genetics.Ancestry;
import dev.quickening.api.genetics.Gene;
import dev.quickening.api.genetics.GeneRange;
import dev.quickening.api.genetics.Lineage;
import dev.quickening.api.genetics.Sex;
import dev.quickening.api.genetics.Sexes;
import dev.quickening.api.genetics.StatRanges;
import dev.quickening.api.path.Locomotion;
import dev.quickening.api.path.PathCosts;
import dev.quickening.api.species.PerceptionProfile;
import dev.quickening.api.species.SocialMode;
import dev.quickening.api.world.VanillaSwitches;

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

    // Perezoso: InputSpec usa EcoCodecs.ID y EcoCodecs usa InputSpec.CODEC; segun que clase se cargue
    // primero, una veria a la otra a medio inicializar (null).
    public static final Codec<Consideration> CONSIDERATION = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.optionalFieldOf("name", "").forGetter(Consideration::name),
            Codec.lazyInitialized(() -> InputSpec.CODEC).fieldOf("input").forGetter(c -> (InputSpec) c.input()),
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

    /** Bloque "locomotion": lo que no se ponga queda sin limitar. */
    public static final Codec<Locomotion> LOCOMOTION = RecordCodecBuilder.create(i -> i.group(
            Codec.FLOAT.optionalFieldOf("turn_rate", -1f).forGetter(Locomotion::turnRate),
            Codec.FLOAT.optionalFieldOf("turn_rate_sprint", -1f).forGetter(Locomotion::turnRateSprint),
            Codec.FLOAT.optionalFieldOf("acceleration", -1f).forGetter(Locomotion::acceleration),
            Codec.BOOL.optionalFieldOf("pivot_when_stopped").forGetter(l -> l.pivotWhenStopped() < 0
                    ? java.util.Optional.empty() : java.util.Optional.of(l.pivots())),
            Codec.FLOAT.optionalFieldOf("strafe_speed", -1f).forGetter(Locomotion::strafeSpeed),
            Codec.FLOAT.optionalFieldOf("backward_speed", -1f).forGetter(Locomotion::backwardSpeed),
            Codec.FLOAT.optionalFieldOf("backward_max_distance", -1f).forGetter(Locomotion::backwardMaxDistance),
            Codec.FLOAT.optionalFieldOf("separation", -1f).forGetter(Locomotion::separation),
            Codec.FLOAT.optionalFieldOf("young_climb", -1f).forGetter(Locomotion::youngClimb)
    ).apply(i, (turn, sprint, accel, pivot, strafe, back, backMax, sep, climb) ->
            new Locomotion(turn, sprint, accel, pivot.map(b -> b ? 1 : 0).orElse(-1), strafe, back, backMax, sep, climb)));

    /** Bloque "vision": vision nocturna y silueta propia. */
    public static final Codec<dev.quickening.api.species.Vision> VISION = RecordCodecBuilder.create(i -> i.group(
            Codec.FLOAT.optionalFieldOf("night_vision", -1f).forGetter(dev.quickening.api.species.Vision::nightVision),
            Codec.STRING.optionalFieldOf("silhouette", "").forGetter(dev.quickening.api.species.Vision::silhouette)
    ).apply(i, dev.quickening.api.species.Vision::new));

    /** Bloque "path_costs": preferencias de camino de la especie. */
    public static final Codec<PathCosts> PATH_COSTS = RecordCodecBuilder.create(i -> i.group(
            Codec.unboundedMap(Codec.STRING, Codec.FLOAT).optionalFieldOf("blocks", java.util.Map.of()).forGetter(PathCosts::blocks),
            Codec.FLOAT.optionalFieldOf("default", 0f).forGetter(PathCosts::defaultCost),
            Codec.FLOAT.optionalFieldOf("open_sky", 0f).forGetter(PathCosts::openSky),
            Codec.FLOAT.optionalFieldOf("threats", 0f).forGetter(PathCosts::threats)
    ).apply(i, PathCosts::new));

    /** Un numero por gen: {@code {"size": 0.4}}. */
    public static final Codec<java.util.Map<Gene, Float>> GENE_VALUES = Codec.unboundedMap(lowerEnum(Gene.class), Codec.FLOAT);
    /** Un numero por rasgo de personalidad: {@code {"boldness": 0.15}}. */
    public static final Codec<java.util.Map<dev.quickening.api.personality.Trait, Float>> TRAIT_VALUES =
            Codec.unboundedMap(lowerEnum(dev.quickening.api.personality.Trait.class), Codec.FLOAT);

    private static final Codec<Sexes.Shift> SEX_SHIFT = RecordCodecBuilder.<Sexes.Shift>create(i -> i.group(
            GENE_VALUES.optionalFieldOf("genes", java.util.Map.of()).forGetter(Sexes.Shift::genes),
            TRAIT_VALUES.optionalFieldOf("personality", java.util.Map.of()).forGetter(Sexes.Shift::personality)
    ).apply(i, Sexes.Shift::new));

    /** Bloque "sexes": parte de machos y lo propio de cada sexo. */
    public static final Codec<Sexes> SEXES = RecordCodecBuilder.create(i -> i.group(
            Codec.floatRange(0f, 1f).optionalFieldOf("male_share", 0.5f).forGetter(Sexes::maleShare),
            SEX_SHIFT.optionalFieldOf("male", Sexes.Shift.NONE).forGetter(Sexes::male),
            SEX_SHIFT.optionalFieldOf("female", Sexes.Shift.NONE).forGetter(Sexes::female)
    ).apply(i, Sexes::new));

    private static final Codec<Ancestry> ANCESTRY = Codec.unboundedMap(ID, Codec.FLOAT).xmap(Ancestry::of, Ancestry::parts);
    private static final Codec<Alleles> ALLELES = Codec.unboundedMap(Codec.STRING, Codec.STRING.listOf(2, 2)).xmap(Alleles::of, Alleles::copies);

    /** Como se guarda y se envia el linaje de un individuo. */
    public static final com.mojang.serialization.MapCodec<Lineage> LINEAGE = RecordCodecBuilder.mapCodec(i -> i.group(
            ANCESTRY.optionalFieldOf("ancestry", Ancestry.NONE).forGetter(Lineage::ancestry),
            ALLELES.optionalFieldOf("alleles", Alleles.NONE).forGetter(Lineage::alleles),
            Codec.LONG.optionalFieldOf("seed", 0L).forGetter(Lineage::seed),
            lowerEnum(Sex.class).optionalFieldOf("sex").forGetter(l -> java.util.Optional.ofNullable(l.sex()))
    ).apply(i, (ancestry, alleles, seed, sex) -> new Lineage(ancestry, alleles, seed, sex.orElse(null))));

    private static final Codec<GeneRange> GENE_RANGE = RecordCodecBuilder.<float[]>create(i -> i.group(
            Codec.FLOAT.fieldOf("wild").forGetter(r -> r[0]),
            Codec.FLOAT.optionalFieldOf("max", -1f).forGetter(r -> r[1]),
            Codec.FLOAT.optionalFieldOf("low", -1f).forGetter(r -> r[2])
    ).apply(i, (wild, max, low) -> new float[]{wild, max, low})).comapFlatMap(r -> {
        try {
            return DataResult.success(new GeneRange(r[0], r[1] < 0f ? r[0] : r[1], r[2] < 0f ? r[0] : r[2]));
        } catch (IllegalArgumentException e) {
            return DataResult.error(e::getMessage);
        }
    }, r -> new float[]{r.wild(), r.max(), r.low()});

    /** Bloque "stats": que varia entre individuos. Sin {@code max}, criando no se pasa de lo natural. */
    public static final Codec<StatRanges> STATS =
            Codec.unboundedMap(lowerEnum(Gene.class), GENE_RANGE).xmap(StatRanges::new, StatRanges::ranges);

    /** Cuando se apaga un comportamiento de Minecraft: {@code "always"} o la lista de acciones en que se apaga. */
    public static final Codec<VanillaSwitches.When> VANILLA_OFF = Codec.either(Codec.STRING, ID.listOf()).comapFlatMap(
            either -> either.map(word -> word.equals("always") ? DataResult.success(VanillaSwitches.When.ALWAYS)
                            : DataResult.error(() -> "Se esperaba \"always\" o una lista de acciones y llego \"" + word + "\""),
                    actions -> actions.isEmpty() ? DataResult.error(() -> "La lista de acciones esta vacia (usa \"always\")")
                            : DataResult.success(new VanillaSwitches.When(java.util.Set.copyOf(actions)))),
            when -> when.always() ? Either.left("always") : Either.right(List.copyOf(when.actions())));
}
