package dev.quickening.api.world;

import com.mojang.serialization.Codec;
import dev.quickening.api.QuickeningApiMod;
import dev.quickening.api.data.EcoCodecs;
import dev.quickening.api.genetics.Alleles;
import dev.quickening.api.genetics.Ancestry;
import dev.quickening.api.genetics.Genes;
import dev.quickening.api.genetics.Lineage;
import net.minecraft.network.codec.ByteBufCodecs;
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

    /** Razas, genes de aspecto y sexo (ver {@link Individuals}). Tambien lo conoce el cliente. */
    public static final Supplier<AttachmentType<Lineage>> LINEAGE =
            TYPES.register("lineage", () -> AttachmentType.builder(() -> new Lineage(Ancestry.NONE, Alleles.NONE, 0L, null))
                    .serialize(EcoCodecs.LINEAGE)
                    .sync(ByteBufCodecs.fromCodecWithRegistries(EcoCodecs.LINEAGE.codec()))
                    .build());

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
    }
}
