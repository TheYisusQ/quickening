package dev.quickening.wildlife.behavior;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.need.Needs;
import dev.quickening.api.perception.PerceptionMemory;
import dev.quickening.api.perception.StimulusKinds;
import dev.quickening.api.world.behavior.ActionBehavior;
import dev.quickening.api.world.behavior.BasicBehaviors;
import dev.quickening.api.world.behavior.Behaviors;
import dev.quickening.api.world.behavior.Movement;
import dev.quickening.wildlife.QuickeningWildlifeMod;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.animal.armadillo.Armadillo;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.animal.dolphin.Dolphin;
import net.minecraft.world.entity.animal.equine.Llama;
import net.minecraft.world.entity.animal.fish.Pufferfish;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.animal.panda.Panda;
import net.minecraft.world.entity.animal.polarbear.PolarBear;
import net.minecraft.world.entity.animal.sniffer.Sniffer;
import net.minecraft.world.entity.animal.squid.Squid;
import net.minecraft.world.entity.animal.turtle.Turtle;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TurtleEggBlock;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.Optional;

/**
 * Comportamientos propios de cada especie. Antes los hacia la IA de Minecraft; ahora son acciones
 * de Quickening como las demas: cada una se elige por utilidad (necesidades, personalidad y lo que el
 * animal percibe) desde el JSON de su especie.
 */
public final class Specials {
    private Specials() {}

    private static EcoId id(String path) {
        return EcoId.of(QuickeningWildlifeMod.MOD_ID, path);
    }

    public static final EcoId RAM = id("ram");
    public static final EcoId CURL_UP = id("curl_up");
    public static final EcoId PLAY_DEAD = id("play_dead");
    public static final EcoId TONGUE = id("tongue");
    public static final EcoId SPIT = id("spit");
    public static final EcoId PUFF = id("puff");
    public static final EcoId INK = id("ink");
    public static final EcoId STALK = id("stalk");
    public static final EcoId NAP = id("nap");
    public static final EcoId LIE_DOWN = id("lie_down");
    public static final EcoId PANDA_PLAY = id("panda_play");
    public static final EcoId BEAR_CHARGE = id("bear_charge");
    public static final EcoId LAY_EGG = id("lay_egg");
    public static final EcoId DIG = id("dig");
    public static final EcoId FETCH = id("fetch");
    public static final EcoId LEAP = id("leap");

    public static void registerAll() {
        Behaviors.register(RAM, new Ram());
        Behaviors.register(CURL_UP, new CurlUp());
        Behaviors.register(PLAY_DEAD, new PlayDead());
        Behaviors.register(TONGUE, new Tongue());
        Behaviors.register(SPIT, new Spit());
        Behaviors.register(PUFF, new Puff());
        Behaviors.register(INK, new Ink());
        Behaviors.register(STALK, new Stalk());
        Behaviors.register(NAP, new Nap());
        Behaviors.register(LIE_DOWN, new LieDown());
        Behaviors.register(PANDA_PLAY, new PandaPlay());
        Behaviors.register(BEAR_CHARGE, new BearCharge());
        Behaviors.register(LAY_EGG, new LayEgg());
        Behaviors.register(DIG, new Dig());
        Behaviors.register(FETCH, new Fetch());
        Behaviors.register(LEAP, new Leap());
        // La tortuga no tiene la cria al momento: queda preñada y luego pone huevos en su playa.
        BasicBehaviors.setBreedingHandler(EntityTypes.TURTLE, (mother, father) -> {
            if (mother instanceof Turtle turtle) turtle.setHasEgg(true);
            mother.resetLove();
            father.resetLove();
        });
    }

    /** La entidad viva que recuerda con mas fuerza de un tipo (amenaza, presa...), o null. */
    static @Nullable LivingEntity strongest(Mob mob, EcoBrain brain, EcoId kind, long now) {
        Optional<PerceptionMemory.Memory> m = brain.memory().strongest(kind, now);
        if (m.isEmpty()) return null;
        Entity e = mob.level().getEntity((int) m.get().sourceKey());
        return e instanceof LivingEntity living && living.isAlive() ? living : null;
    }

