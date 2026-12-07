package dev.quickening.api;

import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Configuracion de Quickening API. Es de tipo "sincronizada": el servidor manda y la envia a los
 * jugadores que se conectan. Se edita en {@code config/quickening_api-synced.toml}, desde el menu Mods
 * del juego (boton Configurar) o con cualquier pantalla que lea configuraciones de NeoForge.
 */
public final class QuickeningConfig {
    public static final ModConfigSpec SPEC;
    public static final QuickeningConfig INSTANCE;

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
    /** Rutas de Quickening (en cualquier angulo, con giros por especie) en vez de las de Minecraft. */
    public final ModConfigSpec.BooleanValue quickeningPaths;
    /** Una trampilla abierta en el suelo es un hueco, no suelo firme. */
    public final ModConfigSpec.BooleanValue openTrapdoorsAreHoles;

    private QuickeningConfig(ModConfigSpec.Builder b) {
        b.comment("Domesticacion por animal. true = se puede domesticar; false = el animal ignora por completo",
                        "cualquier intento (comida, montarlo...). Los ya domesticados no cambian.",
                        "Mientras se rehace la domesticacion, todos vienen desactivados.")
                .translation("quickening_api.configuration.taming")
                .push("taming");
        for (String animal : VANILLA_TAMEABLES) {
            taming.put(animal, b.translation("quickening_api.configuration.taming." + animal)
                    .define(animal, false));
        }
        otherTamingDisabled = b
                .comment("Animales de otros mods que no se pueden domesticar, por id. Ejemplo: [\"otromod:tigre\"]")
                .translation("quickening_api.configuration.taming.other_disabled")
                .defineListAllowEmpty("other_disabled", List.of(), () -> "", o -> o instanceof String s && s.contains(":"));
        b.pop();

        b.comment("Rutas y movimiento de los animales que controla Quickening.")
                .translation("quickening_api.configuration.paths")
                .push("paths");
        quickeningPaths = b
                .comment("true = rutas de Quickening: en cualquier angulo, con giros, aceleracion y andar de lado segun la especie.",
                        "false = rutas y movimiento de Minecraft.")
                .translation("quickening_api.configuration.paths.quickening_paths")
                .define("quickening_paths", true);
        openTrapdoorsAreHoles = b
                .comment("true = una trampilla abierta en el suelo es un hueco y los animales la rodean.",
                        "false = como en Minecraft: la pisan como si fuera suelo y se caen (granjas de siempre).")
                .translation("quickening_api.configuration.paths.open_trapdoors_are_holes")
                .define("open_trapdoors_are_holes", true);
        b.pop();
    }

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        INSTANCE = new QuickeningConfig(builder);
        SPEC = builder.build();
    }
}
