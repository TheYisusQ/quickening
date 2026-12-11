package dev.quickening.wildlife;

import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Configuracion de Quickening: Wildlife. Es de tipo "sincronizada": el servidor manda y la envia a
 * los jugadores. Se edita en {@code config/quickening_wildlife-synced.toml} o desde el menu Mods.
 */
public final class WildlifeConfig {
    public static final ModConfigSpec SPEC;
    public static final WildlifeConfig INSTANCE;

    /** Montables de Minecraft que no se pueden montar mientras llega el sistema de monta universal. */
    public static final List<String> DEFAULT_NO_RIDING = List.of(
            "minecraft:horse", "minecraft:donkey", "minecraft:mule", "minecraft:skeleton_horse", "minecraft:zombie_horse",
            "minecraft:llama", "minecraft:trader_llama", "minecraft:camel", "minecraft:camel_husk",
            "minecraft:pig", "minecraft:strider", "minecraft:nautilus", "minecraft:zombie_nautilus");

    /** Si los jugadores no pueden montar los animales de {@link #noRidingList}. */
    public final ModConfigSpec.BooleanValue noRiding;
    /** Animales que no se pueden montar, por id. */
    public final ModConfigSpec.ConfigValue<List<? extends String>> noRidingList;

    private WildlifeConfig(ModConfigSpec.Builder b) {
        b.comment("Montar animales. Mientras llega el sistema de monta universal, los montables vienen desactivados:",
                        "el jugador no se sube (ni con clic derecho, ni con silla, ni a uno ya domesticado).",
                        "Las demas interacciones (comida, cofres, alfombras, sillas, correa) siguen igual.")
                .translation("quickening_wildlife.configuration.riding")
                .push("riding");
        noRiding = b.comment("true = los animales de la lista no se pueden montar; false = como en Minecraft.")
                .translation("quickening_wildlife.configuration.riding.no_riding")
                .define("no_riding", true);
        noRidingList = b.comment("Animales que no se pueden montar, por id (tambien de otros mods).")
                .translation("quickening_wildlife.configuration.riding.no_riding_list")
                .defineListAllowEmpty("no_riding_list", DEFAULT_NO_RIDING, () -> "", o -> o instanceof String s && s.contains(":"));
        b.pop();
    }

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        INSTANCE = new WildlifeConfig(builder);
        SPEC = builder.build();
    }
}
