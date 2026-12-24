package dev.quickening.api.world;

import dev.quickening.api.QuickeningApiMod;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.genetics.Breed;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SplittableRandom;
import java.util.random.RandomGenerator;

/**
 * Las razas de cada especie ({@code data/<espacio>/quickening/breed/**.json}). Solo estan en el
 * servidor; al cliente se le envian sus valores de forma ({@link Individuals#shape}).
 */
public final class Breeds {
    private Breeds() {}

    /** Lado, en chunks (potencia de 2), de cada zona: dentro de una, la mayoria son de la misma raza. */
    private static final int REGION_SHIFT = 3;
    /** Parte de los animales de una zona que son de la raza de esa zona. */
    private static final double LOCAL_SHARE = 0.85;

    private static volatile Map<EcoId, Breed> byId = Map.of();
    private static volatile Map<EcoId, List<Breed>> byEntity = Map.of();
    /** Los valores de forma que ha enviado el servidor. */
    private static volatile Map<EcoId, Map<EcoId, Float>> clientShapes = Map.of();

    /** Sustituye todas las razas (lo llama la recarga de datos). */
    public static void replaceAll(Collection<Breed> breeds) {
        Map<EcoId, Breed> ids = new HashMap<>();
        Map<EcoId, List<Breed>> entities = new HashMap<>();
        breeds.stream().sorted(Comparator.comparing(Breed::id)).forEach(b -> {
            ids.put(b.id(), b);
            entities.computeIfAbsent(b.entity(), k -> new ArrayList<>()).add(b);
        });
        entities.replaceAll((k, v) -> List.copyOf(v));
        byId = Map.copyOf(ids);
        byEntity = Map.copyOf(entities);
    }

    public static Optional<Breed> get(EcoId id) {
        return Optional.ofNullable(byId.get(id));
    }

    /** Los ids de todas las razas cargadas. */
    public static java.util.Set<EcoId> ids() {
        return byId.keySet();
    }

    /** Las razas de un tipo de entidad, en orden de id; lista vacia si no tiene. */
    public static List<Breed> of(EntityType<?> type) {
        if (byEntity.isEmpty()) return List.of();
        Identifier key = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        return byEntity.getOrDefault(EcoId.of(key.getNamespace(), key.getPath()), List.of());
    }

    /** La raza de un animal que aparece: casi siempre la de su zona, entre las propias del bioma. */
    static Optional<Breed> wild(Mob mob, ServerLevel level) {
        List<Breed> all = of(mob.getType());
        if (all.isEmpty()) return Optional.empty();
        Holder<Biome> biome = level.getBiome(mob.blockPosition());
        float[] weights = new float[all.size()];
        for (int i = 0; i < weights.length; i++) weights[i] = weight(all.get(i), biome);
        int region = REGION_SHIFT + 4;
        long seed = level.getSeed() + (mob.getBlockX() >> region) * 341873128712L + (mob.getBlockZ() >> region) * 132897987541L
                + all.getFirst().entity().toString().hashCode();
        int local = pick(weights, new SplittableRandom(seed));
        if (local < 0) return Optional.empty();
        SplittableRandom rng = new SplittableRandom();
        if (rng.nextDouble() >= LOCAL_SHARE) {
            weights[local] = 0f;
            int other = pick(weights, rng);
            if (other >= 0) return Optional.of(all.get(other));
        }
        return Optional.of(all.get(local));
    }

    private static float weight(Breed breed, Holder<Biome> biome) {
        float best = -1f;
        for (var e : breed.biomes().entrySet()) {
            String name = e.getKey();
            Identifier id = Identifier.tryParse(name.startsWith("#") ? name.substring(1) : name);
            if (id == null) continue;
            boolean match = name.startsWith("#") ? biome.is(TagKey.create(Registries.BIOME, id)) : biome.is(id);
            if (match) best = Math.max(best, e.getValue());
        }
        return best < 0f ? breed.weight() : best;
    }

    private static int pick(float[] weights, RandomGenerator rng) {
        double total = 0;
        for (float w : weights) total += w;
        if (!(total > 0)) return -1;
        double roll = rng.nextDouble() * total;
        int last = -1;
        for (int i = 0; i < weights.length; i++) {
            if (weights[i] <= 0f) continue;
            last = i;
            roll -= weights[i];
            if (roll < 0) return i;
        }
        return last;
    }

    /** El valor de forma de una raza, o {@code fallback} si no lo declara. */
    static float shape(EcoId breed, EcoId shape, float fallback, boolean client) {
        Map<EcoId, Float> values = client ? clientShapes.get(breed) : get(breed).map(Breed::shape).orElse(null);
        return values == null ? fallback : values.getOrDefault(shape, fallback);
    }

    // --- Envio al cliente ---

    /** Valores de forma de todas las razas: al entrar y tras {@code /reload}. */
    record Shapes(Map<EcoId, Map<EcoId, Float>> values) implements CustomPacketPayload {
        static final Type<Shapes> TYPE = new Type<>(Identifier.fromNamespaceAndPath(QuickeningApiMod.MOD_ID, "breed_shapes"));
        private static final StreamCodec<RegistryFriendlyByteBuf, EcoId> ID =
                ByteBufCodecs.STRING_UTF8.map(EcoId::parse, EcoId::toString).cast();
        static final StreamCodec<RegistryFriendlyByteBuf, Shapes> CODEC = ByteBufCodecs.<RegistryFriendlyByteBuf, EcoId, Map<EcoId, Float>, Map<EcoId, Map<EcoId, Float>>>map(
                HashMap::new, ID, ByteBufCodecs.map(HashMap::new, ID, ByteBufCodecs.FLOAT)).map(Shapes::new, Shapes::values);

        @Override
        public Type<Shapes> type() {
            return TYPE;
        }
    }

    static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(Shapes.TYPE, Shapes.CODEC, (payload, context) -> clientShapes = Map.copyOf(payload.values()));
    }

    static void onDatapackSync(OnDatapackSyncEvent event) {
        Map<EcoId, Map<EcoId, Float>> values = new HashMap<>();
        byId.forEach((id, breed) -> {
            if (!breed.shape().isEmpty()) values.put(id, breed.shape());
        });
        Shapes shapes = new Shapes(values);
        event.getRelevantPlayers().forEach(player -> {
            if (player.connection.hasChannel(Shapes.TYPE)) PacketDistributor.sendToPlayer(player, shapes);
        });
    }
}
