package dev.quickening.api.world;

import dev.quickening.api.core.EcoId;
import dev.quickening.api.perception.StimulusKinds;
import dev.quickening.api.species.PerceptionProfile;
import dev.quickening.api.species.Silhouette;
import dev.quickening.api.species.Vision;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Vista realista: ver algo no es saber que es.
 * <ol>
 *   <li><b>Detectar</b>: "hay algo ahi". El alcance baja con poca luz (salvo a quien ve bien de
 *       noche), sube si se mueve o lleva una luz, y baja si va agachado.</li>
 *   <li><b>Reconocer</b>: "es un jugador". De cerca y con luz, al momento; mas lejos, mirando un rato.
 *       Si tiene la misma silueta que quien mira, hace falta acercarse mas (sobre todo de noche). El
 *       olfato reconoce de cerca, y a los suyos los reconoce tambien por el oido.</li>
 * </ol>
 * Lo que ve sin reconocer se recuerda como {@link StimulusKinds#UNKNOWN}.
 */
public final class WorldVision {
    private WorldVision() {}

    public enum Seen { NO, UNKNOWN, RECOGNIZED }

    /** Progreso de reconocimiento por criatura y objetivo. */
    private static final Map<Mob, Map<Integer, float[]>> PROGRESS = new WeakHashMap<>();
    private static final Map<EntityType<?>, Silhouette> SILHOUETTES = new ConcurrentHashMap<>();

    /** Silueta de una entidad: la de su especie si la pone, si no por su forma y tamano. */
    public static Silhouette silhouetteOf(Entity e) {
        if (e instanceof Player) return Silhouette.HUMANOID;
        return SILHOUETTES.computeIfAbsent(e.getType(), t -> {
            Silhouette bySize;
            if (e instanceof Spider) bySize = Silhouette.SPIDER;
            else if (e instanceof Shulker || e instanceof AbstractCubeMob) bySize = Silhouette.BLOCK;
            else if (e instanceof Mob m && m.getNavigation() instanceof net.minecraft.world.entity.ai.navigation.FlyingPathNavigation
                    || e instanceof net.minecraft.world.entity.ambient.Bat
                    || e instanceof net.minecraft.world.entity.monster.Ghast || e instanceof net.minecraft.world.entity.monster.Phantom
                    || e instanceof net.minecraft.world.entity.monster.Vex || e instanceof net.minecraft.world.entity.monster.Blaze)
                bySize = Silhouette.FLYING;
            else bySize = Silhouette.ofSize(e.getBbWidth(), e.getBbHeight());
            return QuickeningSpecies.get(t).map(b -> Silhouette.parse(b.vision().silhouette(), bySize)).orElse(bySize);
        });
    }

    /** Se olvida lo calculado (tras recargar las especies). */
    public static void clearCache() {
        SILHOUETTES.clear();
    }

    /** Si lleva o despide luz y se ve desde lejos: antorcha en la mano, ardiendo o brillando. */
    static boolean conspicuous(Entity e) {
        if (e.isOnFire() || e.isCurrentlyGlowing()) return true;
        if (e instanceof LivingEntity l) return emitsLight(l.getMainHandItem()) || emitsLight(l.getOffhandItem());
        return false;
    }

    private static boolean emitsLight(ItemStack stack) {
        return stack.getItem() instanceof BlockItem bi && bi.getBlock().defaultBlockState().getLightEmission() > 0;
    }

    /**
     * Mira una entidad que tiene en linea de vision dentro de su alcance de vista.
     *
     * @param kind  lo que seria si la reconoce
     * @param sight alcance de vista de ahora (ya con el factor de lo que esta haciendo)
     */
    static Seen look(Mob mob, SpeciesBinding binding, PerceptionProfile p, Entity other, EcoId kind,
                     double dist, double sight, long now) {
        float light = mob.level().getMaxLocalRawBrightness(other.blockPosition()) / 15f;
        float seeing = Math.max(light, binding.vision().nightVisionOrDefault());
        boolean bright = conspicuous(other);
        if (bright) seeing = 1f;
        double detect = sight * visibility(mob, binding.vision().nightVisionOrDefault(), other);
        if (dist > detect) return Seen.NO;

        // Ya sabe lo que es: no lo pierde por alejarse un poco o porque se haga de noche.
        if (mob.getId() >= 0 && QuickeningWorld.brainOf(mob)
                .map(b -> b.memory().confidenceOf(kind, other.getId(), now) > 0.2f).orElse(false)) {
            return Seen.RECOGNIZED;
        }
        // El olfato reconoce de cerca (la mitad de su alcance: el olor llega flojo).
        if (dist <= p.smellRange() * 0.5) return Seen.RECOGNIZED;
        if (StimulusKinds.KIN.equals(kind) && dist <= p.hearingRange()) return Seen.RECOGNIZED;

        double recognize = detect * (0.3 + 0.4 * seeing);
        // Con la misma silueta que el que mira cuesta mas, sobre todo con poca luz.
        if (silhouetteOf(other) == silhouetteOf(mob)) recognize *= 0.6 + 0.4 * seeing;
        if (bright) recognize *= 1.5;
        if (dist <= recognize) {
            clear(mob, other);
            return Seen.RECOGNIZED;
        }
        // Mirando un rato se reconoce tambien desde mas lejos: mas despacio cuanto mas lejos.
        float[] prog = PROGRESS.computeIfAbsent(mob, m -> new HashMap<>()).computeIfAbsent(other.getId(), id -> new float[]{0f, now});
        float dt = Math.min(2f, Math.max(0f, (now - (long) prog[1]) / 20f));
        prog[1] = now;
        double closeness = 1.0 - (dist - recognize) / Math.max(0.5, detect - recognize);
        prog[0] += (float) (dt * 0.8 * closeness);
        if (prog[0] >= 1f) {
            clear(mob, other);
            return Seen.RECOGNIZED;
        }
        return Seen.UNKNOWN;
    }

    /**
     * Lo facil que es ver a alguien, de 0 a 1 (fraccion del alcance de vista a la que se le detecta):
     * la luz donde esta (o lo bien que ve de noche quien mira), si se mueve, si va agachado o lleva una
     * luz, y la invisibilidad, la armadura y la cabeza de la especie que mira como en Minecraft.
     * Es la entrada {@code target_visibility}.
     */
    public static float visibility(Mob mob, float nightVision, Entity other) {
        float light = mob.level().getMaxLocalRawBrightness(other.blockPosition()) / 15f;
        float seeing = Math.max(light, nightVision);
        if (conspicuous(other)) seeing = 1f;
        double v = 0.25 + 0.75 * seeing;
        if (other.getDeltaMovement().horizontalDistanceSqr() > 0.0025) v *= 1.15;
        if (other.isCrouching()) v *= 0.75;
        if (other instanceof net.minecraft.world.entity.LivingEntity l && mob.level() instanceof net.minecraft.server.level.ServerLevel server)
            v *= l.getVisibilityPercent(server, mob);
        return (float) Math.max(0.0, Math.min(1.0, v));
    }

    private static void clear(Mob mob, Entity other) {
        Map<Integer, float[]> m = PROGRESS.get(mob);
        if (m != null) m.remove(other.getId());
    }
}
