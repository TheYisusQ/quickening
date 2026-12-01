package dev.ecotone.wildlife.species;

import dev.ecotone.api.core.EcoId;
import dev.ecotone.api.decision.ActionDefinition;
import dev.ecotone.api.decision.Inputs;
import dev.ecotone.api.decision.ResponseCurve;
import dev.ecotone.api.need.Needs;
import dev.ecotone.api.perception.StimulusKinds;
import dev.ecotone.api.personality.Trait;
import dev.ecotone.api.species.PerceptionProfile;
import dev.ecotone.api.species.SocialMode;
import dev.ecotone.api.species.SpeciesProfile;
import dev.ecotone.api.world.behavior.Behaviors;
import dev.ecotone.wildlife.behavior.Graze;

/**
 * La oveja: herbivoro de rebano, asustadiza, pasta a menudo y duerme de noche cerca de los suyos.
 */
public final class SheepSpecies {
    private SheepSpecies() {}

    public static SpeciesProfile create() {
        return SpeciesProfile.builder(EcoId.of("minecraft", "sheep"))
                .social(SocialMode.HERD)
                // Presa: ve casi todo a su alrededor, oye bien y recuerda el peligro un rato.
                .perception(new PerceptionProfile(16f, 300f, 14f, 6f, 12, 25f))
                .needRate(Needs.HUNGER.id(), 3f)   // pasta mucho: unos 13 minutos hasta tener mucha hambre
                .needRate(Needs.THIRST.id(), 0f)   // beber llega mas adelante
                .needRate(Needs.SOCIAL.id(), 1.5f)
                .needRate(Needs.PLAY.id(), 0f)
                .action(ActionDefinition.builder(Behaviors.IDLE).weight(0.15f).build())
                .action(ActionDefinition.builder(Behaviors.WANDER).weight(0.3f)
                        .consider("actividad", Inputs.trait(Trait.ACTIVITY), ResponseCurve.linear(0.6f, 0.4f))
                        .consider("de dia", Inputs.night(), ResponseCurve.INVERSE)
                        .build())
                .action(ActionDefinition.builder(Graze.ID).weight(1f).inertia(0.3f)
                        .consider("hambre", Inputs.need(Needs.HUNGER), ResponseCurve.power(1.5f))
                        .consider("tranquila", Inputs.need(Needs.SAFETY), ResponseCurve.INVERSE)
                        .build())
                .action(ActionDefinition.builder(Behaviors.FLEE).weight(3f).inertia(0.4f)
                        .consider("hay amenaza", Inputs.knows(StimulusKinds.THREAT), ResponseCurve.IDENTITY)
                        .consider("amenaza", Inputs.stimulus(StimulusKinds.THREAT), ResponseCurve.logistic(15f, 0.35f))
                        .consider("cerca", Inputs.proximity(StimulusKinds.THREAT, 16f), ResponseCurve.logistic(8f, 0.2f))
                        .consider("miedosa", Inputs.trait(Trait.BOLDNESS), ResponseCurve.linear(-0.5f, 1f))
                        .build())
                .action(ActionDefinition.builder(Behaviors.REST).weight(0.8f)
                        .consider("cansancio", Inputs.need(Needs.FATIGUE), ResponseCurve.power(2f))
                        .build())
                .action(ActionDefinition.builder(Behaviors.SLEEP).weight(1f).inertia(0.5f)
                        .consider("sueno", Inputs.need(Needs.SLEEP), ResponseCurve.power(1.5f))
                        .consider("noche", Inputs.night(), ResponseCurve.logistic(10f, 0.6f))
                        .consider("tranquila", Inputs.need(Needs.SAFETY), ResponseCurve.INVERSE)
                        .build())
                .action(ActionDefinition.builder(Behaviors.SOCIALIZE).weight(0.7f)
                        .consider("soledad", Inputs.need(Needs.SOCIAL), ResponseCurve.power(1.5f))
                        .consider("ve a los suyos", Inputs.knows(StimulusKinds.KIN), ResponseCurve.IDENTITY)
                        .consider("sociable", Inputs.trait(Trait.SOCIABILITY), ResponseCurve.linear(0.6f, 0.4f))
                        .build())
                .build();
    }
}
