package dev.ecotone.api;

import dev.ecotone.api.brain.EcoBrain;
import dev.ecotone.api.core.EcoId;
import dev.ecotone.api.decision.UtilityReasoner;
import dev.ecotone.api.need.Needs;
import dev.ecotone.api.perception.Sense;
import dev.ecotone.api.perception.Stimulus;
import dev.ecotone.api.perception.StimulusKinds;
import dev.ecotone.api.personality.Personality;
import org.junit.jupiter.api.Test;

import java.util.SplittableRandom;

import static dev.ecotone.api.TestSupport.*;
import static org.junit.jupiter.api.Assertions.*;

class BrainTest {

    private EcoBrain newSheep() {
        EcoBrain b = EcoBrain.create(sheep(), needRegistry(), new SplittableRandom(1));
        b.setPersonality(Personality.NEUTRAL);
        return b;
    }

    @Test
    void satisfiedSheepIdles() {
        EcoBrain b = newSheep();
        b.needs().set(Needs.HUNGER, 0f);
        b.needs().set(Needs.SLEEP, 0f);
        UtilityReasoner.Decision d = b.think(new Ctx(b, 0, 0.25f));
        assertNotNull(d);
        assertEquals(IDLE, d.id());
    }

    @Test
    void hungrySheepEats() {
        EcoBrain b = newSheep();
        b.needs().set(Needs.HUNGER, 0.9f);
        assertEquals(EAT, b.think(new Ctx(b, 0, 0.25f)).id());
    }

    @Test
    void threatBeatsHunger() {
        EcoBrain b = newSheep();
        b.needs().set(Needs.HUNGER, 0.9f);
        b.perceive(new Stimulus(StimulusKinds.THREAT, 42L, Sense.SIGHT, 5, 64, 5, 0.9f, 0));
        assertEquals(FLEE, b.think(new Ctx(b, 0, 0.25f)).id());
    }

    @Test
    void forgetsThreatAndGoesBackToEating() {
        EcoBrain b = newSheep();
        b.needs().set(Needs.HUNGER, 0.9f);
        b.perceive(new Stimulus(StimulusKinds.THREAT, 42L, Sense.SIGHT, 5, 64, 5, 0.9f, 0));
        assertEquals(FLEE, b.think(new Ctx(b, 0, 0.25f)).id());
        // 2 minutos despues (2400 ticks) la amenaza ya esta olvidada.
        assertEquals(EAT, b.think(new Ctx(b, 2400, 0.25f)).id());
    }

    @Test
    void sleepsAtNightWhenTired() {
        EcoBrain b = newSheep();
        b.needs().set(Needs.HUNGER, 0f);
        b.needs().set(Needs.SLEEP, 0.8f);
        assertEquals(SLEEP, b.think(new Ctx(b, 0, 0.75f)).id());
        assertNotEquals(SLEEP, b.think(new Ctx(b, 1, 0.25f)).id());
    }

    @Test
    void needsAdvanceWithElapsedTimeOnly() {
        EcoBrain b = newSheep();
        b.needs().set(Needs.HUNGER, 0f);
        b.updateNeeds(1000);
        assertEquals(0f, b.needs().get(Needs.HUNGER), 1e-6, "la primera actualizacion solo fija el reloj");
        b.updateNeeds(1000 + 20 * 240); // 240 segundos
        assertEquals(240f / 2400f, b.needs().get(Needs.HUNGER), 1e-4);
    }

    @Test
    void inertiaKeepsCurrentActionOnNearTie() {
        EcoBrain b = newSheep();
        b.needs().set(Needs.HUNGER, 0.5f); // eat ~ 0.25*compensado; ajustamos para empate
        b.needs().set(Needs.SLEEP, 0f);
        EcoId first = b.think(new Ctx(b, 0, 0.25f)).id();
        // Cambio muy pequeno: no deberia cambiar de idea.
        b.needs().add(Needs.HUNGER, first.equals(EAT) ? -0.02f : 0.02f);
        assertEquals(first, b.think(new Ctx(b, 1, 0.25f)).id());
    }
}