    /** El objetivo de un ataque: quien le ataco hace poco o, si no, la amenaza mas fuerte. */
    public static @Nullable LivingEntity foe(Mob mob, EcoBrain brain, long now) {
        LivingEntity attacker = BasicBehaviors.recentAttacker(mob);
        return attacker != null ? attacker : strongest(mob, brain, StimulusKinds.THREAT, now);
    }

    /**
     * Embestir (cabra): se coloca a distancia, baja la cabeza un segundo y carga en linea recta.
     * Si alcanza al objetivo lo empuja con fuerza.
     */
    public static final class Ram implements ActionBehavior {
        private static final long PREPARE_TICKS = 20, CHARGE_TICKS = 40;

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            LivingEntity target = foe(mob, brain, now);
            if (target == null) target = strongest(mob, brain, StimulusKinds.PLAYER, now);
            if (target == null) return Status.FAILURE;
            mob.getLookControl().setLookAt(target, 30f, 30f);
            long t = brain.actionTimer();
            double d2 = mob.distanceToSqr(target);
            if (t == 0L) {
                if (d2 > 10 * 10) {
                    Movement.follow(mob, target, 1.0);
                    return Status.RUNNING;
                }
                if (d2 < 4 * 4 && brain.ticksInCurrentAction(now) < 60) {
                    // Demasiado cerca para coger carrerilla: recula unos pasos encarandolo.
                    Movement.face(mob, target);
                    if (Movement.isDone(mob)) {
                        Vec3 away = Escape.straightBack(mob, target.position(), 4);
                        if (away != null) Movement.moveTo(mob, away.x, away.y, away.z, 1.0);
                    }
                    return Status.RUNNING;
                }
                Movement.stopFacing(mob);
                Movement.stop(mob);
                mob.level().broadcastEntityEvent(mob, (byte) 58); // baja la cabeza
                brain.setActionTimer(now + PREPARE_TICKS);
                return Status.RUNNING;
            }
            if (now < t) return Status.RUNNING; // preparando
            if (now > t + CHARGE_TICKS) {
                mob.level().broadcastEntityEvent(mob, (byte) 59);
                return Status.SUCCESS;
            }
            Movement.follow(mob, target, 2.5);
            if (d2 < 2.0 * 2.0 && mob.level() instanceof ServerLevel server) {
                Vec3 dir = target.position().subtract(mob.position()).normalize();
                var source = mob.damageSources().mobAttack(mob);
                float damage = mob instanceof Goat goat && goat.isScreamingGoat() ? 3f : 2f;
                target.hurtServer(server, source, damage);
                target.knockback(2.5, -dir.x, -dir.z, source, damage);
                mob.playSound(SoundEvents.GOAT_RAM_IMPACT, 1f, 1f);
                mob.level().broadcastEntityEvent(mob, (byte) 59);
                brain.needs().add(Needs.FATIGUE, 0.1f);
                return Status.SUCCESS;
            }
            return Status.RUNNING;
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            mob.level().broadcastEntityEvent(mob, (byte) 59);
            Movement.stopFacing(mob);
            Movement.stop(mob);
        }
    }

    /** Enrollarse en su caparazon (armadillo) mientras el peligro siga cerca. */
    public static final class CurlUp implements ActionBehavior {
        @Override
        public void start(Mob mob, EcoBrain brain) {
            Movement.stop(mob);
            if (mob instanceof Armadillo a && !a.isScared()) a.rollUp();
        }

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            Movement.stop(mob);
            if (brain.memory().strongestConfidence(StimulusKinds.THREAT, now) <= 0f) return Status.SUCCESS;
            return Status.RUNNING;
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            if (mob instanceof Armadillo a) a.switchToState(Armadillo.ArmadilloState.UNROLLING);
        }
    }

    /** Hacerse el muerto (ajolote) cuando esta malherido: se queda quieto y se recupera. */
    public static final class PlayDead implements ActionBehavior {
        private static final long DURATION = 200;

        @Override
        public void start(Mob mob, EcoBrain brain) {
            Movement.stop(mob);
            if (mob instanceof Axolotl a) {
                a.setPlayingDead(true);
                a.addEffect(new MobEffectInstance(MobEffects.REGENERATION, (int) DURATION, 0));
            }
        }

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            if (brain.actionTimer() == 0L) brain.setActionTimer(now + DURATION);
            Movement.stop(mob);
            return now >= brain.actionTimer() ? Status.SUCCESS : Status.RUNNING;
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            if (mob instanceof Axolotl a) a.setPlayingDead(false);
        }
    }

    /** La lengua de la rana: atrapa a una presa pequena cercana y se la come. */
    public static final class Tongue implements ActionBehavior {
        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            if (!(mob instanceof Frog frog)) return Status.FAILURE;
            LivingEntity prey = strongest(mob, brain, StimulusKinds.PREY, now);
            if (prey == null) return Status.FAILURE;
            long t = brain.actionTimer();
            if (t == 0L) {
                if (mob.distanceToSqr(prey) > 3.5 * 3.5) {
                    Movement.follow(mob, prey, 1.0);
                    return Status.RUNNING;
                }
                Movement.stop(mob);
                frog.setTongueTarget(prey);
                frog.setPose(Pose.USING_TONGUE);
                mob.playSound(SoundEvents.FROG_TONGUE, 2f, 1f);
                brain.setActionTimer(now + 6);
                return Status.RUNNING;
            }
            if (now < t) return Status.RUNNING;
            if (mob.level() instanceof ServerLevel server && prey.isAlive()) {
                mob.playSound(SoundEvents.FROG_EAT, 2f, 1f);
                prey.hurtServer(server, mob.damageSources().mobAttack(mob), 1000f);
            }
            return Status.SUCCESS;
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            if (mob instanceof Frog frog) {
                frog.eraseTongueTarget();
                frog.setPose(Pose.STANDING);
            }
        }
    }

    /** Escupir (llama) a quien la amenaza, desde lejos y cada dos segundos. */
    public static final class Spit implements ActionBehavior {
        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            if (!(mob instanceof Llama llama)) return Status.FAILURE;
            LivingEntity target = foe(mob, brain, now);
            if (target == null) return Status.SUCCESS;
            llama.getLookControl().setLookAt(target, 30f, 30f);
            double d2 = mob.distanceToSqr(target);
            if (d2 > 12 * 12) {
                Movement.follow(mob, target, 1.0);
            } else {
                Movement.stop(mob);
                if (now >= brain.actionTimer()) {
                    llama.performRangedAttack(target, 1f);
                    brain.setActionTimer(now + 40);
                }
            }
            return Status.RUNNING;
        }
    }

    /** Hincharse (pez globo) si algo se le acerca; luego se deshincha solo. */
    public static final class Puff implements ActionBehavior {
        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            if (!(mob instanceof Pufferfish fish)) return Status.FAILURE;
            Movement.stop(mob);
            if (fish.getPuffState() < 2) {
                fish.setPuffState(2);
                mob.playSound(SoundEvents.PUFFER_FISH_BLOW_UP, 1f, 1f);
            }
            if (brain.actionTimer() == 0L) brain.setActionTimer(now + 60);
            return now >= brain.actionTimer() ? Status.SUCCESS : Status.RUNNING;
        }
    }

    /** Soltar tinta (calamar) al ser atacado y salir disparado en direccion contraria. */
    public static final class Ink implements ActionBehavior {
        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            LivingEntity attacker = BasicBehaviors.recentAttacker(mob);
            if (attacker == null) return Status.SUCCESS;
            boolean first = brain.actionTimer() == 0L;
            if (first) {
                if (mob instanceof Squid squid) squid.spawnInk();
                brain.setActionTimer(now + 40);
            }
            // Un solo chorro lejos del atacante (antes buscaba otro sitio en cada pensamiento y daba
            // tirones). Si Minecraft no encuentra sitio (al calamar le pasa), recto hacia el otro lado.
            if (first || Movement.isDone(mob)) {
                Vec3 away = Movement.awayFrom(mob, 10, attacker.position());
                if (away == null) {
                    Vec3 dir = mob.position().subtract(attacker.position());
                    dir = dir.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : dir.normalize();
                    away = mob.position().add(dir.scale(8));
                }
                Movement.moveTo(mob, away.x, away.y, away.z, 3.0);
            }
            return now >= brain.actionTimer() ? Status.SUCCESS : Status.RUNNING;
        }
    }

    /**
     * Acechar y saltar sobre la presa (zorro, gato, ocelote): se acerca agachado y despacio, y a
     * pocos bloques salta encima. Muerde como en una caza normal.
     */
    public static final class Stalk implements ActionBehavior {
        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            LivingEntity prey = strongest(mob, brain, StimulusKinds.PREY, now);
            if (prey == null) {
                // La presa ya no esta (muerta o lejos): se olvida, para no quedarse parado esperandola.
                brain.memory().strongest(StimulusKinds.PREY, now)
                        .ifPresent(m -> brain.memory().forget(StimulusKinds.PREY, m.sourceKey()));
                return Status.FAILURE;
            }
            mob.getLookControl().setLookAt(prey, 30f, 30f);
            double d2 = mob.distanceToSqr(prey);
            Fox fox = mob instanceof Fox f ? f : null;
            if (mob.isWithinMeleeAttackRange(prey)) {
                crouch(mob, false);
                if (now >= brain.actionTimer() && mob.level() instanceof ServerLevel server) {
                    mob.swingForAttack(InteractionHand.MAIN_HAND);
                    mob.doHurtTarget(server, prey);
                    brain.setActionTimer(now + 20);
                }
            } else if (d2 < 4.5 * 4.5 && mob.onGround() && now >= brain.actionTimer()) {
                // Salto: hacia arriba y hacia la presa.
                Vec3 dir = prey.position().subtract(mob.position()).normalize();
                mob.setDeltaMovement(dir.x * 0.8, 0.6, dir.z * 0.8);
                crouch(mob, false);
                if (fox != null) fox.setIsPouncing(true);
                brain.setActionTimer(now + 20);
            } else {
                double near = crouchRange(prey);
                // Ya agachado no se levanta hasta que la presa se aleja un poco mas (sin parpadeos).
                double keep = CROUCHED.contains(mob) ? near + 3.0 : near;
                boolean close = d2 < keep * keep;
                crouch(mob, close);
                // Agachado se ve peor (la vista del motor lo tiene en cuenta). Si la presa esta alerta
                // mirando, se queda quieto: lo que no se mueve tambien se ve peor.
                if (close && preyIsWatching(prey, mob)) {
                    Movement.stop(mob);
                } else {
                    Movement.follow(mob, prey, close ? 0.6 : 1.2);
                }
            }
            brain.needs().add(Needs.FATIGUE, seconds / 90f);
            return Status.RUNNING;
        }

        /**
         * Los que van agachados. Minecraft los vuelve a poner de pie en cada tick (el zorro si no
         * tiene objetivo; el gato y el ocelote segun su control de movimiento, que Quickening no usa), y
         * el motor no piensa en todos los ticks: {@link #holdCrouch} lo repite al final de cada tick.
         */
        private static final java.util.Set<Mob> CROUCHED =
                java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

        /** Agacharse: el zorro con su postura propia; el gato y el ocelote con la de agachado. */
        private static void crouch(Mob mob, boolean down) {
            if (down) CROUCHED.add(mob);
            else CROUCHED.remove(mob);
            applyCrouch(mob, down);
        }

        private static void applyCrouch(Mob mob, boolean down) {
            // Agachado pisa con cuidado: no se le oye (el gato y el ocelote ya lo hacen por su postura).
            if (mob.isShiftKeyDown() != down) mob.setShiftKeyDown(down);
            if (mob instanceof Fox fox) {
                if (fox.isCrouching() != down) fox.setIsCrouching(down);
            } else if (down && mob.getPose() != Pose.CROUCHING) {
                mob.setPose(Pose.CROUCHING);
            } else if (!down && mob.getPose() == Pose.CROUCHING) {
                mob.setPose(Pose.STANDING);
            }
        }

        /** Al final de cada tick de entidad: los que acechan siguen agachados. */
        public static void holdCrouch(net.neoforged.neoforge.event.tick.EntityTickEvent.Post event) {
            if (event.getEntity() instanceof Mob mob && !mob.level().isClientSide() && CROUCHED.contains(mob)) {
                if (!mob.isAlive()) CROUCHED.remove(mob);
                else applyCrouch(mob, true);
            }
        }

        /**
         * Desde donde va agachado: antes de que la presa pueda oirlo (su oido mas dos bloques), y
         * como poco a 12 bloques. Si se agachara mas cerca, la presa ya lo habria oido llegar.
         */
        private static double crouchRange(LivingEntity prey) {
            double hearing = dev.quickening.api.world.QuickeningWorld.brainOf(prey)
                    .map(b -> (double) b.species().perception().hearingRange()).orElse(0.0);
            return Math.min(24.0, Math.max(12.0, hearing + 2.0));
        }

        /** Si la presa esta alerta (vigilando o con una figura a la vista) y mira hacia el cazador. */
        private static boolean preyIsWatching(LivingEntity prey, Mob hunter) {
            boolean alert = dev.quickening.api.world.QuickeningWorld.brainOf(prey)
                    .map(b -> Wary.ID.equals(b.currentActionId()) || Calls.WATCH.equals(b.currentActionId()))
                    .orElse(false);
            if (!alert) return false;
            Vec3 toHunter = hunter.position().subtract(prey.position()).normalize();
            return prey.getViewVector(1f).dot(toHunter) > 0.7;
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            crouch(mob, false);
            if (mob instanceof Fox fox) fox.setIsPouncing(false);
            Movement.stop(mob);
        }
    }

    /** Dormir hecho un ovillo (zorro): con su postura de dormir de Minecraft. */
    public static final class Nap implements ActionBehavior {
        @Override
        public void start(Mob mob, EcoBrain brain) {
            Movement.stop(mob);
            if (mob instanceof Fox fox) fox.setSleeping(true);
        }

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            Movement.stop(mob);
            brain.needs().satisfy(Needs.SLEEP, seconds / 120f);
            brain.needs().satisfy(Needs.FATIGUE, seconds / 60f);
            return brain.needs().get(Needs.SLEEP) <= 0f ? Status.SUCCESS : Status.RUNNING;
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            if (mob instanceof Fox fox) fox.setSleeping(false);
        }
    }

    /** Echarse a descansar (camello: se sienta en el suelo). */
    public static final class LieDown implements ActionBehavior {
        @Override
        public void start(Mob mob, EcoBrain brain) {
            Movement.stop(mob);
            if (mob instanceof Camel camel && !camel.isCamelSitting()) camel.sitDown();
        }

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            brain.needs().satisfy(Needs.FATIGUE, seconds / 30f);
            brain.needs().satisfy(Needs.SLEEP, seconds / 240f);
            return Status.RUNNING;
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            if (mob instanceof Camel camel && camel.isCamelSitting()) camel.standUp();
        }
    }

    /** Jugar (panda): rodar por el suelo un rato; un panda bebe a veces estornuda. */
    public static final class PandaPlay implements ActionBehavior {
        @Override
        public void start(Mob mob, EcoBrain brain) {
            Movement.stop(mob);
            if (mob instanceof Panda panda) {
                if (panda.isBaby() && panda.getRandom().nextInt(3) == 0) panda.sneeze(true);
                else panda.roll(true);
            }
        }

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            if (brain.actionTimer() == 0L) brain.setActionTimer(now + 40);
            brain.needs().satisfy(Needs.PLAY, seconds / 6f);
            return now >= brain.actionTimer() ? Status.SUCCESS : Status.RUNNING;
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            if (mob instanceof Panda panda) {
                panda.roll(false);
                panda.sneeze(false);
            }
        }
    }

    /** Defenderse como un oso (oso polar): se levanta sobre las patas al atacar. */
    public static final class BearCharge implements ActionBehavior {
        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            LivingEntity foe = foe(mob, brain, now);
            if (foe == null) return Status.SUCCESS;
            mob.getLookControl().setLookAt(foe, 30f, 30f);
            boolean close = mob.isWithinMeleeAttackRange(foe);
            if (mob instanceof PolarBear bear) bear.setStanding(close || mob.distanceToSqr(foe) < 9.0);
            if (close) {
                if (now >= brain.actionTimer() && mob.level() instanceof ServerLevel server) {
                    mob.swingForAttack(InteractionHand.MAIN_HAND);
                    mob.doHurtTarget(server, foe);
                    brain.setActionTimer(now + 20);
                }
            } else {
                Movement.follow(mob, foe, 1.3);
            }
            return Status.RUNNING;
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            if (mob instanceof PolarBear bear) bear.setStanding(false);
            Movement.stop(mob);
        }
    }

    /** Poner huevos (tortuga preñada): vuelve a su playa y entierra los huevos en la arena. */
    public static final class LayEgg implements ActionBehavior {
        private static final int LAYING_TICKS = 200;

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            if (!(mob instanceof Turtle turtle) || !turtle.hasEgg()) return Status.FAILURE;
            BlockPos home = turtle.getHomePos();
            Level level = turtle.level();
            BlockPos below = turtle.blockPosition().below();
            boolean onSand = level.getBlockState(below).is(BlockTags.SAND) && level.isEmptyBlock(turtle.blockPosition());
            if (!onSand || turtle.isInWater() || home.distSqr(turtle.blockPosition()) > 64) {
                Movement.moveTo(turtle, home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 1.0);
                return Status.RUNNING;
            }
            Movement.stop(turtle);
            if (!turtle.isLayingEgg()) turtle.setLayingEgg(true);
            turtle.layEggCounter++;
            if (turtle.layEggCounter > LAYING_TICKS / 4) { // se llama cada ~4 ticks
                level.playSound(null, turtle.blockPosition(), SoundEvents.TURTLE_LAY_EGG, SoundSource.BLOCKS, 0.3f, 1f);
                level.setBlockAndUpdate(turtle.blockPosition(),
                        Blocks.TURTLE_EGG.defaultBlockState().setValue(TurtleEggBlock.EGGS, turtle.getRandom().nextInt(4) + 1));
                turtle.setHasEgg(false);
                turtle.setLayingEgg(false);
                turtle.setInLoveTime(600);
                return Status.SUCCESS;
            }
            return Status.RUNNING;
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            if (mob instanceof Turtle turtle) turtle.setLayingEgg(false);
            Movement.stop(mob);
        }
    }

    /** Escarbar (sniffer): olfatea el suelo, escarba y saca semillas antiguas. */
    public static final class Dig implements ActionBehavior {
        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            if (!(mob instanceof Sniffer sniffer)) return Status.FAILURE;
            long t = brain.actionTimer();
            if (t == 0L) {
                BlockPos below = sniffer.blockPosition().below();
                if (!sniffer.onGround() || !sniffer.level().getBlockState(below).is(BlockTags.SNIFFER_DIGGABLE_BLOCK)) {
                    if (Movement.isDone(sniffer)) {
                        Vec3 next = Movement.randomTarget(sniffer, 10);
                        if (next == null) return Status.FAILURE;
                        Movement.moveTo(sniffer, next.x, next.y, next.z, 1.0);
                    }
                    return Status.RUNNING;
                }
                Movement.stop(sniffer);
                sniffer.transitionTo(Sniffer.State.SNIFFING);
                brain.setActionTimer(now + 40);
                return Status.RUNNING;
            }
            if (now < t) return Status.RUNNING;
            Sniffer.State state = sniffer.getState();
            if (state == Sniffer.State.SNIFFING) {
                sniffer.transitionTo(Sniffer.State.DIGGING);
                brain.setActionTimer(now + 130);
            } else if (state == Sniffer.State.DIGGING) {
                sniffer.transitionTo(Sniffer.State.RISING);
                brain.setActionTimer(now + 30);
            } else {
                sniffer.onDiggingComplete(true);
                sniffer.transitionTo(Sniffer.State.IDLING);
                brain.needs().satisfy(Needs.HUNGER, 0.3f);
                return Status.SUCCESS;
            }
            return Status.RUNNING;
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            if (mob instanceof Sniffer sniffer && sniffer.getState() != Sniffer.State.IDLING) {
                sniffer.transitionTo(Sniffer.State.IDLING);
            }
        }
    }

    /**
     * Traer objetos (allay): si lleva un objeto en la mano, busca otros iguales tirados cerca, los
     * recoge (Minecraft los recoge al tocarlos) y se los lleva al jugador que se lo dio.
     */
    public static final class Fetch implements ActionBehavior {
        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            if (!(mob instanceof Allay allay) || !allay.hasItemInHand() || !(allay.level() instanceof ServerLevel server)) {
                return Status.FAILURE;
            }
            ItemStack wanted = allay.getMainHandItem();
            if (allay.getInventory().isEmpty() || allay.getInventory().getItem(0).getCount() < 8) {
                ItemEntity item = server.getEntitiesOfClass(ItemEntity.class, allay.getBoundingBox().inflate(16),
                                e -> ItemStack.isSameItem(e.getItem(), wanted) && allay.wantsToPickUp(server, e.getItem()))
                        .stream().min(Comparator.comparingDouble(allay::distanceToSqr)).orElse(null);
                if (item != null) {
                    Movement.moveTo(allay, item.getX(), item.getY(), item.getZ(), 1.2);
                    return Status.RUNNING;
                }
            }
            if (allay.getInventory().isEmpty()) return Status.SUCCESS;
            Player owner = allay.getBrain().getMemory(MemoryModuleType.LIKED_PLAYER).map(server::getPlayerByUUID).orElse(null);
            if (owner == null) return Status.FAILURE;
            if (allay.distanceToSqr(owner) > 3 * 3) {
                Movement.follow(allay, owner, 1.2);
                return Status.RUNNING;
            }
            ItemStack carried = allay.getInventory().removeAllItems().stream().findFirst().orElse(ItemStack.EMPTY);
            if (!carried.isEmpty()) {
                ItemEntity dropped = new ItemEntity(server, allay.getX(), allay.getY(), allay.getZ(), carried);
                dropped.setDeltaMovement(owner.position().subtract(allay.position()).normalize().scale(0.3));
                // Que no lo vuelva a recoger al instante (le gusta ese objeto): da tiempo al jugador.
                dropped.setPickUpDelay(40);
                server.addFreshEntity(dropped);
                allay.playSound(SoundEvents.ALLAY_THROW, 1f, 1f);
            }
            return Status.SUCCESS;
        }
    }

    /** Saltar fuera del agua jugando (delfin). */
    public static final class Leap implements ActionBehavior {
        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            if (!(mob instanceof Dolphin) || !mob.isInWater()) return Status.FAILURE;
            if (!mob.level().isEmptyBlock(mob.blockPosition().above(2))) {
                BlockPos.MutableBlockPos cursor = mob.blockPosition().mutable();
                for (int i = 0; i < 12 && !mob.level().isEmptyBlock(cursor); i++) cursor.move(0, 1, 0);
                Movement.moveTo(mob, cursor.getX() + 0.5, cursor.getY(), cursor.getZ() + 0.5, 1.5);
                return Status.RUNNING;
            }
            Vec3 look = mob.getLookAngle();
            mob.setDeltaMovement(look.x * 0.6, 0.7, look.z * 0.6);
            mob.playSound(SoundEvents.DOLPHIN_JUMP, 1f, 1f);
            brain.needs().satisfy(Needs.PLAY, 0.4f);
            return Status.SUCCESS;
        }
    }
}
