package dev.quickening.api.world;

import dev.quickening.api.core.EcoId;
import dev.quickening.api.perception.StimulusKinds;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/**
 * Decide que es otra entidad para una criatura: amenaza, presa, uno de los suyos...
 * Cada especie puede tener el suyo; asi se arman las cadenas alimenticias.
 */
@FunctionalInterface
public interface EntityClassifier {
    /** @return el tipo de estimulo (ver {@link StimulusKinds}), o null si no le interesa */
    @Nullable EcoId classify(Mob self, Entity other);

    /**
     * Clasificador por defecto: los de su misma especie son {@code kin}, los monstruos son
     * {@code threat} y los jugadores en supervivencia son {@code player}.
     */
    EntityClassifier DEFAULT = (self, other) -> {
        if (other.getType() == self.getType()) return StimulusKinds.KIN;
        if (other instanceof Player p) {
            return p.isCreative() || p.isSpectator() ? null : StimulusKinds.PLAYER;
        }
        if (other instanceof Enemy) return StimulusKinds.THREAT;
        return null;
    };

    /** Prueba primero este clasificador y, si no sabe, el otro. */
    default EntityClassifier orElse(EntityClassifier fallback) {
        return (self, other) -> {
            EcoId kind = classify(self, other);
            return kind != null ? kind : fallback.classify(self, other);
        };
    }
}
