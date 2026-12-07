package dev.quickening.wildlife.behavior;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.need.Needs;
import dev.quickening.api.path.PathCosts;
import dev.quickening.api.world.QuickeningSpecies;
import dev.quickening.api.world.SpeciesBinding;
import dev.quickening.api.world.behavior.ActionBehavior;
import dev.quickening.api.world.behavior.Behaviors;
import dev.quickening.api.world.behavior.Movement;
import dev.quickening.wildlife.QuickeningWildlifeMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.Map;

/**
 * Pasear a cubierto ({@code quickening_wildlife:wander_cover}): como el paseo del motor, pero de
 * varios sitios al azar elige el que mas le gusta segun sus {@code path_costs} (el bloque donde
 * acaba y lo expuesto que esta al cielo). Las rutas ya preferian ir entre las algas; con esto el
 * destino tambien, y el pez pasa mas tiempo a cubierto que en agua abierta (R4).
 */
public final class Cover {
    private Cover() {}

    public static final EcoId WANDER_COVER = EcoId.of(QuickeningWildlifeMod.MOD_ID, "wander_cover");

    public static void registerAll() {
        Behaviors.register(WANDER_COVER, new WanderCover(10, 1.0, 6));
    }

    /**
     * Pasear eligiendo, de {@code samples} sitios al azar, el de menor coste para su especie. Los
     * sitios los da el motor (desde la 0.23.0 tambien bajo el agua para los nadadores 3D, y la
     * llegada depende del radio de giro), asi que ya no hacen falta rodeos propios.
     */
    public record WanderCover(int radius, double speed, int samples) implements ActionBehavior {
        @Override
        public Status tick(Mob mob, EcoBrain brain, long gameTime, float seconds) {
            brain.needs().add(Needs.FATIGUE, seconds / 400f);
            if (!Movement.isDone(mob)) return Status.RUNNING;
            PathCosts costs = QuickeningSpecies.get(mob.getType()).map(SpeciesBinding::pathCosts).orElse(PathCosts.NONE);
            Vec3 best = null;
            double bestCost = Double.MAX_VALUE;
            for (int i = 0; i < (costs.isEmpty() ? 1 : samples); i++) {
                Vec3 t = Movement.randomTarget(mob, radius);
                if (t == null) continue;
                // Un poco de azar para que no vaya siempre al mismo rincon.
                double c = cost(mob, costs, t) + mob.getRandom().nextDouble() * 0.05;
                if (c < bestCost) {
                    bestCost = c;
                    best = t;
                }
            }
            if (best == null) return Status.FAILURE;
            Movement.moveTo(mob, best.x, best.y, best.z, speed);
            return Status.RUNNING;
        }
    }

    /**
     * Lo que le cuesta estar en {@code at}: el coste del bloque (el primero de "blocks" que encaje,
     * si no "default") y "open_sky" por la luz del cielo que llega (bajo el agua baja con la
     * profundidad: asi "open_sky" lleva al fondo a los que no quieren estar expuestos).
     */
    static double cost(Mob mob, PathCosts costs, Vec3 at) {
        if (costs.isEmpty()) return 0;
        BlockPos pos = BlockPos.containing(at);
        BlockState state = mob.level().getBlockState(pos);
        double c = costs.defaultCost();
        for (Map.Entry<String, Float> e : costs.blocks().entrySet()) {
            if (matches(state, e.getKey())) {
                c = e.getValue();
                break;
            }
        }
        if (costs.openSky() > 0f) {
            c += costs.openSky() * mob.level().getBrightness(LightLayer.SKY, pos) / 15.0;
        }
        return c;
    }

    private static boolean matches(BlockState state, String key) {
        if (key.startsWith("#")) {
            Identifier id = Identifier.tryParse(key.substring(1));
            return id != null && state.is(TagKey.create(Registries.BLOCK, id));
        }
        Identifier id = Identifier.tryParse(key);
        return id != null && BuiltInRegistries.BLOCK.getKey(state.getBlock()).equals(id);
    }
}
