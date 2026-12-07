package dev.quickening.api.pheromone;

import dev.quickening.api.QuickeningRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Punto de entrada a las feromonas: un {@link PheromoneField} por dimension. Cualquier mod puede
 * dejar y oler feromonas con estos metodos, por ejemplo para sus propios insectos.
 */
public final class PheromoneWorld {
    private PheromoneWorld() {}

    private static final Map<ResourceKey<Level>, PheromoneField> FIELDS = new ConcurrentHashMap<>();
    /** Cada cuantos ticks se borran las celdas evaporadas. */
    private static final int SWEEP_EVERY = 600;

    public static PheromoneField field(ServerLevel level) {
        return FIELDS.computeIfAbsent(level.dimension(), k -> new PheromoneField(QuickeningRegistries.PHEROMONES));
    }

    public static void deposit(ServerLevel level, BlockPos pos, PheromoneType type, float amount) {
        field(level).deposit(pos, type, amount, level.getGameTime());
    }

    /** Deja una feromona con dueno (ver {@link PheromoneField#deposit(BlockPos, PheromoneType, float, long, long)}). */
    public static void deposit(ServerLevel level, BlockPos pos, PheromoneType type, float amount, long owner) {
        field(level).deposit(pos, type, amount, level.getGameTime(), owner);
    }

    /** Lo que se huele de otros duenos que no son {@code self}. */
    public static float smellForeign(ServerLevel level, BlockPos pos, PheromoneType type, long self) {
        return field(level).smellForeign(pos, type, self, level.getGameTime());
    }

    public static @Nullable BlockPos uphillForeign(ServerLevel level, BlockPos from, PheromoneType type, int radius, long self) {
        return field(level).uphillForeign(from, type, radius, self, level.getGameTime());
    }

    public static float smell(ServerLevel level, BlockPos pos, PheromoneType type) {
        return field(level).smell(pos, type, level.getGameTime());
    }

    public static @Nullable BlockPos uphill(ServerLevel level, BlockPos from, PheromoneType type, int radius) {
        return field(level).uphill(from, type, radius, level.getGameTime());
    }

    public static void init() {
        NeoForge.EVENT_BUS.addListener(PheromoneWorld::onLevelTick);
        NeoForge.EVENT_BUS.addListener(PheromoneWorld::onServerStopped);
    }

    private static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel server && server.getGameTime() % SWEEP_EVERY == 0) {
            PheromoneField f = FIELDS.get(server.dimension());
            if (f != null) f.sweep(server.getGameTime());
        }
    }

    private static void onServerStopped(ServerStoppedEvent event) {
        FIELDS.clear();
    }
}
