package dev.quickening.wildlife.client.anim;

import com.geckolib.cache.model.BakedGeoModel;
import com.geckolib.renderer.base.BoneSnapshots;
import dev.quickening.wildlife.anim.AnimalTextureEdit;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LlamaRenderer;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.client.renderer.entity.state.LlamaRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.resources.model.EquipmentAssetManager;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.animal.equine.Llama;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.equipment.Equippable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Llama y llama ambulante animadas (modelos {@code llama} y {@code llama_baby}). Ver
 * {@link CreatureGeoRenderer}.
 *
 * <p>Como en Minecraft: la alfombra (solo adultas) o los adornos de la llama ambulante van en los
 * huesos {@code decor_*}, el modelo entero inflado, con la textura de su equipo; los cofres son cubos
 * del modelo que se ven si lleva.
 */
public final class LlamaGeoRenderer<E extends Llama> extends CreatureGeoRenderer<E, LlamaRenderState> {
    private final EquipmentAssetManager equipment;

    public LlamaGeoRenderer(EntityRendererProvider.Context context) {
        this(context, false);
    }

    private LlamaGeoRenderer(EntityRendererProvider.Context context, boolean baby) {
        super(context, "llama", baby, baby ? null : new LlamaRenderer(context, ModelLayers.LLAMA, ModelLayers.LLAMA_BABY));
        this.equipment = context.getEquipmentAssets();
        withRenderLayer(new PartLayer<>(this, PartLayer.prefixed("decor_"), this::decor));
    }

    @Override
    protected CreatureGeoRenderer<E, LlamaRenderState> createBaby(EntityRendererProvider.Context context) {
        return new LlamaGeoRenderer<>(context, true);
    }

    @Override
    protected LlamaRenderState newState() {
        return new LlamaRenderState();
    }

    @Override
    protected void extractSpecies(E llama, LlamaRenderState state, float partialTick) {
        state.variant = llama.getVariant();
        state.hasChest = !llama.isBaby() && llama.hasChest();
        state.bodyItem = llama.getBodyArmorItem().copy();
        state.isTraderLlama = llama.isTraderLlama();
    }

    @Override
    protected Identifier texture(LlamaRenderState state) {
        String name = "llama_" + state.variant.name().toLowerCase(Locale.ROOT) + (isBaby ? "_baby" : "");
        return CreatureTextures.INSTANCE.get(Identifier.withDefaultNamespace("textures/entity/llama/" + name + ".png"),
                isBaby ? AnimalTextureEdit.Kind.LLAMA_BABY : AnimalTextureEdit.Kind.LLAMA);
    }

    @Override
    protected void speciesBones(LlamaRenderState state, BakedGeoModel model, BoneSnapshots snapshots, CreatureAnimState st) {
        EquineGeoRenderer.hide(model, snapshots, !state.hasChest, "right_chest", "left_chest", "decor_right_chest", "decor_left_chest");
    }

    private List<PartLayer.Pass> decor(LlamaRenderState state) {
        ItemStack item = state.bodyItem;
        Equippable equippable = item.get(DataComponents.EQUIPPABLE);
        if (equippable != null && equippable.assetId().isPresent() && !isBaby) return passes(equippable.assetId().get(), item);
        if (state.isTraderLlama) return passes(isBaby ? EquipmentAssets.TRADER_LLAMA_BABY : EquipmentAssets.TRADER_LLAMA, ItemStack.EMPTY);
        return List.of();
    }

    private List<PartLayer.Pass> passes(ResourceKey<EquipmentAsset> asset, ItemStack item) {
        EquipmentClientInfo.LayerType type = EquipmentClientInfo.LayerType.LLAMA_BODY;
        List<EquipmentClientInfo.Layer> layers = equipment.get(asset).getLayers(type);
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
