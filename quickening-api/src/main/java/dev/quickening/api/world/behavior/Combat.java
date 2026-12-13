package dev.quickening.api.world.behavior;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.core.EcoId;
import dev.quickening.api.core.EcoMath;
import dev.quickening.api.need.NeedType;
import dev.quickening.api.need.Needs;
import dev.quickening.api.perception.PerceptionMemory;
import dev.quickening.api.perception.StimulusKinds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.ToIntFunction;

/**
 * Combate generico, para cualquier mod de monstruos: elegir a quien atacar, cuerpo a cuerpo
 * ({@link Melee}) y a distancia ({@link Ranged}), con el proyectil que ponga cada especie
 * ({@link Shooter}).
 *
 * <p>Reglas comunes:
 * <ul>
 *   <li>Solo ataca a lo que tiene localizado: si hace un rato ({@link #LOST_SECONDS}) que no nota a
 *       la presa, le ha perdido el rastro y el combate falla (lo sigue {@link Search}).</li>
 *   <li>Entre varias presas elige la mas facil y cercana: la que nota mejor, herida, sin armas, y
 *       segun las preferencias de su especie. Se queda con la que ya ataca salvo que otra sea
 *       claramente mejor.</li>
 *   <li>En Pacifico no ataca a jugadores, y nunca a jugadores en creativo o espectador.</li>
 * </ul>
 */
public final class Combat {
    private Combat() {}

    /** Segundos sin notar a la presa a partir de los que se le ha perdido el rastro. */
    public static final float LOST_SECONDS = 3f;
    /** Bonus para seguir con la presa que ya ataca (evita cambiar de objetivo a cada momento). */
    private static final float STICKINESS = 1.3f;

    /** A quien prefiere una especie: multiplica la puntuacion de cada presa (1 normal, mas = la prefiere). */
    @FunctionalInterface
    public interface Preference {
        float weight(Mob self, LivingEntity target);

        Preference NONE = (self, target) -> 1f;
    }

    /** Objetivo actual de cada atacante (para no cambiar sin motivo). */
    private static final Map<Mob, Integer> CURRENT = new WeakHashMap<>();

    /**
     * La presa a la que atacar: entre los recuerdos de {@code kind} que ha notado hace menos de
     * {@code lostSeconds}, la de mayor {@link #score}. Null si no hay ninguna localizada.
     */
    public static @Nullable LivingEntity pickTarget(Mob mob, EcoBrain brain, long now, EcoId kind,
                                                    Preference preference, float lostSeconds) {
        Level level = mob.level();
        boolean peaceful = level.getDifficulty() == Difficulty.PEACEFUL;
        Integer current = CURRENT.get(mob);
        LivingEntity best = null;
        float bestScore = 0f;
        List<PerceptionMemory.Memory> candidates = new ArrayList<>(4);
        brain.memory().forEach(now, m -> {
            if (m.kind().equals(kind) && m.sourceKey() >= 0 && m.sourceKey() <= Integer.MAX_VALUE
                    && (now - m.lastTime()) / 20f <= lostSeconds) {
                candidates.add(m);
            }
        });
        for (PerceptionMemory.Memory m : candidates) {
            Entity e = level.getEntity((int) m.sourceKey());
            if (!(e instanceof LivingEntity living) || !living.isAlive()) {
                brain.memory().forgetSource(m.sourceKey());
                continue;
            }
            if (living instanceof Player p && (peaceful || p.isCreative() || p.isSpectator())) continue;
            float s = score(m.confidence(), living.getHealth() / Math.max(1f, living.getMaxHealth()), isArmed(living),
                    preference.weight(mob, living), current != null && current == living.getId());
            if (s > bestScore) {
                bestScore = s;
                best = living;
            }
        }
        if (best == null) CURRENT.remove(mob);
        else CURRENT.put(mob, best.getId());
        return best;
    }

    /**
     * Puntuacion de una presa: lo bien que la nota (ya baja con la distancia), lo herida que esta,
     * si va armada (devuelve el golpe: x0,7), la preferencia de la especie y un bonus si ya es su
     * objetivo.
     */
    public static float score(float confidence, float healthFraction, boolean armed, float preference, boolean current) {
        float ease = 0.75f + 0.25f * (1f - EcoMath.clamp01(healthFraction));
        float s = EcoMath.clamp01(confidence) * ease * (armed ? 0.7f : 1f) * Math.max(0f, preference);
        return current ? s * STICKINESS : s;
    }

    /** Si lleva un arma con la que devolver el golpe (espada, hacha, lanza, arco, ballesta, tridente). */
    public static boolean isArmed(LivingEntity e) {
        ItemStack main = e.getMainHandItem();
        return main.is(ItemTags.SWORDS) || main.is(ItemTags.AXES) || main.is(ItemTags.SPEARS) || holdsRangedWeapon(e);
    }

    /** Si lleva un arma a distancia en alguna mano (arco, ballesta, tridente...). */
    public static boolean holdsRangedWeapon(LivingEntity e) {
        return isRanged(e.getMainHandItem()) || isRanged(e.getOffhandItem());
    }

