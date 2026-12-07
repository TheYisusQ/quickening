package dev.quickening.api.world.path;

import dev.quickening.api.path.PathCosts;
import dev.quickening.api.path.Terrain;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.NodeEvaluator;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * El mundo visto por un mob para buscarle ruta. Usa la clasificacion de bloques de Minecraft
 * (que ya sabe de vallas, losas, puertas, agua, fuego...) con la cache de tipos del propio mundo, y
 * le pone encima:
 * <ul>
 *   <li>los costes del mob (los "malus" de Minecraft: agua, fuego, peligro...);</li>
 *   <li>la correccion de las trampillas abiertas (un hueco, si esta activada en la configuracion);</li>
 *   <li>las preferencias de la especie ({@link PathCosts}): bloques, cielo abierto y amenazas.</li>
 * </ul>
 * Nunca carga chunks: lo que no esta cargado cuenta como bloqueado.
 */
final class WorldTerrain implements Terrain {
    private final Level level;
    private final Mob mob;
    private final PathfindingContext context;
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    private final int height;
    private final boolean trapdoorHoles;
    private final boolean canOpenDoors, canPassDoors;
    private final PathCosts costs;
    private final List<Vec3> threats;
    private final List<BlockCost> blockCosts;

    private record BlockCost(Block block, TagKey<Block> tag, float cost) {
        boolean matches(BlockState state) {
            return block != null ? state.is(block) : state.is(tag);
        }
    }

    private static final Map<PathCosts, List<BlockCost>> COMPILED = new ConcurrentHashMap<>();

    WorldTerrain(Mob mob, int height, boolean trapdoorHoles, PathCosts costs, List<Vec3> threats) {
        this.level = mob.level();
        this.mob = mob;
        this.context = new PathfindingContext(level, mob);
        this.height = Math.max(1, height);
        this.trapdoorHoles = trapdoorHoles;
        NodeEvaluator evaluator = mob.getNavigation().getNodeEvaluator();
        this.canOpenDoors = evaluator != null && evaluator.canOpenDoors();
        this.canPassDoors = evaluator == null || evaluator.canPassDoors();
        this.costs = costs;
        this.threats = threats;
        this.blockCosts = costs.blocks().isEmpty() ? List.of() : COMPILED.computeIfAbsent(costs, WorldTerrain::compile);
    }

    private static List<BlockCost> compile(PathCosts costs) {
        List<BlockCost> out = new ArrayList<>();
        costs.blocks().forEach((key, cost) -> {
            if (key.startsWith("#")) {
                Identifier id = Identifier.tryParse(key.substring(1));
                if (id != null) out.add(new BlockCost(null, TagKey.create(Registries.BLOCK, id), Math.max(0f, cost)));
            } else {
                Identifier id = Identifier.tryParse(key);
                if (id != null) {
                    BuiltInRegistries.BLOCK.getOptional(id).ifPresent(b -> out.add(new BlockCost(b, null, Math.max(0f, cost))));
                }
            }
        });
        return List.copyOf(out);
    }

    private boolean loaded(int x, int z) {
        return level.hasChunk(x >> 4, z >> 4);
    }

    /** Tipo de Minecraft del bloque con los pies ahi, con las puertas segun lo que sepa hacer el mob. */
    private PathType type(int x, int y, int z) {
        PathType t = WalkNodeEvaluator.getPathTypeStatic(context, pos.set(x, y, z));
        if (t == PathType.DOOR_WOOD_CLOSED && canOpenDoors && canPassDoors) return PathType.WALKABLE_DOOR;
        if (t == PathType.DOOR_OPEN && !canPassDoors) return PathType.BLOCKED;
        return t;
    }

    private boolean openTrapdoorBelow(int x, int y, int z) {
        BlockState below = level.getBlockState(pos.set(x, y - 1, z));
        return below.is(BlockTags.TRAPDOORS) && below.getValue(TrapDoorBlock.OPEN);
    }

    @Override
    public float standCost(int x, int y, int z) {
        if (!loaded(x, z) || y <= level.getMinY() || y >= level.getMaxY()) return BLOCKED;
        PathType feet = type(x, y, z);
        // Sin suelo debajo: se caeria.
        if (feet == PathType.OPEN) return BLOCKED;
        if (feet == PathType.ON_TOP_OF_TRAPDOOR && trapdoorHoles && openTrapdoorBelow(x, y, z)) return BLOCKED;
        float worst = mob.getPathfindingMalus(feet);
        if (worst < 0f) return BLOCKED;
        for (int dy = 1; dy < height; dy++) {
            float m = mob.getPathfindingMalus(type(x, y + dy, z));
            if (m < 0f) return BLOCKED;
            worst = Math.max(worst, m);
        }
        return worst + speciesCost(x, y, z);
    }

    private float speciesCost(int x, int y, int z) {
        if (costs.isEmpty()) return 0f;
        float c = 0f;
        if (!blockCosts.isEmpty() || costs.defaultCost() > 0f) {
            BlockState under = level.getBlockState(pos.set(x, y - 1, z));
            float block = costs.defaultCost();
            for (BlockCost bc : blockCosts) {
                if (bc.matches(under)) {
                    block = bc.cost();
                    break;
                }
            }
            c += block;
        }
        if (costs.openSky() > 0f && level.canSeeSky(pos.set(x, y, z))) c += costs.openSky();
        if (costs.threats() > 0f) {
            for (Vec3 t : threats) {
                double dx = x + 0.5 - t.x, dz = z + 0.5 - t.z;
                c += costs.threatCost(Math.sqrt(dx * dx + dz * dz));
            }
        }
        return c;
    }

    @Override
    public boolean clear(int x, int y, int z) {
        if (!loaded(x, z)) return false;
        PathType raw = context.getPathTypeFromState(x, y, z);
        return switch (raw) {
            case OPEN, WATER, DOOR_OPEN, RAIL, DAMAGE_CAUTIOUS -> true;
            case TRAPDOOR -> {
                BlockState s = level.getBlockState(pos.set(x, y, z));
                yield s.is(BlockTags.TRAPDOORS) && s.getValue(TrapDoorBlock.OPEN);
            }
            default -> false;
        };
    }

    @Override
    public double floor(int x, int y, int z) {
        if (!loaded(x, z)) return y;
        BlockPos p = pos.set(x, y, z);
        if (level.getFluidState(p).isSource() || !level.getFluidState(p).isEmpty()) return y + 0.5;
        return WalkNodeEvaluator.getFloorLevel(level, p.immutable());
    }
}
