package dev.quickening.api.world;

import dev.quickening.api.QuickeningRegistries;
import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.need.NeedType;
import dev.quickening.api.personality.Personality;
import dev.quickening.api.personality.Trait;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.common.util.ValueIOSerializable;
import org.jspecify.annotations.Nullable;

import java.util.Locale;
import java.util.SplittableRandom;

/**
 * Lo que Quickening guarda en cada criatura: su cerebro y el estado del comportamiento en curso.
 * Va adjunto a la entidad (data attachment) y se guarda con el mundo.
 *
 * <p>La memoria a corto plazo no se guarda a proposito: al cargar el mundo la criatura vuelve a
 * mirar a su alrededor.
 */
public final class CreatureState implements ValueIOSerializable {
    private @Nullable EcoBrain brain;
    private long lastBehaviorTick = -1L;
    private boolean urgent;

    CreatureState(IAttachmentHolder holder) {
        SpeciesBinding binding = holder instanceof net.minecraft.world.entity.Entity e
                ? QuickeningSpecies.get(e.getType()).orElse(null) : null;
        this.brain = binding == null ? null
                : EcoBrain.create(binding.profile(), QuickeningRegistries.NEEDS, new SplittableRandom());
    }

    /** El cerebro, o null si la entidad no es de una especie controlada por Quickening. */
    public @Nullable EcoBrain brain() {
        return brain;
    }

    /**
     * Cambia el perfil de especie (por ejemplo, tras {@code /reload}) conservando necesidades,
     * personalidad y reloj. La memoria a corto plazo se pierde.
     */
    void rebind(dev.quickening.api.species.SpeciesProfile profile) {
        EcoBrain fresh = EcoBrain.create(profile, QuickeningRegistries.NEEDS, new SplittableRandom());
        if (brain != null) {
            fresh.needs().restore(brain.needs().snapshot());
            fresh.setPersonality(brain.personality());
            fresh.setLastUpdateTick(brain.lastUpdateTick());
        }
        brain = fresh;
    }

    /** Pide que piense en el proximo tick aunque no le toque (por ejemplo, tras recibir un golpe). */
    public void markUrgent() {
        urgent = true;
    }

    boolean consumeUrgent() {
        boolean u = urgent;
        urgent = false;
        return u;
    }

    /** Segundos desde el ultimo tick de comportamiento, y anota el tick actual. */
    float behaviorSeconds(long now) {
        float s = lastBehaviorTick < 0L ? 0f : Math.max(0L, now - lastBehaviorTick) / 20f;
        lastBehaviorTick = now;
        return Math.min(s, 10f);
    }

    @Override
    public void serialize(ValueOutput output) {
        if (brain == null) return;
        ValueOutput needs = output.child("needs");
        for (NeedType type : brain.needs().registry().entries()) {
            needs.putFloat(type.id().toString(), brain.needs().get(type));
        }
        ValueOutput traits = output.child("personality");
        for (Trait t : Trait.all()) {
            traits.putFloat(t.name().toLowerCase(Locale.ROOT), brain.personality().get(t));
        }
        output.putLong("last_update", brain.lastUpdateTick());
    }

    @Override
    public void deserialize(ValueInput input) {
        if (brain == null) return;
        input.child("needs").ifPresent(needs -> {
            for (NeedType type : brain.needs().registry().entries()) {
                brain.needs().set(type, needs.getFloatOr(type.id().toString(), type.initialValue()));
            }
        });
        input.child("personality").ifPresent(traits -> {
            float[] v = new float[Trait.all().length];
            for (Trait t : Trait.all()) {
                v[t.ordinal()] = traits.getFloatOr(t.name().toLowerCase(Locale.ROOT), 0.5f);
            }
            brain.setPersonality(Personality.of(v));
        });
        brain.setLastUpdateTick(input.getLongOr("last_update", -1L));
    }

    /** Id de la especie, o null. */
    public @Nullable EcoId speciesId() {
        return brain == null ? null : brain.species().id();
    }
}
