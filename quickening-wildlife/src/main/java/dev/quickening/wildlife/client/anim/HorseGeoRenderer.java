package dev.quickening.wildlife.client.anim;

import dev.quickening.wildlife.anim.AnimalTextureEdit;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HorseRenderer;
import net.minecraft.client.renderer.entity.state.HorseRenderState;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.entity.animal.equine.Markings;

import java.util.List;
import java.util.Locale;

/**
 * Caballo animado (modelos {@code horse} y {@code horse_baby}). Ver {@link EquineGeoRenderer}.
 *
 * <p>Pelaje y marcas van en una sola textura compuesta (la de las marcas encima de la del pelaje),
 * una por combinacion. La armadura (huesos {@code armor_*}: el caballo entero inflado 0.1, como en
 * Minecraft) se dibuja con la textura de su equipo y su tinte.
 */
public final class HorseGeoRenderer extends EquineGeoRenderer<Horse, HorseRenderState> {
    public HorseGeoRenderer(EntityRendererProvider.Context context) {
        this(context, false);
    }

    private HorseGeoRenderer(EntityRendererProvider.Context context, boolean baby) {
        super(context, "horse", baby, baby ? null : new HorseRenderer(context), EquipmentClientInfo.LayerType.HORSE_SADDLE);
        if (!baby) withRenderLayer(new PartLayer<>(this, PartLayer.prefixed("armor_"), this::armor));
    }

    @Override
    protected CreatureGeoRenderer<Horse, HorseRenderState> createBaby(EntityRendererProvider.Context context) {
        return new HorseGeoRenderer(context, true);
    }

    @Override
    protected HorseRenderState newState() {
        return new HorseRenderState();
    }

    @Override
    protected void extractSpecies(Horse horse, HorseRenderState state, float partialTick) {
        super.extractSpecies(horse, state, partialTick);
        state.variant = horse.getVariant();
        state.markings = horse.getMarkings();
    }

    @Override
    protected Identifier texture(HorseRenderState state) {
        String coat = switch (state.variant) {
            case DARK_BROWN -> "darkbrown";
            default -> state.variant.name().toLowerCase(Locale.ROOT);
        };
        String baby = isBaby ? "_baby" : "";
        Identifier source = Identifier.withDefaultNamespace("textures/entity/horse/horse_" + coat + baby + ".png");
        Identifier marks = state.markings == Markings.NONE ? null : Identifier.withDefaultNamespace(
                "textures/entity/horse/horse_markings_" + state.markings.name().toLowerCase(Locale.ROOT).replace("_", "") + baby + ".png");
        return CreatureTextures.INSTANCE.get(source, marks, isBaby ? AnimalTextureEdit.Kind.HORSE_BABY : AnimalTextureEdit.Kind.HORSE);
    }

    private List<PartLayer.Pass> armor(HorseRenderState state) {
        return equipmentPasses(state.bodyArmorItem, EquipmentClientInfo.LayerType.HORSE_BODY);
    }
}
