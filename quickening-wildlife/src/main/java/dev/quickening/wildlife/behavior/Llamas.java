package dev.quickening.wildlife.behavior;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.need.Needs;
import dev.quickening.api.personality.Trait;
import dev.quickening.api.world.QuickeningWorld;
import dev.quickening.api.world.behavior.ActionBehavior.Status;
import dev.quickening.api.world.behavior.Movement;
import dev.quickening.wildlife.WildlifeConfig;
import dev.quickening.wildlife.anim.AnimSync;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.equine.Llama;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.LlamaSpit;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Cuando y a quien escupe una llama (0.41.0), segun como se comportan las de verdad:
 * <ul>
 *   <li><b>A una persona</b>, casi nunca a la primera. El golpe la asusta y se aparta (con las orejas
 *   pegadas atras, {@link Fright}); si la siguen molestando (otro golpe, o pegados a ella) avisa:
 *   se para, la encara, sube la nariz y resopla. Si aun asi insisten, escupe una vez. Despues tiene
 *   "mal sabor de boca" un rato: labio de abajo colgando y orejas medio atras. Las crias no escupen.</li>
 *   <li><b>A otra llama</b>, de vez en cuando, pastando juntas: la mas dominante avisa a la otra y a
 *   veces le escupe; no le hace dano ni asusta al rebano. La otra deja de comer alli.</li>
 *   <li><b>A un lobo o un zorro</b>, no huye: hace de guardiana. Grito de alarma, va hacia el, le
 *   escupe y, si se le acerca, le da coces. Solo una por rebano; las demas se apartan detras.</li>
 * </ul>
 * La accion {@code quickening_wildlife:spit} se elige cuando aqui se marca {@link #READY} (entrada
 * {@code data} del cerebro).
 */
public final class Llamas {
    private Llamas() {}

    /** Entrada de la decision: 1 si tiene a quien avisar, escupir o plantar cara ahora. */
    public static final String READY = "quickening_wildlife:escupir";
    private static final Map<Mob, S> STATES = new WeakHashMap<>();
    private static final double GUARD_RANGE = 12, HERD = 20;
    /** Molestia a la que avisa (el segundo golpe) y a la que escupe (el tercero, o seguir encima tras el aviso). */
    private static final float WARN = 1.5f, SPIT = 2.5f;

