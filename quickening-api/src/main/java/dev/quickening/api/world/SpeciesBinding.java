package dev.quickening.api.world;

import dev.quickening.api.core.EcoId;
import dev.quickening.api.genetics.StatRanges;
import dev.quickening.api.path.Locomotion;
import dev.quickening.api.path.PathCosts;
import dev.quickening.api.species.SpeciesProfile;

/**
 * Une un perfil de especie con un tipo de entidad del juego. Mientras una especie este registrada,
 * Quickening controla del todo a sus animales: la IA de Minecraft queda apagada ({@link QuickeningControl}).
 *
 * @param profile    el perfil (su id debe ser el del tipo de entidad, p. ej. {@code minecraft:sheep})
 * @param classifier como clasifica a las demas entidades
 * @param blocks     que bloques le interesan (agua, comida...)
 * @param senses     sentidos extra: {@link #NOISE}, {@link #LIGHT}
 * @param locomotion como gira y se mueve (lo que falte queda sin limitar)
 * @param pathCosts  preferencias de camino
 * @param vision     vision nocturna y silueta propia
 * @param stats      que caracteristicas varian entre individuos y cuanto
 * @param vanillaOff que comportamientos propios de Minecraft se apagan y cuando ({@link VanillaSwitches})
 * @param sexes      en que se diferencian machos y hembras, si la especie los distingue
 */
public record SpeciesBinding(SpeciesProfile profile, EntityClassifier classifier, BlockClassifier blocks,
                             java.util.Set<String> senses, Locomotion locomotion, PathCosts pathCosts,
                             dev.quickening.api.species.Vision vision, StatRanges stats,
                             java.util.Map<EcoId, VanillaSwitches.When> vanillaOff,
                             java.util.Optional<dev.quickening.api.genetics.Sexes> sexes) {

    /** Sentido extra: oye los ruidos del mundo (bloques rotos, puertas, peleas, pasos al correr). */
    public static final String NOISE = "noise";
    /** Sentido extra: le atraen las luces que destacan sobre la oscuridad. */
    public static final String LIGHT = "light";

    public SpeciesBinding(SpeciesProfile profile, EntityClassifier classifier, BlockClassifier blocks) {
        this(profile, classifier, blocks, java.util.Set.of());
    }

    public SpeciesBinding(SpeciesProfile profile, EntityClassifier classifier, BlockClassifier blocks,
                          java.util.Set<String> senses) {
        this(profile, classifier, blocks, senses, Locomotion.UNSET, PathCosts.NONE, dev.quickening.api.species.Vision.UNSET);
    }

    public SpeciesBinding(SpeciesProfile profile, EntityClassifier classifier, BlockClassifier blocks,
                          java.util.Set<String> senses, Locomotion locomotion, PathCosts pathCosts,
                          dev.quickening.api.species.Vision vision) {
        this(profile, classifier, blocks, senses, locomotion, pathCosts, vision, StatRanges.NONE, java.util.Map.of());
    }

    public SpeciesBinding(SpeciesProfile profile, EntityClassifier classifier, BlockClassifier blocks,
                          java.util.Set<String> senses, Locomotion locomotion, PathCosts pathCosts,
                          dev.quickening.api.species.Vision vision, StatRanges stats,
                          java.util.Map<EcoId, VanillaSwitches.When> vanillaOff) {
        this(profile, classifier, blocks, senses, locomotion, pathCosts, vision, stats, vanillaOff, java.util.Optional.empty());
    }

    public SpeciesBinding {
        senses = java.util.Set.copyOf(senses);
        vanillaOff = java.util.Map.copyOf(vanillaOff);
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
