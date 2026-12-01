package dev.ecotone.api.world;

import dev.ecotone.api.EcotoneApiMod;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

/** Datos que Ecotone adjunta a las entidades. */
public final class EcotoneAttachments {
    private EcotoneAttachments() {}

    private static final DeferredRegister<AttachmentType<?>> TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, EcotoneApiMod.MOD_ID);

    /** Estado de cada criatura controlada por Ecotone. */
    public static final Supplier<AttachmentType<CreatureState>> CREATURE =
            TYPES.register("creature", () -> AttachmentType.serializable(CreatureState::new).build());

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
    }
}
