package dev.quickening.wildlife.behavior;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.perception.Sense;
import dev.quickening.api.perception.Stimulus;
import dev.quickening.api.perception.StimulusKinds;
import dev.quickening.api.personality.Trait;
import dev.quickening.api.world.QuickeningAttachments;
import dev.quickening.api.world.QuickeningWorld;
import dev.quickening.wildlife.QuickeningWildlifeMod;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Supplier;

/**
 * El susto de un golpe (0.33.0). Un animal golpeado huye en serio y no lo olvida enseguida:
 *
 * <ol>
 *   <li><b>Carrera:</b> corre hasta alejarse {@code run} bloques de donde le pegaron y de quien le
 *       pego (la memoria de la amenaza sigue a esa persona mientras corre, no al sitio del golpe).</li>
 *   <li><b>Nervios:</b> despues, de 30 a 60 s alerta: se aleja andando si se le acerca y mira atras
 *       de vez en cuando (ver {@link Escape.Retreat}).</li>
 *   <li><b>Rencor:</b> durante varios minutos recuerda a quien le pego: si lo ve acercarse, se aparta
 *       andando, y si llega cerca, vuelve a correr.</li>
 * </ol>
 *
 * <p>El susto se guarda con el animal (attachment {@code quickening_wildlife:fright}, 0.34.0): quien
 * le pego (UUID) y los plazos en ticks de juego. Asi sobrevive a salir y volver al mundo y a la
 * descarga del chunk, y con {@code /tick freeze} los plazos no corren (el tiempo de juego se para).
 *
 * <p>Los de su especie que estan cerca se asustan tambien, con una carrera mas corta. Los valores de
 * cada especie estan en {@code data/quickening_wildlife/quickening/susto.json} (lo escribe
 * {@code tools/generar_especies.py}).
 */
public final class Fright {
    private Fright() {}

    /** Valores de una especie. {@code standGround}: lo que planta cara a algo pequeno (0 nunca, 1 siempre si es valiente). */
    public record Params(double run, int nervousMin, int nervousMax, int grudge, double herdRun, double standGround) {}

    /** El susto de un animal. */
    public static final class State {
        UUID attacker;
        Vec3 start = Vec3.ZERO;
        double run;
        boolean running;
        long runUntil, nervousUntil, grudgeUntil;

        State() {}

        State(UUID attacker, Vec3 start, double run, boolean running, long runUntil, long nervousUntil, long grudgeUntil) {
            this.attacker = attacker;
            this.start = start;
            this.run = run;
            this.running = running;
            this.runUntil = runUntil;
            this.nervousUntil = nervousUntil;
            this.grudgeUntil = grudgeUntil;
        }

        public boolean running() { return running; }

        public boolean nervous(long now) { return now < nervousUntil; }

        /** Si {@code e} es quien le asusto. */
        public boolean isAttacker(Entity e) { return attacker != null && attacker.equals(e.getUUID()); }

        boolean active() { return attacker != null && (grudgeUntil > 0 || nervousUntil > 0); }

