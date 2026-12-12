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
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * El susto de un golpe (0.31.0). Un animal golpeado huye en serio y no lo olvida enseguida:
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
        int attacker;
        Vec3 start;
        double run;
        boolean running;
        long runUntil, nervousUntil, grudgeUntil;

        public boolean running() { return running; }

        public boolean nervous(long now) { return now < nervousUntil; }

        public int attacker() { return attacker; }
    }

    private static final Params DEFAULT = new Params(16, 30, 45, 120, 0.6, 0);
    private static final Map<EntityType<?>, Params> TABLE = new HashMap<>();
    private static final Map<Mob, State> STATES = new WeakHashMap<>();
    /** Radio en que los de su especie se asustan con el golpe. */
    private static final double HERD = 16;

    public static void register() {
        load();
        NeoForge.EVENT_BUS.addListener(Fright::onDamage);
        NeoForge.EVENT_BUS.addListener(Fright::onTick);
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
        s.attacker = attacker.getId();
        s.start = mob.position();
        s.run = p.run() * strength * (1.2 - 0.4 * bold);
        s.running = true;
        s.runUntil = now + 20L * 25;
        int nervous = p.nervousMin() + mob.getRandom().nextInt(Math.max(1, p.nervousMax() - p.nervousMin() + 1));
        s.nervousUntil = now + 20L * Math.round(nervous * strength);
        s.grudgeUntil = now + 20L * Math.round(p.grudge() * (strength >= 1f ? 1f : 0.5f));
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
                if (d < Math.max(7, s.run * 0.4)) {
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
    }
}
