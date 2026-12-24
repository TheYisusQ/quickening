package dev.quickening.wildlife.behavior;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.world.QuickeningWorld;
import dev.quickening.wildlife.anim.AnimAction;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.entity.animal.panda.Panda;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Posturas de Minecraft que dejan al animal clavado en el sitio y que siguen funcionando por debajo
 * de la IA de Quickening (0.41.0). Los que lleva un jinete no se tocan.
 * <ul>
 *   <li>Caballos, burros, mulas, llamas y camellos ({@code AbstractHorse.isImmobile}): Minecraft les
 *   pone a comer al azar sobre la hierba (hasta 2,5 s quietos); aqui no se usa, pastan con la accion
 *   de Wildlife. Y al recibir un golpe se encabritan 1 s: el que huye sale corriendo ya.</li>
 *   <li>Camello sentado ({@code Camel.refuseToMove}): levantarse tarda unos 2,5 s sin poder andar; si
 *   huye se pone de pie al momento (la animacion se levanta deprisa, ver CreatureAnimState).</li>
 *   <li>Panda sentado, comiendo, panza arriba o rodando ({@code Panda.canPerformAction}): si huye lo
 *   deja todo (un panda preocupado se sienta solo cuando hay tormenta).</li>
 *   <li>Zorro dormido: si huye se despierta (la siesta de Wildlife ya lo hace al acabar; esto cubre
 *   el que se quedara dormido por otra via).</li>
 * </ul>
 */
public final class Posturas {
    private Posturas() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(Posturas::tick);
    }

    private static void tick(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof Mob mob) || mob.level().isClientSide() || mob.isVehicle()) return;
        if (!(mob instanceof AbstractHorse || mob instanceof Panda || mob instanceof Fox)) return;
        boolean stuck = mob instanceof AbstractHorse h && (h.isEating() || h.isStanding() || h instanceof Camel c && c.refuseToMove())
                || mob instanceof Panda p && !p.canPerformAction()
                || mob instanceof Fox f && f.isSleeping();
        if (!stuck) return;
        EcoBrain brain = QuickeningWorld.brainOf(mob).orElse(null);
        if (brain == null) return;
        if (mob instanceof AbstractHorse h && h.isEating()) h.setEating(false);
        if (!fleeing(mob, brain)) return;
        if (mob instanceof AbstractHorse h && h.isStanding()) h.clearStanding();
        if (mob instanceof Camel c && c.refuseToMove()) c.standUpInstantly();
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
