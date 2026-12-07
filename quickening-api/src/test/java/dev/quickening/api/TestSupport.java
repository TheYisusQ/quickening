package dev.quickening.api;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.core.EcoRegistry;
import dev.quickening.api.decision.ActionDefinition;
import dev.quickening.api.decision.DecisionContext;
import dev.quickening.api.decision.Inputs;
import dev.quickening.api.decision.ResponseCurve;
import dev.quickening.api.need.NeedType;
import dev.quickening.api.need.Needs;
import dev.quickening.api.perception.StimulusKinds;
import dev.quickening.api.personality.Trait;
import dev.quickening.api.species.SocialMode;
import dev.quickening.api.species.SpeciesProfile;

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
