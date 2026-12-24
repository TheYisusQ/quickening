package dev.quickening.wildlife.behavior;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.genetics.Gene;
import dev.quickening.api.world.Individuals;
import dev.quickening.api.world.QuickeningWorld;
import dev.quickening.wildlife.QuickeningWildlifeMod;
import dev.quickening.wildlife.anim.AnimAction;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Carrera de huida (0.40.0). A pie no se alcanza a un caballo que huye: mientras un animal huye
 * corriendo, su velocidad sube hasta la de su especie (bloques por segundo), primero una arrancada,
 * luego la sostenida y, cuando se le acaba el aguante, un trote. Descansando lo recupera.
 *
 * <p>La velocidad se ajusta midiendo la real (no depende de como mueva el motor al animal): un
 * modificador transitorio de la velocidad de movimiento que sube o baja hasta llegar a la deseada.
 * Andando, pastando o paseando no cambia nada.
 *
 * <p>Cada individuo corre a su velocidad y aguanta lo suyo segun sus genes ({@link Individuals}). Lo que
 * le queda de aguante se guarda con el (attachment {@code quickening_wildlife:vigor}).
 */
public final class Sprint {
    private Sprint() {}

    /** Por especie: arrancada, sostenida y trote (bloques/s), segundos de arrancada y de aguante total. */
    public record Speeds(double burst, double sustained, double trot, double burstTime, double endurance) {}

    private static final Map<EntityType<?>, Speeds> TABLE = Map.ofEntries(
            Map.entry(EntityTypes.HORSE, new Speeds(13.0, 10.0, 6.0, 4, 35)),
            Map.entry(EntityTypes.CAMEL, new Speeds(10.5, 9.0, 5.0, 4, 40)),
            Map.entry(EntityTypes.LLAMA, new Speeds(9.0, 8.0, 5.0, 3, 25)),
            Map.entry(EntityTypes.TRADER_LLAMA, new Speeds(9.0, 8.0, 5.0, 3, 25)),
            Map.entry(EntityTypes.MULE, new Speeds(9.0, 8.0, 5.0, 3, 35)),
            Map.entry(EntityTypes.DONKEY, new Speeds(8.5, 7.5, 5.0, 3, 30)),
            Map.entry(EntityTypes.GOAT, new Speeds(8.0, 7.0, 5.0, 3, 20)),
            Map.entry(EntityTypes.COW, new Speeds(7.0, 6.0, 4.5, 3, 15)),
            Map.entry(EntityTypes.MOOSHROOM, new Speeds(7.0, 6.0, 4.5, 3, 15)),
            Map.entry(EntityTypes.SHEEP, new Speeds(7.0, 6.0, 4.5, 3, 15)),
            Map.entry(EntityTypes.PIG, new Speeds(4.9, 4.5, 3.8, 2, 12)));
    /** Las crias corren un poco menos. */
    private static final double BABY = 0.85;
    private static final Identifier ID = Identifier.fromNamespaceAndPath(QuickeningWildlifeMod.MOD_ID, "flee_sprint");

