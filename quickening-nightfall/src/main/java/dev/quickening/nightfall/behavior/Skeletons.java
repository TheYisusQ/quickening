package dev.quickening.nightfall.behavior;

import dev.quickening.api.core.EcoId;
import dev.quickening.api.perception.StimulusKinds;
import dev.quickening.api.world.behavior.Behaviors;
import dev.quickening.api.world.behavior.Combat;
import dev.quickening.nightfall.QuickeningNightfallMod;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.monster.skeleton.Bogged;
import net.minecraft.world.entity.monster.skeleton.Parched;

/**
 * Esqueletos (esqueleto, stray, bogged y parched): combate a distancia de verdad con el
 * {@link Combat.Ranged} del motor. Mantienen una distancia comoda, se mueven de lado mientras tensan,
 * retroceden si te acercas, buscan altura y algo con lo que cubrirse, se recolocan si no tienen
 * linea de tiro y no se amontonan. Cada uno dispara su flecha de Minecraft (la del stray ralentiza,
 * la del bogged envenena, la del parched debilita). Sin arco pelean cuerpo a cuerpo.
 */
public final class Skeletons {
    private Skeletons() {}

    public static final EcoId SKELETON_RANGED = EcoId.of(QuickeningNightfallMod.MOD_ID, "skeleton_ranged");

    /** Los golems son presa, pero poco apetecible: antes un humano. */
    public static final Combat.Preference TASTE = (self, target) -> target instanceof IronGolem ? 0.5f : 1f;

    public static void registerAll() {
        Behaviors.register(SKELETON_RANGED, new Combat.Ranged(4f, 10f, 15f, 20, Skeletons::cooldown,
                Combat.Shooter.BOW, 1.0, TASTE, StimulusKinds.PREY));
    }

    /**
     * Descanso entre flechas, como en Minecraft: 1 segundo en dificil y 2 en las demas; el bogged y
     * el parched, 2,5 y 3,5.
     */
    static int cooldown(Mob mob) {
        boolean slow = mob instanceof Bogged || mob instanceof Parched;
        boolean hard = mob.level().getDifficulty() == Difficulty.HARD;
        return slow ? (hard ? 50 : 70) : (hard ? 20 : 40);
    }
}
