package dev.ecotone.wildlife.behavior;

import dev.ecotone.api.brain.EcoBrain;
import dev.ecotone.api.core.EcoId;
import dev.ecotone.api.need.Needs;
import dev.ecotone.api.path.PathCosts;
import dev.ecotone.api.world.EcotoneSpecies;
import dev.ecotone.api.world.SpeciesBinding;
import dev.ecotone.api.world.behavior.ActionBehavior;
import dev.ecotone.api.world.behavior.Behaviors;
import dev.ecotone.api.world.behavior.Movement;
import dev.ecotone.wildlife.EcotoneWildlifeMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.Map;

/**
 * Pasear a cubierto ({@code ecotone_wildlife:wander_cover}): como el paseo del motor, pero de
 * varios sitios al azar elige el que mas le gusta segun sus {@code path_costs} (el bloque donde
 * acaba y lo expuesto que esta al cielo). Las rutas ya preferian ir entre las algas; con esto el
 * destino tambien, y el pez pasa mas tiempo a cubierto que en agua abierta (R4).
 */
public final class Cover {
    private Cover() {}

    public static final EcoId WANDER_COVER = EcoId.of(EcotoneWildlifeMod.MOD_ID, "wander_cover");

    public static void registerAll() {
        Behaviors.register(WANDER_COVER, new WanderCover(10, 1.0, 6));
    }

    /** Pasear eligiendo, de {@code samples} sitios al azar, el de menor coste para su especie. */
    public record WanderCover(int radius, double speed, int samples) implements ActionBehavior {
        private static final double MIN_DIST = 3.0;
        private static final long GIVE_UP_TICKS = 200;

        @Override
        public Status tick(Mob mob, EcoBrain brain, long gameTime, float seconds) {
            brain.needs().add(Needs.FATIGUE, seconds / 400f);
            if (!Movement.isDone(mob)) {
                // Si tarda demasiado (un nadador rapido puede quedarse dando vueltas alrededor de un
                // punto sin llegar a tocarlo), lo deja y elige otro sitio.
                if (gameTime < brain.actionTimer()) return Status.RUNNING;
                Movement.stop(mob);
            }
            PathCosts costs = EcotoneSpecies.get(mob.getType()).map(SpeciesBinding::pathCosts).orElse(PathCosts.NONE);
            Vec3 best = null;
            double bestCost = Double.MAX_VALUE;
            for (int i = 0; i < (costs.isEmpty() ? 1 : samples); i++) {
                // En el agua, la mitad de las veces un sitio cualquiera del agua: a los anfibios
                // (ajolote) Minecraft solo les da sitios en la superficie y se quedaban arriba.
                Vec3 t = mob.isInWater() && (i & 1) == 1 ? randomInMedium(mob, radius) : Movement.randomTarget(mob, radius);
                if (t == null) t = randomInMedium(mob, radius);
                // Muy cerca no: los que nadan rapido dan vueltas alrededor de un punto tan proximo.
                if (t == null || t.distanceToSqr(mob.position()) < MIN_DIST * MIN_DIST) continue;
                // Un poco de azar para que no vaya siempre al mismo rincon.
                double c = cost(mob, costs, t) + mob.getRandom().nextDouble() * 0.05;
                if (c < bestCost) {
                    bestCost = c;
                    best = t;
                }
            }
            if (best == null) return Status.FAILURE;
            Movement.moveTo(mob, best.x, best.y, best.z, speed);
            brain.setActionTimer(gameTime + GIVE_UP_TICKS);
            return Status.RUNNING;
        }
    }

    /**
     * Un sitio al azar en su mismo medio (agua si esta en el agua, aire si no). Para los que la
     * busqueda de Minecraft no sabe mover (el calamar no tiene navegacion de nadador y se quedaba
     * quieto sin pasear).
     */
    static Vec3 randomInMedium(Mob mob, int radius) {
        boolean water = mob.isInWater();
        var random = mob.getRandom();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < 10; i++) {
            pos.set(mob.getBlockX() + random.nextInt(radius * 2 + 1) - radius,
                    mob.getBlockY() + random.nextInt(9) - 4,
                    mob.getBlockZ() + random.nextInt(radius * 2 + 1) - radius);
            if (pos.getY() <= mob.level().getMinY() || !mob.level().hasChunkAt(pos)) continue;
            boolean ok = water ? mob.level().getFluidState(pos).is(FluidTags.WATER) : mob.level().isEmptyBlock(pos);
            if (ok) return Vec3.atCenterOf(pos);
        }
        return null;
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
