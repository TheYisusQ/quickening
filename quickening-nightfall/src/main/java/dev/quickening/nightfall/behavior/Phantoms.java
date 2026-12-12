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
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.feline.Cat;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * El phantom: caza en picado desde el aire. Da vueltas muy por encima de la presa y, cada pocos
 * segundos, se lanza en picado; tras el golpe (o si choca o le hieren) vuelve a subir. Cuando uno se
 * lanza avisa a los suyos cercanos, asi que cazan en grupo pequeño. Huye de los gatos (los gatos le
 * bufan). Sin presa da vueltas sobre su sitio. El sol le quema, como en Minecraft.
 *
 * <p>Vuela con su propio vuelo de Minecraft ({@code Movement.GLIDE} de la API): el motor solo le dice
 * hacia que punto.
 */
public final class Phantoms {
    private Phantoms() {}

    public static final EcoId CIRCLE = EcoId.of(QuickeningNightfallMod.MOD_ID, "phantom_circle");
    public static final EcoId SWOOP = EcoId.of(QuickeningNightfallMod.MOD_ID, "phantom_swoop");

    public static void registerAll() {
        Behaviors.register(CIRCLE, new Circle());
        Behaviors.register(SWOOP, new Swoop());
    }

    /** Un punto de la vuelta alrededor de {@code anchor}, adelantado {@code ahead} radianes (sin efectos). */
    public static Vec3 orbitPoint(Vec3 pos, Vec3 anchor, double radius, double height, double ahead, int clockwise) {
        double angle = Math.atan2(pos.z - anchor.z, pos.x - anchor.x) + ahead * clockwise;
        return new Vec3(anchor.x + radius * Math.cos(angle), anchor.y + height, anchor.z + radius * Math.sin(angle));
    }

    private static final class Orbit {
        double radius, height;
        int clockwise;
        long change;
    }

    private static final Map<Mob, Orbit> ORBITS = new WeakHashMap<>();

    /** Da una vuelta mas alrededor de {@code anchor}. */
    static void orbit(Mob mob, Vec3 anchor, long now) {
        Orbit o = ORBITS.computeIfAbsent(mob, m -> new Orbit());
        var random = mob.getRandom();
        if (now >= o.change) {
            o.radius = 5 + random.nextDouble() * 10;
            o.height = -4 + random.nextDouble() * 9;
            if (o.clockwise == 0 || random.nextInt(3) == 0) o.clockwise = random.nextBoolean() ? 1 : -1;
            o.change = now + 200 + random.nextInt(300);
        }
        Vec3 p = orbitPoint(mob.position(), anchor, o.radius, o.height, Math.toRadians(40), o.clockwise);
        // No meterse en el suelo ni en el techo.
        if (!mob.level().isEmptyBlock(BlockPos.containing(p))) p = p.add(0, 3, 0);
        Movement.moveTo(mob, p.x, p.y, p.z, 1.0);
    }

    static Vec3 anchorOf(Phantom phantom) {
        return Vec3.atCenterOf(Movement.glideAnchor(phantom));
    }

