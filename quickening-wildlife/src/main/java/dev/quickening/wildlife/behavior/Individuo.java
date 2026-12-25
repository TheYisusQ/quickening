package dev.quickening.wildlife.behavior;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.genetics.Gene;
import dev.quickening.api.genetics.Genes;
import dev.quickening.api.need.Needs;
import dev.quickening.api.world.Individuals;
import dev.quickening.api.world.QuickeningAttachments;
import dev.quickening.api.world.QuickeningSpecies;
import dev.quickening.api.world.QuickeningWorld;
import dev.quickening.wildlife.QuickeningWildlifeMod;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Lo que cada animal tiene de propio (0.41.0): aplica sus genes a la vida, la fuerza, la velocidad,
 * el salto y el tamano, y le cobra en hambre la energia que gasta al moverse.
 *
 * <p>Se revisa al aparecer y una vez por segundo: asi se notan al momento los cambios de
 * configuracion, de datapack o de jinete, y solo se toca lo que cambia.
 */
public final class Individuo {
    private Individuo() {}

    private static final int EVERY = 20;
    /** A la velocidad de carrera media de su especie, el hambre sube 1 + esto veces mas rapido. */
    static final double EFFORT = 4.0;
    /** Velocidad de referencia (bloques/s) de las especies que no estan en la tabla de {@link Sprint}. */
    private static final double DEFAULT_RUN = 7.0;
    /** Mas rapido que esto no es andar ni correr: lo han movido (teletransporte, portal...). */
    private static final double MAX_SPEED = 30.0;

    private static final Map<Mob, Vec3> LAST = new WeakHashMap<>();

    public static void register() {
        NeoForge.EVENT_BUS.addListener(Individuo::onJoin);
        NeoForge.EVENT_BUS.addListener(Individuo::onTick);
    }

    private static boolean varies(Mob mob) {
        return QuickeningSpecies.get(mob.getType()).map(s -> !s.stats().isEmpty()).orElse(false);
    }

