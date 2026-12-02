package dev.ecotone.api.world;

import dev.ecotone.api.core.EcoId;
import dev.ecotone.api.species.SpeciesProfile;

/**
 * Une un perfil de especie con un tipo de entidad del juego. Mientras una especie este registrada,
 * Ecotone controla del todo a sus animales: la IA de Minecraft queda apagada ({@link EcotoneControl}).
 *
 * @param profile    el perfil (su id debe ser el del tipo de entidad, p. ej. {@code minecraft:sheep})
 * @param classifier como clasifica a las demas entidades
 * @param blocks     que bloques le interesan (agua, comida...)
 */
public record SpeciesBinding(SpeciesProfile profile, EntityClassifier classifier, BlockClassifier blocks) {

    public EcoId id() {
        return profile.id();
    }

    public static SpeciesBinding of(SpeciesProfile profile) {
        return new SpeciesBinding(profile, EntityClassifier.DEFAULT, BlockClassifier.NONE);
    }
}
