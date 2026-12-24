package dev.quickening.wildlife.behavior;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.world.QuickeningWorld;
import dev.quickening.wildlife.anim.AnimAction;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.entity.animal.panda.Panda;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Al huir, Wildlife saca al animal de las posturas de Minecraft que lo dejan clavado (0.41.0). Lo que
 * Minecraft decidia por su cuenta (comer y encabritarse los caballos, despertarse el zorro, sentarse
 * el panda con tormenta...) ya no pasa: lo apagan los interruptores de la API y de
 * {@link WildlifeSwitches}. Aqui queda lo que si es de Wildlife pero tiene que cortarse al huir:
 * <ul>
 *   <li>Camello sentado ({@code Camel.refuseToMove}): levantarse tarda unos 2,5 s sin poder andar; si
 *   huye se pone de pie al momento (la animacion se levanta deprisa, ver CreatureAnimState).</li>
 *   <li>Panda sentado, comiendo, panza arriba o rodando ({@code Panda.canPerformAction}): lo deja todo.</li>
 *   <li>Zorro dormido: se despierta.</li>
 * </ul>
 * Los que lleva un jinete no se tocan.
 */
public final class Posturas {
    private Posturas() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(Posturas::tick);
    }

    private static void tick(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof Mob mob) || mob.level().isClientSide() || mob.isVehicle()) return;
        boolean stuck = mob instanceof Camel c && c.refuseToMove()
                || mob instanceof Panda p && !p.canPerformAction()
                || mob instanceof Fox f && f.isSleeping();
        if (!stuck) return;
        EcoBrain brain = QuickeningWorld.brainOf(mob).orElse(null);
        if (brain == null || !fleeing(mob, brain)) return;
        if (mob instanceof Camel c) c.standUpInstantly();
        if (mob instanceof Panda p) {
            p.sit(false);
            p.eat(false);
            p.setOnBack(false);
            p.roll(false);
            p.sneeze(false);
        }
        if (mob instanceof Fox f) f.setSleeping(false);
    }

    /** Huye: le acaban de pegar o su accion es de huida. */
    static boolean fleeing(Mob mob, EcoBrain brain) {
        Fright.State f = Fright.get(mob);
        if (f != null && f.running()) return true;
        var id = brain.currentActionId();
        return id != null && AnimAction.of(id.namespace() + ":" + id.path()) == AnimAction.FLEE;
    }
}
