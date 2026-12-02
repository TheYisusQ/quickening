package dev.ecotone.wildlife;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.event.entity.living.AnimalTameEvent;

/**
 * Domesticacion desactivada (temporal, hasta el rework de la domesticacion).
 *
 * <p>Ningun animal de la etiqueta {@code ecotone_wildlife:taming_disabled} se puede domesticar: el
 * intento falla como si hubiera tenido mala suerte. Por defecto estan todos los domesticables de
 * Minecraft que pasan por el aviso de domesticacion de NeoForge (lobo, gato, ocelote, loro y la
 * familia del caballo). Un datapack puede quitar o anadir animales a la etiqueta.
 */
public final class NoTaming {
    private NoTaming() {}

    public static final TagKey<EntityType<?>> TAMING_DISABLED = TagKey.create(Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(EcotoneWildlifeMod.MOD_ID, "taming_disabled"));

    static void onTame(AnimalTameEvent event) {
        if (event.getAnimal().getType().builtInRegistryHolder().is(TAMING_DISABLED)) {
            event.setCanceled(true);
        }
    }
}
