package dev.quickening.wildlife;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Sonidos propios. Minecraft no trae aullido ni golpe de conejo: se hacen con sonidos suyos
 * cambiados de tono (ver assets/quickening_wildlife/sounds.json).
 */
public final class WildlifeSounds {
    private WildlifeSounds() {}

    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, QuickeningWildlifeMod.MOD_ID);

    public static final DeferredHolder<SoundEvent, SoundEvent> WOLF_HOWL = register("entity.wolf.howl");
    public static final DeferredHolder<SoundEvent, SoundEvent> RABBIT_THUMP = register("entity.rabbit.thump");

    private static DeferredHolder<SoundEvent, SoundEvent> register(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(
                Identifier.fromNamespaceAndPath(QuickeningWildlifeMod.MOD_ID, name)));
    }

    public static void register(IEventBus modBus) {
        SOUNDS.register(modBus);
    }
}
