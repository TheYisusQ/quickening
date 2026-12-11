package dev.quickening.wildlife.client.anim;

import com.geckolib.animation.state.BoneSnapshot;
import com.geckolib.cache.model.BakedGeoModel;
import com.geckolib.renderer.base.BoneSnapshots;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.client.renderer.entity.state.EquineRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.resources.model.EquipmentAssetManager;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.equipment.Equippable;

import java.util.ArrayList;
import java.util.List;

/**
 * Caballo, burro o mula animados. Ver {@link CreatureGeoRenderer}.
 *
 * <p>Como en Minecraft: la silla (huesos {@code saddle_*}, solo lo que no es el caballo) con la
 * textura de su equipo; al comer baja la cabeza (clip de pastar) y al encabritarse se levanta sobre
 * las patas de atras (todo el modelo gira sobre ellas, {@link CreatureAnimState#rear}, con el clip
 * {@code rear}). Las crias no llevan silla.
 */
public abstract class EquineGeoRenderer<E extends AbstractHorse, S extends EquineRenderState> extends CreatureGeoRenderer<E, S> {
    private final EquipmentAssetManager equipment;
    private final EquipmentClientInfo.LayerType saddleLayer;

    protected EquineGeoRenderer(EntityRendererProvider.Context context, String name, boolean baby,
                                EntityRenderer<? super E, S> vanilla, EquipmentClientInfo.LayerType saddleLayer) {
        super(context, name, baby, vanilla);
        this.equipment = context.getEquipmentAssets();
        this.saddleLayer = saddleLayer;
        if (!baby) withRenderLayer(new PartLayer<>(this, PartLayer.prefixed("saddle_"), this::saddle));
    }

    @Override
    protected void extractSpecies(E horse, S state, float partialTick) {
        state.saddle = horse.getItemBySlot(EquipmentSlot.SADDLE).copy();
        state.bodyArmorItem = horse.getBodyArmorItem().copy();
        state.eatAnimation = horse.getEatAnim(partialTick);
        state.standAnimation = horse.getStandAnim(partialTick);
        state.animateTail = horse.tailCounter > 0;
    }

    @Override
    protected void beforeUpdate(E horse, CreatureAnimState st) {
        float stand = horse.getStandAnim(1f);
        st.rear = stand;
        if (stand > 0.05f) st.forceRole = "rear";
        else if (horse.getEatAnim(1f) > 0.2f) st.forceRole = "graze";
        // Minecraft mueve la cola a ratos (tailCounter): un latigazo
        if (horse.tailCounter == 1) st.swatNow = true;
    }

    /** Pasadas de una capa de equipo (silla o armadura) para {@code item}, con su tinte. */
    protected List<PartLayer.Pass> equipmentPasses(ItemStack item, EquipmentClientInfo.LayerType type) {
        if (item == null || item.isEmpty()) return List.of();
        Equippable equippable = item.get(DataComponents.EQUIPPABLE);
        if (equippable == null || equippable.assetId().isEmpty()) return List.of();
        List<EquipmentClientInfo.Layer> layers = equipment.get(equippable.assetId().get()).getLayers(type);
        List<PartLayer.Pass> out = new ArrayList<>(layers.size());
        int dye = DyedItemColor.getOrDefault(item, 0);
        for (EquipmentClientInfo.Layer layer : layers) {
            int color = EquipmentLayerRenderer.getColorForLayer(layer, dye);
            if (color == 0) continue;
            Identifier tex = layer.getTextureLocation(type);
            out.add(new PartLayer.Pass(RenderTypes.armorCutoutNoCull(tex), color, false));
        }
        return out;
    }

    private List<PartLayer.Pass> saddle(S state) {
        return equipmentPasses(state.saddle, saddleLayer);
    }

    /** Oculta los huesos {@code names} (y sus hijos) si {@code hide}. */
    static void hide(BakedGeoModel model, BoneSnapshots snapshots, boolean hide, String... names) {
        if (!hide) return;
        for (String n : names) {
            BoneSnapshot s = snap(model, snapshots, n);
            if (s != null) s.skipRender(true);
        }
    }
}
