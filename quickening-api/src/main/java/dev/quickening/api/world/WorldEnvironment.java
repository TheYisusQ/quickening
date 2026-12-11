package dev.quickening.api.world;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;

/**
 * Lo que una criatura puede saber de su entorno: el sol que quema, la dificultad, la luna, la luz.
 * Lo usan las entradas del JSON ({@code daylight_burns}, {@code sun_exposed}, {@code difficulty},
 * {@code moon_phase}, {@code light_level}) y los comportamientos (buscar sombra).
 */
public final class WorldEnvironment {
    private WorldEnvironment() {}

    /**
     * Si el sol quemaria a esta criatura si estuviera a cielo abierto: es de las que arden de dia
     * (etiqueta {@code minecraft:burn_in_daylight}), no lleva nada en la cabeza, no resiste el fuego,
     * es de dia, en su dimension el sol quema a los monstruos y no llueve donde esta.
     */
    public static boolean daylightBurns(Mob mob) {
        if (!mob.getType().builtInRegistryHolder().is(EntityTypeTags.BURN_IN_DAYLIGHT)) return false;
        if (mob.fireImmune() || mob.hasEffect(MobEffects.FIRE_RESISTANCE)) return false;
        if (!mob.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) return false;
        Level level = mob.level();
        if (!level.isBrightOutside()) return false;
        if (!level.environmentAttributes().getValue(EnvironmentAttributes.MONSTERS_BURN, mob.position())) return false;
        BlockPos pos = mob.blockPosition();
        return !(level.isRaining() && level.getBiome(pos).value().getPrecipitationAt(pos, level.getSeaLevel()) == Biome.Precipitation.RAIN);
    }

    /** Si ahora mismo el sol la esta quemando (o la quemara enseguida): {@link #daylightBurns} y a cielo abierto. */
    public static boolean sunExposed(Mob mob) {
        if (!daylightBurns(mob)) return false;
        if (mob.isInWaterOrRain() || mob.isInPowderSnow || mob.wasInPowderSnow) return false;
        return isUnderOpenSky(mob.level(), BlockPos.containing(mob.getX(), mob.getEyeY(), mob.getZ()))
                && mob.getLightLevelDependentMagicValue() > 0.5f;
    }

    /** Si desde ese bloque se ve el cielo (no hay techo). */
    public static boolean isUnderOpenSky(Level level, BlockPos pos) {
        return level.canSeeSky(pos);
    }

    /** La dificultad como numero: 0 pacifico, 1/3 facil, 2/3 normal, 1 dificil. */
    public static float difficulty(Difficulty difficulty) {
        return switch (difficulty) {
            case PEACEFUL -> 0f;
            case EASY -> 1f / 3f;
            case NORMAL -> 2f / 3f;
            case HARD -> 1f;
        };
    }

    /** Lo llena que esta la luna esta noche: 1 luna llena, 0 luna nueva. */
    public static float moonFullness(Level level) {
        return moonFullness(level.environmentAttributes().getDimensionValue(EnvironmentAttributes.MOON_PHASE).index());
    }

    /** Lo llena que esta la luna segun su fase (0 llena ... 4 nueva ... 7 casi llena). */
    public static float moonFullness(int phaseIndex) {
        int i = Math.floorMod(phaseIndex, 8);
        return Math.abs(4 - i) / 4f;
    }

    /** La luz donde esta, de 0 a 1 (la mayor entre la del cielo, ya oscurecida por la hora, y la de bloques). */
    public static float lightLevel(Mob mob) {
        return mob.level().getMaxLocalRawBrightness(mob.blockPosition()) / 15f;
    }
}
