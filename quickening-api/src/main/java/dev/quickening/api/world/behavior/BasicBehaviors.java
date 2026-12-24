package dev.quickening.api.world.behavior;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.need.Needs;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;

/**
 * Lo basico que antes hacia la IA de Minecraft y que ahora hace Quickening, decidido igual que todo lo
 * demas: criar, seguir a quien lleva comida, que las crias sigan a los adultos, defenderse y salir a
 * respirar.
 */
public final class BasicBehaviors {
    private BasicBehaviors() {}

    public static final EcoId MATE = EcoId.of("mate");
    public static final EcoId TEMPTED = EcoId.of("tempted");
    public static final EcoId FOLLOW_PARENT = EcoId.of("follow_parent");
    public static final EcoId DEFEND = EcoId.of("defend");
    public static final EcoId SURFACE = EcoId.of("surface");

    /** Como cria cada especie, si no es tener una cria al momento (la tortuga, por ejemplo, pone huevos). */
    private static final java.util.Map<net.minecraft.world.entity.EntityType<?>, java.util.function.BiConsumer<Animal, Animal>> BREEDING =
            new java.util.concurrent.ConcurrentHashMap<>();

    /** Cambia lo que pasa al criar para una especie (lo usan los mods de contenido). */
    public static void setBreedingHandler(net.minecraft.world.entity.EntityType<?> type, java.util.function.BiConsumer<Animal, Animal> handler) {
        BREEDING.put(type, handler);
    }

    static void registerAll() {
        Behaviors.register(MATE, new Mate());
        Behaviors.register(TEMPTED, new Tempted());
        Behaviors.register(FOLLOW_PARENT, new FollowParent());
        Behaviors.register(DEFEND, new Defend());
        Behaviors.register(SURFACE, new Surface());
    }

    /** La pareja mas cercana con la que puede criar (los dos "enamorados"), o null. */
    public static @Nullable Animal findMate(Mob mob, double range) {
        if (!(mob instanceof Animal animal) || !animal.isInLove()) return null;
        return mob.level().getEntitiesOfClass(Animal.class, mob.getBoundingBox().inflate(range),
                        other -> other != animal && animal.canMate(other)
                                && dev.quickening.api.world.Individuals.canPair(animal, other))
                .stream().min(Comparator.comparingDouble(mob::distanceToSqr)).orElse(null);
    }

    /** El jugador cercano que lleva en la mano una comida que le gusta, o null. */
    public static @Nullable Player findTempter(Mob mob, double range) {
        if (!(mob instanceof Animal animal)) return null;
        Player player = mob.level().getNearestPlayer(mob, range);
        if (player == null || player.isSpectator()) return null;
        boolean holdsFood = animal.isFood(player.getMainHandItem()) || animal.isFood(player.getOffhandItem());
        return holdsFood ? player : null;
    }

    /** El adulto de su especie mas cercano, para una cria, o null. */
    public static @Nullable Mob findParent(Mob mob, double range) {
        if (!mob.isBaby()) return null;
        AABB box = mob.getBoundingBox().inflate(range);
        return mob.level().getEntitiesOfClass(Mob.class, box, other -> other.getType() == mob.getType() && !other.isBaby())
                .stream().min(Comparator.comparingDouble(mob::distanceToSqr)).orElse(null);
    }

    /** Quien le ha atacado hace poco (unos 5 segundos), si sigue vivo y cerca. */
    public static @Nullable LivingEntity recentAttacker(Mob mob) {
        LivingEntity attacker = mob.getLastHurtByMob();
        if (attacker == null || !attacker.isAlive()) return null;
        if (mob.tickCount - mob.getLastHurtByMobTimestamp() > 100) return null;
        return mob.distanceToSqr(attacker) < 24 * 24 ? attacker : null;
    }

