package dev.quickening.api.species;

import dev.quickening.api.core.EcoId;
import dev.quickening.api.core.Keyed;
import dev.quickening.api.decision.ActionDefinition;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Todo lo que define el comportamiento de una especie. Mas adelante se cargara desde JSON en los
 * datapacks; de momento se construye en codigo con {@link #builder}.
 *
 * @param id                  id de la especie (normalmente el del tipo de entidad, p. ej. {@code minecraft:wolf})
 * @param social              como vive con los suyos
 * @param perception          sus sentidos
 * @param needRateMultipliers multiplicadores del ritmo de cada necesidad (falta = 1)
 * @param actions             acciones que puede elegir
 * @param personalitySpread   cuanto varia la personalidad entre individuos (0 = todos iguales)
 */
public record SpeciesProfile(EcoId id, SocialMode social, PerceptionProfile perception,
                             Map<EcoId, Float> needRateMultipliers, List<ActionDefinition> actions,
                             float personalitySpread) implements Keyed {

    public SpeciesProfile {
        needRateMultipliers = Map.copyOf(needRateMultipliers);
        actions = List.copyOf(actions);
        java.util.HashSet<EcoId> seen = new java.util.HashSet<>();
        for (ActionDefinition a : actions) {
            if (!seen.add(a.id())) throw new IllegalArgumentException("Accion repetida en " + id + ": " + a.id());
        }
    }

    public static Builder builder(EcoId id) {
        return new Builder(id);
    }

    public static final class Builder {
        private final EcoId id;
        private SocialMode social = SocialMode.SOLITARY;
        private PerceptionProfile perception = PerceptionProfile.DEFAULT;
        private final Map<EcoId, Float> rates = new LinkedHashMap<>();
        private final List<ActionDefinition> actions = new ArrayList<>();
        private float personalitySpread = 0.12f;

        private Builder(EcoId id) {
            this.id = id;
        }

        public Builder social(SocialMode social) {
            this.social = social;
            return this;
        }

        public Builder perception(PerceptionProfile perception) {
            this.perception = perception;
            return this;
        }

        public Builder needRate(EcoId need, float multiplier) {
            rates.put(need, multiplier);
            return this;
        }

        public Builder action(ActionDefinition action) {
            actions.add(action);
            return this;
        }

        public Builder personalitySpread(float spread) {
            this.personalitySpread = spread;
            return this;
        }

        public SpeciesProfile build() {
            return new SpeciesProfile(id, social, perception, rates, actions, personalitySpread);
        }
    }
}