    /** Aguante: segundos de carrera que le quedan; -1 = lleno. */
    public record Vigor(float stamina) {
        static final Vigor NEW = new Vigor(-1f);
        static final MapCodec<Vigor> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.FLOAT.fieldOf("stamina").forGetter(Vigor::stamina)).apply(i, Vigor::new));
    }

    private static final DeferredRegister<AttachmentType<?>> TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, QuickeningWildlifeMod.MOD_ID);
    public static final Supplier<AttachmentType<Vigor>> VIGOR = TYPES.register("vigor",
            () -> AttachmentType.builder(() -> Vigor.NEW).serialize(Vigor.CODEC, v -> v.stamina() >= 0f).build());

    /** Estado de la carrera en curso (no se guarda). */
    private static final class Run {
        double mult = 1, speed;
        int ticks;
    }

    private static final Map<Mob, Run> RUNS = new WeakHashMap<>();
    /** Ultimo multiplicador estable por especie, para un individuo medio: la siguiente carrera arranca desde ahi. */
    private static final Map<EntityType<?>, Double> LEARNED = new java.util.concurrent.ConcurrentHashMap<>();

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
        NeoForge.EVENT_BUS.addListener(Sprint::tick);
    }

    /** Cuanto mas lejos huye que un animal normal (la arrancada respecto a 7 bloques/s; nunca menos de 1). */
    public static double runScale(Mob mob) {
        Speeds sp = TABLE.get(mob.getType());
        return sp == null ? 1.0 : Math.max(1.0, sp.burst() / 7.0);
    }

    /** Si su especie tiene carrera propia. */
    static boolean has(Mob mob) {
        return TABLE.containsKey(mob.getType());
    }

    /** Arrancada media de su especie en bloques/s, o {@code fallback} si no esta en la tabla. */
    static double meanRun(Mob mob, double fallback) {
        Speeds sp = TABLE.get(mob.getType());
        return sp == null ? fallback : sp.burst();
    }

    /** Arrancada de este individuo en bloques/s; 0 si su especie no esta en la tabla. */
    static double ownRun(Mob mob) {
        return meanRun(mob, 0) * Individuals.factor(mob, Gene.SPEED);
    }

    /** Velocidad que lleva el animal en bloques/s (para medir). */
    public static double speedOf(Mob mob) {
        Run r = RUNS.get(mob);
        return r == null ? 0 : r.speed;
    }

    private static void tick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Mob mob) || !(mob.level() instanceof ServerLevel level)) return;
        Speeds sp = TABLE.get(mob.getType());
        if (sp == null) return;
        if (!level.tickRateManager().runsNormally()) return;
        AttributeInstance attr = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        if (attr == null) return;
        Vigor vigor = mob.getData(VIGOR.get());
        boolean fleeing = fleeing(mob);
        Run run = RUNS.get(mob);
        if (!fleeing && run == null && vigor.stamina() < 0f) return; // descansado: nada que hacer
        double endurance = sp.endurance() * Individuals.factor(mob, Gene.STAMINA);
        float stamina = vigor.stamina() < 0f ? (float) endurance : vigor.stamina();
        if (!fleeing) {
            if (run != null) {
                RUNS.remove(mob);
                attr.removeModifier(ID);
            }
            // Recupera el aguante descansando: entero en un minuto
            if (vigor.stamina() >= 0f && mob.tickCount % 20 == 0) {
                float s = (float) Math.min(endurance, stamina + endurance / 60.0);
                mob.setData(VIGOR.get(), new Vigor(s >= endurance - 1.0E-3 ? -1f : s));
            }
            return;
        }
        // Lo suyo respecto a un adulto medio de su especie
        double own = Individuals.factor(mob, Gene.SPEED) * (mob.isBaby() ? BABY : 1.0);
        if (run == null) {
            run = new Run();
            // La velocidad real crece con el cuadrado del multiplicador: de ahi las raices
            run.mult = LEARNED.getOrDefault(mob.getType(), 1.0) * Math.sqrt(own);
            RUNS.put(mob, run);
        }
        run.ticks++;
        // Lo que se ha desplazado de verdad en este tick (el motor no siempre lo refleja en la velocidad)
        double dx = mob.getX() - mob.xo, dz = mob.getZ() - mob.zo;
        double now = Math.min(40, Math.sqrt(dx * dx + dz * dz) * 20);
        run.speed += (now - run.speed) * 0.25;
        // Lo que deberia llevar ahora
        double t = run.ticks / 20.0;
        double want = stamina <= 0f ? sp.trot() : t < sp.burstTime() ? sp.burst() : sp.sustained();
        want *= own;
        // Ajuste suave del multiplicador hacia la velocidad deseada (solo si ya se mueve: no en giros parados)
        // (mientras arranca o gira casi parado no sube: se pasaria de largo al coger velocidad)
        if (run.ticks > 10 && run.speed > 0.3) {
            double ratio = Math.min(3.0, want / run.speed);
            double next = run.mult * Math.pow(ratio, ratio > 1 ? 0.08 : 0.3);
            run.mult = Mth.clamp(Math.min(next, run.mult + 0.04), 0.5, 6.0);
            if (run.ticks > 60 && Math.abs(ratio - 1) < 0.1) LEARNED.put(mob.getType(), run.mult / Math.sqrt(own));
        }
        AttributeModifier cur = attr.getModifier(ID);
        double amount = Math.round((run.mult - 1.0) * 100) / 100.0;
        if (cur == null || cur.amount() != amount) {
            attr.addOrUpdateTransientModifier(new AttributeModifier(ID, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
        if (mob.tickCount % 20 == 0) {
            mob.setData(VIGOR.get(), new Vigor(Math.max(0f, stamina - 1f)));
        }
    }

    /** Huyendo a la carrera (no apartandose andando). */
    private static boolean fleeing(Mob mob) {
        EcoBrain brain = QuickeningWorld.brainOf(mob).orElse(null);
        if (brain == null || brain.currentActionId() == null) return false;
        var id = brain.currentActionId();
        String name = id.namespace() + ":" + id.path();
        if (AnimAction.of(name) != AnimAction.FLEE) return false;
        // Apartarse (retreat) es andar, salvo en la carrera del susto de un golpe
        if (name.equals("quickening_wildlife:retreat")) {
            Fright.State f = Fright.get(mob);
            return f != null && f.running();
        }
        return true;
    }
}
