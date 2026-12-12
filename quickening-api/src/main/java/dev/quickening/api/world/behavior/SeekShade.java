package dev.quickening.api.world.behavior;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.world.WorldEnvironment;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Buscar sombra: mientras el sol le quemaria ({@link WorldEnvironment#daylightBurns}), va al sitio
 * a cubierto mas cercano (bajo un arbol, un techo, en una cueva o, si lo acepta, en el agua) y se
 * queda alli hasta que deje de haber peligro (anochece, llueve). Si no encuentra sombra cerca, falla
 * y se quema como en Minecraft.
 *
 * <p>Se elige desde el JSON con la entrada {@code daylight_burns} (y no {@code sun_exposed}): asi
 * sigue eligiendola ya a la sombra, en vez de salir otra vez al sol a pasear.
 */
public final class SeekShade implements ActionBehavior {
    private static final int SAMPLES = 24;

    private final int radius;
    private final double speed;
    private final boolean acceptsWater;
    private final java.util.function.Predicate<Mob> danger;
    private final java.util.function.Predicate<Mob> exposed;
    private final Map<Mob, Vec3> spots = new WeakHashMap<>();

    /**
     * @param radius       hasta donde busca, en bloques
     * @param speed        velocidad al ir
     * @param acceptsWater si meterse en el agua cuenta como refugio (no se quema en ella)
     */
    public SeekShade(int radius, double speed, boolean acceptsWater) {
        this(radius, speed, acceptsWater, WorldEnvironment::daylightBurns, WorldEnvironment::sunExposed);
    }

    /**
     * Con otra idea de peligro: {@code danger} dice si hay que estar a cubierto (para los no muertos,
     * que el sol queme) y {@code exposed} si ahora mismo esta a la vista del cielo.
     */
    public SeekShade(int radius, double speed, boolean acceptsWater,
                     java.util.function.Predicate<Mob> danger, java.util.function.Predicate<Mob> exposed) {
        this.radius = radius;
        this.speed = speed;
        this.acceptsWater = acceptsWater;
        this.danger = danger;
        this.exposed = exposed;
    }

    /**
     * Para los seres vivos de noche (las arañas): de dia descansan a la sombra. Peligro = es de dia y
     * no llueve; expuesto = ve el cielo.
     */
    public static SeekShade fromDaylight(int radius, double speed) {
        return new SeekShade(radius, speed, false,
                m -> m.level().isBrightOutside() && !m.level().isRainingAt(m.blockPosition()),
                m -> WorldEnvironment.isUnderOpenSky(m.level(), net.minecraft.core.BlockPos.containing(m.getX(), m.getEyeY(), m.getZ())));
    }

    @Override
    public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
        if (!danger.test(mob)) return Status.SUCCESS;
        if (!exposed.test(mob) && !mob.isOnFire()) {
            // A cubierto: espera quieto mirando alrededor.
            spots.remove(mob);
            Movement.stop(mob);
            if (mob.getRandom().nextInt(6) == 0) {
                double a = mob.getRandom().nextDouble() * Math.PI * 2;
                mob.getLookControl().setLookAt(mob.getX() + Math.cos(a) * 5, mob.getEyeY(), mob.getZ() + Math.sin(a) * 5);
            }
            return Status.RUNNING;
        }
        Vec3 spot = spots.get(mob);
        if (spot != null && (Movement.isDone(mob) || mob.position().distanceToSqr(spot) < 1.0)) {
            // Llego (o se paro) y sigue al sol: ese sitio no servia.
            spot = null;
        }
        if (spot == null) {
            spot = find(mob);
            if (spot == null || !Movement.moveTo(mob, spot.x, spot.y, spot.z, speed)) {
                spots.remove(mob);
                return Status.FAILURE;
            }
            spots.put(mob, spot);
        }
        return Status.RUNNING;
    }

    @Override
    public void stop(Mob mob, EcoBrain brain) {
        spots.remove(mob);
        Movement.stop(mob);
    }

    /** El sitio a cubierto mas cercano que encuentra mirando unos cuantos al azar, o null. */
    public @Nullable Vec3 find(Mob mob) {
        Level level = mob.level();
        var random = mob.getRandom();
        Vec3 best = null;
        double bestDist = Double.MAX_VALUE;
        int height = Math.max(1, Mth.ceil(mob.getBbHeight()));
        for (int i = 0; i < SAMPLES; i++) {
            // La mitad de las miradas, cerca: lo primero es lo que tiene al lado.
            int r = (i % 2 == 0) ? Math.max(3, radius / 2) : radius;
            double x = mob.getX() + random.nextInt(r * 2 + 1) - r;
            double z = mob.getZ() + random.nextInt(r * 2 + 1) - r;
            Vec3 g = Combat.Vantage.ground(level, x, mob.getY(), z, mob);
            if (g == null && acceptsWater) g = water(level, x, mob.getY(), z);
            if (g == null) continue;
            BlockPos eyes = BlockPos.containing(g.x, g.y + height - 0.5, g.z);
            boolean shaded = !WorldEnvironment.isUnderOpenSky(level, eyes)
                    || acceptsWater && level.getFluidState(BlockPos.containing(g)).is(FluidTags.WATER);
            if (!shaded) continue;
            double d = g.distanceToSqr(mob.position());
            if (d < bestDist) {
                bestDist = d;
                best = g;
            }
        }
        return best;
    }

    /** Un bloque de agua en esa columna, cerca de la altura {@code y}, o null. */
    private static @Nullable Vec3 water(Level level, double x, double y, double z) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dy = 2; dy >= -4; dy--) {
            pos.set(Mth.floor(x), Mth.floor(y) + dy, Mth.floor(z));
            if (level.getFluidState(pos).is(FluidTags.WATER)) return Vec3.atBottomCenterOf(pos);
        }
        return null;
    }
}