    static final class S {
        /** Lo molesta que esta con {@link #foe} (una persona): +1 por golpe, +1 cada 4 s pegado a ella. */
        float annoy;
        int foe = -1, rival = -1, canid = -1;
        long warnedAt = -100000, spatAt = -100000, sourUntil, gestureUntil, rivalAt, kickAt, lastScan;
        boolean guarding;
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, Llamas::onDamage);
        NeoForge.EVENT_BUS.addListener(Llamas::onTick);
    }

    private static S state(Mob mob) {
        return STATES.computeIfAbsent(mob, m -> new S());
    }

    private static void onDamage(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide()) return;
        DamageSource source = event.getSource();
        // Entre llamas el escupitajo es una rina, no un ataque.
        if (source.getDirectEntity() instanceof LlamaSpit && source.getEntity() instanceof Llama && victim instanceof Llama) {
            event.setCanceled(true);
            return;
        }
        if (!(victim instanceof Llama llama) || !(source.getEntity() instanceof LivingEntity attacker)) return;
        if (!isPerson(attacker) || QuickeningWorld.brainOf(llama).isEmpty()) return;
        S s = state(llama);
        if (s.foe != attacker.getId()) {
            s.foe = attacker.getId();
            s.annoy = 0f;
        }
        s.annoy = Math.min(4f, s.annoy + 1f);
    }

    private static boolean isPerson(Entity e) {
        return e instanceof Player || e instanceof AbstractVillager;
    }

    private static void onTick(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof Llama llama) || llama.level().isClientSide()) return;
        EcoBrain brain = QuickeningWorld.brainOf(llama).orElse(null);
        if (brain == null) return;
        long now = llama.level().getGameTime();
        if ((now + llama.getId()) % 10 == 0) scanCanids(llama, now);
        if ((now + llama.getId()) % 40 == 0) squabble(llama, brain, now);
        S s = STATES.get(llama);
        if (s == null) return;
        boolean adult = !llama.isBaby() && !llama.isVehicle();

        // Molestia con una persona: baja sola (1 cada 40 s) y sube si se le pega mucho.
        // Lo recuerda aunque se haya alejado; lo olvida cuando se le pasa el enfado.
        s.annoy = Math.max(0f, s.annoy - 1f / 800f);
        if (s.annoy <= 0f) s.foe = -1;
        Entity foe = alive(llama, s.foe, 24);
        if (foe != null && s.annoy > 0.5f && llama.distanceToSqr(foe) < 3 * 3) s.annoy = Math.min(4f, s.annoy + 1f / 80f);
        // Avisa como mucho cada 10 s; escupe si sigue tras un aviso de hace menos de 30 s, y no mas de una vez cada 20 s.
        boolean person = adult && foe != null && llama.distanceToSqr(foe) < 10 * 10 && now - s.spatAt > 400
                && (s.annoy >= SPIT && now - s.warnedAt > 40 && now - s.warnedAt < 600 || s.annoy >= WARN && now - s.warnedAt > 200);

        Entity rival = alive(llama, s.rival, 4);
        if (rival == null || now - s.rivalAt > 100) s.rival = -1;
        Entity canid = alive(llama, s.canid, GUARD_RANGE);
        if (canid == null) s.canid = -1;
        s.guarding = adult && canid != null && (s.guarding || !otherGuard(llama));

        setReady(llama, person || s.rival >= 0 || s.guarding);
        if (s.annoy <= 0f && s.foe < 0 && s.rival < 0 && s.canid < 0 && now > s.sourUntil && now > s.gestureUntil) STATES.remove(llama);
    }

    private static @Nullable Entity alive(Mob mob, int id, double range) {
        if (id < 0) return null;
        Entity e = mob.level().getEntity(id);
        return e != null && e.isAlive() && e.distanceToSqr(mob) < range * range ? e : null;
    }

    private static void setReady(Mob mob, boolean ready) {
        if (ready) mob.getPersistentData().putFloat(READY, 1f);
        else mob.getPersistentData().remove(READY);
    }

    /** Lobos (no domesticados) y zorros cerca: la llama los vigila. */
    private static void scanCanids(Llama llama, long now) {
        LivingEntity near = null;
        double best = GUARD_RANGE * GUARD_RANGE;
        for (LivingEntity e : llama.level().getEntitiesOfClass(LivingEntity.class, llama.getBoundingBox().inflate(GUARD_RANGE),
                e -> e.isAlive() && (e instanceof Wolf w && !w.isTame() || e instanceof Fox))) {
            double d = e.distanceToSqr(llama);
            if (d < best) { best = d; near = e; }
        }
        S s = near == null ? STATES.get(llama) : state(llama);
        if (s != null) s.canid = near == null ? -1 : near.getId();
    }

    private static boolean otherGuard(Llama llama) {
        for (Llama other : llama.level().getEntitiesOfClass(Llama.class, llama.getBoundingBox().inflate(HERD), l -> l != llama)) {
            S o = STATES.get(other);
            if (o != null && o.guarding) return true;
        }
        return false;
    }

    /** Pastando pegada a otra mas sumisa, de vez en cuando la echa (de media, una vez por minuto). */
    private static void squabble(Llama llama, EcoBrain brain, long now) {
        if (llama.isBaby() || !grazing(brain) || llama.getRandom().nextInt(30) != 0) return;
        float mine = brain.personality().get(Trait.AGGRESSION);
        for (Llama other : llama.level().getEntitiesOfClass(Llama.class, llama.getBoundingBox().inflate(2.5), l -> l != llama && !l.isBaby())) {
            EcoBrain ob = QuickeningWorld.brainOf(other).orElse(null);
            if (ob == null || !grazing(ob) || ob.personality().get(Trait.AGGRESSION) >= mine) continue;
            S s = state(llama);
            if (s.rival >= 0 || now < s.sourUntil) return;
            s.rival = other.getId();
            s.rivalAt = now;
            return;
        }
    }

    private static boolean grazing(EcoBrain brain) {
        var id = brain.currentActionId();
        return id != null && id.path().startsWith("graze");
    }

    /** Lo que muestra la cara (ver {@link dev.quickening.wildlife.anim.AnimTracker}). */
    public static int animFlags(Mob mob) {
        if (!(mob instanceof Llama)) return 0;
        S s = STATES.get(mob);
        if (s == null) return 0;
        long now = mob.level().getGameTime();
        int f = 0;
        if (now < s.gestureUntil) f |= AnimSync.WARN | AnimSync.ANGRY;
        if (s.annoy >= 1f && s.foe >= 0 || s.guarding) f |= AnimSync.ANGRY;
        if (now < s.sourUntil) f |= AnimSync.SOUR;
        return f;
    }

    // --- La accion "escupir" -------------------------------------------------------------------

    public static Status tick(Llama llama, EcoBrain brain, long now) {
        S s = STATES.get(llama);
        if (s == null) return Status.SUCCESS;
        if (s.guarding) {
            Entity canid = alive(llama, s.canid, GUARD_RANGE);
            if (canid instanceof LivingEntity c) return guard(llama, brain, s, c, now);
        }
        Entity foe = alive(llama, s.foe, 10);
        if (foe instanceof LivingEntity f && s.annoy >= WARN) {
            boolean spit = s.annoy >= SPIT && now - s.warnedAt < 600 && WildlifeConfig.INSTANCE.llamaSpit.get();
            return scold(llama, brain, s, f, spit, now, false);
        }
        Entity rival = alive(llama, s.rival, 4);
        if (rival instanceof LivingEntity r) return scold(llama, brain, s, r, (r.getId() + now / 400) % 2 == 0, now, true);
        setReady(llama, false);
        return Status.SUCCESS;
    }

    /**
     * Avisar y, si toca, escupir: se para encarada, sube la nariz y resopla (1,5 s); escupiendo, el
     * aviso es corto y suelta el escupitajo al final.
     */
    private static Status scold(Llama llama, EcoBrain brain, S s, LivingEntity target, boolean spit, long now, boolean rival) {
        if (brain.actionTimer() == 0L) brain.setActionTimer(now);
        long t = now - brain.actionTimer();
        Movement.stop(llama);
        Movement.face(llama, target);
        llama.getLookControl().setLookAt(target, 30f, 30f);
        s.gestureUntil = now + 8;
        if (t == 6 && !llama.isSilent()) {
            llama.playSound(SoundEvents.LLAMA_ANGRY, rival ? 0.6f : 1f, 0.9f + llama.getRandom().nextFloat() * 0.2f);
        }
        long end = spit ? 24 : 30;
        if (spit && t == 18) {
            llama.performRangedAttack(target, 1f);
            s.spatAt = now;
            s.sourUntil = now + 20 * 60;
            if (rival) spatOn(target, now);
            else s.annoy = 1f;
        }
        if (t < end) return Status.RUNNING;
        if (rival) {
            if (!spit) spatOn(target, now);
            s.rival = -1;
            s.sourUntil = Math.max(s.sourUntil, now + 20 * 10);
        } else if (!spit) {
            s.warnedAt = now;
        }
        setReady(llama, false);
        return Status.SUCCESS;
    }

    /** La llama a la que le han escupido (o avisado) deja de comer alli y pone mala cara. */
    private static void spatOn(LivingEntity other, long now) {
        if (!(other instanceof Llama l)) return;
        state(l).sourUntil = now + 20 * 8;
        QuickeningWorld.brainOf(l).ifPresent(b -> b.needs().satisfy(Needs.HUNGER, 0.5f));
    }

    /**
     * Guardiana ante un lobo o un zorro: grito de alarma, va hacia el y le escupe cada 3 s desde unos
     * bloques; si se le acerca, coces.
     */
    private static Status guard(Llama llama, EcoBrain brain, S s, LivingEntity canid, long now) {
        if (brain.actionTimer() == 0L) {
            brain.setActionTimer(now + 30);
            if (!llama.isSilent()) llama.playSound(SoundEvents.LLAMA_ANGRY, 1.6f, 1.35f);
        }
        llama.getLookControl().setLookAt(canid, 30f, 30f);
        s.gestureUntil = now + 8;
        double d2 = llama.distanceToSqr(canid);
        if (d2 < 2.4 * 2.4) {
            Movement.stop(llama);
            Movement.face(llama, canid);
            if (now >= s.kickAt && llama.level() instanceof ServerLevel level) {
                DamageSource kick = llama.damageSources().mobAttack(llama);
                float damage = 2f * dev.quickening.api.world.Individuals.factor(llama, dev.quickening.api.genetics.Gene.STRENGTH);
                canid.hurtServer(level, kick, damage);
                canid.knockback(0.9, llama.getX() - canid.getX(), llama.getZ() - canid.getZ(), kick, damage);
                llama.playSound(SoundEvents.LLAMA_STEP, 1f, 0.7f);
                s.kickAt = now + 30;
            }
        } else if (d2 > 6 * 6) {
            Movement.follow(llama, canid, 1.15);
        } else {
            Movement.stop(llama);
            Movement.face(llama, canid);
        }
        if (d2 > 2.4 * 2.4 && now >= brain.actionTimer()) {
            llama.performRangedAttack(canid, 1f);
            brain.setActionTimer(now + 60);
        }
        return Status.RUNNING;
    }
}
