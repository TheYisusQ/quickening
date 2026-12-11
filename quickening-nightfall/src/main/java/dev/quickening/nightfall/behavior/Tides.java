package dev.quickening.nightfall.behavior;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.perception.Sense;
import dev.quickening.api.perception.Stimulus;
import dev.quickening.api.perception.StimulusKinds;
import dev.quickening.api.world.CreatureTicker;
import dev.quickening.api.world.QuickeningWorld;
import dev.quickening.api.world.WorldEnvironment;
import dev.quickening.api.world.behavior.ActionBehavior;
import dev.quickening.api.world.behavior.Behaviors;
import dev.quickening.api.world.behavior.Combat;
import dev.quickening.api.world.behavior.Movement;
import dev.quickening.api.world.behavior.SeekShade;
import dev.quickening.nightfall.QuickeningNightfallMod;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.zombie.Drowned;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * El ahogado: caza desde el agua. De dia solo va a por lo que esta en el agua y, si esta fuera,
 * vuelve a ella; de noche o con lluvia sale a la orilla. Con tridente ataca desde lejos manteniendo
 * la distancia. Oye a quien nada o rema por encima.
 */
public final class Tides {
    private Tides() {}

    public static final EcoId DROWNED_HUNT = EcoId.of(QuickeningNightfallMod.MOD_ID, "drowned_hunt");
    public static final EcoId TRIDENT = EcoId.of(QuickeningNightfallMod.MOD_ID, "trident");
    public static final EcoId GO_ASHORE = EcoId.of(QuickeningNightfallMod.MOD_ID, "go_ashore");
    public static final EcoId RETURN_TO_WATER = EcoId.of(QuickeningNightfallMod.MOD_ID, "return_to_water");

    /** Hasta donde oye a quien nada o rema, en horizontal. */
    private static final double LISTEN_RANGE = 24;

    public static void registerAll() {
        Behaviors.register(DROWNED_HUNT, new DrownedHunt(Combat.Melee.DEFAULT.withPreference(Undead.ZOMBIE_TASTE)));
        Behaviors.register(TRIDENT, new Combat.Ranged(3f, 8f, 12f, 20, m -> 40, Combat.Shooter.TRIDENT, 1.0,
                Undead.ZOMBIE_TASTE, StimulusKinds.PREY));
        Behaviors.register(GO_ASHORE, new GoAshore());
        Behaviors.register(RETURN_TO_WATER, new ReturnToWater());
    }

