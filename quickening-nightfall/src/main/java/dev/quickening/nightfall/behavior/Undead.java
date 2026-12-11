package dev.quickening.nightfall.behavior;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.perception.PerceptionMemory;
import dev.quickening.api.perception.Sense;
import dev.quickening.api.perception.Stimulus;
import dev.quickening.api.perception.StimulusKinds;
import dev.quickening.api.world.QuickeningWorld;
import dev.quickening.api.world.Signals;
import dev.quickening.api.world.behavior.ActionBehavior;
import dev.quickening.api.world.behavior.Behaviors;
import dev.quickening.api.world.behavior.Combat;
import dev.quickening.api.world.behavior.Movement;
import dev.quickening.nightfall.QuickeningNightfallMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathType;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Los no muertos que van a por los vivos (husk, zombi, ahogado; los esqueletos usan parte de esto).
 * Los mueve el ansia: oyen ruidos, les atraen las luces que destacan, gimen para llamar a la horda,
 * persiguen a la presa mas facil y cercana, la buscan si la pierden, rompen puertas en dificil y se
 * aletargan cuando no pasa nada.
 *
 * <p>No temen a quien les pega: solo huyen de lo que los destruye ({@link #BANE}): el golem de hierro
 * (si van solos) y quien les ha hecho dano con magia (la pocion de curacion de una bruja), que
 * recuerdan mucho rato.
 */
public final class Undead {
    private Undead() {}

    public static final EcoId GROAN = EcoId.of(QuickeningNightfallMod.MOD_ID, "groan");
    public static final EcoId LETHARGY = EcoId.of(QuickeningNightfallMod.MOD_ID, "lethargy");
    public static final EcoId UNDEAD_HUNT = EcoId.of(QuickeningNightfallMod.MOD_ID, "undead_hunt");
    public static final EcoId AVOID_BANE = EcoId.of(QuickeningNightfallMod.MOD_ID, "avoid_bane");
    /**
     * Lo que destruye a un no muerto y de lo que si huye: el golem de hierro, los lobos para los
     * esqueletos y quien le ha herido con magia. Va en las relaciones del JSON como cualquier otro tipo.
     */
    public static final EcoId BANE = EcoId.of(QuickeningNightfallMod.MOD_ID, "bane");
    /** Los que acuden al gemido de los suyos: zombis, husks, ahogados y aldeanos zombi. */
    public static final TagKey<EntityType<?>> HORDE = TagKey.create(Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(QuickeningNightfallMod.MOD_ID, "horde"));

    /** Lo que dura el recuerdo de quien le hizo dano con magia (segundos de vida media). */
    private static final float MAGIC_GRUDGE = 120f;

    /**
     * A quien prefiere un zombi: aldeanos los primeros (como en Minecraft), despues cualquier otro
     * humano (jugador, bruja, illager) y por ultimo los animales.
     */
    public static final Combat.Preference ZOMBIE_TASTE = (self, target) -> {
        if (target instanceof AbstractVillager) return 1.6f;
        if (target instanceof Animal) return 0.6f;
        if (target instanceof IronGolem) return 0.4f;
        return 1f;
    };

    public static void registerAll() {
        Behaviors.register(GROAN, new Groan());
        Behaviors.register(LETHARGY, new Lethargy());
        Behaviors.register(UNDEAD_HUNT, new UndeadHunt(Combat.Melee.DEFAULT.withPreference(ZOMBIE_TASTE)));
        Behaviors.register(AVOID_BANE, new Behaviors.Flee(BANE));
    }

    /**
     * El husk rodea el agua: si se ahoga se convierte en zombi. Para su navegacion el agua no se
     * puede cruzar.
     */
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof Husk husk) {
            husk.setPathfindingMalus(PathType.WATER, -1f);
            husk.setPathfindingMalus(PathType.WATER_BORDER, 8f);
        }
    }

    /**
     * Rencor al reves: quien hiere a un no muerto con magia (la pocion de curacion le hace dano) se
     * convierte en algo de lo que huir, y lo recuerda mucho rato. Asi aprenden a no acercarse a las
     * brujas sin ninguna regla por especie.
     */
    public static void onDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || mob.level().isClientSide()) return;
        DamageSource source = event.getSource();
        if (!source.is(DamageTypes.MAGIC) && !source.is(DamageTypes.INDIRECT_MAGIC)) return;
        if (!(source.getEntity() instanceof LivingEntity attacker) || attacker == mob) return;
        EcoBrain brain = QuickeningWorld.brainOf(mob).orElse(null);
        if (brain == null || !mob.getType().builtInRegistryHolder().is(net.minecraft.tags.EntityTypeTags.UNDEAD)) return;
        long now = mob.level().getGameTime();
        brain.memory().remember(new Stimulus(BANE, attacker.getId(), Sense.TOUCH,
                attacker.getX(), attacker.getY(), attacker.getZ(), 1f, now), MAGIC_GRUDGE);
        // Ya no es una presa: es lo que le destruye.
        brain.memory().forget(StimulusKinds.PREY, attacker.getId());
    }

    /**
     * Gemir: al ver una presa suelta un gemido. Los de la horda que lo oyen (32 bloques) se enteran
     * de donde esta la presa y van a por ella. Asi se juntan las hordas, sin lider.
     */
    public static final class Groan implements ActionBehavior {
        private static final double RANGE = 32;

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            Optional<PerceptionMemory.Memory> prey = brain.memory().strongest(StimulusKinds.PREY, now);
            if (prey.isEmpty()) return Status.FAILURE;
            Entity target = mob.level().getEntity((int) prey.get().sourceKey());
            if (target == null) return Status.FAILURE;
            mob.getLookControl().setLookAt(target, 30f, 30f);
            // Mas fuerte y grave que su gemido normal: se oye lejos.
            if (mob instanceof Husk) mob.playSound(SoundEvents.HUSK_AMBIENT, 2.5f, 0.8f);
            else if (mob instanceof net.minecraft.world.entity.monster.zombie.Drowned) mob.playSound(SoundEvents.DROWNED_AMBIENT, 2.5f, 0.8f);
            else if (mob instanceof Zombie) mob.playSound(SoundEvents.ZOMBIE_AMBIENT, 2.5f, 0.8f);
            else mob.playAmbientSound();
            Signals.share(mob, StimulusKinds.PREY, target, RANGE, m -> m.getType().builtInRegistryHolder().is(HORDE));
            return Status.SUCCESS;
        }
    }

    /** Letargo: saciado y sin nada que oir ni ver, se queda quieto. Percibe algo menos. */
    public static final class Lethargy implements ActionBehavior {
        @Override
        public float perceptionFactor() {
            return 0.7f;
        }

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            Movement.stop(mob);
            if (brain.actionTimer() == 0L) brain.setActionTimer(now + 200 + mob.getRandom().nextInt(200));
            return now < brain.actionTimer() ? Status.RUNNING : Status.SUCCESS;
        }
    }

    /**
     * Perseguir y atacar como el cuerpo a cuerpo del motor, pero un zombi que puede romper puertas
     * (en dificil, como en Minecraft, y si {@code mobGriefing} lo permite) se pone a golpear la
     * puerta de madera que le corta el paso.
     */
    public static final class UndeadHunt implements ActionBehavior {
        /** Ticks que tarda en romper una puerta (como en Minecraft). */
        private static final int BREAK_TICKS = 240;

        private record Breaking(BlockPos door, long start) {}

        private final Map<Integer, Breaking> breaking = new HashMap<>();
        private final ActionBehavior melee;

        public UndeadHunt(ActionBehavior melee) {
            this.melee = melee;
        }

        @Override
        public void start(Mob mob, EcoBrain brain) {
            melee.start(mob, brain);
        }

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            if (mob instanceof Zombie zombie && zombie.canBreakDoors() && mob.level().getDifficulty() == Difficulty.HARD
                    && mob.level() instanceof ServerLevel server && EventHooks.canEntityGrief(server, mob)) {
                Breaking b = breaking.get(mob.getId());
                BlockPos door = b != null ? b.door() : doorAhead(mob);
                if (door != null && isClosedWoodenDoor(mob.level(), door)) {
                    if (b == null) {
                        b = new Breaking(door, now);
                        breaking.put(mob.getId(), b);
                    }
                    breakDoor(mob, b, now);
                    return Status.RUNNING;
                }
                clear(mob);
            }
            return melee.tick(mob, brain, now, seconds);
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            clear(mob);
            melee.stop(mob, brain);
        }

        private void clear(Mob mob) {
            Breaking b = breaking.remove(mob.getId());
            if (b != null) mob.level().destroyBlockProgress(mob.getId(), b.door(), -1);
        }

        private void breakDoor(Mob mob, Breaking b, long now) {
            Level level = mob.level();
            Movement.stop(mob);
            mob.getLookControl().setLookAt(b.door().getX() + 0.5, b.door().getY() + 0.5, b.door().getZ() + 0.5);
            if (mob.getRandom().nextInt(4) == 0) {
                level.levelEvent(1019, b.door(), 0);
                mob.swingForAttack(mob.getUsedItemHand());
            }
            long elapsed = now - b.start();
            level.destroyBlockProgress(mob.getId(), b.door(), (int) (elapsed * 10 / BREAK_TICKS));
            if (elapsed >= BREAK_TICKS) {
                BlockState state = level.getBlockState(b.door());
                level.removeBlock(b.door(), false);
                level.levelEvent(1021, b.door(), 0);
                level.levelEvent(2001, b.door(), Block.getId(state));
                breaking.remove(mob.getId());
            }
        }

        /** Una puerta de madera cerrada en los proximos pasos de su camino, o justo delante. */
        private static BlockPos doorAhead(Mob mob) {
            if (!mob.horizontalCollision) return null;
            Path path = mob.getNavigation().getPath();
            if (path != null && !path.isDone()) {
                for (int i = 0; i < Math.min(path.getNextNodeIndex() + 2, path.getNodeCount()); i++) {
                    Node node = path.getNode(i);
                    BlockPos pos = new BlockPos(node.x, node.y + 1, node.z);
                    if (mob.distanceToSqr(pos.getX(), mob.getY(), pos.getZ()) <= 2.25 && isClosedWoodenDoor(mob.level(), pos)) {
                        return pos;
                    }
                }
            }
            BlockPos ahead = mob.blockPosition().relative(mob.getDirection()).above();
            if (isClosedWoodenDoor(mob.level(), ahead)) return ahead;
            ahead = mob.blockPosition().relative(mob.getDirection());
            return isClosedWoodenDoor(mob.level(), ahead) ? ahead : null;
        }

        private static boolean isClosedWoodenDoor(Level level, BlockPos pos) {
            BlockState state = level.getBlockState(pos);
            return DoorBlock.isWoodenDoor(state) && !state.getValue(DoorBlock.OPEN);
        }
    }
}
