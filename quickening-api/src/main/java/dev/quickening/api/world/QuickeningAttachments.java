package dev.quickening.api.world;

import dev.quickening.api.QuickeningApiMod;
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

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
    }
}
