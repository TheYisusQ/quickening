package dev.quickening.api.world;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.perception.Sense;
import dev.quickening.api.perception.Stimulus;
import dev.quickening.api.perception.StimulusKinds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.VanillaGameEvent;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Sentidos que no son mirar a otras entidades: los <b>ruidos</b> del mundo y las <b>luces</b> que
 * destacan. Solo los tienen las especies que los piden en su JSON ({@code "senses": ["noise", "light"]}).
 *
 * <p>Ruidos: lo que pasa en el mundo (romper o poner bloques, abrir puertas, peleas, explosiones, un
 * jugador corriendo) deja un estimulo de ruido donde paso. Quien lo oye no sabe quien lo hizo, solo
 * donde. Un jugador agachado no hace ruido al andar.
 *
 * <p>Luces: lo que atrae es el <em>contraste</em>. Una antorcha a medianoche destaca mucho; a pleno
 * dia, nada; en una cueva oscura, todo.
 */
public final class WorldSenses {
    private WorldSenses() {}

    /** Hasta donde se oye cada ruido, en bloques. Lo que no esta aqui no hace ruido que importe. */
    private static final Map<GameEvent, Float> LOUDNESS = new IdentityHashMap<>();

    private static void loud(Holder<GameEvent> event, float range) {
        LOUDNESS.put(event.value(), range);
    }

    static {
        loud(GameEvent.BLOCK_DESTROY, 16);
        loud(GameEvent.BLOCK_PLACE, 8);
        loud(GameEvent.BLOCK_OPEN, 12);
        loud(GameEvent.BLOCK_CLOSE, 12);
        loud(GameEvent.CONTAINER_OPEN, 8);
        loud(GameEvent.CONTAINER_CLOSE, 8);
        loud(GameEvent.ENTITY_DAMAGE, 16);
        loud(GameEvent.ENTITY_DIE, 12);
        loud(GameEvent.EXPLODE, 48);
        loud(GameEvent.PROJECTILE_SHOOT, 12);
        loud(GameEvent.PROJECTILE_LAND, 8);
        loud(GameEvent.HIT_GROUND, 6);
        loud(GameEvent.NOTE_BLOCK_PLAY, 16);
        loud(GameEvent.JUKEBOX_PLAY, 32);
        loud(GameEvent.INSTRUMENT_PLAY, 32);
        loud(GameEvent.PRIME_FUSE, 8);
        loud(GameEvent.SHEAR, 6);
        loud(GameEvent.SPLASH, 8);
        loud(GameEvent.EAT, 4);
        loud(GameEvent.DRINK, 4);
        loud(GameEvent.TELEPORT, 8);
        loud(GameEvent.STEP, 4);
        loud(GameEvent.SWIM, 6);
    }

    /** Lo poco que dura el recuerdo de un ruido (segundos de vida media). */
    private static final float NOISE_MEMORY = 20f;
    /** Lo que dura el recuerdo de una luz. */
    private static final float LIGHT_MEMORY = 45f;
    /** Contraste minimo (en niveles de luz, de 0 a 15) para que una luz llame la atencion. */
    private static final int MIN_CONTRAST = 6;
    private static final int LIGHT_SAMPLES = 8;

    static void onGameEvent(VanillaGameEvent event) {
        Level level = event.getLevel();
        if (level.isClientSide()) return;
        Float range = LOUDNESS.get(event.getVanillaEvent().value());
        if (range == null) return;
        Entity cause = event.getCause();
        GameEvent ge = event.getVanillaEvent().value();
        float r = range;
        // Pasos y brazadas: solo los de jugadores cuentan (los animales andan todo el rato), mas fuertes
        // al correr; agachado no se oye.
        if (ge == GameEvent.STEP.value() || ge == GameEvent.SWIM.value()) {
            if (!(cause instanceof Player p) || p.isSteppingCarefully() || p.isSpectator()) return;
            if (p.isSprinting()) r = 10f;
        }
        if (cause instanceof Player p && (p.isSpectator() || p.isCreative()) && ge != GameEvent.EXPLODE.value()) return;
        Vec3 pos = event.getEventPosition();
        long now = level.getGameTime();
        BlockPos block = BlockPos.containing(pos);
        long key = CreatureTicker.blockKey(block);
        final float loudness = r;
        List<Mob> listeners = level.getEntitiesOfClass(Mob.class, new AABB(pos, pos).inflate(r),
                m -> m != cause && m.hasData(QuickeningAttachments.CREATURE));
        for (Mob mob : listeners) {
            SpeciesBinding binding = QuickeningSpecies.get(mob.getType()).orElse(null);
            if (binding == null || !binding.senses(SpeciesBinding.NOISE)) continue;
            double dist = Math.sqrt(mob.distanceToSqr(pos));
            if (dist > loudness) continue;
            CreatureState state = mob.getData(QuickeningAttachments.CREATURE);
            EcoBrain brain = state.brain();
            if (brain == null) continue;
            float intensity = (float) (1.0 - dist / loudness);
            brain.memory().rememberPlace(new Stimulus(StimulusKinds.NOISE, key, Sense.HEARING,
                    pos.x, pos.y, pos.z, intensity, now), 4f, NOISE_MEMORY);
        }
    }

    /**
     * Mira unos cuantos sitios al azar a su alrededor buscando luz de bloques que destaque sobre la
     * luz del cielo de alli y de donde esta. Solo cuenta lo que ve (sin paredes en medio).
     */
    static void perceiveLights(Mob mob, EcoBrain brain, long now) {
        Level level = mob.level();
        float range = brain.species().perception().sightRange();
        int own = ambient(level, mob.blockPosition());
        var random = mob.getRandom();
        Vec3 eye = mob.getEyePosition();
        for (int i = 0; i < LIGHT_SAMPLES; i++) {
            BlockPos pos = BlockPos.containing(mob.getX() + (random.nextDouble() * 2 - 1) * range,
                    mob.getY() + random.nextInt(9) - 3, mob.getZ() + (random.nextDouble() * 2 - 1) * range);
            if (!level.isLoaded(pos) || !level.isEmptyBlock(pos)) continue;
            int light = level.getBrightness(LightLayer.BLOCK, pos);
            int contrast = light - Math.max(own, ambient(level, pos));
            if (contrast < MIN_CONTRAST) continue;
            Vec3 target = Vec3.atCenterOf(pos);
            if (level.clip(new ClipContext(eye, target, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mob))
                    .getType() != HitResult.Type.MISS) continue;
            brain.memory().rememberPlace(new Stimulus(StimulusKinds.LIGHT, CreatureTicker.blockKey(pos), Sense.SIGHT,
                    target.x, target.y, target.z, contrast / 15f, now), 6f, LIGHT_MEMORY);
        }
    }

    /** Luz del cielo que llega a un sitio a esta hora (0 de noche o bajo techo, 15 a pleno sol). */
    private static int ambient(Level level, BlockPos pos) {
        return Math.max(0, level.getBrightness(LightLayer.SKY, pos) - level.getSkyDarken());
    }
}
