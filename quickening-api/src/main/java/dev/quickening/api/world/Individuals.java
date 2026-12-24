package dev.quickening.api.world;

import dev.quickening.api.QuickeningConfig;
import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.genetics.Gene;
import dev.quickening.api.genetics.Genes;
import dev.quickening.api.genetics.StatRanges;
import dev.quickening.api.personality.Personality;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingConversionEvent;

import java.util.Optional;
import java.util.SplittableRandom;

/**
 * Diferencias entre individuos: los genes de cada criatura y lo que heredan las crias.
 *
 * <p>Solo tienen genes las especies que declaran {@code stats} en su JSON. Se deciden la primera vez
 * que hacen falta y se guardan con la entidad, aparte de {@link CreatureState}: asi no se pierden si
 * su especie se apaga en la configuracion.
 *
 * <p>El motor no aplica los genes a nada: los mods de contenido preguntan {@link #factor}.
 */
public final class Individuals {
    private Individuals() {}

    static void init() {
        // Al final: otros mods pueden cambiar la cria o cancelar el nacimiento.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, Individuals::onBaby);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, Individuals::onConversion);
    }

    /** Si las diferencias entre individuos estan activadas en la configuracion. */
    public static boolean enabled() {
        return !QuickeningConfig.SPEC.isLoaded() || QuickeningConfig.INSTANCE.individualDifferences.get();
    }

    private static StatRanges stats(Entity entity) {
        return QuickeningSpecies.get(entity.getType()).map(SpeciesBinding::stats).orElse(StatRanges.NONE);
    }

    /**
     * Los genes de una criatura, o vacio si su especie no declara {@code stats}. Si aun no tiene, se
     * le dan ahora unos de salvaje. Solo en el servidor: no se envian al cliente.
     */
    public static Optional<Genes> genesOf(Entity entity) {
        if (entity.level().isClientSide() || !(entity instanceof Mob)) return Optional.empty();
        if (entity.hasData(QuickeningAttachments.GENES)) return Optional.of(entity.getData(QuickeningAttachments.GENES));
        if (!enabled() || stats(entity).isEmpty()) return Optional.empty();
        Genes fresh = Genes.random(new SplittableRandom());
        entity.setData(QuickeningAttachments.GENES, fresh);
        return Optional.of(fresh);
    }

    /** Cambia los genes de una criatura. */
    public static void setGenes(Entity entity, Genes genes) {
        entity.setData(QuickeningAttachments.GENES, genes);
    }

    /**
     * Por cuanto multiplicar una caracteristica de esta criatura respecto a la media de su especie.
     * 1 si no varia en su especie o si las diferencias estan desactivadas.
     */
    public static float factor(Entity entity, Gene gene) {
        if (!enabled()) return 1f;
        StatRanges stats = stats(entity);
        if (stats.isEmpty()) return 1f;
        float factor = genesOf(entity).map(g -> stats.factor(gene, g)).orElse(1f);
        double intensity = QuickeningConfig.SPEC.isLoaded() ? QuickeningConfig.INSTANCE.differenceIntensity.get() : 1.0;
        return (float) Math.max(0.1, 1.0 + (factor - 1.0) * intensity);
    }

    private static void onBaby(BabyEntitySpawnEvent event) {
        Mob child = event.getChild();
        if (child == null || child.level().isClientSide()) return;
        inherit(event.getParentA(), event.getParentB(), child, event.getCausedByPlayer() != null);
    }

    /**
     * Da a una cria los genes y la personalidad de sus padres. El motor ya lo hace con las crias
     * normales; es publico para los mods con otra forma de criar (huevos...).
     *
     * @param byPlayer si un jugador busco el cruce: solo asi se puede pasar de lo natural
     */
    public static void inherit(Mob mother, Mob father, Mob child, boolean byPlayer) {
        SplittableRandom rng = new SplittableRandom();
        if (enabled() && !stats(child).isEmpty()) {
            Genes a = genesOf(mother).orElse(Genes.NEUTRAL), b = genesOf(father).orElse(Genes.NEUTRAL);
            boolean beyond = !QuickeningConfig.SPEC.isLoaded() || QuickeningConfig.INSTANCE.breedBeyondWild.get();
            setGenes(child, byPlayer ? Genes.breed(a, b, rng, beyond ? Genes.BRED_LIMIT : Genes.WILD_LIMIT)
                    : Genes.breedWild(a, b, rng));
        }
        EcoBrain ma = brain(mother), pa = brain(father), baby = brain(child);
        if (ma != null && pa != null && baby != null) {
            // Con esta variacion la poblacion conserva su variedad generacion tras generacion.
            float mutation = baby.species().personalitySpread() / (float) Math.sqrt(3);
            baby.setPersonality(Personality.inherit(ma.personality(), pa.personality(), rng, mutation));
        }
    }

    /** Un animal que se transforma en otro (renacuajo en rana...) sigue siendo el mismo individuo. */
    private static void onConversion(LivingConversionEvent.Post event) {
        if (!(event.getEntity() instanceof Mob from) || !(event.getOutcome() instanceof Mob to)) return;
        if (from.level().isClientSide()) return;
        if (from.hasData(QuickeningAttachments.GENES)) setGenes(to, from.getData(QuickeningAttachments.GENES));
        EcoBrain before = brain(from), after = brain(to);
        if (before != null && after != null) after.setPersonality(before.personality());
    }

    /** El cerebro, creandolo si aun no ha pensado nunca (una cria recien nacida), o null si no le toca. */
    private static EcoBrain brain(Mob mob) {
        if (QuickeningSpecies.get(mob.getType()).isEmpty()) return null;
        return mob.getData(QuickeningAttachments.CREATURE).brain();
    }
}
