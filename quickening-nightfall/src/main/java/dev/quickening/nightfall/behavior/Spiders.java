package dev.quickening.nightfall.behavior;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.need.Needs;
import dev.quickening.api.perception.Sense;
import dev.quickening.api.perception.Stimulus;
import dev.quickening.api.perception.StimulusKinds;
import dev.quickening.api.world.QuickeningWorld;
import dev.quickening.api.world.behavior.ActionBehavior;
import dev.quickening.api.world.behavior.Behaviors;
import dev.quickening.api.world.behavior.Combat;
import dev.quickening.api.world.behavior.Movement;
import dev.quickening.nightfall.QuickeningNightfallMod;
import com.mojang.serialization.Codec;
import it.unimi.dsi.fastutil.longs.Long2LongMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.rabbit.Rabbit;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Arañas y arañas de cueva: depredadoras con hambre de verdad. De noche (o a oscuras) cazan
 * animales pequeños y jugadores, saltan sobre la presa, la esperan escondidas, siguen el rastro de
 * sangre y tejen telarañas en rincones y techos; la presa que cae en una avisa a las arañas de
 * alrededor. De dia descansan a la sombra y solo atacan si las provocan. Malheridas se retiran.
 * La araña de cueva envenena (Minecraft) y se aparta tras cada mordisco.
 *
 * <p>Las telarañas que tejen respetan {@code mobGriefing}, se guardan con el mundo y se deshacen
 * solas si en {@link #WEB_LIFETIME} ticks no atrapan nada, para no llenar el mundo.
 */
public final class Spiders {
    private Spiders() {}

    public static final EcoId SPIDER_HUNT = EcoId.of(QuickeningNightfallMod.MOD_ID, "spider_hunt");
    public static final EcoId CAVE_SPIDER_HUNT = EcoId.of(QuickeningNightfallMod.MOD_ID, "cave_spider_hunt");
    public static final EcoId RETREAT = EcoId.of(QuickeningNightfallMod.MOD_ID, "spider_retreat");
    public static final EcoId WEAVE = EcoId.of(QuickeningNightfallMod.MOD_ID, "weave");

    /** Ticks que dura una telaraña tejida que no atrapa nada (5 minutos). */
    public static final long WEB_LIFETIME = Long.getLong("quickening.nightfall.webLifetime", 6000L);
    /** Telarañas tejidas como mucho en 8 bloques alrededor, y en todo el mundo. */
    private static final int MAX_NEAR = 3, MAX_TOTAL = 400;
    private static final int CHECK_EVERY = 20;

    /** Prefieren presas pequeñas, faciles de cazar y de comer. */
    public static final Combat.Preference TASTE = (self, target) -> target instanceof Chicken || target instanceof Rabbit ? 1.3f : 1f;

    public static void registerAll() {
        Combat.Melee spider = Combat.Melee.DEFAULT.withPreference(TASTE).withLeap(0.3f).feeding(Needs.HUNGER, 0.05f, 0.6f);
        Behaviors.register(SPIDER_HUNT, spider);
        Behaviors.register(CAVE_SPIDER_HUNT, spider.withLeap(0.2f).withHitAndRun(30));
        Behaviors.register(RETREAT, new Behaviors.Flee(StimulusKinds.PREY));
        Behaviors.register(WEAVE, new Weave());
    }

    // ---- Telarañas tejidas ----

    /** Las telarañas que han tejido las arañas en una dimension: posicion y ultima vez que atraparon algo. */
    public static final class Webs extends SavedData {
        final Long2LongOpenHashMap webs = new Long2LongOpenHashMap();

        public static final Codec<Webs> CODEC = Codec.LONG.listOf().xmap(Webs::fromList, Webs::toList);
        public static final SavedDataType<Webs> TYPE = new SavedDataType<>(
                Identifier.fromNamespaceAndPath(QuickeningNightfallMod.MOD_ID, "spider_webs"), Webs::new, CODEC);

        public Webs() {
        }

        private static Webs fromList(List<Long> list) {
            Webs w = new Webs();
            for (int i = 0; i + 1 < list.size(); i += 2) w.webs.put((long) list.get(i), (long) list.get(i + 1));
            return w;
        }

        private List<Long> toList() {
            List<Long> out = new ArrayList<>(webs.size() * 2);
            for (Long2LongMap.Entry e : webs.long2LongEntrySet()) {
                out.add(e.getLongKey());
                out.add(e.getLongValue());
            }
            return out;
        }

        public int size() {
            return webs.size();
        }

        int countNear(BlockPos pos, int radius) {
            int n = 0;
            long r2 = (long) radius * radius;
            for (long key : webs.keySet()) {
                if (BlockPos.of(key).distSqr(pos) <= r2) n++;
            }
            return n;
        }
    }

    public static Webs webs(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(Webs.TYPE);
    }

    /**
     * Cada segundo: las telarañas tejidas que atrapan a alguien avisan a las arañas de alrededor (16
     * bloques), que lo notan como presa; las que llevan {@link #WEB_LIFETIME} sin atrapar nada se
     * deshacen. Las que alguien ha roto se olvidan.
     */
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % CHECK_EVERY != 0) return;
        Webs data = level.getDataStorage().get(Webs.TYPE);
        if (data == null || data.webs.isEmpty()) return;
        long now = level.getGameTime();
        List<Long> remove = new ArrayList<>();
        for (Long2LongMap.Entry e : data.webs.long2LongEntrySet()) {
            BlockPos pos = BlockPos.of(e.getLongKey());
            if (!level.isLoaded(pos)) continue;
            if (!level.getBlockState(pos).is(Blocks.COBWEB)) {
                remove.add(e.getLongKey());
                continue;
            }
            List<LivingEntity> caught = level.getEntitiesOfClass(LivingEntity.class, new AABB(pos),
                    l -> l.isAlive() && !(l instanceof Spider) && !l.isSpectator());
            if (!caught.isEmpty()) {
                e.setValue(now);
                data.setDirty();
                alert(level, pos, caught, now);
            } else if (now - e.getLongValue() > WEB_LIFETIME) {
                level.removeBlock(pos, false);
                remove.add(e.getLongKey());
            }
        }
        if (!remove.isEmpty()) {
            for (long k : remove) data.webs.remove(k);
            data.setDirty();
        }
    }

    private static void alert(ServerLevel level, BlockPos web, List<LivingEntity> caught, long now) {
        for (Spider spider : level.getEntitiesOfClass(Spider.class, new AABB(web).inflate(16))) {
            EcoBrain brain = QuickeningWorld.brainOf(spider).orElse(null);
            if (brain == null) continue;
            spider.getData(dev.quickening.api.world.QuickeningAttachments.CREATURE).markUrgent();
            for (LivingEntity prey : caught) {
                brain.perceive(new Stimulus(StimulusKinds.PREY, prey.getId(), Sense.TOUCH,
                        prey.getX(), prey.getY(), prey.getZ(), 1f, now));
            }
        }
    }

    /**
     * Tejer: buscar cerca un rincon (un hueco con pared o techo en al menos dos lados, poco
     * iluminado) y poner una telaraña. Respeta {@code mobGriefing} y no teje si ya hay muchas cerca.
     */
    public static final class Weave implements ActionBehavior {
        private final Map<Mob, BlockPos> spots = new WeakHashMap<>();

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            if (!(mob.level() instanceof ServerLevel level) || !EventHooks.canEntityGrief(level, mob)) return Status.FAILURE;
            Webs data = webs(level);
            if (data.size() >= MAX_TOTAL || data.countNear(mob.blockPosition(), 8) >= MAX_NEAR) return Status.FAILURE;
            BlockPos spot = spots.get(mob);
            if (spot == null) {
                spot = find(mob);
                if (spot == null) return Status.FAILURE;
                spots.put(mob, spot);
                Movement.moveTo(mob, spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 0.9);
            }
            if (mob.blockPosition().distSqr(spot) <= 9) {
                spots.remove(mob);
                if (!level.getBlockState(spot).isAir()) return Status.FAILURE;
                level.setBlock(spot, Blocks.COBWEB.defaultBlockState(), 3);
                level.playSound(null, spot, SoundEvents.SPIDER_STEP, SoundSource.HOSTILE, 0.6f, 0.6f);
                data.webs.put(spot.asLong(), now);
                data.setDirty();
                brain.needs().add(Needs.FATIGUE, 0.05f);
                return Status.SUCCESS;
            }
            if (Movement.isDone(mob)) {
                spots.remove(mob);
                return Status.FAILURE;
            }
            return Status.RUNNING;
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            spots.remove(mob);
            Movement.stop(mob);
        }

        /**
         * El rincon mas cerrado (mas paredes, techo u hojas alrededor), oscuro y cercano donde tejer, o
         * null. Mira todos los huecos a 4 bloques: tejer es raro, asi que no importa el coste.
         */
        static @Nullable BlockPos find(Mob mob) {
            ServerLevel level = (ServerLevel) mob.level();
            BlockPos here = mob.blockPosition();
            BlockPos best = null;
            int bestFaces = 1;
            double bestDist = Double.MAX_VALUE;
            for (BlockPos p : BlockPos.betweenClosed(here.offset(-4, -1, -4), here.offset(4, 3, 4))) {
                if (p.equals(here) || p.equals(here.above()) || !level.getBlockState(p).isAir()) continue;
                if (level.getMaxLocalRawBrightness(p) > 11) continue;
                int faces = solidFaces(level, p);
                double d = p.distSqr(here);
                if (faces > bestFaces || (faces == bestFaces && faces > 1 && d < bestDist)) {
                    bestFaces = faces;
                    bestDist = d;
                    best = p.immutable();
                }
            }
            return best;
        }

        static int solidFaces(ServerLevel level, BlockPos p) {
            int n = 0;
            for (Direction d : Direction.values()) {
                if (d == Direction.DOWN) continue;
                BlockPos q = p.relative(d);
                if (level.getBlockState(q).isFaceSturdy(level, q, d.getOpposite())) n++;
                else if (level.getBlockState(q).is(net.minecraft.tags.BlockTags.LEAVES)) n++;
            }
            return n;
        }
    }
}
