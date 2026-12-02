package dev.ecotone.api;

import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Configuracion de Ecotone API. Es de tipo "sincronizada": el servidor manda y la envia a los
 * jugadores que se conectan. Se edita en {@code config/ecotone_api-synced.toml}, desde el menu Mods
 * del juego (boton Configurar) o con cualquier pantalla que lea configuraciones de NeoForge.
 */
public final class EcotoneConfig {
    public static final ModConfigSpec SPEC;
    public static final EcotoneConfig INSTANCE;

    /**
     * Animales domesticables de Minecraft, cada uno con su interruptor. Los de otros mods van en
     * {@link #otherTamingDisabled}.
     */
    public static final List<String> VANILLA_TAMEABLES = List.of(
            "wolf", "cat", "ocelot", "parrot", "horse", "donkey", "mule", "llama", "trader_llama",
            "skeleton_horse", "zombie_horse", "nautilus", "zombie_nautilus");

    /** Interruptor por animal: true = se puede domesticar. */
    public final Map<String, ModConfigSpec.BooleanValue> taming = new LinkedHashMap<>();
    /** Animales de otros mods con la domesticacion desactivada, por id ("otromod:animal"). */
    public final ModConfigSpec.ConfigValue<List<? extends String>> otherTamingDisabled;

    private EcotoneConfig(ModConfigSpec.Builder b) {
        b.comment("Domesticacion por animal. true = se puede domesticar; false = el animal ignora por completo",
                        "cualquier intento (comida, montarlo...). Los ya domesticados no cambian.",
                        "Mientras se rehace la domesticacion, todos vienen desactivados.")
                .translation("ecotone_api.configuration.taming")
                .push("taming");
        for (String animal : VANILLA_TAMEABLES) {
            taming.put(animal, b.translation("ecotone_api.configuration.taming." + animal)
                    .define(animal, false));
        }
        otherTamingDisabled = b
                .comment("Animales de otros mods que no se pueden domesticar, por id. Ejemplo: [\"otromod:tigre\"]")
                .translation("ecotone_api.configuration.taming.other_disabled")
                .defineListAllowEmpty("other_disabled", List.of(), () -> "", o -> o instanceof String s && s.contains(":"));
        b.pop();
    }

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        INSTANCE = new EcotoneConfig(builder);
        SPEC = builder.build();
    }
}