    /** Criar: ir hacia la pareja enamorada y, al llegar, tener una cria (como en Minecraft). */
    public static final class Mate implements ActionBehavior {
        @Override
        public Status tick(Mob mob, EcoBrain brain, long gameTime, float seconds) {
            Animal partner = findMate(mob, 8);
            if (partner == null) return Status.FAILURE;
            mob.getLookControl().setLookAt(partner, 10f, mob.getMaxHeadXRot());
            if (mob.distanceToSqr(partner) < 9.0) {
                if (mob.level() instanceof ServerLevel server && mob instanceof Animal animal) {
                    var handler = BREEDING.get(animal.getType());
                    if (handler != null) handler.accept(animal, partner);
                    else animal.spawnChildFromBreeding(server, partner);
                }
                return Status.SUCCESS;
            }
            Movement.follow(mob, partner, 1.0);
            return Status.RUNNING;
        }
    }

    /** Seguir al jugador que lleva su comida, sin pegarse del todo. */
    public static final class Tempted implements ActionBehavior {
        @Override
        public Status tick(Mob mob, EcoBrain brain, long gameTime, float seconds) {
            Player player = findTempter(mob, 10);
            if (player == null) return Status.FAILURE;
            mob.getLookControl().setLookAt(player, mob.getMaxHeadYRot() + 20f, mob.getMaxHeadXRot());
            if (mob.distanceToSqr(player) < 6.25) {
                Movement.stop(mob);
            } else {
                Movement.follow(mob, player, 1.1);
            }
            return Status.RUNNING;
        }
    }

    /** Una cria va detras del adulto mas cercano de su especie. */
    public static final class FollowParent implements ActionBehavior {
        @Override
        public Posture.Settle settles(Mob mob, EcoBrain brain) {
            return Posture.Settle.STANDING;
        }

        @Override
        public Status tick(Mob mob, EcoBrain brain, long gameTime, float seconds) {
            Mob parent = findParent(mob, 12);
            if (parent == null) return Status.FAILURE;
            if (mob.distanceToSqr(parent) < 9.0) {
                Movement.stop(mob);
                brain.needs().satisfy(Needs.SOCIAL, seconds / 20f);
                return Status.SUCCESS;
            }
            Movement.follow(mob, parent, 1.15);
            return Status.RUNNING;
        }
    }

    /** Defenderse: plantar cara y morder o golpear a quien le ha atacado. */
    public static final class Defend implements ActionBehavior {
        private static final long ATTACK_COOLDOWN = 20L;

        @Override
        public Status tick(Mob mob, EcoBrain brain, long gameTime, float seconds) {
            LivingEntity attacker = recentAttacker(mob);
            if (attacker == null) return Status.SUCCESS;
            mob.getLookControl().setLookAt(attacker, 30f, 30f);
            if (mob.isWithinMeleeAttackRange(attacker)) {
                if (gameTime >= brain.actionTimer() && mob.level() instanceof ServerLevel server) {
                    mob.swingForAttack(InteractionHand.MAIN_HAND);
                    mob.doHurtTarget(server, attacker);
                    brain.setActionTimer(gameTime + ATTACK_COOLDOWN);
                }
            } else {
                Movement.follow(mob, attacker, 1.4);
            }
            brain.needs().add(Needs.FATIGUE, seconds / 90f);
            return Status.RUNNING;
        }
    }

    /** Salir a respirar: subir hasta el aire mas cercano por encima (delfines). */
    public static final class Surface implements ActionBehavior {
        @Override
        public Status tick(Mob mob, EcoBrain brain, long gameTime, float seconds) {
            if (mob.getAirSupply() >= mob.getMaxAirSupply() * 0.9) return Status.SUCCESS;
            BlockPos.MutableBlockPos cursor = mob.blockPosition().mutable();
            for (int i = 0; i < 24; i++) {
                cursor.move(0, 1, 0);
                if (mob.level().getBlockState(cursor).isAir()) {
                    Movement.moveTo(mob, cursor.getX() + 0.5, cursor.getY(), cursor.getZ() + 0.5, 1.3);
                    return Status.RUNNING;
                }
            }
            return Status.FAILURE;
        }
    }
}
