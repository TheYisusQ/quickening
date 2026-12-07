package dev.quickening.api.world;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.perception.PerceptionMemory;
import dev.quickening.api.perception.Sense;
import dev.quickening.api.perception.Stimulus;
import dev.quickening.api.perception.StimulusKinds;
import dev.quickening.api.personality.Trait;
import dev.quickening.api.species.SocialMode;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Vida en grupo: quien manda en la manada y que se cuentan entre ellos.
 *
 * <p>No hay un objeto "manada" guardado en ningun sitio. Cada criatura mira a los suyos que
 * recuerda y sigue al mas dominante, si es mas dominante que ella. Asi las manadas se forman, se
 * parten y se juntan solas, sin datos que se puedan quedar desincronizados.
 */
public final class PackLogic {
    private PackLogic() {}

    /** Dominancia de un individuo: valentia mas agresividad. */
    public static float dominance(EcoBrain brain) {
        return brain.personality().get(Trait.BOLDNESS) + brain.personality().get(Trait.AGGRESSION);
    }

    /** El lider que sigue esta criatura, o null si ella misma es la mas dominante de los que recuerda. */
    public static @Nullable Entity findLeader(Mob mob, EcoBrain brain, long now) {
        float own = dominance(brain);
        Entity best = null;
        float bestDominance = own;
        for (Entity kin : kinInMemory(mob, brain, now)) {
            EcoBrain other = QuickeningWorld.brainOf(kin).orElse(null);
            if (other == null) continue;
            float d = dominance(other);
            // Desempate estable por id para que dos iguales no se sigan el uno al otro.
            if (d > bestDominance || (d == bestDominance && best == null && kin.getId() < mob.getId())) {
                bestDominance = d;
                best = kin;
            }
        }
        return best;
    }

    /**
     * A que grupo pertenece, para cosas compartidas como las marcas de territorio: el id del lider
     * que sigue, o el suyo propio si va solo o es el lider.
     */
    public static long groupKey(Mob mob, EcoBrain brain, long now) {
        if (brain.species().social() == SocialMode.SOLITARY) return mob.getId() + 1L;
        Entity leader = findLeader(mob, brain, now);
        return (leader == null ? mob.getId() : leader.getId()) + 1L;
    }

    /** Distancia al lider, si tiene uno. */
    public static Optional<Double> leaderDistance(Mob mob, EcoBrain brain, long now) {
        Entity leader = findLeader(mob, brain, now);
        return leader == null ? Optional.empty() : Optional.of(Math.sqrt(mob.distanceToSqr(leader)));
    }

    /** Entidades vivas de su especie que recuerda. */
    public static List<Entity> kinInMemory(Mob mob, EcoBrain brain, long now) {
        List<Entity> out = new ArrayList<>(4);
        brain.memory().forEach(now, m -> {
            if (!m.kind().equals(StimulusKinds.KIN)) return;
            Entity e = mob.level().getEntity((int) m.sourceKey());
            if (e != null && e.isAlive()) out.add(e);
        });
        return out;
    }

    /**
     * Comparte con los suyos lo que esta criatura acaba de ver: los rebanos se avisan de las
     * amenazas y las manadas, ademas, de las presas. Lo compartido llega como algo oido y con algo
     * menos de fuerza, y no se vuelve a compartir (asi el aviso no rebota sin fin).
     */
    static void shareWithGroup(Mob mob, EcoBrain brain, long now) {
        SocialMode social = brain.species().social();
        if (social == SocialMode.SOLITARY) return;
        boolean sharePrey = social == SocialMode.PACK;
        List<PerceptionMemory.Memory> toShare = new ArrayList<>(2);
        brain.memory().forEach(now, m -> {
            if (m.lastTime() != now || m.sense() == Sense.HEARING) return; // solo lo visto ahora mismo
            if (m.kind().equals(StimulusKinds.THREAT) || (sharePrey && m.kind().equals(StimulusKinds.PREY))) {
                toShare.add(m);
            }
        });
        if (toShare.isEmpty()) return;
        for (Entity kin : kinInMemory(mob, brain, now)) {
            EcoBrain other = QuickeningWorld.brainOf(kin).orElse(null);
            if (other == null) continue;
            for (PerceptionMemory.Memory m : toShare) {
                other.perceive(new Stimulus(m.kind(), m.sourceKey(), Sense.HEARING, m.x(), m.y(), m.z(),
                        m.confidence() * 0.8f, now));
            }
        }
    }
}
