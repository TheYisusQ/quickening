package dev.quickening.nightfall.behavior;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.perception.StimulusKinds;
import dev.quickening.api.world.Grudge;
import dev.quickening.api.world.QuickeningWorld;
import dev.quickening.api.world.behavior.ActionBehavior;
import dev.quickening.api.world.behavior.Behaviors;
import dev.quickening.api.world.behavior.Combat;
import dev.quickening.api.world.behavior.Movement;
import dev.quickening.api.world.behavior.VanillaBrain;
import dev.quickening.nightfall.QuickeningNightfallMod;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Los enemigos del Nether y del End (etapa 7): piglin zombificado, zoglin, ghast, blaze, esqueleto
 * wither, endermite y shulker. Casi todo esta en sus JSON con piezas de la API; aqui va lo propio:
 *
 * <ul>
 *   <li><b>Rencor de grupo</b> ({@link Grudge}): el piglin zombificado es neutral, pero si le pegas se
 *       enfadan contigo todos los de alrededor (32 bloques) durante 40 s, y te persiguen aunque te
 *       escondas. El blaze y el shulker avisan a los suyos a 16 bloques.</li>
 *   <li><b>Ghast</b>: flota con su propio control ({@code Movement.FLOAT}) y escupe bolas de fuego
 *       como habilidad con carga guardando la distancia ({@code Combat.Standoff}); entre disparos no se
 *       acerca y, si te le acercas mucho, se aleja.</li>
 *   <li><b>Blaze</b>: pelea con sus ordenes de Minecraft (rafagas de tres bolas de fuego, sube a la
 *       altura del objetivo) dentro del sistema ({@link VanillaBrain}).</li>
 *   <li><b>Shulker</b>: abre el caparazon y dispara balas que hacen levitar ({@code Combat.SHULKER_BULLET});
 *       se asoma de vez en cuando y lo cierra al acabar. Teletransportarse herido es de Minecraft.</li>
 * </ul>
 */
public final class Nether {
    private Nether() {}

    public static final EcoId GHAST_FIREBALL = EcoId.of(QuickeningNightfallMod.MOD_ID, "ghast_fireball");
    public static final EcoId GHAST_FLOAT = EcoId.of(QuickeningNightfallMod.MOD_ID, "ghast_float");
    public static final EcoId BLAZE_FIGHT = EcoId.of(QuickeningNightfallMod.MOD_ID, "blaze_fight");
    public static final EcoId SHULKER_FIGHT = EcoId.of(QuickeningNightfallMod.MOD_ID, "shulker_fight");
    public static final EcoId SHULKER_PEEK = EcoId.of(QuickeningNightfallMod.MOD_ID, "shulker_peek");

    public static void registerAll() {
        // Rencor: cuanto dura, a que distancia se lo cuenta a los suyos y hasta donde sabe donde esta.
        Grudge.enable(EntityTypes.ZOMBIFIED_PIGLIN, new Grudge.Rule(800, 32, 48));
        Grudge.enable(EntityTypes.BLAZE, new Grudge.Rule(600, 16, 48));
        Grudge.enable(EntityTypes.SHULKER, new Grudge.Rule(600, 16, 20));

        // Ghast: dispara a 64 bloques (como Minecraft), 1 s de carga y 2 s de descanso; entre disparos
        // a unos 20 bloques y se aleja si te acercas a menos de 10.
        Behaviors.register(GHAST_FIREBALL, new Combat.Standoff(new Combat.Charged(1.0, 64f, 72f, 20, 40,
                Combat.GHAST_FIREBALL, Combat.Preference.NONE, StimulusKinds.PREY), 10f, 20f, 1.0, 8f));
        Behaviors.register(GHAST_FLOAT, new Soar(16, 12));
        Behaviors.register(BLAZE_FIGHT, new VanillaBrain(StimulusKinds.PREY, Combat.Preference.NONE));
        // Shulker: alcance de 20 bloques; 1 s apuntando y entre 1 y 5 s de descanso, como Minecraft.
        Behaviors.register(SHULKER_FIGHT, new ShellClosesAfter(new Combat.Charged(0.0, 20f, 20f, 20, 50,
                Combat.SHULKER_BULLET, Combat.Preference.NONE, StimulusKinds.PREY)));
        Behaviors.register(SHULKER_PEEK, new Peek());
    }

    /** El ghast mira hacia donde va, o a quien ataca (lo que hacia su orden de mirar). */
    public static void onTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof Ghast ghast && ghast.level() instanceof ServerLevel
                && QuickeningWorld.brainOf(ghast).isPresent()) {
            Ghast.faceMovementDirection(ghast);
        }
    }

    /**
     * Flotar alto (ghast): como vagar, pero si esta a menos de {@code minHeight} bloques del suelo busca
     * un sitio mas alto. Asi, al perder a la presa no se queda a su altura y vuelve a subir.
     */
    record Soar(int radius, int minHeight) implements ActionBehavior {
        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            if (!Movement.isDone(mob)) return Status.RUNNING;
            Vec3 p = Movement.randomTarget(mob, radius);
            if (p == null) return Status.SUCCESS;
            int height = heightAboveGround(mob, minHeight);
            if (height < minHeight) {
                double up = p.y + (minHeight - height);
                if (mob.level().isEmptyBlock(BlockPos.containing(p.x, up, p.z))) p = new Vec3(p.x, up, p.z);
            }
            return Movement.moveTo(mob, p.x, p.y, p.z, 1.0) ? Status.RUNNING : Status.SUCCESS;
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            Movement.stop(mob);
        }

        private static int heightAboveGround(Mob mob, int max) {
            BlockPos.MutableBlockPos cursor = mob.blockPosition().mutable();
            for (int i = 0; i < max; i++) {
                cursor.move(0, -1, 0);
                if (!mob.level().isEmptyBlock(cursor)) return i;
            }
            return max;
        }
    }

    /** La pelea del shulker; al terminar cierra el caparazon. */
    record ShellClosesAfter(Combat.Charged inner) implements ActionBehavior {
        @Override
        public void start(Mob mob, EcoBrain brain) {
            inner.start(mob, brain);
        }

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            Status s = inner.tick(mob, brain, now, seconds);
            return s == Status.SUCCESS ? Status.RUNNING : s;
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            inner.stop(mob, brain);
            if (mob instanceof Shulker shulker) Combat.shulkerPeek(shulker, 0);
        }
    }

    /** Asomarse: entreabre el caparazon 1-3 s y lo cierra. */
    record Peek() implements ActionBehavior {
        private static final java.util.Map<Mob, Long> UNTIL = new java.util.WeakHashMap<>();

        @Override
        public void start(Mob mob, EcoBrain brain) {
            if (!(mob instanceof Shulker shulker)) return;
            Combat.shulkerPeek(shulker, 30);
            UNTIL.put(mob, mob.level().getGameTime() + 20L * (1 + mob.getRandom().nextInt(3)));
        }

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            Long until = UNTIL.get(mob);
            return until == null || now >= until ? Status.SUCCESS : Status.RUNNING;
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            UNTIL.remove(mob);
            if (mob instanceof Shulker shulker) Combat.shulkerPeek(shulker, 0);
        }
    }
}
