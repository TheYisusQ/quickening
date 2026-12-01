package dev.ecotone.api;

import dev.ecotone.api.brain.EcoBrain;
import dev.ecotone.api.core.EcoId;
import dev.ecotone.api.core.EcoRegistry;
import dev.ecotone.api.decision.ActionDefinition;
import dev.ecotone.api.decision.DecisionContext;
import dev.ecotone.api.decision.Inputs;
import dev.ecotone.api.decision.ResponseCurve;
import dev.ecotone.api.need.NeedType;
import dev.ecotone.api.need.Needs;
import dev.ecotone.api.perception.StimulusKinds;
import dev.ecotone.api.personality.Trait;
import dev.ecotone.api.species.SocialMode;
import dev.ecotone.api.species.SpeciesProfile;

/** Datos de prueba compartidos: un registro propio y una "oveja" sencilla. */
public final class TestSupport {
    private TestSupport() {}

    public static final EcoId IDLE = EcoId.of("idle");
    public static final EcoId EAT = EcoId.of("eat");
    public static final EcoId FLEE = EcoId.of("flee");
    public static final EcoId SLEEP = EcoId.of("sleep");

    public static EcoRegistry<NeedType> needRegistry() {
        EcoRegistry<NeedType> r = new EcoRegistry<>("test_needs");
        Needs.registerDefaults(r);
        r.freeze();
        return r;
    }

    public static SpeciesProfile sheep() {
        return SpeciesProfile.builder(EcoId.of("minecraft", "sheep"))
                .social(SocialMode.HERD)
                .action(ActionDefinition.builder(IDLE).weight(0.2f).build())
                .action(ActionDefinition.builder(EAT)
                        .consider("hambre", Inputs.need(Needs.HUNGER), ResponseCurve.power(2f))
                        .consider("sin peligro", Inputs.stimulus(StimulusKinds.THREAT), ResponseCurve.INVERSE)
                        .build())
                .action(ActionDefinition.builder(FLEE).weight(3f)
                        .consider("amenaza", Inputs.stimulus(StimulusKinds.THREAT), ResponseCurve.logistic(12f, 0.3f))
                        .consider("miedo", Inputs.trait(Trait.BOLDNESS), ResponseCurve.linear(-0.6f, 1f))
                        .build())
                .action(ActionDefinition.builder(SLEEP)
                        .consider("sueno", Inputs.need(Needs.SLEEP), ResponseCurve.power(2f))
                        .consider("noche", Inputs.night(), ResponseCurve.logistic(10f, 0.6f))
                        .build())
                .build();
    }

    /** Contexto con hora fija. */
    public record Ctx(EcoBrain brain, long gameTime, float dayTime) implements DecisionContext {
    }
}
