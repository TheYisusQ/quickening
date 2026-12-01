package dev.ecotone.api.world;

import dev.ecotone.api.core.EcoId;
import dev.ecotone.api.species.SpeciesProfile;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.TemptGoal;

import java.util.function.Predicate;

/**
 * Une un perfil de especie con un tipo de entidad del juego.
 *
 * @param profile         el perfil (su id debe ser el del tipo de entidad, p. ej. {@code minecraft:sheep})
 * @param classifier      como clasifica a las demas entidades
 * @param keepVanillaGoal que objetivos de IA de Minecraft se conservan; el resto se quitan al entrar
 *                        la criatura en el mundo y Ecotone toma el control
 */
public record SpeciesBinding(SpeciesProfile profile, EntityClassifier classifier, Predicate<Goal> keepVanillaGoal) {

    /** Conserva solo nadar: Ecotone lo controla todo. */
    public static final Predicate<Goal> KEEP_ONLY_SWIMMING = goal -> goal instanceof FloatGoal;

    /**
     * Conserva nadar, criar, seguir al jugador con comida y seguir a los padres, hasta que Ecotone
     * tenga sus propias versiones.
     */
    public static final Predicate<Goal> KEEP_BASIC_VANILLA = goal -> goal instanceof FloatGoal
            || goal instanceof BreedGoal || goal instanceof TemptGoal || goal instanceof FollowParentGoal;

    /** No quita nada: la IA original y Ecotone conviven (util para depurar). */
    public static final Predicate<Goal> KEEP_ALL = goal -> true;

    public EcoId id() {
        return profile.id();
    }

    public static SpeciesBinding of(SpeciesProfile profile) {
        return new SpeciesBinding(profile, EntityClassifier.DEFAULT, KEEP_BASIC_VANILLA);
    }
}
