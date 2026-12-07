package dev.quickening.api.world.path;

import dev.quickening.api.path.PathCosts;
import dev.quickening.api.path.Volume;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * El agua o el aire vistos por un mob para buscarle ruta en 3D.
 * <ul>
 *   <li>Nadando: solo bloques con agua por los que se pueda pasar (agua, algas, hierba marina...).</li>
 *   <li>Volando: solo bloques sin liquido y sin colision (aire, hierba, flores...). Los sitios
 *       peligrosos de Minecraft (fuego, cactus, bayas...) cuestan segun el mob.</li>
 * </ul>
 * Encima van las preferencias de la especie ({@link PathCosts}): el bloque donde esta, cielo abierto
 * y amenazas. Nunca carga chunks: lo que no esta cargado cuenta como bloqueado.
 */
final class WorldVolume implements Volume {
    private final Level level;
    private final Mob mob;
    private final boolean swim;
    private final PathfindingContext context;
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    private final PathCosts costs;
    private final List<Vec3> threats;
    private final List<BlockCost> blockCosts;

    private record BlockCost(Block block, TagKey<Block> tag, float cost) {
        boolean matches(BlockState state) {
            return block != null ? state.is(block) : state.is(tag);
        }
    }

    private static final Map<PathCosts, List<BlockCost>> COMPILED = new ConcurrentHashMap<>();

    WorldVolume(Mob mob, boolean swim, PathCosts costs, List<Vec3> threats) {
        this.level = mob.level();
        this.mob = mob;
        this.swim = swim;
        this.context = new PathfindingContext(level, mob);
        this.costs = costs;
        this.threats = threats;
        this.blockCosts = costs.blocks().isEmpty() ? List.of() : COMPILED.computeIfAbsent(costs, WorldVolume::compile);
    }

    private static List<BlockCost> compile(PathCosts costs) {
        List<BlockCost> out = new ArrayList<>();
        costs.blocks().forEach((key, cost) -> {
            if (key.startsWith("#")) {
                Identifier id = Identifier.tryParse(key.substring(1));
                if (id != null) out.add(new BlockCost(null, TagKey.create(Registries.BLOCK, id), Math.max(0f, cost)));
            } else {
                Identifier id = Identifier.tryParse(key);
                if (id != null) BuiltInRegistries.BLOCK.getOptional(id).ifPresent(b -> out.add(new BlockCost(b, null, Math.max(0f, cost))));
            }
        });
        return List.copyOf(out);
    }

    @Override
    public float cost(int x, int y, int z) {
        if (!level.hasChunk(x >> 4, z >> 4) || y <= level.getMinY() || y >= level.getMaxY()) return BLOCKED;
        BlockState state = level.getBlockState(pos.set(x, y, z));
        FluidState fluid = state.getFluidState();
        float c = 0f;
        if (swim) {
            if (!fluid.is(FluidTags.WATER) || !state.isPathfindable(PathComputationType.WATER)) return BLOCKED;
        } else {
            if (!fluid.isEmpty() || !state.isPathfindable(PathComputationType.AIR)) return BLOCKED;
            PathType type = WalkNodeEvaluator.getPathTypeStatic(context, pos);
            if (type != PathType.OPEN && type != PathType.WALKABLE) {
                float m = mob.getPathfindingMalus(type);
                if (m > 0f) c += m;
            }
            pos.set(x, y, z);
        }
        return c + speciesCost(state, x, y, z);
    }

    private float speciesCost(BlockState state, int x, int y, int z) {
        if (costs.isEmpty()) return 0f;
        float c = 0f;
        if (!blockCosts.isEmpty() || costs.defaultCost() > 0f) {
            float block = costs.defaultCost();
            for (BlockCost bc : blockCosts) {
                if (bc.matches(state)) {
                    block = bc.cost();
                    break;
                }
            }
            c += block;
        }
        if (costs.openSky() > 0f && level.canSeeSky(pos.set(x, y, z))) c += costs.openSky();
        if (costs.threats() > 0f) {
            for (Vec3 t : threats) {
                double dx = x + 0.5 - t.x, dy = y + 0.5 - t.y, dz = z + 0.5 - t.z;
                c += costs.threatCost(Math.sqrt(dx * dx + dy * dy + dz * dz));
            }
        }
        return c;
    }
}
