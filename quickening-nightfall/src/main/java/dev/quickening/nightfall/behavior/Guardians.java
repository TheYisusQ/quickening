package dev.quickening.nightfall.behavior;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.perception.StimulusKinds;
import dev.quickening.api.world.QuickeningWorld;
import dev.quickening.api.world.behavior.ActionBehavior;
import dev.quickening.api.world.behavior.Behaviors;
import dev.quickening.api.world.behavior.Combat;
import dev.quickening.nightfall.QuickeningNightfallMod;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.ElderGuardian;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * El guardian (no el anciano, que va a Quickening: Bosses): territorial. Su territorio es donde
 * aparecio, mas grande si es dentro de un monumento. Ataca a quien entra con el rayo de Minecraft como
 * habilidad con carga (se ve cargarse 4 segundos; si la presa se esconde o se aleja, se cancela), y entre
 * rayo y rayo guarda la distancia: si te acercas a menos de 4 bloques se aparta. No persigue fuera de
 * su territorio y vuelve a el. Las espinas cuando esta quieto son de Minecraft.
 *
 * <p>Fuera de casa lo dice la entrada {@code quickening_nightfall:far_from_home} (ver {@link Homes}).
 */
public final class Guardians {
    private Guardians() {}

    public static final EcoId BEAM = EcoId.of(QuickeningNightfallMod.MOD_ID, "guardian_beam");
    public static final EcoId GO_HOME = EcoId.of(QuickeningNightfallMod.MOD_ID, "guardian_home");
    public static final String IN_MONUMENT = QuickeningNightfallMod.MOD_ID + ":in_monument";
    /** Radio del territorio fuera y dentro de un monumento. */
    static final int TERRITORY = 16, MONUMENT_TERRITORY = 32;

    public static void registerAll() {
        Behaviors.register(BEAM, new Territorial(new Combat.Standoff(new Combat.Charged(1.0, 14f, 18f, 80, 40,
                Combat.GUARDIAN_BEAM, Combat.Preference.NONE, StimulusKinds.PREY), 4f, 8f, 1.0)));
        Behaviors.register(GO_HOME, new Homes.GoHome(6));
    }

    static int territory(Mob mob) {
        return mob.getPersistentData().getFloatOr(IN_MONUMENT, 0f) > 0f ? MONUMENT_TERRITORY : TERRITORY;
    }

    public static void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Guardian guardian) || guardian instanceof ElderGuardian
                || !(guardian.level() instanceof ServerLevel level) || guardian.tickCount % 20 != 0
                || QuickeningWorld.brainOf(guardian).isEmpty()) return;
        if (!Homes.hasHome(guardian)) {
            BlockPos home = Homes.home(guardian);
            boolean monument = level.structureManager()
                    .getStructureWithPieceAt(home, h -> h.is(BuiltinStructures.OCEAN_MONUMENT)).isValid();
            guardian.getPersistentData().putFloat(IN_MONUMENT, monument ? 1f : 0f);
        }
        Homes.update(guardian, territory(guardian));
    }

    /** El rayo guardando la distancia ({@link Combat.Standoff}), pero solo contra quien esta en su territorio. */
    record Territorial(Combat.Standoff inner) implements ActionBehavior {
        @Override
        public void start(Mob mob, EcoBrain brain) {
            inner.start(mob, brain);
        }

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            if (!(mob instanceof Guardian)) return Status.FAILURE;
            LivingEntity target = Combat.pickTarget(mob, brain, now, StimulusKinds.PREY, Combat.Preference.NONE, Combat.LOST_SECONDS);
            if (target == null) return Status.FAILURE;
            BlockPos home = Homes.home(mob);
            if (!Territory.inTerritory(Math.sqrt(target.blockPosition().distSqr(home)), territory(mob))) return Status.FAILURE;
            return inner.tick(mob, brain, now, seconds);
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            inner.stop(mob, brain);
        }
    }
}
