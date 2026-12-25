package dev.quickening.api.world;

import dev.quickening.api.QuickeningConfig;
import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.genetics.Alleles;
import dev.quickening.api.genetics.Ancestry;
import dev.quickening.api.genetics.Breed;
import dev.quickening.api.genetics.Gene;
import dev.quickening.api.genetics.Genes;
import dev.quickening.api.genetics.Lineage;
import dev.quickening.api.genetics.Sex;
import dev.quickening.api.genetics.Sexes;
import dev.quickening.api.genetics.StatRanges;
import dev.quickening.api.personality.Personality;
import dev.quickening.api.personality.Trait;
import net.minecraft.server.level.ServerLevel;
import org.jspecify.annotations.Nullable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingConversionEvent;

import java.util.Map;
import java.util.Optional;
import java.util.SplittableRandom;

/**
 * Diferencias entre individuos: los genes de cada criatura y lo que heredan las crias.
 *
 * <p>Solo tienen genes las especies que declaran {@code stats} en su JSON, y linaje (razas y sexo) las que
 * tienen razas o declaran {@code sexes}. Se deciden la primera vez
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

    /** Si las razas cuentan. Apagadas, cada animal conserva la suya sin que se note. */
    public static boolean breedsEnabled() {
        return enabled() && (!QuickeningConfig.SPEC.isLoaded() || QuickeningConfig.INSTANCE.breeds.get());
    }

    /** Si machos y hembras son distintos. Apagado, cada animal conserva su sexo sin que se note. */
    public static boolean sexesEnabled() {
        return enabled() && (!QuickeningConfig.SPEC.isLoaded() || QuickeningConfig.INSTANCE.sexes.get());
    }

    // --- Linaje: razas, genes de aspecto y sexo ---

    /**
     * De donde viene una criatura, este o no activado en la configuracion; vacio si su especie no
     * tiene razas ni sexos. En el servidor, si aun no lo tiene se le da ahora. En el cliente, lo que
     * ha enviado el servidor.
     */
    public static Optional<Lineage> lineageOf(Entity entity) {
        Lineage known = entity.hasData(QuickeningAttachments.LINEAGE) ? entity.getData(QuickeningAttachments.LINEAGE) : null;
        if (!(entity instanceof Mob mob) || !(mob.level() instanceof ServerLevel level) || !enabled()) return Optional.ofNullable(known);
        Sexes sexes = sexes(mob);
        boolean needsSex = sexes != null && (known == null || known.sex() == null);
        boolean needsBreed = (known == null || known.ancestry().isEmpty()) && !Breeds.of(mob.getType()).isEmpty()
                && QuickeningSpecies.get(mob.getType()).isPresent();
        if (!needsSex && !needsBreed) return Optional.ofNullable(known);

        SplittableRandom rng = new SplittableRandom();
        Lineage lineage = known != null ? known : new Lineage(Ancestry.NONE, Alleles.NONE, rng.nextLong(), null);
        if (needsSex) lineage = lineage.withSex(rng.nextFloat() < sexes.maleShare() ? Sex.MALE : Sex.FEMALE);
        if (needsBreed) {
            Breed breed = Breeds.wild(mob, level).orElse(null);
            if (breed != null) lineage = lineage.withBreeds(Ancestry.of(breed.id()), Alleles.random(breed.alleles(), rng));
        }
        // Si ninguna raza sale en este bioma, no hay nada nuevo que guardar
        if (lineage.equals(known) || lineage.sex() == null && lineage.ancestry().isEmpty()) return Optional.ofNullable(known);
        entity.setData(QuickeningAttachments.LINEAGE, lineage);
        // Solo al que acaba de aparecer: el que ya tenia su caracter lo conserva.
        EcoBrain brain = known == null ? brain(mob) : null;
        if (brain != null && brain.lastUpdateTick() < 0L) {
            Personality p = brain.personality();
            if (breedsEnabled()) {
                for (var part : lineage.ancestry().parts().entrySet()) {
                    Breed breed = Breeds.get(part.getKey()).orElse(null);
                    if (breed != null) p = shift(p, breed.personality(), part.getValue());
                }
            }
            brain.setPersonality(shift(p, sexPersonality(mob), 1f));
        }
        return Optional.of(lineage);
    }

    /** Cambia el linaje de una criatura (y lo envia a quien la ve). */
    public static void setLineage(Entity entity, Lineage lineage) {
        entity.setData(QuickeningAttachments.LINEAGE, lineage);
    }

    /** Su sexo; vacio si su especie no los distingue o si estan apagados. Tambien en el cliente. */
    public static Optional<Sex> sexOf(Entity entity) {
        return sexesEnabled() ? lineageOf(entity).map(Lineage::sex) : Optional.empty();
    }

    /** Sus razas y en que parte; {@link Ancestry#NONE} si no tiene o si estan apagadas. Tambien en el cliente. */
    public static Ancestry ancestryOf(Entity entity) {
        return breedsEnabled() ? lineageOf(entity).map(Lineage::ancestry).orElse(Ancestry.NONE) : Ancestry.NONE;
    }

    /** Su raza, si tiene al menos 7/8 de una; vacio si es cruzado. Tambien en el cliente. */
    public static Optional<EcoId> breedOf(Entity entity) {
        return ancestryOf(entity).main();
    }

    /**
     * Un valor de forma de sus razas (campo {@code shape} de su JSON), en proporcion a lo que tiene de
     * cada una. La raza que no lo declara cuenta como {@code fallback}. Tambien en el cliente.
     */
    public static float shape(Entity entity, EcoId id, float fallback) {
        Ancestry ancestry = ancestryOf(entity);
        if (ancestry.isEmpty()) return fallback;
        float sum = 0f;
        for (var part : ancestry.parts().entrySet()) {
            sum += part.getValue() * Breeds.shape(part.getKey(), id, fallback, entity.level().isClientSide());
        }
        return sum;
    }

    /** Si estos dos pueden criar por su sexo: solo se lo impide ser los dos del mismo. */
    public static boolean canPair(Entity a, Entity b) {
        if (!sexesEnabled() || QuickeningConfig.SPEC.isLoaded() && !QuickeningConfig.INSTANCE.oppositeSexToBreed.get()) return true;
        Sex one = sexOf(a).orElse(null);
        return one == null || one != sexOf(b).orElse(null);
    }

    private static @Nullable Sexes sexes(Entity entity) {
        return QuickeningSpecies.get(entity.getType()).flatMap(SpeciesBinding::sexes).orElse(null);
    }

    private static Map<Trait, Float> sexPersonality(Mob mob) {
        Sexes sexes = sexes(mob);
        Sex sex = sexes == null ? null : sexOf(mob).orElse(null);
        return sex == null ? Map.of() : sexes.of(sex).personality();
    }

    private static Personality shift(Personality p, Map<Trait, Float> by, float times) {
        for (var e : by.entrySet()) p = p.with(e.getKey(), p.get(e.getKey()) + e.getValue() * times);
        return p;
    }

    /** Lo que suman a cada gen su raza y su sexo, por {@link Gene#ordinal}. */
    private static float[] shiftOf(Entity entity) {
        float[] shift = new float[Gene.all().length];
        for (var part : ancestryOf(entity).parts().entrySet()) {
            Breed breed = Breeds.get(part.getKey()).orElse(null);
            if (breed != null) breed.genes().forEach((g, v) -> shift[g.ordinal()] += v * part.getValue());
        }
        Sexes sexes = sexes(entity);
        Sex sex = sexes == null ? null : sexOf(entity).orElse(null);
        if (sex != null) sexes.of(sex).genes().forEach((g, v) -> shift[g.ordinal()] += v);
        return shift;
    }

    // --- Genes ---

    /** Sus genes con lo que suman su raza y su sexo. Es lo que se nota ({@link #factor}). Solo en el servidor. */
    public static Optional<Genes> totalGenesOf(Entity entity) {
        return genesOf(entity).map(g -> g.plus(shiftOf(entity)));
    }

    /**
     * Los genes propios de una criatura (sin lo de su raza y su sexo), o vacio si su especie no declara {@code stats}. Si aun no tiene, se
     * le dan ahora unos de salvaje. Solo en el servidor: no se envian al cliente.
     */
    public static Optional<Genes> genesOf(Entity entity) {
        if (entity.level().isClientSide() || !(entity instanceof Mob)) return Optional.empty();
        if (entity.hasData(QuickeningAttachments.GENES)) return Optional.of(entity.getData(QuickeningAttachments.GENES));
        if (!enabled() || stats(entity).isEmpty()) return Optional.empty();
        float spread = Genes.WILD_SPREAD;
        if (breedsEnabled()) {
            spread = ancestryOf(entity).main().flatMap(Breeds::get).map(Breed::spread).orElse(spread);
        }
        Genes fresh = Genes.random(new SplittableRandom(), spread);
        entity.setData(QuickeningAttachments.GENES, fresh);
        return Optional.of(fresh);
    }

    /** Cambia los genes propios de una criatura. */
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
        float factor = totalGenesOf(entity).map(g -> stats.factor(gene, g)).orElse(1f);
        double intensity = QuickeningConfig.SPEC.isLoaded() ? QuickeningConfig.INSTANCE.differenceIntensity.get() : 1.0;
        return (float) Math.max(0.1, 1.0 + (factor - 1.0) * intensity);
    }

    private static void onBaby(BabyEntitySpawnEvent event) {
        Mob child = event.getChild();
        if (child == null || child.level().isClientSide()) return;
        inherit(event.getParentA(), event.getParentB(), child, event.getCausedByPlayer() != null);
    }

    /**
     * Da a una cria los genes, las razas y la personalidad de sus padres. El motor ya lo hace con las crias
     * normales; es publico para los mods con otra forma de criar (huevos...).
     *
     * @param byPlayer si un jugador busco el cruce: solo asi se puede pasar de lo natural
     */
    public static void inherit(Mob mother, Mob father, Mob child, boolean byPlayer) {
        SplittableRandom rng = new SplittableRandom();
        if (enabled() && (sexes(child) != null || !Breeds.of(child.getType()).isEmpty())) {
            Lineage none = new Lineage(Ancestry.NONE, Alleles.NONE, 0L, null);
            Lineage a = lineageOf(mother).orElse(none), b = lineageOf(father).orElse(none);
            setLineage(child, new Lineage(Ancestry.mix(a.ancestry(), b.ancestry()), Alleles.cross(a.alleles(), b.alleles(), rng),
                    rng.nextLong(), sexes(child) == null ? null : rng.nextBoolean() ? Sex.MALE : Sex.FEMALE));
        }
        if (enabled() && !stats(child).isEmpty()) {
            Genes a = genesOf(mother).orElse(Genes.NEUTRAL), b = genesOf(father).orElse(Genes.NEUTRAL);
            boolean beyond = !QuickeningConfig.SPEC.isLoaded() || QuickeningConfig.INSTANCE.breedBeyondWild.get();
            setGenes(child, byPlayer ? Genes.breed(a, b, rng, beyond ? Genes.BRED_LIMIT : Genes.WILD_LIMIT, shiftOf(child))
                    : Genes.breedWild(a, b, rng));
        }
        EcoBrain ma = brain(mother), pa = brain(father), baby = brain(child);
        if (ma != null && pa != null && baby != null) {
            // Con esta variacion la poblacion conserva su variedad generacion tras generacion.
            float mutation = baby.species().personalitySpread() / (float) Math.sqrt(3);
            // Lo propio de su sexo no se hereda: se quita a cada padre y se suma lo de la cria.
            Personality mixed = Personality.inherit(shift(ma.personality(), sexPersonality(mother), -1f),
                    shift(pa.personality(), sexPersonality(father), -1f), rng, mutation);
            baby.setPersonality(shift(mixed, sexPersonality(child), 1f));
        }
    }

    /** Un animal que se transforma en otro (renacuajo en rana...) sigue siendo el mismo individuo. */
    private static void onConversion(LivingConversionEvent.Post event) {
        if (!(event.getEntity() instanceof Mob from) || !(event.getOutcome() instanceof Mob to)) return;
        if (from.level().isClientSide()) return;
        if (from.hasData(QuickeningAttachments.GENES)) setGenes(to, from.getData(QuickeningAttachments.GENES));
        if (from.hasData(QuickeningAttachments.LINEAGE)) setLineage(to, from.getData(QuickeningAttachments.LINEAGE));
        EcoBrain before = brain(from), after = brain(to);
        if (before != null && after != null) after.setPersonality(before.personality());
    }

    /** El cerebro, creandolo si aun no ha pensado nunca (una cria recien nacida), o null si no le toca. */
    private static EcoBrain brain(Mob mob) {
        if (QuickeningSpecies.get(mob.getType()).isEmpty()) return null;
        return mob.getData(QuickeningAttachments.CREATURE).brain();
    }
}
