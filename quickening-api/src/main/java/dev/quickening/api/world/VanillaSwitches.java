package dev.quickening.api.world;

import dev.quickening.api.brain.EcoBrain;
import dev.quickening.api.core.EcoId;
import net.minecraft.world.entity.Mob;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lo que las clases de Minecraft deciden por su cuenta, fuera de sus ordenes y su cerebro (el caballo
 * que se pone a comer, el que se encabrita con un golpe...). Cada comportamiento tiene un id y cada
 * especie dice en su JSON cuales apaga y cuando (bloque {@code vanilla_off}). Lo que no se nombra
 * sigue como en Minecraft.
 *
 * <p>El motor trae los que comparten muchos mobs. Un mod puede anadir los de sus criaturas: registra
 * su id con {@link #register} y, en su mixin sobre la clase de Minecraft, pregunta {@link #allows}.
 */
public final class VanillaSwitches {
    private VanillaSwitches() {}

    private static final Set<EcoId> KNOWN = ConcurrentHashMap.newKeySet();

    /** Caballos, burros, mulas y camellos: ponerse a comer al azar sobre la hierba (2,5 s quietos). */
    public static final EcoId HORSE_GRAZE = register(EcoId.of("horse_graze"));
    /** Caballos, burros y mulas: encabritarse al recibir un golpe (1 s quietos). */
    public static final EcoId REAR_ON_HIT = register(EcoId.of("rear_on_hit"));
    /** Coger objetos del suelo. */
    public static final EcoId PICK_UP_LOOT = register(EcoId.of("pick_up_loot"));
    /** Los sonidos que hace de vez en cuando porque si. */
    public static final EcoId AMBIENT_SOUND = register(EcoId.of("ambient_sound"));

    /** Da de alta un interruptor, para que el motor avise de los mal escritos. Devuelve el mismo id. */
    public static EcoId register(EcoId id) {
        KNOWN.add(id);
        return id;
    }

    public static boolean isKnown(EcoId id) {
        return KNOWN.contains(id);
    }

    /**
     * Si Minecraft puede hacer esto ahora con este mob. Siempre que si en los que no controla
     * Quickening, los que llevan jinete, los que tienen devuelta la IA de Minecraft
     * ({@link QuickeningControl#delegate}) y en el cliente.
     */
    public static boolean allows(Mob mob, EcoId id) {
        if (mob.level().isClientSide()) return true;
        SpeciesBinding species = QuickeningSpecies.get(mob.getType()).orElse(null);
        if (species == null) return true;
        When when = species.vanillaOff().get(id);
        if (when == null || mob.isVehicle() || QuickeningControl.isDelegated(mob)) return true;
        if (when.always()) return false;
        EcoBrain brain = QuickeningWorld.brainOf(mob).orElse(null);
        EcoId action = brain == null ? null : brain.currentActionId();
        return action == null || !when.actions().contains(action);
    }

    /**
     * Cuando se apaga: siempre, o solo mientras hace una de estas acciones.
     *
     * @param actions las acciones; vacio = siempre
     */
    public record When(Set<EcoId> actions) {
        public static final When ALWAYS = new When(Set.of());

        public When {
            actions = Set.copyOf(actions);
        }

        public boolean always() {
            return actions.isEmpty();
        }
    }

    /** Los ids de un bloque {@code vanilla_off} que nadie ha registrado. */
    public static Set<EcoId> unknown(Map<EcoId, When> off) {
        Set<EcoId> out = new java.util.TreeSet<>(java.util.Comparator.comparing(EcoId::toString));
        for (EcoId id : off.keySet()) if (!isKnown(id)) out.add(id);
        return out;
    }
}
