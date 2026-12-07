package dev.quickening.api.world.taming;

import dev.quickening.api.QuickeningConfig;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.AnimalTameEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Reglas de domesticacion por tipo de animal.
 *
 * <p>Un animal con la domesticacion desactivada no reacciona a nada de lo que un jugador haga con
 * el mientras no este domesticado: ni comida, ni montarlo, ni ningun otro clic. No hay intento ni
 * particulas, simplemente no pasa nada. Solo se permiten la correa y la etiqueta de nombre, que no
 * tienen que ver con domesticar. Si aun asi el juego intentara domesticarlo por otra via, se
 * cancela.
 *
 * <p>De donde sale la regla, de mas fuerte a mas debil:
 * <ol>
 *   <li>Lo que un mod fije en codigo con {@link #setTamingAllowed}.</li>
 *   <li>La configuracion ({@link QuickeningConfig}): un interruptor por cada animal domesticable de
 *       Minecraft y una lista para los de otros mods. Se cambia en el archivo de config, en el menu
 *       Mods del juego o en cualquier pantalla de configuracion de NeoForge.</li>
 *   <li>Si no aparece en ninguna, se permite, como en Minecraft.</li>
 * </ol>
 *
 * <p>Esta clase es la base del futuro sistema de domesticacion: ese sistema decidira por animal con
 * {@link #setTamingAllowed} y anadira sus propias formas de domesticar.
 *
 * <p>Los animales que ya estaban domesticados antes no cambian: se puede seguir interactuando con
 * ellos (sentarlos, montarlos...).
 */
public final class TamingRules {
    private TamingRules() {}

    private static final Map<EntityType<?>, Boolean> OVERRIDES = new ConcurrentHashMap<>();

    /** Permite o prohibe domesticar un tipo de animal, por encima de la etiqueta. */
    public static void setTamingAllowed(EntityType<?> type, boolean allowed) {
        OVERRIDES.put(type, allowed);
    }

    /** Quita lo fijado en codigo: vuelve a mandar la etiqueta. */
    public static void clearOverride(EntityType<?> type) {
        OVERRIDES.remove(type);
    }

    /** Lo fijado en codigo para un tipo, si hay algo. */
    public static Optional<Boolean> override(EntityType<?> type) {
        return Optional.ofNullable(OVERRIDES.get(type));
    }

    /** Si este tipo de animal se puede domesticar. */
    public static boolean isTamingAllowed(EntityType<?> type) {
        Boolean forced = OVERRIDES.get(type);
        if (forced != null) return forced;
        Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        if (!QuickeningConfig.SPEC.isLoaded()) return true;
        if ("minecraft".equals(id.getNamespace())) {
            ModConfigSpec.BooleanValue value = QuickeningConfig.INSTANCE.taming.get(id.getPath());
            if (value != null) return value.get();
        }
        return !QuickeningConfig.INSTANCE.otherTamingDisabled.get().contains(id.toString());
    }

    /** Si el animal ya tiene dueno (domesticado antes de desactivar la domesticacion). */
    public static boolean isAlreadyTamed(Entity entity) {
        if (entity instanceof TamableAnimal tamable) return tamable.isTame();
        if (entity instanceof AbstractHorse horse) return horse.isTamed();
        return false;
    }

    public static void init() {
        NeoForge.EVENT_BUS.addListener(TamingRules::onInteract);
        NeoForge.EVENT_BUS.addListener(TamingRules::onTame);
    }

    /** Bloquea cualquier interaccion con un animal sin domesticar que no se puede domesticar. */
    private static void onInteract(PlayerInteractEvent.EntityInteract event) {
        Entity target = event.getTarget();
        if (isTamingAllowed(target.getType()) || isAlreadyTamed(target)) return;
        ItemStack held = event.getItemStack();
        if (held.is(Items.LEAD) || held.is(Items.NAME_TAG)) return;
        // Se cancela en cliente y servidor: no hay animacion, ni consumo, ni intento.
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.PASS);
    }

    /** Red de seguridad: cualquier otra via de domesticacion queda cancelada. */
    private static void onTame(AnimalTameEvent event) {
        if (!isTamingAllowed(event.getAnimal().getType())) event.setCanceled(true);
    }
}
