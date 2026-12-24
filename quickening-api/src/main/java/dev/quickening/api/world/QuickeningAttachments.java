package dev.quickening.api.world;

import com.mojang.serialization.Codec;
import dev.quickening.api.QuickeningApiMod;
import dev.quickening.api.genetics.Genes;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

/** Datos que Quickening adjunta a las entidades. */
public final class QuickeningAttachments {
    private QuickeningAttachments() {}

    private static final DeferredRegister<AttachmentType<?>> TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, QuickeningApiMod.MOD_ID);

    /** Estado de cada criatura controlada por Quickening. */
    public static final Supplier<AttachmentType<CreatureState>> CREATURE =
            TYPES.register("creature", () -> AttachmentType.serializable(CreatureState::new).build());

    /** Genes de cada individuo. Solo existe en los que ya los tienen (ver {@link Individuals}). */
    public static final Supplier<AttachmentType<Genes>> GENES =
            TYPES.register("genes", () -> AttachmentType.builder(() -> Genes.NEUTRAL)
                    .serialize(Codec.unboundedMap(Codec.STRING, Codec.FLOAT).xmap(Genes::of, Genes::toMap).fieldOf("genes"))
                    .build());

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
    }
}
