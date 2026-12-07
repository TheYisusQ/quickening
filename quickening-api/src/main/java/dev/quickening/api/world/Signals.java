package dev.quickening.api.world;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.need.Needs;
import dev.quickening.api.perception.Sense;
import dev.quickening.api.perception.Stimulus;
import dev.quickening.api.perception.StimulusKinds;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Llamadas entre animales de la misma especie: un aviso de peligro (el golpe del conejo, el bufido
 * del centinela) o una llamada para reunirse (el aullido del lobo). A diferencia de lo que se cuentan
 * los miembros de un grupo que se conocen ({@link PackLogic}), una llamada la oye cualquiera de su
 * especie que este a su alcance, aunque no la conozca.
 */
public final class Signals {
    private Signals() {}

    /**
     * Aviso de peligro: los de su especie a menos de {@code radius} bloques recuerdan la amenaza como
     * algo oido, se ponen en alerta y piensan enseguida (para huir a la vez).
     *
     * @param threat la amenaza, o null si solo se sabe que hay peligro donde esta quien avisa
     * @return cuantos lo oyeron
     */
    public static int alarm(Mob caller, @Nullable Entity threat, double radius) {
        long now = caller.level().getGameTime();
        Entity source = threat != null ? threat : caller;
        long key = threat != null ? threat.getId() : -1L - caller.getId();
        int heard = 0;
        for (Mob other : listeners(caller, radius)) {
            CreatureState state = other.getData(QuickeningAttachments.CREATURE);
            EcoBrain brain = state.brain();
            if (brain == null) continue;
            brain.perceive(new Stimulus(StimulusKinds.THREAT, key, Sense.HEARING,
                    source.getX(), source.getY(), source.getZ(), 0.9f, now));
            brain.needs().set(Needs.SAFETY, Math.max(brain.needs().get(Needs.SAFETY), 0.8f));
            state.markUrgent();
            heard++;
        }
        return heard;
    }

    /**
     * Llamada para reunirse: los de su especie a menos de {@code radius} bloques recuerdan a quien
     * llama como uno de los suyos, aunque este lejos, y pueden ir hacia el.
     *
     * @return cuantos lo oyeron
     */
    public static int call(Mob caller, double radius) {
        long now = caller.level().getGameTime();
        int heard = 0;
        for (Mob other : listeners(caller, radius)) {
            EcoBrain brain = QuickeningWorld.brainOf(other).orElse(null);
            if (brain == null) continue;
            brain.perceive(new Stimulus(StimulusKinds.KIN, caller.getId(), Sense.HEARING,
                    caller.getX(), caller.getY(), caller.getZ(), 1f, now));
            heard++;
        }
        return heard;
    }

    /**
     * Contar a otros donde hay algo (por ejemplo una presa: el gemido de un zombi que atrae a la horda).
     * Lo oyen los que cumplen {@code who} a menos de {@code radius} bloques, aunque sean de otra
     * especie, y lo recuerdan como algo oido.
     *
     * @return cuantos lo oyeron
     */
    public static int share(Mob caller, dev.quickening.api.core.EcoId kind, Entity what, double radius,
                            java.util.function.Predicate<Mob> who) {
        long now = caller.level().getGameTime();
        int heard = 0;
        for (Mob other : caller.level().getEntitiesOfClass(Mob.class, caller.getBoundingBox().inflate(radius),
                m -> m != caller && m.isAlive() && who.test(m) && m.distanceToSqr(caller) <= radius * radius)) {
            if (!other.hasData(QuickeningAttachments.CREATURE)) continue;
            CreatureState state = other.getData(QuickeningAttachments.CREATURE);
            EcoBrain brain = state.brain();
            if (brain == null) continue;
            brain.perceive(new Stimulus(kind, what.getId(), Sense.HEARING, what.getX(), what.getY(), what.getZ(), 0.7f, now));
            state.markUrgent();
            heard++;
        }
        return heard;
    }

    private static List<Mob> listeners(Mob caller, double radius) {
        return caller.level().getEntitiesOfClass(Mob.class, caller.getBoundingBox().inflate(radius),
                m -> m != caller && m.isAlive() && m.getType() == caller.getType()
                        && m.distanceToSqr(caller) <= radius * radius && m.hasData(QuickeningAttachments.CREATURE));
    }
}
