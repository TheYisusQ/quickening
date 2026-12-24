package dev.quickening.wildlife.cattle;

import com.mojang.serialization.Codec;
import dev.quickening.api.genetics.Gene;
import dev.quickening.api.genetics.Sex;
import dev.quickening.api.world.Individuals;
import dev.quickening.wildlife.QuickeningWildlifeMod;
import dev.quickening.wildlife.WildlifeConfig;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

/**
 * Lo que da una vaca. Leche: solo las hembras, y tras ordenarla hay que esperar; las buenas lecheras
 * tardan menos. Carne: segun su tamano. La champinaca sigue como en Minecraft.
 */
public final class Cattle {
    private Cattle() {}

    /** Espera entre ordenos de una vaca media, en ticks (medio dia de juego). */
    static final double MILK_WAIT = 12000;
    /** Filetes de una vaca media respecto a Minecraft. */
    static final double MEAT = 1.5;

    private static final DeferredRegister<AttachmentType<?>> TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, QuickeningWildlifeMod.MOD_ID);
    /** Momento (hora de juego) en que vuelve a tener leche. Lo conoce el cliente: asi no ve un cubo que no existe. */
    private static final Supplier<AttachmentType<Long>> MILK_READY = TYPES.register("milk_ready",
            () -> AttachmentType.builder(() -> 0L).serialize(Codec.LONG.fieldOf("tick")).sync(ByteBufCodecs.VAR_LONG.cast()).build());

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
        // Al final: si otro mod ya ha cancelado el clic, no se ha ordenado.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, Cattle::onInteract);
        NeoForge.EVENT_BUS.addListener(Cattle::onDrops);
    }

    private static boolean isCow(Entity entity) {
        return entity.getType() == EntityTypes.COW;
    }

    /** Si ahora mismo daria leche (sin contar que las crias no dan). Tambien en el cliente. */
    public static boolean hasMilk(LivingEntity cow) {
        if (Individuals.sexOf(cow).orElse(Sex.FEMALE) == Sex.MALE) return false;
        return !cow.hasData(MILK_READY) || cow.level().getGameTime() >= cow.getData(MILK_READY);
    }

    private static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof LivingEntity cow) || !isCow(cow) || cow.isBaby()) return;
        if (!event.getItemStack().is(Items.BUCKET) || WildlifeConfig.INSTANCE.infiniteMilk.get()) return;
        if (hasMilk(cow)) {
            // El ordeno lo hace Minecraft justo despues
            if (!cow.level().isClientSide()) {
                cow.setData(MILK_READY, cow.level().getGameTime() + Math.round(MILK_WAIT / Individuals.factor(cow, Gene.MILK)));
            }
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.CONSUME);
        // Por si el cliente creia que si tenia
        if (event.getEntity() instanceof ServerPlayer player) player.containerMenu.sendAllDataToRemote();
    }

    private static void onDrops(LivingDropsEvent event) {
        LivingEntity cow = event.getEntity();
        if (!isCow(cow)) return;
        double scale = cow.getAttributeValue(Attributes.SCALE);
        event.getDrops().removeIf(drop -> {
            ItemStack stack = drop.getItem();
            if (!stack.is(Items.BEEF) && !stack.is(Items.COOKED_BEEF)) return false;
            int count = round(stack.getCount() * MEAT * scale * scale * scale, cow.getRandom());
            if (count <= 0) return true;
            drop.setItem(stack.copyWithCount(count));
            return false;
        });
    }

    /** Redondea al azar segun la fraccion: 2,3 da 3 el 30 % de las veces. */
    private static int round(double value, RandomSource random) {
        int whole = (int) value;
        return random.nextDouble() < value - whole ? whole + 1 : whole;
    }
}