    /**
     * Oido bajo el agua: cada medio segundo, quien nada o va en barca moviendose por encima (hasta
     * {@link #LISTEN_RANGE} bloques) deja un ruido donde esta. Un jugador agachado en la barca o
     * quieto no hace ruido.
     */
    public static void listen(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Drowned drowned) || drowned.level().isClientSide()
                || (drowned.tickCount + drowned.getId()) % 10 != 0 || !drowned.isInWater()) return;
        EcoBrain brain = QuickeningWorld.brainOf(drowned).orElse(null);
        if (brain == null) return;
        Level level = drowned.level();
        long now = level.getGameTime();
        for (Player player : level.players()) {
            if (player.isSpectator() || player.isCreative() || player.isSteppingCarefully()) continue;
            double dx = player.getX() - drowned.getX(), dz = player.getZ() - drowned.getZ();
            double horizontal = Math.sqrt(dx * dx + dz * dz);
            if (horizontal > LISTEN_RANGE || player.getY() < drowned.getY() - 2 || player.getY() > drowned.getY() + 24) continue;
            boolean swimming = player.isInWater() && player.getDeltaMovement().horizontalDistanceSqr() > 1.0E-3;
            boolean rowing = player.getVehicle() instanceof AbstractBoat boat && boat.isInWater()
                    && boat.getDeltaMovement().horizontalDistanceSqr() > 1.0E-3;
            if (!swimming && !rowing) continue;
            float intensity = (float) Mth.clamp(0.8 - horizontal / (LISTEN_RANGE * 1.5), 0.15, 0.8);
            BlockPos at = player.blockPosition();
            brain.memory().rememberPlace(new Stimulus(StimulusKinds.NOISE, CreatureTicker.blockKey(at), Sense.HEARING,
                    player.getX(), player.getY(), player.getZ(), intensity, now), 4f, 20f);
        }
    }

    /**
     * Cuerpo a cuerpo de ahogado: el de los zombis, pero nada de verdad cuando la presa esta en el
     * agua (Minecraft solo le deja nadar si tiene un objetivo en el agua).
     */
    public static final class DrownedHunt implements ActionBehavior {
        private final ActionBehavior melee;

        public DrownedHunt(ActionBehavior melee) {
            this.melee = melee;
        }

        @Override
        public void start(Mob mob, EcoBrain brain) {
            if (mob instanceof Drowned d) d.setSearchingForLand(false);
            melee.start(mob, brain);
        }

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            return melee.tick(mob, brain, now, seconds);
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            melee.stop(mob, brain);
        }
    }

    /**
     * Salir a la orilla: busca cerca un sitio en tierra junto al agua (con hueco para estar de pie)
     * y nada hacia arriba hasta alli.
     */
    public static final class GoAshore implements ActionBehavior {
        private final Map<Mob, Vec3> targets = new WeakHashMap<>();

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            if (!mob.isInWater()) return Status.SUCCESS;
            Vec3 target = targets.get(mob);
            if (target == null) {
                target = findShore(mob);
                if (target == null) return Status.FAILURE;
                targets.put(mob, target);
                if (mob instanceof Drowned d) d.setSearchingForLand(true);
            }
            if (Movement.isDone(mob) && !Movement.moveTo(mob, target.x, target.y, target.z, 1.0)) {
                targets.remove(mob);
                return Status.FAILURE;
            }
            return Status.RUNNING;
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            targets.remove(mob);
            if (mob instanceof Drowned d) d.setSearchingForLand(false);
            Movement.stop(mob);
        }

        /** Un bloque de tierra con hueco encima, junto al agua, a menos de 12 bloques. */
        private static @Nullable Vec3 findShore(Mob mob) {
            Level level = mob.level();
            var random = mob.getRandom();
            int sea = level.getSeaLevel();
            Vec3 best = null;
            double bestDist = Double.MAX_VALUE;
            for (int i = 0; i < 20; i++) {
                double x = mob.getX() + random.nextInt(25) - 12, z = mob.getZ() + random.nextInt(25) - 12;
                double y = Math.max(mob.getY(), sea - 1);
                Vec3 g = Combat.Vantage.ground(level, x, y + 1, z, mob);
                if (g == null || g.y < sea - 1) continue;
                if (!nearWater(level, BlockPos.containing(g))) continue;
                double d = g.distanceToSqr(mob.position());
                if (d < bestDist) {
                    bestDist = d;
                    best = g;
                }
            }
            return best;
        }

        private static boolean nearWater(Level level, BlockPos pos) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (level.getFluidState(pos.offset(dx, -1, dz)).is(FluidTags.WATER)) return true;
                }
            }
            return false;
        }
    }

    /**
     * Volver al agua cuando el sol quema: va al agua mas cercana y se mete. Si no la hay, busca
     * sombra como un zombi.
     */
    public static final class ReturnToWater implements ActionBehavior {
        private final SeekShade shade = new SeekShade(12, 1.2, true);
        private final Map<Mob, Vec3> targets = new WeakHashMap<>();

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            if (mob.isInWater() || !WorldEnvironment.daylightBurns(mob)) return Status.SUCCESS;
            Vec3 target = targets.get(mob);
            if (target == null || Movement.isDone(mob)) {
                target = findWater(mob);
                if (target == null) return shade.tick(mob, brain, now, seconds);
                targets.put(mob, target);
                if (!Movement.moveTo(mob, target.x, target.y, target.z, 1.2)) {
                    targets.remove(mob);
                    return shade.tick(mob, brain, now, seconds);
                }
            }
            return Status.RUNNING;
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            targets.remove(mob);
            shade.stop(mob, brain);
        }

        /** El agua mas cercana de unas cuantas miradas al azar, a menos de 16 bloques. */
        private static @Nullable Vec3 findWater(Mob mob) {
            Level level = mob.level();
            var random = mob.getRandom();
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            Vec3 best = null;
            double bestDist = Double.MAX_VALUE;
            for (int i = 0; i < 24; i++) {
                int r = i % 2 == 0 ? 8 : 16;
                int x = Mth.floor(mob.getX()) + random.nextInt(r * 2 + 1) - r;
                int z = Mth.floor(mob.getZ()) + random.nextInt(r * 2 + 1) - r;
                for (int dy = 2; dy >= -6; dy--) {
                    pos.set(x, Mth.floor(mob.getY()) + dy, z);
                    if (level.getFluidState(pos).is(FluidTags.WATER)) {
                        Vec3 v = Vec3.atBottomCenterOf(pos);
                        double d = v.distanceToSqr(mob.position());
                        if (d < bestDist) {
                            bestDist = d;
                            best = v;
                        }
                        break;
                    }
                }
            }
            return best;
        }
    }
}
