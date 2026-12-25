package dev.quickening.wildlife.anim;

import dev.quickening.api.world.behavior.Posture;
import dev.quickening.api.world.path.Navigator;
import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.perception.PerceptionMemory;
import dev.quickening.api.perception.StimulusKinds;
import dev.quickening.api.world.QuickeningWorld;
import dev.quickening.wildlife.QuickeningWildlifeMod;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Servidor: resume el cerebro de los animales animados en un {@link AnimSync} y lo manda al
 * cliente solo cuando cambia. Solo lee el cerebro: no toca la IA.
 */
public final class AnimTracker {
    private AnimTracker() {}

    private static final DeferredRegister<AttachmentType<?>> TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, QuickeningWildlifeMod.MOD_ID);

    /** Sin serializar (se recalcula al cargar) y sincronizado con quien ve al animal. */
    public static final Supplier<AttachmentType<AnimSync>> ANIM = TYPES.register("anim",
            () -> AttachmentType.builder(() -> AnimSync.NONE).sync(AnimSync.STREAM_CODEC).build());

    /** Animales con animaciones de Quickening. */
    public static final Set<EntityType<?>> ANIMATED = Set.of(EntityTypes.COW, EntityTypes.SHEEP, EntityTypes.PIG,
            EntityTypes.MOOSHROOM, EntityTypes.GOAT, EntityTypes.HORSE, EntityTypes.DONKEY, EntityTypes.MULE, EntityTypes.LLAMA, EntityTypes.TRADER_LLAMA, EntityTypes.CAMEL);
    /** Cada cuantos ticks se recalcula el resumen de cada animal. */
    private static final int PERIOD = 4;
    /** Confianza minima para que una amenaza o figura cuente. */
    private static final float NOTICE = 0.08f;

    private static final Map<EcoId, AnimAction> ACTIONS = new HashMap<>();

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
        NeoForge.EVENT_BUS.addListener(AnimTracker::onTick);
    }

    private static void onTick(EntityTickEvent.Post event) {
        Entity entity = event.getEntity();
        if (entity.level().isClientSide() || !ANIMATED.contains(entity.getType())) return;
        if (!(entity instanceof Mob mob)) return;
        if ((entity.tickCount + entity.getId()) % PERIOD != 0) {
            climbing(mob);
            return;
        }
        Optional<EcoBrain> brain = QuickeningWorld.brainOf(mob);
        AnimSync next = brain.map(b -> summarize(mob, b)).orElse(AnimSync.NONE);
        if (next.lookEntity() >= 0 || next.lookPos() != AnimSync.NO_POS) dev.quickening.wildlife.behavior.Medir.anotar("mira", mob);
        AnimSync current = mob.getExistingDataOrNull(ANIM.get());
        if (current == null ? !next.equals(AnimSync.NONE) : !current.equals(next)) {
            mob.setData(ANIM.get(), next); // setData lo sincroniza con los clientes
        }
    }

    /** Coger impulso dura pocos tics: se avisa en cuanto empieza y en cuanto acaba. */
    private static void climbing(Mob mob) {
        if (!mob.isBaby()) return;
        AnimSync now = mob.getExistingDataOrNull(ANIM.get());
        if (now == null) return;
        if (Navigator.climbing(mob) == now.has(AnimSync.CLIMBING)) return;
        mob.setData(ANIM.get(), new AnimSync(now.action(), now.alert(), (byte) (now.flags() ^ AnimSync.CLIMBING), now.lookEntity(), now.lookPos(), now.growth()));
    }

    static AnimSync summarize(Mob mob, EcoBrain brain) {
        long now = mob.level().getGameTime();
        EcoId id = brain.currentActionId();
        AnimAction action = id == null ? AnimAction.NONE
                : ACTIONS.computeIfAbsent(id, k -> AnimAction.of(k.namespace() + ":" + k.path()));

        PerceptionMemory memory = brain.memory();
        Optional<PerceptionMemory.Memory> threat = memory.strongest(StimulusKinds.THREAT, now);
        Optional<PerceptionMemory.Memory> unknown = memory.strongest(StimulusKinds.UNKNOWN, now);
        float danger = Math.max(threat.map(PerceptionMemory.Memory::confidence).orElse(0f),
                0.7f * unknown.map(PerceptionMemory.Memory::confidence).orElse(0f));
        int alert = danger >= 0.6f ? 3 : danger >= 0.3f ? 2 : danger >= NOTICE ? 1 : 0;
        if (action == AnimAction.FLEE || action == AnimAction.DEFEND) alert = 3;
        else if (action == AnimAction.ALERT) alert = Math.max(alert, 2);

        // Buscando una postura mejor: ni tumbado ni comiendo todavia
        if (Posture.adjusting(mob)) action = AnimAction.WANDER;

        int flags = 0;
        if (action == AnimAction.REST || action == AnimAction.SLEEP) flags |= AnimSync.LYING;
        if (action == AnimAction.SLEEP) flags |= AnimSync.SLEEPING;
        // Pastar y beber esperan con el temporizador puesto mientras comen o beben (ver Graze y Drink).
        if ((action == AnimAction.GRAZE || action == AnimAction.DRINK) && brain.actionTimer() > 0L) flags |= AnimSync.EATING;

        flags |= dev.quickening.wildlife.behavior.Llamas.animFlags(mob);

        if (mob.isBaby() && Navigator.climbing(mob)) flags |= AnimSync.CLIMBING;

        // A donde mira: la amenaza, lo desconocido o el agua al beber. Si no, el cliente usa la cabeza de Minecraft.
        int lookEntity = -1;
        long lookPos = AnimSync.NO_POS;
        PerceptionMemory.Memory target = null;
        // Alerta, huyendo o defendiendose mira lo que lo ha puesto asi aunque ya lo recuerde poco.
        // 0.31.0: huyendo o tranquilo, mirar lo que le preocupa es un gesto de un momento (1,5 s de cada
        // 7, distinto en cada animal), no una mirada fija; alerta o defendiendose, si la mantiene.
        boolean glance = (now + mob.getId() * 37L) % 140 < 30;
        boolean fixed = action == AnimAction.ALERT || action == AnimAction.DEFEND;
        if (fixed) {
            if (threat.isPresent()) target = threat.get();
            else if (unknown.isPresent()) target = unknown.get();
        } else if (glance) {
            if (threat.isPresent() && (action == AnimAction.FLEE || threat.get().confidence() >= NOTICE)) target = threat.get();
            else if (unknown.isPresent() && unknown.get().confidence() >= 0.3f) target = unknown.get();
        }
        else if (action == AnimAction.DRINK) target = memory.strongest(StimulusKinds.WATER, now).orElse(null);
        if (target != null) {
            Entity seen = target.sourceKey() >= 0 && target.sourceKey() <= Integer.MAX_VALUE
                    ? mob.level().getEntity((int) target.sourceKey()) : null;
            if (seen != null && seen != mob) lookEntity = seen.getId();
            else lookPos = BlockPos.containing(target.x(), target.y(), target.z()).asLong();
        }
        return new AnimSync(action.code(), (byte) alert, (byte) flags, lookEntity, lookPos, growth(mob));
    }

    /** Edad de una cria en saltos de 0 a GROWN (de -24000 ticks al nacer hasta 0, cuando crece). */
    static byte growth(Mob mob) {
        if (!(mob instanceof AgeableMob ageable) || !ageable.isBaby()) return AnimSync.GROWN;
        int age = Math.max(ageable.getAge(), AgeableMob.BABY_START_AGE);
        return (byte) Math.min(AnimSync.GROWN - 1, (long) (age - AgeableMob.BABY_START_AGE) * AnimSync.GROWN / -AgeableMob.BABY_START_AGE);
    }
}
