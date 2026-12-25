package dev.quickening.wildlife.behavior;

import dev.quickening.api.core.EcoId;
import dev.quickening.api.world.VanillaSwitches;

/**
 * Lo que las clases de Minecraft de los animales de Wildlife deciden fuera de su IA y que Wildlife
 * puede apagar (0.41.0). Cada uno lo corta un mixin de {@code dev.quickening.wildlife.mixin}; cada
 * especie dice en su JSON ({@code vanilla_off}) cuales apaga y cuando. Los comunes (comer y
 * encabritarse los caballos, recoger objetos, sonidos) son de la API: ver {@link VanillaSwitches}.
 */
public final class WildlifeSwitches {
    private WildlifeSwitches() {}

    private static EcoId id(String path) {
        return VanillaSwitches.register(EcoId.of("quickening_wildlife", path));
    }

    /** Ajolote: hacerse el muerto por un golpe (Axolotl.hurtServer y customServerAiStep). */
    public static final EcoId AXOLOTL_PLAY_DEAD = id("axolotl_play_dead");
    /** Zorro: despertarse solo con tormenta, agua u objetivo (Fox.tick). */
    public static final EcoId FOX_WAKE = id("fox_wake");
    /** Zorro: dejar de estar agachado o interesado si no tiene objetivo de Minecraft (Fox.aiStep). */
    public static final EcoId FOX_CLEAR_CROUCH = id("fox_clear_crouch");
    /** Zorro: comerse al rato lo que lleva en la boca (Fox.aiStep). */
    public static final EcoId FOX_EAT_HELD = id("fox_eat_held");
    /** Panda: sentarse solo con tormenta si es preocupado (Panda.tick). */
    public static final EcoId PANDA_WORRIED_SIT = id("panda_worried_sit");
    /** Panda: ponerse a comer lo que tiene en la pata (Panda.handleEating). */
    public static final EcoId PANDA_EAT_HELD = id("panda_eat_held");
    /** Armadillo: enrollarse o desenrollarse con un golpe (Armadillo.actuallyHurt). */
    public static final EcoId ARMADILLO_ROLL_ON_HIT = id("armadillo_roll_on_hit");
    /** Gato y ocelote: postura y carrera segun la velocidad pedida (customServerAiStep). */
    public static final EcoId FELINE_SPEED_POSE = id("feline_speed_pose");

    /** Para cargar la clase (y dar de alta los ids) al arrancar, antes de leer las especies. */
    public static void register() {}
}