    private static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof Mob mob) || !varies(mob)) return;
        apply(mob);
    }

    private static void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Mob mob) || mob.level().isClientSide()) return;
        if ((mob.tickCount + mob.getId()) % EVERY != 0 || !mob.isAlive()) return;
        spendEnergy(mob);
        if (varies(mob)) apply(mob);
    }

    // --- Genes ---

    private static void apply(Mob mob) {
        if (Individuals.enabled()) equineBase(mob);
        health(mob);
        set(mob, Attributes.ATTACK_DAMAGE, "gene_strength", Individuals.factor(mob, Gene.STRENGTH), false);
        set(mob, Attributes.JUMP_STRENGTH, "gene_jump", Individuals.factor(mob, Gene.JUMP), false);
        // Los que tienen carrera propia ya corren a su velocidad (Sprint); con jinete no manda Sprint.
        // Andando por su cuenta, la velocidad real crece con el cuadrado del atributo (Minecraft lo usa para
        // el empuje y para el paso): de ahi la raiz. Con jinete es proporcional.
        double gene = Individuals.factor(mob, Gene.SPEED);
        double speed = mob.isVehicle() ? gene : Sprint.has(mob) ? 1.0 : Math.sqrt(gene);
        set(mob, Attributes.MOVEMENT_SPEED, "gene_speed", speed, false);
        set(mob, Attributes.FLYING_SPEED, "gene_speed", speed, false);
        set(mob, Attributes.SCALE, "gene_size", scale(mob), false);
    }

    /** El tamano de su cuerpo. El que cabe por un hueco de un bloque sigue cabiendo, por grande que salga. */
    private static double scale(Mob mob) {
        double scale = Individuals.factor(mob, Gene.SIZE);
        float width = mob.getType().getWidth();
        return width < 1f ? Math.min(scale, 0.995 / width) : scale;
    }

    /**
     * La vida va con un modificador que se guarda: Minecraft recorta la vida al maximo al cargar,
     * antes de que nadie pueda ponerle uno temporal. Al cambiar el maximo, conserva la proporcion.
     */
    private static void health(Mob mob) {
        float before = mob.getMaxHealth();
        if (!set(mob, Attributes.MAX_HEALTH, "gene_health", Individuals.factor(mob, Gene.HEALTH), true)) return;
        if (before > 0f && mob.isAlive()) mob.setHealth(mob.getHealth() / before * mob.getMaxHealth());
    }

    /** Deja un atributo multiplicado por {@code factor}. Devuelve si ha cambiado algo. */
    private static boolean set(Mob mob, Holder<Attribute> attribute, String name, double factor, boolean saved) {
        AttributeInstance attr = mob.getAttribute(attribute);
        if (attr == null) return false;
        Identifier id = Identifier.fromNamespaceAndPath(QuickeningWildlifeMod.MOD_ID, name);
        AttributeModifier current = attr.getModifier(id);
        double amount = factor - 1.0;
        if (Math.abs(amount) < 1.0E-4) {
            if (current == null) return false;
            attr.removeModifier(id);
            return true;
        }
        if (current != null && Math.abs(current.amount() - amount) < 1.0E-4) return false;
        AttributeModifier fresh = new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        if (saved) attr.addOrReplacePermanentModifier(fresh);
        else attr.addOrUpdateTransientModifier(fresh);
        return true;
    }

    // --- Caballos y parientes: Minecraft ya les da vida, velocidad y salto al azar ---

    /** Un valor de Minecraft que varia: la media con la que se queda la especie y sus extremos. */
    private record Vanilla(Holder<Attribute> attribute, Gene gene, double mean, double min, double max) {}

    private static final Vanilla HEALTH = new Vanilla(Attributes.MAX_HEALTH, Gene.HEALTH, 22.5, 15, 30);
    private static final Map<EntityType<?>, Vanilla[]> EQUINES = Map.of(
            EntityTypes.HORSE, new Vanilla[]{HEALTH,
                    new Vanilla(Attributes.MOVEMENT_SPEED, Gene.SPEED, 0.225, 0.1125, 0.3375),
                    new Vanilla(Attributes.JUMP_STRENGTH, Gene.JUMP, 0.7, 0.4, 1.0)},
            EntityTypes.DONKEY, fixed(), EntityTypes.MULE, fixed(),
            EntityTypes.LLAMA, fixed(), EntityTypes.TRADER_LLAMA, fixed());

    /** Solo les varia la vida; velocidad y salto, los suyos de siempre (al criar Minecraft los mezcla). */
    private static Vanilla[] fixed() {
        return new Vanilla[]{HEALTH,
                new Vanilla(Attributes.MOVEMENT_SPEED, null, 0.175, 0, 0),
                new Vanilla(Attributes.JUMP_STRENGTH, null, 0.5, 0, 0)};
    }

    /**
     * Pone los valores base de Minecraft en la media de la especie, para que su variacion no se sume a
     * la de los genes. En un animal que aun no tiene genes, esa variacion pasa a ser su gen: el
     * caballo mas rapido de un mundo antiguo sigue siendo el mas rapido.
     */
    private static void equineBase(Mob mob) {
        Vanilla[] values = EQUINES.get(mob.getType());
        if (values == null) return;
        if (!mob.hasData(QuickeningAttachments.GENES)) {
            Genes genes = Individuals.genesOf(mob).orElse(null);
            if (genes == null) return;
            for (Vanilla v : values) {
                AttributeInstance attr = v.gene() == null ? null : mob.getAttribute(v.attribute());
                if (attr != null) genes = genes.with(v.gene(), toGene(attr.getBaseValue(), v.mean(), v.min(), v.max()));
            }
            Individuals.setGenes(mob, genes);
        }
        for (Vanilla v : values) {
            AttributeInstance attr = mob.getAttribute(v.attribute());
            if (attr == null || Math.abs(attr.getBaseValue() - v.mean()) < 1.0E-6) continue;
            float before = mob.getMaxHealth();
            attr.setBaseValue(v.mean());
            if (v.gene() == Gene.HEALTH && before > 0f && mob.isAlive()) {
                mob.setHealth(mob.getHealth() / before * mob.getMaxHealth());
            }
        }
    }

    /** De un valor de Minecraft al gen: la media es 0 y los extremos, lo mas que se da en la naturaleza. */
    static float toGene(double value, double mean, double min, double max) {
        double g = value >= mean ? (value - mean) / (max - mean) : (value - mean) / (mean - min);
        return (float) Math.max(-Genes.WILD_LIMIT, Math.min(Genes.WILD_LIMIT, g));
    }

    // --- Energia ---

    /**
     * Moverse da hambre: cuanto mas rapido, mas energia por segundo. Se mide contra la velocidad media
     * de la especie, no la del individuo: el mas veloz gasta mas solo cuando usa su velocidad.
     */
    private static void spendEnergy(Mob mob) {
        EcoBrain brain = QuickeningWorld.brainOf(mob).orElse(null);
        if (brain == null) return;
        Vec3 now = mob.position(), before = LAST.put(mob, now);
        // Llevado por otro (barca, vagoneta, correa) no gasta: no va por su pie.
        if (before == null || mob.isPassenger() || mob.isLeashed()) return;
        double speed = now.distanceTo(before) * 20.0 / EVERY;
        if (speed > MAX_SPEED) return;
        float perSecond = Needs.HUNGER.ratePerSecond() * brain.needs().rateMultiplier(Needs.HUNGER.id());
        brain.needs().add(Needs.HUNGER, (float) (perSecond * EVERY / 20.0 * effort(speed, Sprint.meanRun(mob, DEFAULT_RUN))));
    }

    /** Hambre extra respecto a estar quieto (0 = nada, {@link #EFFORT} = a la carrera media). */
    static double effort(double speed, double meanRun) {
        double r = Math.min(2.0, speed / meanRun);
        return EFFORT * r * r;
    }
}
