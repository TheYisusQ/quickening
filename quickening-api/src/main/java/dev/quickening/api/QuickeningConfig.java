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

    /**
     * Enemigos de Minecraft (y los golems, el ghast feliz y el allay, que tambien son de Nightfall), cada uno con su interruptor: true = lo controla Quickening (si algun mod,
     * como Quickening: Nightfall, le da una especie); false = se queda con la IA de Minecraft.
     */
    public static final List<String> VANILLA_HOSTILES = List.of(
            "zombie", "husk", "drowned", "skeleton", "stray", "bogged", "parched", "creeper", "spider",
            "cave_spider", "enderman", "witch", "slime", "magma_cube", "phantom", "guardian", "breeze",
            "creaking", "zombified_piglin", "zoglin", "ghast", "blaze", "wither_skeleton", "endermite", "shulker",
            "iron_golem", "snow_golem", "copper_golem", "happy_ghast", "allay");

    /** Interruptor por enemigo: true = lo controla Quickening. */
    public final Map<String, ModConfigSpec.BooleanValue> hostiles = new LinkedHashMap<>();
    /** Criaturas de otros mods que se quedan con su propia IA aunque haya una especie para ellas. */
    public final ModConfigSpec.ConfigValue<List<? extends String>> otherSpeciesDisabled;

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

        b.comment("Enemigos (y los golems, el ghast feliz y el allay) que controla Quickening. true = cerebro de Quickening (si un mod como Quickening: Nightfall",
                        "le da una especie); false = ese enemigo vuelve a la IA de Minecraft. Se puede cambiar con el juego en marcha.")
                .translation("quickening_api.configuration.hostiles")
                .push("hostiles");
        for (String hostile : VANILLA_HOSTILES) {
            hostiles.put(hostile, b.translation("quickening_api.configuration.hostiles." + hostile)
                    .define(hostile, true));
        }
        otherSpeciesDisabled = b
                .comment("Criaturas de otros mods (o de Minecraft que no esten arriba) que se quedan con su IA de siempre, por id.",
                        "Ejemplo: [\"otromod:goblin\"]")
                .translation("quickening_api.configuration.hostiles.other_disabled")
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
