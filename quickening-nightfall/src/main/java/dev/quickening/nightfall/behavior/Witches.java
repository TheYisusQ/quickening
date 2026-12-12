package dev.quickening.nightfall.behavior;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.perception.StimulusKinds;
import dev.quickening.api.world.QuickeningWorld;
import dev.quickening.api.world.behavior.ActionBehavior;
import dev.quickening.api.world.behavior.Behaviors;
import dev.quickening.api.world.behavior.Combat;
import dev.quickening.api.world.behavior.Movement;
import dev.quickening.nightfall.QuickeningNightfallMod;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * La bruja: vive cerca de su casa (donde aparecio; su cabaña si nacio alli) y no se aleja mucho. A la
 * presa le lanza pociones desde una distancia comoda, retrocede si se le acercan y elige la pocion
 * segun la situacion (como en Minecraft: lentitud si esta lejos, veneno si esta sana, daño, debilidad
 * de cerca). Ella misma bebe curacion, velocidad, resistencia al fuego o respiracion cuando le hace
 * falta (eso es de Minecraft y sigue igual). Malherida se retira.
 *
 * <p>Lejos de casa lo dice la entrada {@code {"type": "data", "key": "quickening_nightfall:far_from_home"}}
 * (0 cerca, 1 a mas de 32 bloques).
 */
public final class Witches {
    private Witches() {}

    public static final EcoId POTIONS = EcoId.of(QuickeningNightfallMod.MOD_ID, "witch_potions");
    public static final EcoId GO_HOME = EcoId.of(QuickeningNightfallMod.MOD_ID, "go_home");
    public static final EcoId RETREAT = EcoId.of(QuickeningNightfallMod.MOD_ID, "witch_retreat");
    public static final String HOME = QuickeningNightfallMod.MOD_ID + ":home";
    public static final String FAR = QuickeningNightfallMod.MOD_ID + ":far_from_home";

    public static void registerAll() {
        Behaviors.register(POTIONS, new Combat.Ranged(4f, 8f, 12f, 20, m -> 60, Combat.Shooter.THROW, 1.0,
                Combat.Preference.NONE, StimulusKinds.PREY));
        Behaviors.register(GO_HOME, new GoHome(8));
        Behaviors.register(RETREAT, new Behaviors.Flee(StimulusKinds.PREY));
    }

    /** Lejos de casa, de 0 a 1 (sin efectos: se prueba aparte). */
    public static float farFromHome(double distance) {
        return (float) Math.max(0, Math.min(1, (distance - 12) / 20));
    }

    static BlockPos home(Mob mob) {
        var data = mob.getPersistentData();
        if (!data.contains(HOME)) data.putLong(HOME, mob.blockPosition().asLong());
        return BlockPos.of(data.getLongOr(HOME, mob.blockPosition().asLong()));
    }

    public static void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Witch witch) || !(witch.level() instanceof ServerLevel)
                || witch.tickCount % 20 != 0 || QuickeningWorld.brainOf(witch).isEmpty()) return;
        BlockPos home = home(witch);
        witch.getPersistentData().putFloat(FAR, farFromHome(Math.sqrt(witch.blockPosition().distSqr(home))));
    }

    /** Volver a casa hasta estar a {@code near} bloques. */
    record GoHome(int near) implements ActionBehavior {
        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            BlockPos home = home(mob);
            if (mob.blockPosition().distSqr(home) < near * near) return Status.SUCCESS;
            if (Movement.isDone(mob)) {
                Vec3 to = Vec3.atBottomCenterOf(home);
                if (!Movement.moveTo(mob, to.x, to.y, to.z, 1.0)) {
                    // Sin camino hasta casa: se queda donde esta como su nueva casa.
                    mob.getPersistentData().putLong(HOME, mob.blockPosition().asLong());
                    return Status.SUCCESS;
                }
            }
            return Status.RUNNING;
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            Movement.stop(mob);
        }
    }
}
