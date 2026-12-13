package dev.quickening.nightfall.behavior;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.perception.StimulusKinds;
import dev.quickening.api.world.Guard;
import dev.quickening.api.world.behavior.ActionBehavior;
import dev.quickening.api.world.behavior.Behaviors;
import dev.quickening.api.world.behavior.Combat;
import dev.quickening.api.world.behavior.Movement;
import dev.quickening.api.world.behavior.VanillaBrain;
import dev.quickening.api.world.behavior.VanillaRoutine;
import dev.quickening.nightfall.QuickeningNightfallMod;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.golem.CopperGolem;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

import java.util.Comparator;

/**
 * Los golems (etapa 8). Protegen con {@link Guard} de la API:
 *
 * <ul>
 *   <li><b>Golem de hierro</b>: el de una aldea protege a los aldeanos de su zona (32 bloques alrededor
 *       de donde aparecio); el que construye un jugador protege a quien lo construyo y le acompaña (16
 *       bloques) mientras este cerca. Caza a los monstruos (menos a los creepers, como en Minecraft),
 *       se revuelve contra quien le pega o hace daño a lo que protege, y regala amapolas.</li>
 *   <li><b>Golem de nieve</b>: tira bolas de nieve a los monstruos con su orden de Minecraft
 *       ({@link VanillaBrain}); acompaña a quien lo construyo y le defiende. No se revuelve contra
 *       quien le pega.</li>
 *   <li><b>Golem de cobre</b>: ordena cofres con su cerebro de Minecraft ({@link VanillaRoutine}); huye
 *       de los monstruos que se le acercan.</li>
 * </ul>
 */
public final class Golems {
    private Golems() {}

    public static final EcoId SNOW_FIGHT = id("snow_golem_fight");
    public static final EcoId COPPER_WORK = id("copper_work");
    public static final EcoId OFFER_FLOWER = id("golem_flower");
    /** Ya se miro quien lo construyo (solo al aparecer por primera vez). */
    private static final String SET_UP = QuickeningNightfallMod.MOD_ID + ":golem_set_up";

    private static EcoId id(String path) {
        return EcoId.of(QuickeningNightfallMod.MOD_ID, path);
    }

    public static void registerAll() {
        // Zona de 32 bloques (la aldea) o 16 alrededor de quien lo construyo; rencor de 30 s.
        Guard.enable(EntityTypes.IRON_GOLEM, new Guard.Rule(32, 16,
                (golem, victim) -> victim instanceof AbstractVillager || victim instanceof CopperGolem, 600, true));
        Guard.enable(EntityTypes.SNOW_GOLEM, new Guard.Rule(16, 10, (golem, victim) -> false, 400, false));
        Behaviors.register(SNOW_FIGHT, new VanillaBrain(StimulusKinds.PREY, Combat.Preference.NONE));
        Behaviors.register(COPPER_WORK, new VanillaRoutine());
        Behaviors.register(OFFER_FLOWER, new OfferFlower());
    }

    /** Al construirlo, quien estaba al lado (a 6 bloques, como el logro de Minecraft) es su protegido. */
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof Mob mob)
                || Guard.rule(mob) == null || mob.getPersistentData().getBooleanOr(SET_UP, false)) return;
        mob.getPersistentData().putBoolean(SET_UP, true);
        Guard.home(mob);
        boolean built = mob instanceof SnowGolem || (mob instanceof IronGolem iron && iron.isPlayerCreated());
        if (!built) return;
        level.getEntitiesOfClass(ServerPlayer.class, mob.getBoundingBox().inflate(6), p -> !p.isSpectator())
                .stream().min(Comparator.comparingDouble(mob::distanceToSqr))
                .ifPresent(p -> Guard.setWard(mob, p));
    }

    /**
     * Regalar una amapola (golem de hierro): a un aldeano o golem de cobre cercano, de dia, durante 20 s
     * (como su orden de Minecraft). Si al acabar toca a un golem de cobre sin nada en la antena, se la pone.
     */
    static final class OfferFlower implements ActionBehavior {
        private static final int TICKS = 400;

        @Override
        public void start(Mob mob, EcoBrain brain) {
            brain.setActionTimer(mob.level().getGameTime() + TICKS);
            if (mob instanceof IronGolem golem) golem.offerFlower(true);
            Movement.stop(mob);
        }

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            if (!(mob instanceof IronGolem golem) || !(mob.level() instanceof ServerLevel level)) return Status.FAILURE;
            LivingEntity friend = level.getEntitiesOfClass(LivingEntity.class, golem.getBoundingBox().inflate(6, 2, 6),
                            e -> e.is(EntityTypeTags.CANDIDATE_FOR_IRON_GOLEM_GIFT))
                    .stream().min(Comparator.comparingDouble(golem::distanceToSqr)).orElse(null);
            if (friend == null) return Status.FAILURE;
            Movement.face(golem, friend);
            if (now < brain.actionTimer()) return Status.RUNNING;
            if (friend instanceof Mob m && m.is(EntityTypeTags.ACCEPTS_IRON_GOLEM_GIFT)
                    && m.getItemBySlot(CopperGolem.EQUIPMENT_SLOT_ANTENNA).isEmpty()
                    && golem.getBoundingBox().inflate(1).intersects(m.getBoundingBox())) {
                m.setItemSlot(CopperGolem.EQUIPMENT_SLOT_ANTENNA, Items.POPPY.getDefaultInstance());
                m.setGuaranteedDrop(CopperGolem.EQUIPMENT_SLOT_ANTENNA);
            }
            return Status.SUCCESS;
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            if (mob instanceof IronGolem golem) golem.offerFlower(false);
        }
    }
}