    private static boolean isRanged(ItemStack stack) {
        return stack.getItem() instanceof ProjectileWeaponItem || stack.getItem() instanceof TridentItem;
    }

    /** Olvida el objetivo de un atacante (al terminar su accion). */
    public static void clearTarget(Mob mob) {
        CURRENT.remove(mob);
        if (mob.getTarget() != null) mob.setTarget(null);
    }

    /** Pone el objetivo tambien en Minecraft: lo usan sus animaciones y controles (el nado del ahogado). */
    public static void markTarget(Mob mob, LivingEntity target) {
        if (mob.getTarget() != target) mob.setTarget(target);
    }

    // ---- Cuerpo a cuerpo ----

    /**
     * Cuerpo a cuerpo: perseguir a la presa elegida y golpearla al alcance, con los brazos en alto
     * (como los zombis de Minecraft). Si le pierde el rastro, falla.
     *
     * <p>Opciones por especie: saltar sobre la presa en los ultimos metros ({@code leapChance}, como
     * la araña de Minecraft), apartarse tras cada golpe ({@code retreatTicks}, golpear y retirarse) y
     * que necesidad le quita atacar ({@code feeds}: el ansia de los no muertos, el hambre de una araña).
     *
     * @param chaseSpeed     velocidad al perseguir
     * @param sprintSpeed    velocidad en los ultimos metros
     * @param sprintDistance a cuantos bloques esprinta
     * @param cooldownTicks  ticks entre golpes (20 en Minecraft)
     * @param preference     a quien prefiere
     * @param kind           que ataca (normalmente {@code quickening:prey})
     * @param leapChance     probabilidad de saltar sobre la presa cada vez que piensa, a 2-4 bloques (0 nunca)
     * @param retreatTicks   ticks que se aparta tras un golpe (0 nunca)
     * @param feeds          necesidad que le quita (ansia o hambre)
     * @param perHit         cuanto le quita cada golpe
     * @param perKill        cuanto le quita matar (comerse la presa)
     */
    public record Melee(double chaseSpeed, double sprintSpeed, double sprintDistance, int cooldownTicks,
                        Preference preference, EcoId kind, float leapChance, int retreatTicks,
                        NeedType feeds, float perHit, float perKill) implements ActionBehavior {
        public static final Melee DEFAULT = new Melee(1.0, 1.25, 5.0, 20, Preference.NONE, StimulusKinds.PREY,
                0f, 0, Needs.CRAVING, 0.05f, 0f);

        /** Cuando puede volver a atacar cada uno tras apartarse. */
        private static final Map<Mob, Long> RETREATING = new WeakHashMap<>();

        /** El mismo, con otras preferencias. */
        public Melee withPreference(Preference p) {
            return new Melee(chaseSpeed, sprintSpeed, sprintDistance, cooldownTicks, p, kind, leapChance, retreatTicks, feeds, perHit, perKill);
        }

        /** El mismo, saltando sobre la presa. */
        public Melee withLeap(float chance) {
            return new Melee(chaseSpeed, sprintSpeed, sprintDistance, cooldownTicks, preference, kind, chance, retreatTicks, feeds, perHit, perKill);
        }

        /** El mismo, apartandose tras cada golpe. */
        public Melee withHitAndRun(int ticks) {
            return new Melee(chaseSpeed, sprintSpeed, sprintDistance, cooldownTicks, preference, kind, leapChance, ticks, feeds, perHit, perKill);
        }

        /** El mismo, quitandole otra necesidad. */
        public Melee feeding(NeedType need, float hit, float kill) {
            return new Melee(chaseSpeed, sprintSpeed, sprintDistance, cooldownTicks, preference, kind, leapChance, retreatTicks, need, hit, kill);
        }

        @Override
        public void start(Mob mob, EcoBrain brain) {
            mob.setAggressive(true);
        }

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            LivingEntity target = pickTarget(mob, brain, now, kind, preference, LOST_SECONDS);
            if (target == null) return Status.FAILURE;
            markTarget(mob, target);
            mob.setAggressive(true);
            brain.needs().add(Needs.FATIGUE, seconds / 90f);
            mob.getLookControl().setLookAt(target, 30f, 30f);
            Long away = RETREATING.get(mob);
            if (away != null) {
                if (now < away) {
                    // Se aparta encarandolo y vuelve cuando pasa el rato.
                    Vec3 back = Vantage.retreat(mob, target, 5);
                    if (back != null) Movement.moveTo(mob, back.x, back.y, back.z, sprintSpeed);
                    return Status.RUNNING;
                }
                RETREATING.remove(mob);
            }
            double distSq = mob.distanceToSqr(target);
            if (mob.isWithinMeleeAttackRange(target) && mob.getSensing().hasLineOfSight(target)) {
                if (now >= brain.actionTimer() && mob.level() instanceof ServerLevel server) {
                    mob.swingForAttack(InteractionHand.MAIN_HAND);
                    if (mob.doHurtTarget(server, target)) {
                        brain.needs().satisfy(feeds, target.isAlive() ? perHit : perHit + perKill);
                        if (retreatTicks > 0) RETREATING.put(mob, now + retreatTicks);
                    }
                    brain.setActionTimer(now + cooldownTicks);
                }
            } else if (leapChance > 0f && distSq > 4.0 && distSq < 16.0 && mob.onGround()
                    && mob.getRandom().nextFloat() < leapChance) {
                leap(mob, target, 0.4);
            }
            double speed = distSq < sprintDistance * sprintDistance ? sprintSpeed : chaseSpeed;
            Movement.follow(mob, target, speed);
            return Status.RUNNING;
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            mob.setAggressive(false);
            RETREATING.remove(mob);
            clearTarget(mob);
            Movement.stop(mob);
        }
    }

    /** Saltar hacia alguien, como la araña de Minecraft: un impulso hacia el y hacia arriba. */
    public static void leap(Mob mob, Entity target, double up) {
        Vec3 movement = mob.getDeltaMovement();
        Vec3 delta = new Vec3(target.getX() - mob.getX(), 0.0, target.getZ() - mob.getZ());
        if (delta.lengthSqr() > 1.0E-7) delta = delta.normalize().scale(0.4).add(movement.scale(0.2));
        mob.setDeltaMovement(delta.x, up, delta.z);
    }

    // ---- Habilidad con carga ----

    /**
     * Lo que se prepara en una {@link Charged}: el siseo del creeper, un hechizo, el rugido del
     * devastador. Cada mod pone el suyo.
     */
    public interface Charge {
        /** Si ahora puede prepararla. */
        default boolean canCharge(Mob mob) {
            return true;
        }

        /** Empieza a prepararla (se ve o se oye: es el aviso justo). */
        void start(Mob mob, LivingEntity target);

        /** Cada vez que piensa mientras la prepara. */
        default void tick(Mob mob, LivingEntity target, int ticks) {
        }

        /** La deja a medias (el objetivo se alejo). */
        void cancel(Mob mob);

        /** Termina de prepararla y la suelta. */
        void release(Mob mob, LivingEntity target);
    }

    /**
     * El rayo del guardian: apunta (se ve el rayo cargarse) y, si no le pierde de vista durante la carga,
     * hace el daño de Minecraft (magia, mas en Dificil) y un golpe. Si la presa se escapa se cancela.
     */
    public static final Charge GUARDIAN_BEAM = new Charge() {
        @Override
        public boolean canCharge(Mob mob) {
            return mob instanceof net.minecraft.world.entity.monster.Guardian;
        }

        @Override
        public void start(Mob mob, LivingEntity target) {
            var guardian = (net.minecraft.world.entity.monster.Guardian) mob;
            mob.getNavigation().stop();
            mob.getLookControl().setLookAt(target, 90f, 90f);
            guardian.setActiveAttackTarget(target.getId());
            if (!mob.isSilent()) mob.level().broadcastEntityEvent(mob, (byte) 21);
        }

        @Override
        public void tick(Mob mob, LivingEntity target, int ticks) {
            mob.getNavigation().stop();
            mob.getLookControl().setLookAt(target, 90f, 90f);
        }

        @Override
        public void cancel(Mob mob) {
            ((net.minecraft.world.entity.monster.Guardian) mob).setActiveAttackTarget(0);
        }

        @Override
        public void release(Mob mob, LivingEntity target) {
            if (!(mob.level() instanceof ServerLevel level)) return;
            float magic = level.getDifficulty() == net.minecraft.world.Difficulty.HARD ? 3f : 1f;
            target.hurtServer(level, mob.damageSources().indirectMagic(mob, mob), magic);
            mob.doHurtTarget(level, target);
            ((net.minecraft.world.entity.monster.Guardian) mob).setActiveAttackTarget(0);
        }
    };

    /**
     * La bola de fuego del ghast: suena el aviso y abre la boca a la mitad de la carga, y al final la
     * escupe hacia la presa (la explosion de Minecraft, que respeta {@code mobGriefing}).
     */
    public static final Charge GHAST_FIREBALL = new Charge() {
        @Override
        public boolean canCharge(Mob mob) {
            return mob instanceof net.minecraft.world.entity.monster.Ghast;
        }

        @Override
        public void start(Mob mob, LivingEntity target) {
        }

        @Override
        public void tick(Mob mob, LivingEntity target, int ticks) {
            if (ticks == 10) {
                if (!mob.isSilent()) mob.level().levelEvent(null, 1015, mob.blockPosition(), 0);
                ((net.minecraft.world.entity.monster.Ghast) mob).setCharging(true);
            }
        }

        @Override
        public void cancel(Mob mob) {
            ((net.minecraft.world.entity.monster.Ghast) mob).setCharging(false);
        }

        @Override
        public void release(Mob mob, LivingEntity target) {
            var ghast = (net.minecraft.world.entity.monster.Ghast) mob;
            ghast.setCharging(false);
            if (!(mob.level() instanceof ServerLevel level)) return;
            net.minecraft.world.phys.Vec3 view = mob.getViewVector(1f);
            net.minecraft.world.phys.Vec3 dir = new net.minecraft.world.phys.Vec3(target.getX() - (mob.getX() + view.x * 4),
                    target.getY(0.5) - (0.5 + mob.getY(0.5)), target.getZ() - (mob.getZ() + view.z * 4));
            if (!mob.isSilent()) level.levelEvent(null, 1016, mob.blockPosition(), 0);
            var ball = new net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball(level, mob, dir.normalize(),
                    ghast.getExplosionPower());
            ball.setPos(mob.getX() + view.x * 4, mob.getY(0.5) + 0.5, ball.getZ() + view.z * 4);
            level.addFreshEntity(ball);
        }
    };

    /** Abre (100), entreabre (30) o cierra (0) el caparazon de un shulker. */
    public static void shulkerPeek(net.minecraft.world.entity.monster.Shulker shulker, int amount) {
        shulker.setRawPeekAmount(amount);
    }

    public static int shulkerPeekAmount(net.minecraft.world.entity.monster.Shulker shulker) {
        return shulker.getRawPeekAmount();
    }

    /**
     * La bala del shulker: abre el caparazon (es cuando se le puede herir), apunta y dispara una bala
     * que persigue a la presa y la hace levitar (la de Minecraft). El caparazon queda abierto entre
     * disparos; lo cierra quien termina la pelea ({@link #shulkerPeek}).
     */
    public static final Charge SHULKER_BULLET = new Charge() {
        @Override
        public boolean canCharge(Mob mob) {
            return mob instanceof net.minecraft.world.entity.monster.Shulker
                    && mob.level().getDifficulty() != Difficulty.PEACEFUL;
        }

        @Override
        public void start(Mob mob, LivingEntity target) {
            shulkerPeek((net.minecraft.world.entity.monster.Shulker) mob, 100);
        }

        @Override
        public void tick(Mob mob, LivingEntity target, int ticks) {
            mob.getLookControl().setLookAt(target, 180f, 180f);
        }

        @Override
        public void cancel(Mob mob) {
        }

        @Override
        public void release(Mob mob, LivingEntity target) {
            var shulker = (net.minecraft.world.entity.monster.Shulker) mob;
            mob.level().addFreshEntity(new net.minecraft.world.entity.projectile.ShulkerBullet(mob.level(), shulker, target,
                    shulker.getAttachFace().getAxis()));
            mob.playSound(net.minecraft.sounds.SoundEvents.SHULKER_SHOOT, 2f,
                    (mob.getRandom().nextFloat() - mob.getRandom().nextFloat()) * 0.2f + 1f);
        }
    };

    /**
     * Una habilidad con carga guardando la distancia: entre carga y carga se queda a unos
     * {@code preferred} bloques de la presa (se acerca si esta mucho mas lejos) y, si la presa se le
     * acerca a menos de {@code tooClose}, se aparta. Tras soltar la habilidad sigue en guardia en vez de
     * acabar. El guardian, el ghast.
     *
     * @param speed velocidad al acercarse (al apartarse, un 20 % mas)
     */
    public record Standoff(Charged attack, float tooClose, float preferred, double speed, float hover) implements ActionBehavior {
        /** Sin altura propia: se acerca a la altura de la presa (el guardian). */
        public Standoff(Charged attack, float tooClose, float preferred, double speed) {
            this(attack, tooClose, preferred, speed, 0f);
        }

        /**
         * A que altura acercarse (sin efectos: se prueba aparte): con {@code hover} &gt; 0, al menos
         * {@code hover} bloques por encima de la presa y nunca mas bajo de donde ya esta (el ghast).
         */
        public static double approachY(double mobY, double targetY, float hover) {
            return hover <= 0 ? targetY : Math.max(mobY, targetY + hover);
        }

        /** Que hacer entre cargas segun la distancia (sin efectos: se prueba aparte): -1 apartarse, 1 acercarse, 0 quedarse. */
        public static int between(double distance, float tooClose, float preferred) {
            if (distance < tooClose) return -1;
            return distance > preferred + 6 ? 1 : 0;
        }

        @Override
        public void start(Mob mob, EcoBrain brain) {
            attack.start(mob, brain);
        }

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            LivingEntity target = pickTarget(mob, brain, now, attack.kind(), attack.preference(), LOST_SECONDS);
            if (target == null) return Status.FAILURE;
            if (Charged.isCharging(mob)) return keepGoing(attack.tick(mob, brain, now, seconds));
            boolean resting = now < brain.actionTimer();
            int move = between(mob.distanceTo(target), tooClose, preferred);
            if (move == -1 || resting) {
                markTarget(mob, target);
                Movement.face(mob, target);
                if (move == -1) {
                    if (Movement.isDone(mob)) {
                        net.minecraft.world.phys.Vec3 away = Movement.awayFrom(mob, 8, target.position());
                        if (away != null) Movement.moveTo(mob, away.x, away.y, away.z, speed * 1.2);
                    }
                } else if (move == 1) {
                    approach(mob, target);
                } else {
                    Movement.stop(mob);
                }
                return Status.RUNNING;
            }
            return keepGoing(attack.tick(mob, brain, now, seconds));
        }

        private static Status keepGoing(Status s) {
            return s == Status.SUCCESS ? Status.RUNNING : s;
        }

        private void approach(Mob mob, LivingEntity target) {
            if (hover <= 0) {
                Movement.follow(mob, target, speed);
            } else {
                Movement.moveTo(mob, target.getX(), approachY(mob.getY(), target.getY(), hover), target.getZ(), speed);
            }
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            attack.stop(mob, brain);
        }
    }

    /**
     * Habilidad con carga: acercarse a la presa, prepararla al llegar a {@code triggerRange} (quieto y
     * mirandola), cancelarla si la presa se aleja mas de {@code cancelRange} o se pierde de vista, y
     * soltarla tras {@code chargeTicks}. Despues descansa {@code cooldownTicks}.
     */
    public record Charged(double approachSpeed, float triggerRange, float cancelRange, int chargeTicks,
                          int cooldownTicks, Charge charge, Preference preference, EcoId kind) implements ActionBehavior {
        private static final Map<Mob, long[]> CHARGING = new WeakHashMap<>();

        /** Si ahora mismo esta preparando la habilidad. */
        public static boolean isCharging(Mob mob) {
            return CHARGING.containsKey(mob);
        }

        /** Pura: que hacer segun la distancia (sin efectos: se prueba aparte). */
        public static boolean shouldStart(double distance, boolean sees, float triggerRange) {
            return sees && distance <= triggerRange;
        }

        public static boolean shouldCancel(double distance, boolean sees, long ticksUnseen, float cancelRange) {
            return distance > cancelRange || (!sees && ticksUnseen > 20);
        }

        @Override
        public void start(Mob mob, EcoBrain brain) {
            mob.setAggressive(true);
        }

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            LivingEntity target = pickTarget(mob, brain, now, kind, preference, LOST_SECONDS);
            long[] st = CHARGING.get(mob);
            if (target == null || !charge.canCharge(mob)) {
                if (st != null) {
                    charge.cancel(mob);
                    CHARGING.remove(mob);
                }
                return Status.FAILURE;
            }
            markTarget(mob, target);
            mob.getLookControl().setLookAt(target, 30f, 30f);
            double dist = mob.distanceTo(target);
            boolean sees = mob.getSensing().hasLineOfSight(target);
            if (st != null) {
                if (sees) st[1] = now;
                if (shouldCancel(dist, sees, now - st[1], cancelRange)) {
                    charge.cancel(mob);
                    CHARGING.remove(mob);
                    brain.setActionTimer(now + cooldownTicks / 2);
                    return Status.FAILURE;
                }
                Movement.stop(mob);
                int ticks = (int) (now - st[0]);
                charge.tick(mob, target, ticks);
                if (ticks >= chargeTicks) {
                    charge.release(mob, target);
                    CHARGING.remove(mob);
                    brain.setActionTimer(now + cooldownTicks);
                    return Status.SUCCESS;
                }
                return Status.RUNNING;
            }
            if (now >= brain.actionTimer() && shouldStart(dist, sees, triggerRange)) {
                Movement.stop(mob);
                charge.start(mob, target);
                CHARGING.put(mob, new long[]{now, now});
                return Status.RUNNING;
            }
            Movement.follow(mob, target, approachSpeed);
            return Status.RUNNING;
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            if (CHARGING.remove(mob) != null) charge.cancel(mob);
            mob.setAggressive(false);
            clearTarget(mob);
            Movement.stop(mob);
        }
    }

    // ---- A distancia ----

    /**
     * Como dispara una especie. El motor trae el arco ({@link #BOW}) y el tridente ({@link #TRIDENT});
     * cada mod puede poner el suyo (pociones, bolas de fuego...).
     */
    public interface Shooter {
        /** Si ahora puede disparar (lleva el arma). */
        boolean canShoot(Mob mob);

        /** Empieza a tensar o a preparar el disparo. */
        default void startDraw(Mob mob) {
        }

        /** Dispara, tras {@code drawnTicks} ticks preparando. */
        void release(Mob mob, LivingEntity target, int drawnTicks);

        /** Deja de preparar sin disparar. */
        default void cancel(Mob mob) {
            if (mob.isUsingItem()) mob.stopUsingItem();
        }

        /** Arco: tensa (se ve en la animacion) y dispara con la fuerza de lo que tenso. */
        Shooter BOW = new Shooter() {
            private InteractionHand hand(Mob mob) {
                return ProjectileUtil.getWeaponHoldingHand(mob, item -> item instanceof BowItem);
            }

            @Override
            public boolean canShoot(Mob mob) {
                return mob instanceof RangedAttackMob && mob.getItemInHand(hand(mob)).getItem() instanceof BowItem;
            }

            @Override
            public void startDraw(Mob mob) {
                mob.startUsingItem(hand(mob));
            }

            @Override
            public void release(Mob mob, LivingEntity target, int drawnTicks) {
                mob.stopUsingItem();
                ((RangedAttackMob) mob).performRangedAttack(target, BowItem.getPowerForTime(drawnTicks));
            }
        };

        /**
         * Lanzar algo con el ataque a distancia propio del mob (la bruja y sus pociones: ella elige cual
         * segun la presa). La preparacion es la carga: se ve que va a lanzar y se cancela si la presa
         * se va. No lanza mientras bebe.
         */
        Shooter THROW = new Shooter() {
            @Override
            public boolean canShoot(Mob mob) {
                return mob instanceof RangedAttackMob && !(mob instanceof net.minecraft.world.entity.monster.Witch w && w.isDrinkingPotion());
            }

            @Override
            public void startDraw(Mob mob) {
                mob.swingForAttack(InteractionHand.MAIN_HAND);
            }

            @Override
            public void release(Mob mob, LivingEntity target, int drawnTicks) {
                if (canShoot(mob)) ((RangedAttackMob) mob).performRangedAttack(target, 1f);
            }

            @Override
            public void cancel(Mob mob) {
            }
        };

        /** Tridente: lo levanta y lo lanza. */
        Shooter TRIDENT = new Shooter() {
            @Override
            public boolean canShoot(Mob mob) {
                return mob instanceof RangedAttackMob && mob.getMainHandItem().getItem() instanceof TridentItem;
            }

            @Override
            public void startDraw(Mob mob) {
                mob.startUsingItem(InteractionHand.MAIN_HAND);
            }

            @Override
            public void release(Mob mob, LivingEntity target, int drawnTicks) {
                mob.stopUsingItem();
                ((RangedAttackMob) mob).performRangedAttack(target, 1f);
            }
        };
    }

    /** Que hacer con el cuerpo en un combate a distancia (ver {@link Ranged#plan}). */
    public enum Plan {
        /** Demasiado cerca: retroceder encarandolo. */
        RETREAT,
        /** Sin linea de tiro: buscar otro sitio desde el que disparar. */
        REPOSITION,
        /** Demasiado lejos: acercarse. */
        APPROACH,
        /** A buena distancia y viendolo: moverse de lado mientras dispara. */
        STRAFE
    }

    /**
     * Combate a distancia de verdad: mantiene una distancia comoda, se mueve de lado mientras apunta,
     * retrocede si te acercas, busca otro sitio si no tiene linea de tiro (mejor si esta mas alto o
     * tiene algo delante con lo que cubrirse, y sin pegarse a los suyos, asi varios disparan desde
     * angulos distintos) y avisa antes de disparar (se le ve tensar).
     *
     * @param minDistance       mas cerca que esto, retrocede
     * @param preferredDistance la distancia que busca
     * @param maxDistance       mas lejos que esto, se acerca (y no dispara)
     * @param drawTicks         ticks que tarda en preparar el disparo
     * @param cooldown          ticks de descanso tras disparar (segun el mob: dificultad, especie)
     * @param shooter           como dispara
     * @param moveSpeed         velocidad al moverse
     * @param preference        a quien prefiere
     * @param kind              que ataca
     */
    public record Ranged(float minDistance, float preferredDistance, float maxDistance, int drawTicks,
                         ToIntFunction<Mob> cooldown, Shooter shooter, double moveSpeed, Preference preference,
                         EcoId kind) implements ActionBehavior {
        public static final Ranged DEFAULT = new Ranged(5f, 11f, 16f, 20, m -> 30, Shooter.BOW, 1.0,
                Preference.NONE, StimulusKinds.PREY);

        private static final Map<Mob, State> STATES = new WeakHashMap<>();

        private static final class State {
            long drawStart = -1, nextShot, lastSeen = -1000, strafeUntil, vantageUntil, nextVantage;
            int strafeDir = 1;
            @Nullable Vec3 vantage;
        }

        /** Que hacer con el cuerpo segun la distancia y si lo ve (sin efectos: se prueba aparte). */
        public static Plan plan(double distance, boolean sees, long ticksUnseen, float min, float max) {
            if (distance < min && sees) return Plan.RETREAT;
            if (!sees && ticksUnseen > 10) return Plan.REPOSITION;
            if (distance > max) return Plan.APPROACH;
            if (distance < min) return Plan.REPOSITION;
            return Plan.STRAFE;
        }

        @Override
        public void start(Mob mob, EcoBrain brain) {
            mob.setAggressive(true);
        }

        @Override
        public Status tick(Mob mob, EcoBrain brain, long now, float seconds) {
            LivingEntity target = pickTarget(mob, brain, now, kind, preference, LOST_SECONDS);
            if (target == null || !shooter.canShoot(mob)) return Status.FAILURE;
            State st = STATES.computeIfAbsent(mob, m -> new State());
            markTarget(mob, target);
            mob.setAggressive(true);
            brain.needs().add(Needs.FATIGUE, seconds / 120f);
            double dist = mob.distanceTo(target);
            boolean sees = mob.getSensing().hasLineOfSight(target);
            if (sees) st.lastSeen = now;
            Movement.face(mob, target);

            switch (plan(dist, sees, now - st.lastSeen, minDistance, maxDistance)) {
                case RETREAT -> {
                    Vec3 back = Vantage.retreat(mob, target, 6);
                    if (back != null) Movement.moveTo(mob, back.x, back.y, back.z, moveSpeed * 1.1);
                    else strafe(mob, target, st, now, dist);
                }
                case REPOSITION -> {
                    if (st.vantage == null || now >= st.vantageUntil || mob.position().distanceToSqr(st.vantage) < 1.5) {
                        st.vantage = Vantage.find(mob, brain, target, preferredDistance, now);
                        st.vantageUntil = now + 80;
                        if (st.vantage == null || !Movement.moveTo(mob, st.vantage.x, st.vantage.y, st.vantage.z, moveSpeed)) {
                            st.vantage = null;
                            Movement.follow(mob, target, moveSpeed);
                        }
                    }
                }
                case APPROACH -> {
                    st.vantage = null;
                    Movement.follow(mob, target, moveSpeed);
                }
                case STRAFE -> {
                    // De vez en cuando mira si hay un sitio mejor cerca (mas alto, a cubierto).
                    if (now >= st.nextVantage) {
                        st.nextVantage = now + 100 + mob.getRandom().nextInt(60);
                        Vec3 better = Vantage.find(mob, brain, target, preferredDistance, now);
                        if (better != null && better.distanceToSqr(mob.position()) > 4.0
                                && Vantage.score(mob, brain, target, better, now) > Vantage.score(mob, brain, target, mob.position(), now) + 0.35f) {
                            st.vantage = better;
                            st.vantageUntil = now + 60;
                        }
                    }
                    if (st.vantage != null && now < st.vantageUntil && mob.position().distanceToSqr(st.vantage) > 1.5) {
                        Movement.moveTo(mob, st.vantage.x, st.vantage.y, st.vantage.z, moveSpeed);
                    } else {
                        st.vantage = null;
                        strafe(mob, target, st, now, dist);
                    }
                }
            }

            // Disparar: tensa a la vista y suelta cuando esta listo, si lo sigue viendo.
            if (sees && dist <= maxDistance + 2f) {
                if (st.drawStart < 0 && now >= st.nextShot) {
                    shooter.startDraw(mob);
                    st.drawStart = now;
                } else if (st.drawStart >= 0 && now - st.drawStart >= drawTicks) {
                    shooter.release(mob, target, (int) (now - st.drawStart));
                    st.drawStart = -1;
                    st.nextShot = now + Math.max(0, cooldown.applyAsInt(mob));
                }
            } else if (st.drawStart >= 0 && now - st.lastSeen > 60) {
                shooter.cancel(mob);
                st.drawStart = -1;
            }
            return Status.RUNNING;
        }

        /** De lado alrededor del objetivo, cambiando de sentido cada pocos segundos, sin perder la distancia. */
        private void strafe(Mob mob, LivingEntity target, State st, long now, double dist) {
            var random = mob.getRandom();
            if (now >= st.strafeUntil) {
                st.strafeDir = random.nextBoolean() ? 1 : -1;
                st.strafeUntil = now + 30 + random.nextInt(50);
            }
            Vec3 toTarget = target.position().subtract(mob.position());
            Vec3 flat = new Vec3(toTarget.x, 0, toTarget.z);
            if (flat.lengthSqr() < 1.0E-4) return;
            flat = flat.normalize();
            Vec3 side = new Vec3(-flat.z, 0, flat.x).scale(st.strafeDir * 2.5);
            Vec3 radial = flat.scale(Mth.clamp((dist - preferredDistance) * 0.4, -2.5, 2.5));
            Vec3 goal = mob.position().add(side).add(radial);
            Vec3 ground = Vantage.ground(mob.level(), goal.x, mob.getY(), goal.z, mob);
            if (ground == null || !Movement.moveTo(mob, ground.x, ground.y, ground.z, moveSpeed * 0.8)) {
                st.strafeDir = -st.strafeDir;
                st.strafeUntil = now + 20;
            }
        }

        @Override
        public void stop(Mob mob, EcoBrain brain) {
            shooter.cancel(mob);
            mob.setAggressive(false);
            clearTarget(mob);
            Movement.stopFacing(mob);
            Movement.stop(mob);
            STATES.remove(mob);
        }
    }

    // ---- Sitios desde los que disparar ----

    /** Busca sitios desde los que disparar, y por donde retroceder. */
    public static final class Vantage {
        private Vantage() {}

        private static final int SAMPLES = 12;

        /**
         * El mejor sitio cercano a unos {@code distance} bloques del objetivo con linea de tiro, de
         * su lado (hasta 75 grados a cada lado), o null.
         */
        public static @Nullable Vec3 find(Mob mob, EcoBrain brain, LivingEntity target, float distance, long now) {
            var random = mob.getRandom();
            Vec3 from = target.position();
            double base = Math.atan2(mob.getZ() - from.z, mob.getX() - from.x);
            Vec3 best = null;
            float bestScore = 0f;
            for (int i = 0; i < SAMPLES; i++) {
                double a = base + (random.nextDouble() * 2 - 1) * Math.toRadians(75);
                double r = Math.max(2.0, distance + (random.nextDouble() * 2 - 1) * 3.0);
                Vec3 g = ground(mob.level(), from.x + Math.cos(a) * r, mob.getY(), from.z + Math.sin(a) * r, mob);
                if (g == null) continue;
                float s = score(mob, brain, target, g, now);
                if (s > bestScore) {
                    bestScore = s;
                    best = g;
                }
            }
            return best;
        }

        /**
         * Lo bueno que es un sitio para disparar: 0 sin linea de tiro; mas si esta mas alto, si tiene
         * un bloque delante a la altura de los pies (cobertura) y si esta cerca; menos junto a los suyos.
         */
        public static float score(Mob mob, EcoBrain brain, LivingEntity target, Vec3 spot, long now) {
            Level level = mob.level();
            Vec3 eye = spot.add(0, mob.getEyeHeight(), 0);
            Vec3 aim = target.getEyePosition();
            if (level.clip(new ClipContext(eye, aim, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob)).getType() != HitResult.Type.MISS) {
                return 0f;
            }
            float s = 1f;
            s += 0.5f * (float) Mth.clamp((spot.y - target.getY()) / 4.0, 0.0, 1.0);
            Vec3 toward = new Vec3(aim.x - spot.x, 0, aim.z - spot.z);
            if (toward.lengthSqr() > 1.0E-4) {
                toward = toward.normalize();
                BlockPos front = BlockPos.containing(spot.x + toward.x, spot.y + 0.1, spot.z + toward.z);
                if (!level.getBlockState(front).getCollisionShape(level, front).isEmpty()
                        && level.getBlockState(front.above()).getCollisionShape(level, front.above()).isEmpty()) {
                    s += 0.4f;
                }
            }
            s -= 0.04f * (float) Math.sqrt(spot.distanceToSqr(mob.position()));
            // Sin amontonarse: lejos de los suyos que recuerda.
            float[] crowd = {0f};
            brain.memory().forEach(now, m -> {
                if (StimulusKinds.KIN.equals(m.kind())) {
                    double dx = m.x() - spot.x, dz = m.z() - spot.z;
                    if (dx * dx + dz * dz < 9.0) crowd[0] += 0.4f;
                }
            });
            return Math.max(0.01f, s - crowd[0]);
        }

        /** Un sitio por donde retroceder alejandose del objetivo unos {@code distance} bloques, o null. */
        public static @Nullable Vec3 retreat(Mob mob, LivingEntity target, double distance) {
            Vec3 away = new Vec3(mob.getX() - target.getX(), 0, mob.getZ() - target.getZ());
            if (away.lengthSqr() < 1.0E-4) away = new Vec3(1, 0, 0);
            away = away.normalize();
            for (double turn : new double[]{0, 35, -35, 70, -70}) {
                Vec3 dir = away.yRot((float) Math.toRadians(turn));
                Vec3 g = ground(mob.level(), mob.getX() + dir.x * distance, mob.getY(), mob.getZ() + dir.z * distance, mob);
                if (g != null) return g;
            }
            return null;
        }

        /**
         * Donde se puede estar de pie en esa columna, cerca de la altura {@code y} (de 3 arriba a 4
         * abajo): suelo firme debajo, hueco para el cuerpo y sin liquidos. Null si no hay.
         */
        public static @Nullable Vec3 ground(Level level, double x, double y, double z, Mob mob) {
            int bx = Mth.floor(x), bz = Mth.floor(z), by = Mth.floor(y);
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            int height = Math.max(1, Mth.ceil(mob.getBbHeight()));
            for (int dy = 3; dy >= -4; dy--) {
                pos.set(bx, by + dy, bz);
                if (!level.isLoaded(pos)) return null;
                if (!standable(level, pos, height)) continue;
                return new Vec3(bx + 0.5, by + dy, bz + 0.5);
            }
            return null;
        }

        private static boolean standable(Level level, BlockPos pos, int height) {
            BlockPos below = pos.below();
            BlockState floor = level.getBlockState(below);
            if (!floor.isFaceSturdy(level, below, Direction.UP)) return false;
            for (int h = 0; h < height; h++) {
                BlockPos p = pos.above(h);
                BlockState st = level.getBlockState(p);
                if (!st.getCollisionShape(level, p).isEmpty() || !st.getFluidState().isEmpty()) return false;
            }
            return true;
        }
    }
}