        static final MapCodec<State> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                UUIDUtil.CODEC.fieldOf("attacker").forGetter(s -> s.attacker),
                Vec3.CODEC.fieldOf("start").forGetter(s -> s.start),
                com.mojang.serialization.Codec.DOUBLE.fieldOf("run").forGetter(s -> s.run),
                com.mojang.serialization.Codec.BOOL.fieldOf("running").forGetter(s -> s.running),
                com.mojang.serialization.Codec.LONG.fieldOf("run_until").forGetter(s -> s.runUntil),
                com.mojang.serialization.Codec.LONG.fieldOf("nervous_until").forGetter(s -> s.nervousUntil),
                com.mojang.serialization.Codec.LONG.fieldOf("grudge_until").forGetter(s -> s.grudgeUntil)
        ).apply(i, State::new));
    }

    private static final DeferredRegister<AttachmentType<?>> TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, QuickeningWildlifeMod.MOD_ID);
    /** El susto guardado con el animal (vacio si no tiene). */
    public static final Supplier<AttachmentType<State>> FRIGHT = TYPES.register("fright",
            () -> AttachmentType.builder(State::new).serialize(State.CODEC, State::active).build());

    private static final Params DEFAULT = new Params(16, 30, 45, 120, 0.6, 0);
    private static final Map<EntityType<?>, Params> TABLE = new HashMap<>();
    private static final Map<Mob, State> STATES = new WeakHashMap<>();
    /** Radio en que los de su especie se asustan con el golpe. */
    private static final double HERD = 16;

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
        load();
        NeoForge.EVENT_BUS.addListener(Fright::onDamage);
        NeoForge.EVENT_BUS.addListener(Fright::onTick);
        NeoForge.EVENT_BUS.addListener(Fright::onJoin);
    }

    /** Al cargarse un animal con un susto guardado (volver al mundo, recargar el chunk), sigue con el. */
    private static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof Mob mob) || !covers(mob)) return;
        State s = mob.getExistingDataOrNull(FRIGHT.get());
        if (s == null || !s.active()) return;
        synchronized (STATES) {
            STATES.put(mob, s);
        }
    }

    private static void load() {
        try (InputStream in = Fright.class.getResourceAsStream("/data/quickening_wildlife/quickening/susto.json")) {
            if (in == null) return;
            JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            for (Map.Entry<String, JsonElement> e : root.entrySet()) {
                if (e.getKey().startsWith("_")) continue;
                JsonObject o = e.getValue().getAsJsonObject();
                Params p = new Params(o.get("run").getAsDouble(), o.getAsJsonArray("nervous").get(0).getAsInt(),
                        o.getAsJsonArray("nervous").get(1).getAsInt(), o.get("grudge").getAsInt(),
                        o.get("herd_run").getAsDouble(), o.get("stand_ground").getAsDouble());
                BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.parse(e.getKey())).ifPresent(t -> TABLE.put(t, p));
            }
        } catch (Exception ex) {
            QuickeningWildlifeMod.LOGGER.error("susto.json", ex);
        }
    }

    public static Params params(Mob mob) {
        return TABLE.getOrDefault(mob.getType(), DEFAULT);
    }

    public static boolean covers(Mob mob) {
        return TABLE.containsKey(mob.getType());
    }

    public static State get(Mob mob) {
        synchronized (STATES) {
            return STATES.get(mob);
        }
    }

    private static void onDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || mob.level().isClientSide() || !covers(mob)) return;
        if (!(event.getSource().getEntity() instanceof LivingEntity attacker) || attacker == mob) return;
        if (attacker.getType() == mob.getType()) return;
        long now = mob.level().getGameTime();
        frighten(mob, attacker, now, 1f);
        for (Mob other : mob.level().getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(HERD),
                m -> m != mob && m.getType() == mob.getType() && m.isAlive())) {
            State s = get(other);
            if (s == null || !s.running) frighten(other, attacker, now, (float) params(other).herdRun());
        }
    }

    /** Asusta a {@code mob}: {@code strength} 1 si le han pegado a el, menos si lo ha visto. */
    static void frighten(Mob mob, Entity attacker, long now, float strength) {
        EcoBrain brain = QuickeningWorld.brainOf(mob).orElse(null);
        if (brain == null) return;
        Params p = params(mob);
        float bold = brain.personality().get(Trait.BOLDNESS);
        State s = new State();
        s.attacker = attacker.getUUID();
        s.start = mob.position();
        s.run = p.run() * strength * (1.2 - 0.4 * bold);
        // Los que corren mucho (0.40.0) huyen mas lejos: la carrera dura parecido en segundos
        s.run *= Sprint.runScale(mob);
        s.running = true;
        s.runUntil = now + 20L * 25;
        int nervous = p.nervousMin() + mob.getRandom().nextInt(Math.max(1, p.nervousMax() - p.nervousMin() + 1));
        s.nervousUntil = now + 20L * Math.round(nervous * strength);
        s.grudgeUntil = now + 20L * Math.round(p.grudge() * (strength >= 1f ? 1f : 0.5f));
        mob.setData(FRIGHT.get(), s);
        synchronized (STATES) {
            STATES.put(mob, s);
        }
        see(mob, brain, attacker, now, 1f);
        Medir.anotar(strength >= 1f ? "golpe" : "susto", mob);
    }

    /** Recuerda la amenaza donde esta ahora quien le asusto. */
    private static void see(Mob mob, EcoBrain brain, Entity attacker, long now, float confidence) {
        brain.perceive(new Stimulus(StimulusKinds.THREAT, attacker.getId(), Sense.SIGHT,
                attacker.getX(), attacker.getY(), attacker.getZ(), confidence, now));
        mob.getData(QuickeningAttachments.CREATURE).markUrgent();
    }

    /**
     * Mientras corre, recuerda la amenaza en la direccion de quien le pego pero a 8 bloques como
     * mucho: asi la huida sigue siendo lo mas urgente aunque ya este lejos (la cercania que mira la
     * utilidad llega solo hasta donde ve) y sigue alejandose de esa persona, no del sitio del golpe.
     */
    private static void seeNear(Mob mob, EcoBrain brain, Entity attacker, long now) {
        Vec3 to = attacker.position().subtract(mob.position());
        double d = to.length();
        Vec3 at = d <= 8 || d < 1.0E-3 ? attacker.position() : mob.position().add(to.scale(8 / d));
        brain.perceive(new Stimulus(StimulusKinds.THREAT, attacker.getId(), Sense.SIGHT, at.x, at.y, at.z, 1f, now));
    }

    private static void onTick(ServerTickEvent.Post event) {
        // Con /tick freeze no se hace nada (y el tiempo de juego, del que cuelgan los plazos, no avanza)
        if (!event.getServer().tickRateManager().runsNormally()) return;
        if (event.getServer().getTickCount() % 5 != 0) return;
        List<Map.Entry<Mob, State>> all;
        synchronized (STATES) {
            if (STATES.isEmpty()) return;
            all = new ArrayList<>(STATES.entrySet());
        }
        for (Map.Entry<Mob, State> e : all) {
            Mob mob = e.getKey();
            State s = e.getValue();
            if (mob == null || !mob.isAlive() || !(mob.level() instanceof ServerLevel level)) {
                remove(mob);
                continue;
            }
            long now = level.getGameTime();
            if (now > s.grudgeUntil && now > s.nervousUntil) {
                remove(mob);
                continue;
            }
            EcoBrain brain = QuickeningWorld.brainOf(mob).orElse(null);
            Entity a = level.getEntity(s.attacker);
            if (a == null) a = level.getServer().getPlayerList().getPlayer(s.attacker);
            if (brain == null || a == null || !a.isAlive() || a.isSpectator()) {
                s.running = false;
                continue;
            }
            double d = mob.distanceTo(a);
            if (s.running) {
                seeNear(mob, brain, a, now);
                if ((mob.position().distanceTo(s.start) >= s.run && d >= s.run * 0.8) || now > s.runUntil) {
                    s.running = false;
                    Medir.anotar("fin_carrera", mob);
                }
            } else if (now < s.grudgeUntil) {
                double sight = brain.species().perception().sightRange();
                if (d > sight * 0.75 || !mob.getSensing().hasLineOfSight(a)) continue;
                if (d < Math.max(7, s.run * 0.4) * Sprint.runScale(mob)) {
                    // Se le acerca quien le pego: vuelve a correr, mas corto.
                    s.start = mob.position();
                    s.run = Math.max(10, s.run * 0.7);
                    s.running = true;
                    s.runUntil = now + 20L * 15;
                    s.nervousUntil = Math.max(s.nervousUntil, now + 20L * 30);
                    see(mob, brain, a, now, 1f);
                    Medir.anotar("rencor", mob);
                } else {
                    // Lo ve a lo lejos: lo tiene presente y se aparta andando.
                    see(mob, brain, a, now, 0.6f);
                }
            }
        }
    }

    private static void remove(Mob mob) {
        synchronized (STATES) {
            STATES.remove(mob);
        }
        if (mob != null && mob.isAlive()) mob.removeData(FRIGHT.get());
    }
}