    /** Dar vueltas sobre su sitio. */
    static final class Circle implements ActionBehavior {
        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            if (!(mob instanceof Phantom phantom)) return Status.FAILURE;
            orbit(mob, anchorOf(phantom), now);
            brain.needs().add(Needs.FATIGUE, -seconds / 120f);
            return Status.RUNNING;
        }
    }

    private enum Phase { CIRCLE, SWOOP }

    private static final class Hunt {
        Phase phase = Phase.CIRCLE;
        long nextSwoop;
        LivingEntity target;
        double height;
    }

    private static final Map<Mob, Hunt> HUNTS = new WeakHashMap<>();

    /** Cazar: vueltas por encima y picados. */
    static final class Swoop implements ActionBehavior {
        @Override
        public void start(Mob mob, EcoBrain brain) {
            Hunt h = HUNTS.computeIfAbsent(mob, m -> new Hunt());
            h.nextSwoop = mob.level().getGameTime() + 40 + mob.getRandom().nextInt(60);
            h.height = 16 + mob.getRandom().nextInt(16);
            h.phase = Phase.CIRCLE;
        }

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            if (!(mob instanceof Phantom phantom) || !(mob.level() instanceof ServerLevel level)) return Status.FAILURE;
            LivingEntity target = Combat.pickTarget(mob, brain, now, StimulusKinds.PREY, Combat.Preference.NONE, 6f);
            if (target == null) return Status.FAILURE;
            Hunt h = HUNTS.computeIfAbsent(mob, m -> new Hunt());
            h.target = target;
            Combat.markTarget(mob, target);
            if (scaredByCats(phantom, level)) return Status.FAILURE;
            if (h.phase == Phase.SWOOP) {
                if (phantom.horizontalCollision || phantom.hurtTime > 0) backUp(phantom, h, now);
                else Movement.follow(mob, target, 1.0);
                return Status.RUNNING;
            }
            // Vueltas muy por encima de la presa.
            Vec3 anchor = new Vec3(target.getX(), Math.max(target.getY() + h.height, level.getSeaLevel() + 1), target.getZ());
            Movement.setGlideAnchor(phantom, BlockPos.containing(anchor));
            orbit(mob, anchor, now);
            if (now >= h.nextSwoop) {
                h.phase = Phase.SWOOP;
                Movement.follow(mob, target, 1.0);
                callTheOthers(phantom, level, target, now);
            }
            return Status.RUNNING;
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            HUNTS.remove(mob);
            Combat.clearTarget(mob);
            Movement.stop(mob);
        }
    }

    static void backUp(Phantom phantom, Hunt h, long now) {
        h.phase = Phase.CIRCLE;
        h.nextSwoop = now + 60 + phantom.getRandom().nextInt(80);
        h.height = 16 + phantom.getRandom().nextInt(16);
        Movement.stop(phantom);
    }

    /** Los gatos cercanos le bufan y no se atreve a bajar (como en Minecraft). */
    static boolean scaredByCats(Phantom phantom, ServerLevel level) {
        List<Cat> cats = level.getEntitiesOfClass(Cat.class, phantom.getBoundingBox().inflate(16.0), EntitySelector.ENTITY_STILL_ALIVE);
        for (Cat cat : cats) cat.hiss();
        return !cats.isEmpty();
    }

    /** Al lanzarse, los suyos cercanos se enteran de la presa. */
    static void callTheOthers(Phantom phantom, ServerLevel level, LivingEntity target, long now) {
        for (Phantom other : level.getEntitiesOfClass(Phantom.class, phantom.getBoundingBox().inflate(32.0), p -> p != phantom)) {
            QuickeningWorld.brainOf(other).ifPresent(brain -> brain.perceive(new Stimulus(StimulusKinds.PREY, target.getId(),
                    Sense.HEARING, target.getX(), target.getY(), target.getZ(), 0.9f, now)));
        }
    }

    /** El golpe se mira cada tick (al pasar en picado solo se toca uno o dos ticks). */
    public static void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Phantom phantom) || !(phantom.level() instanceof ServerLevel level)) return;
        Hunt h = HUNTS.get(phantom);
        if (h == null || h.phase != Phase.SWOOP || h.target == null || !h.target.isAlive()) return;
        if (phantom.getBoundingBox().inflate(0.2).intersects(h.target.getBoundingBox())) {
            if (phantom.doHurtTarget(level, h.target)) {
                QuickeningWorld.brainOf(phantom).ifPresent(b -> b.needs().satisfy(Needs.CRAVING, 0.1f));
            }
            if (!phantom.isSilent()) level.levelEvent(1039, phantom.blockPosition(), 0);
            backUp(phantom, h, level.getGameTime());
        }
    }
}
