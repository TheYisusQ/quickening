package dev.quickening.wildlife.client.anim;

import dev.quickening.wildlife.anim.AnimalTextureEdit;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.PigRenderer;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.client.renderer.entity.state.PigRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.resources.model.EquipmentAssetManager;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.animal.pig.PigVariant;
import net.minecraft.world.item.equipment.Equippable;

import java.util.ArrayList;
import java.util.List;

/**
 * Cerdo animado (modelos {@code pig}, {@code pig_cold} para la variante fria, con el pelo, y
 * {@code pig_baby}). Ver {@link CreatureGeoRenderer}.
 *
 * <p>La montura va en los huesos {@code saddle_*} (el modelo inflado 0.5, como en Minecraft) con las
 * texturas del equipo que lleve en la ranura de montura; las crias no la dibujan.
 */
public final class PigGeoRenderer extends CreatureGeoRenderer<Pig, PigRenderState> {
    private final EquipmentAssetManager equipment;

    public PigGeoRenderer(EntityRendererProvider.Context context) {
        this(context, false);
    }

    private PigGeoRenderer(EntityRendererProvider.Context context, boolean baby) {
        super(context, "pig", baby, baby ? null : new PigRenderer(context));
        this.equipment = context.getEquipmentAssets();
        if (!baby) withRenderLayer(new PartLayer<>(this, PartLayer.prefixed("saddle_"), this::saddle));
    }

    @Override
    protected CreatureGeoRenderer<Pig, PigRenderState> createBaby(EntityRendererProvider.Context context) {
        return new PigGeoRenderer(context, true);
    }

    @Override
    protected PigRenderState newState() {
        return new PigRenderState();
    }

    @Override
    protected void extractSpecies(Pig pig, PigRenderState state, float partialTick) {
        state.saddle = pig.getItemBySlot(EquipmentSlot.SADDLE).copy();
        state.variant = pig.getVariant().value();
    }

    @Override
    protected Identifier texture(PigRenderState state) {
        if (state.variant == null) return null;
        Identifier source = isBaby ? state.variant.babyTexture().texturePath() : state.variant.modelAndTexture().asset().texturePath();
        return CreatureTextures.INSTANCE.get(source, isBaby ? AnimalTextureEdit.Kind.PIG_BABY : AnimalTextureEdit.Kind.PIG);
    }

    @Override
    protected Identifier modelFor(PigRenderState state) {
        if (isBaby || state.variant == null) return null;
        return state.variant.modelAndTexture().model() == PigVariant.ModelType.COLD ? CreatureGeoModel.id("pig_cold") : null;
    }

    private List<PartLayer.Pass> saddle(PigRenderState state) {
        if (state.saddle == null || state.saddle.isEmpty()) return List.of();
        Equippable equippable = state.saddle.get(DataComponents.EQUIPPABLE);
        if (equippable == null || equippable.assetId().isEmpty()) return List.of();
        List<EquipmentClientInfo.Layer> layers = equipment.get(equippable.assetId().get()).getLayers(EquipmentClientInfo.LayerType.PIG_SADDLE);
        List<PartLayer.Pass> out = new ArrayList<>(layers.size());
        for (EquipmentClientInfo.Layer layer : layers) {
            int color = EquipmentLayerRenderer.getColorForLayer(layer, 0);
            if (color == 0) continue;
            Identifier tex = layer.getTextureLocation(EquipmentClientInfo.LayerType.PIG_SADDLE);
            out.add(new PartLayer.Pass(RenderTypes.armorCutoutNoCull(tex), color, false));
        }
        return out;
    }
}
