package dev.quickening.api.need;

import dev.quickening.api.core.EcoId;
import dev.quickening.api.core.EcoRegistry;

/**
 * Necesidades basicas que trae el motor. Otros mods pueden registrar mas en
 * {@link dev.quickening.api.QuickeningRegistries#NEEDS} antes de que se congele el registro.
 *
 * <p>Los ritmos son orientativos: cada especie los multiplica desde su perfil. Como referencia, un
 * dia de Minecraft dura 1200 segundos.
 */
public final class Needs {
    private Needs() {}

    /** Hambre: tarda unos 2 dias de juego en volverse urgente. */
    public static final NeedType HUNGER = new NeedType(EcoId.of("hunger"), 1f / 2400f, 0.2f);
    /** Sed: algo mas rapida que el hambre. */
    public static final NeedType THIRST = new NeedType(EcoId.of("thirst"), 1f / 1800f, 0.2f);
    /** Cansancio fisico: sube al moverse y baja al descansar (los comportamientos ajustan el ritmo). */
    public static final NeedType FATIGUE = new NeedType(EcoId.of("fatigue"), 1f / 900f, 0f);
    /** Sueno: unas 3/4 partes de un dia. */
    public static final NeedType SLEEP = new NeedType(EcoId.of("sleep"), 1f / 900f, 0f);
    /** Inseguridad: no sube sola; la empujan las amenazas percibidas y baja con calma. */
    public static final NeedType SAFETY = new NeedType(EcoId.of("safety"), 0f, 0f);
    /** Soledad: ganas de estar con los suyos. */
    public static final NeedType SOCIAL = new NeedType(EcoId.of("social"), 1f / 1200f, 0.1f);
    /** Ganas de jugar: sobre todo en crias y especies juguetonas. */
    public static final NeedType PLAY = new NeedType(EcoId.of("play"), 1f / 1500f, 0f);

    /**
     * Ansia: las ganas de atacar algo vivo de los no muertos (hace el papel del hambre). Sube con el
     * tiempo y baja al herir o matar. Los animales la tienen a 0 (multiplicador 0 en su especie).
     */
    public static final NeedType CRAVING = new NeedType(EcoId.of("craving"), 1f / 1200f, 0.3f);

    /**
     * Coleccion: ganas de coger un bloque y llevarlo a otro sitio (el enderman). Solo sube en las
     * especies que la nombran en {@code need_rates}; las demas la tienen parada a 0.
     */
    public static final NeedType COLLECTION = NeedType.optIn(EcoId.of("collection"), 1f / 300f, 0f);

    /** Registra las necesidades basicas en el registro dado. */
    public static void registerDefaults(EcoRegistry<NeedType> registry) {
        registry.register(HUNGER);
        registry.register(THIRST);
        registry.register(FATIGUE);
        registry.register(SLEEP);
        registry.register(SAFETY);
        registry.register(SOCIAL);
        registry.register(PLAY);
        registry.register(CRAVING);
        registry.register(COLLECTION);
    }
}
