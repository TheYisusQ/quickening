package dev.quickening.wildlife.behavior;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.pheromone.PheromoneWorld;
import dev.quickening.api.pheromone.Pheromones;
import dev.quickening.api.world.behavior.ActionBehavior;
import dev.quickening.api.world.behavior.Behaviors;
import dev.quickening.api.world.behavior.Movement;
import dev.quickening.wildlife.QuickeningWildlifeMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.InfestedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * La lepisma (pececillo de plata): un bicho que vive escondido en la piedra.
 *
 * <ul>
 *   <li>Tranquila y sin nada alrededor, se mete en un bloque de piedra de al lado
 *       ({@code hide_in_stone}), como en Minecraft (solo si las reglas permiten a los mobs cambiar
 *       bloques).</li>
 *   <li>Si la atacan suelta alarma (la misma feromona que las abejas) y despierta a las escondidas en
 *       la piedra de alrededor, que salen.</li>
 *   <li>Las que huelen la alarma van en enjambre a por el atacante ({@code swarm}). Sola y sin alarma,
 *       huye.</li>
 * </ul>
 */
public final class Silverfish {
    private Silverfish() {}

    public static final EcoId HIDE = EcoId.of(QuickeningWildlifeMod.MOD_ID, "hide_in_stone");
    public static final EcoId SWARM = EcoId.of(QuickeningWildlifeMod.MOD_ID, "swarm");

    public static void registerAll() {
        Behaviors.register(HIDE, new Hide());
        Behaviors.register(SWARM, new Swarm());
    }

    /** Al recibir un golpe de alguien: alarma y despertar a las de la piedra de alrededor. */
    public static void onDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity().getType() != EntityTypes.SILVERFISH) return;
        if (!(event.getEntity() instanceof Mob mob) || !(mob.level() instanceof ServerLevel server)) return;
        PheromoneWorld.deposit(server, mob.blockPosition(), Pheromones.ALARM, 4f);
        if (event.getSource().getEntity() instanceof LivingEntity) wakeFriends(server, mob);
    }

    /** Como en Minecraft: las lepismas escondidas a unos bloques salen de la piedra. */
    private static void wakeFriends(ServerLevel level, Mob mob) {
        boolean grief = EventHooks.canEntityGrief(level, mob);
        BlockPos origin = mob.blockPosition();
        BlockPos.MutableBlockPos c = new BlockPos.MutableBlockPos();
        for (int dy = -5; dy <= 5; dy++) {
            for (int dx = -10; dx <= 10; dx++) {
                for (int dz = -10; dz <= 10; dz++) {
                    c.set(origin.getX() + dx, origin.getY() + dy, origin.getZ() + dz);
                    BlockState state = level.getBlockState(c);
                    if (!(state.getBlock() instanceof InfestedBlock infested)) continue;
                    // La alarma llega a las de dentro: salen ya enfadadas.
                    PheromoneWorld.deposit(level, c, Pheromones.ALARM, 4f);
                    if (grief) {
                        // Romperlo hace salir a la lepisma de dentro.
                        level.destroyBlock(c, true, mob);
                    } else {
                        level.setBlock(c, infested.hostStateByInfested(state), Block.UPDATE_ALL);
                    }
                    if (mob.getRandom().nextBoolean()) return;
                }
            }
        }
    }

    /** Meterse en un bloque de piedra de al lado: el bloque pasa a estar infestado y ella desaparece. */
    public static final class Hide implements ActionBehavior {
        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            if (!(mob.level() instanceof ServerLevel server) || !EventHooks.canEntityGrief(server, mob)) return Status.FAILURE;
            BlockPos center = BlockPos.containing(mob.getX(), mob.getY() + 0.5, mob.getZ());
            for (Direction dir : Direction.values()) {
                BlockPos pos = center.relative(dir);
                BlockState state = server.getBlockState(pos);
                if (InfestedBlock.isCompatibleHostBlock(state)) {
                    server.setBlock(pos, InfestedBlock.infestedStateByHost(state), Block.UPDATE_ALL);
                    mob.spawnAnim();
                    mob.discard();
                    return Status.SUCCESS;
                }
            }
            // Sin piedra al lado: busca un poco por ahi.
            if (Movement.isDone(mob)) {
                var next = Movement.randomTarget(mob, 4);
                if (next == null) return Status.FAILURE;
                Movement.moveTo(mob, next.x, next.y, next.z, 1.0);
            }
            return brain.ticksInCurrentAction(now) > 200 ? Status.FAILURE : Status.RUNNING;
        }
    }

    /** Ir en enjambre a por el atacante (o la amenaza que huele cerca) y morderle. */
    public static final class Swarm implements ActionBehavior {
        private static final long ATTACK_COOLDOWN = 20L;

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            LivingEntity foe = Specials.foe(mob, brain, now);
            if (foe == null) return Status.SUCCESS;
            mob.getLookControl().setLookAt(foe, 30f, 30f);
            if (mob.isWithinMeleeAttackRange(foe)) {
                if (now >= brain.actionTimer() && mob.level() instanceof ServerLevel server) {
                    mob.swingForAttack(InteractionHand.MAIN_HAND);
                    mob.doHurtTarget(server, foe);
                    brain.setActionTimer(now + ATTACK_COOLDOWN);
                }
            } else {
                Movement.follow(mob, foe, 1.2);
            }
            return Status.RUNNING;
        }
    }
}
