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

    /** Si cada individuo tiene sus propias caracteristicas (velocidad, vida...) y las hereda. */
    public final ModConfigSpec.BooleanValue individualDifferences;
    /** Cuanto se notan: 0 = todos iguales, 1 = lo que dice cada especie, 2 = el doble. */
    public final ModConfigSpec.DoubleValue differenceIntensity;
    /** Si criando se puede pasar de lo que se da en la naturaleza. */
    public final ModConfigSpec.BooleanValue breedBeyondWild;

    /** Si las razas cambian a los animales. */
    public final ModConfigSpec.BooleanValue breeds;
    /** Si machos y hembras son distintos. */
    public final ModConfigSpec.BooleanValue sexes;
    /** Si hacen falta un macho y una hembra para criar. */
    public final ModConfigSpec.BooleanValue oppositeSexToBreed;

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

        b.comment("Diferencias entre individuos de una misma especie (en las especies que las declaran).")
                .translation("quickening_api.configuration.individuals")
                .push("individuals");
        individualDifferences = b
                .comment("true = cada animal tiene sus propias caracteristicas y sus crias las heredan.",
                        "false = todos los de una especie son iguales. Lo que ya tenia cada uno se conserva.")
                .translation("quickening_api.configuration.individuals.enabled")
                .define("enabled", true);
        differenceIntensity = b
                .comment("Cuanto se notan las diferencias: 0 = nada, 1 = lo que dice cada especie, 2 = el doble.")
                .translation("quickening_api.configuration.individuals.intensity")
                .defineInRange("intensity", 1.0, 0.0, 2.0);
        breedBeyondWild = b
                .comment("true = criando a los mejores se puede pasar de lo que se da en la naturaleza, hasta un limite.",
                        "false = las crias nunca salen de lo natural.")
                .translation("quickening_api.configuration.individuals.breed_beyond_wild")
                .define("breed_beyond_wild", true);
        breeds = b
                .comment("true = en las especies con razas, cada raza tiene sus caracteristicas.",
                        "false = no se notan. Cada animal conserva la suya por si se vuelven a activar.")
                .translation("quickening_api.configuration.individuals.breeds")
                .define("breeds", true);
        sexes = b
                .comment("true = en las especies que los distinguen, machos y hembras son distintos.",
                        "false = no se nota. Cada animal conserva el suyo por si se vuelve a activar.")
                .translation("quickening_api.configuration.individuals.sexes")
                .define("sexes", true);
        oppositeSexToBreed = b
                .comment("true = para criar hacen falta un macho y una hembra (en las especies que los distinguen).",
                        "false = crian dos cualesquiera, como en Minecraft.")
                .translation("quickening_api.configuration.individuals.opposite_sex_to_breed")
                .define("opposite_sex_to_breed", true);
        b.pop();
    }

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        INSTANCE = new QuickeningConfig(builder);
        SPEC = builder.build();
    }
}
