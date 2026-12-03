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
 * @param senses     sentidos extra: {@link #NOISE}, {@link #LIGHT}
 */
public record SpeciesBinding(SpeciesProfile profile, EntityClassifier classifier, BlockClassifier blocks,
                             java.util.Set<String> senses) {

    /** Sentido extra: oye los ruidos del mundo (bloques rotos, puertas, peleas, pasos al correr). */
    public static final String NOISE = "noise";
    /** Sentido extra: le atraen las luces que destacan sobre la oscuridad. */
    public static final String LIGHT = "light";

    public SpeciesBinding(SpeciesProfile profile, EntityClassifier classifier, BlockClassifier blocks) {
        this(profile, classifier, blocks, java.util.Set.of());
    }

    public SpeciesBinding {
        senses = java.util.Set.copyOf(senses);
    }

    public boolean senses(String sense) {
        return senses.contains(sense);
    }

    public EcoId id() {
        return profile.id();
    }

    public static SpeciesBinding of(SpeciesProfile profile) {
        return new SpeciesBinding(profile, EntityClassifier.DEFAULT, BlockClassifier.NONE);
    }
}
