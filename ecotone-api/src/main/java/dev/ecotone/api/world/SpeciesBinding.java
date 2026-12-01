package dev.ecotone.api.world;

import dev.ecotone.api.core.EcoId;
import dev.ecotone.api.species.SpeciesProfile;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.EatBlockGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.target.NonTameRandomTargetGoal;

import java.util.Locale;
import java.util.function.Predicate;

/**
 * Une un perfil de especie con un tipo de entidad del juego.
 *
 * @param profile     el perfil (su id debe ser el del tipo de entidad, p. ej. {@code minecraft:sheep})
 * @param classifier  como clasifica a las demas entidades
 * @param vanillaAi   que hacer con la IA original de Minecraft
 * @param ignoreTamed si es true, las criaturas domesticadas (lobos con dueno...) siguen con su IA de siempre
 * @param blocks      que bloques le interesan (agua, comida...)
 */
public record SpeciesBinding(SpeciesProfile profile, EntityClassifier classifier, VanillaAi vanillaAi,
                             boolean ignoreTamed, BlockClassifier blocks) {

    public EcoId id() {
        return profile.id();
    }

    public static SpeciesBinding of(SpeciesProfile profile) {
        return new SpeciesBinding(profile, EntityClassifier.DEFAULT, VanillaAi.KEEP_BASIC, false, BlockClassifier.NONE);
    }

    /** Que objetivos de IA de Minecraft se conservan cuando Ecotone toma el control. */
    public enum VanillaAi {
        /** Solo nadar: Ecotone lo controla todo. */
        KEEP_ONLY_SWIMMING(goal -> goal instanceof FloatGoal),
        /** Nadar, criar, seguir al jugador con comida y seguir a los padres. */
        KEEP_BASIC(goal -> goal instanceof FloatGoal || goal instanceof BreedGoal
                || goal instanceof TemptGoal || goal instanceof FollowParentGoal),
        /**
         * Quita solo lo que Ecotone sustituye (pasear, mirar alrededor, huir, comer bloques y elegir
         * presas al azar) y conserva el resto: atacar, obedecer al dueno, criar... Para depredadores.
         */
        REMOVE_WANDERING(goal -> !(goal instanceof RandomStrollGoal || goal instanceof LookAtPlayerGoal
                || goal instanceof RandomLookAroundGoal || goal instanceof PanicGoal
                || goal instanceof AvoidEntityGoal<?> || goal instanceof EatBlockGoal
                || goal instanceof NonTameRandomTargetGoal<?>)),
        /** No quita nada: la IA original y Ecotone conviven (util para depurar). */
        KEEP_ALL(goal -> true);

        private final Predicate<Goal> keep;

        VanillaAi(Predicate<Goal> keep) {
            this.keep = keep;
        }

        public boolean keeps(Goal goal) {
            return keep.test(goal);
        }

        public String serializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }
}
