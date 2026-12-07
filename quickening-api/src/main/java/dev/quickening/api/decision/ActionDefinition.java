package dev.quickening.api.decision;

import dev.quickening.api.core.EcoId;
import dev.quickening.api.core.Keyed;

import java.util.List;

/**
 * Una accion que una especie puede elegir, con las razones para elegirla.
 *
 * <p>La definicion solo dice <em>cuando</em> conviene la accion. <em>Como</em> se ejecuta (moverse,
 * comer un bloque, huir) lo hace un comportamiento registrado con el mismo id en la capa de
 * Minecraft.
 *
 * @param id             id de la accion, por ejemplo {@code quickening:eat}
 * @param weight         importancia maxima (1 normal, 2-3 para emergencias como huir)
 * @param considerations motivos; se multiplican entre si, asi que uno a 0 descarta la accion
 * @param inertia        bonus para seguir con esta accion si ya se esta haciendo (0.1 = +10 %);
 *                       evita que la criatura cambie de idea cada pocos ticks
 */
public record ActionDefinition(EcoId id, float weight, List<Consideration> considerations, float inertia)
        implements Keyed {

    public ActionDefinition {
        if (weight < 0f) throw new IllegalArgumentException("weight no puede ser negativo");
        considerations = List.copyOf(considerations);
    }

    public static Builder builder(EcoId id) {
        return new Builder(id);
    }

    public static final class Builder {
        private final EcoId id;
        private float weight = 1f;
        private float inertia = 0.15f;
        private final java.util.ArrayList<Consideration> considerations = new java.util.ArrayList<>();

        private Builder(EcoId id) {
            this.id = id;
        }

        public Builder weight(float weight) {
            this.weight = weight;
            return this;
        }

        public Builder inertia(float inertia) {
            this.inertia = inertia;
            return this;
        }

        public Builder consider(String name, Input input, ResponseCurve curve) {
            considerations.add(new Consideration(name, input, curve));
            return this;
        }

        public Builder consider(Consideration consideration) {
            considerations.add(consideration);
            return this;
        }

        public ActionDefinition build() {
            return new ActionDefinition(id, weight, considerations, inertia);
        }
    }
}
