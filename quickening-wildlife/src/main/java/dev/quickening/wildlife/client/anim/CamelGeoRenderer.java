package dev.quickening.wildlife.client.anim;

import dev.quickening.wildlife.anim.AnimalTextureEdit;
import net.minecraft.client.renderer.entity.CamelRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.client.renderer.entity.state.CamelRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.resources.model.EquipmentAssetManager;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.equipment.Equippable;

import java.util.ArrayList;
import java.util.List;

/**
 * Camello animado (modelos {@code camel} y {@code camel_baby}). Ver {@link CreatureGeoRenderer}.
 *
 * <p>Sentarse es lo de Minecraft (la pose, el tiempo y la caja de choque no cambian): aqui solo se
 * dibuja con el tumbarse del sistema comun, que dobla las patas y baja el cuerpo, y levantarse con su
 * clip de levantarse. La embestida corre con el clip de galope, mas rapido. La silla, las bridas y
 * las riendas van en los huesos {@code saddle_*} con la textura de su equipo.
 */
public final class CamelGeoRenderer extends CreatureGeoRenderer<Camel, CamelRenderState> {
    private final EquipmentAssetManager equipment;

    public CamelGeoRenderer(EntityRendererProvider.Context context) {
        this(context, false);
    }

    private CamelGeoRenderer(EntityRendererProvider.Context context, boolean baby) {
        super(context, "camel", baby, baby ? null : new CamelRenderer(context));
        this.equipment = context.getEquipmentAssets();
        if (!baby) withRenderLayer(new PartLayer<>(this, PartLayer.prefixed("saddle_"), this::saddle));
    }

    @Override
    protected CreatureGeoRenderer<Camel, CamelRenderState> createBaby(EntityRendererProvider.Context context) {
        return new CamelGeoRenderer(context, true);
    }

    @Override
    protected CamelRenderState newState() {
        return new CamelRenderState();
    }

    @Override
    protected void extractSpecies(Camel camel, CamelRenderState state, float partialTick) {
        state.saddle = camel.getItemBySlot(EquipmentSlot.SADDLE).copy();
    }

    @Override
    protected void beforeUpdate(Camel camel, CreatureAnimState st) {
        st.forceLie = camel.isCamelVisuallySitting();
        if (camel.isDashing() && !st.forceLie) {
            st.forceRole = "gallop";
            st.forceRate = 1.5f;
        }
    }

    @Override
    protected Identifier texture(CamelRenderState state) {
        return CreatureTextures.INSTANCE.get(
                Identifier.withDefaultNamespace(isBaby ? "textures/entity/camel/camel_baby.png" : "textures/entity/camel/camel.png"),
                isBaby ? AnimalTextureEdit.Kind.CAMEL_BABY : AnimalTextureEdit.Kind.CAMEL);
    }

    private List<PartLayer.Pass> saddle(CamelRenderState state) {
        ItemStack item = state.saddle;
        Equippable equippable = item.get(DataComponents.EQUIPPABLE);
        if (equippable == null || equippable.assetId().isEmpty()) return List.of();
        EquipmentClientInfo.LayerType type = EquipmentClientInfo.LayerType.CAMEL_SADDLE;
        List<EquipmentClientInfo.Layer> layers = equipment.get(equippable.assetId().get()).getLayers(type);
        List<PartLayer.Pass> out = new ArrayList<>(layers.size());
        int dye = DyedItemColor.getOrDefault(item, 0);
        for (EquipmentClientInfo.Layer layer : layers) {
            int color = EquipmentLayerRenderer.getColorForLayer(layer, dye);
            if (color == 0) continue;
            out.add(new PartLayer.Pass(RenderTypes.armorCutoutNoCull(layer.getTextureLocation(type)), color, false));
        }
        return out;
    }
}
