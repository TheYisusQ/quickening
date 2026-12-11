package dev.quickening.wildlife.client.anim;

import com.geckolib.cache.model.BakedGeoModel;
import com.geckolib.renderer.base.BoneSnapshots;
import dev.quickening.wildlife.anim.AnimalTextureEdit;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.DonkeyRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.DonkeyRenderState;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.animal.equine.AbstractChestedHorse;

/**
 * Burro y mula animados (modelos {@code donkey}/{@code mule} y sus crias). Ver
 * {@link EquineGeoRenderer}. Los cofres son cubos del modelo, como en Minecraft: se ven si lleva.
 */
public final class ChestedHorseGeoRenderer<E extends AbstractChestedHorse> extends EquineGeoRenderer<E, DonkeyRenderState> {
    private final boolean mule;

    private ChestedHorseGeoRenderer(EntityRendererProvider.Context context, boolean mule, boolean baby) {
        super(context, mule ? "mule" : "donkey", baby, baby ? null : vanilla(context, mule),
                mule ? EquipmentClientInfo.LayerType.MULE_SADDLE : EquipmentClientInfo.LayerType.DONKEY_SADDLE);
        this.mule = mule;
    }

    public static <E extends AbstractChestedHorse> ChestedHorseGeoRenderer<E> donkey(EntityRendererProvider.Context context) {
        return new ChestedHorseGeoRenderer<>(context, false, false);
    }

    public static <E extends AbstractChestedHorse> ChestedHorseGeoRenderer<E> mule(EntityRendererProvider.Context context) {
        return new ChestedHorseGeoRenderer<>(context, true, false);
    }

    private static <E extends AbstractChestedHorse> DonkeyRenderer<E> vanilla(EntityRendererProvider.Context context, boolean mule) {
        return mule
                ? new DonkeyRenderer<>(context, EquipmentClientInfo.LayerType.MULE_SADDLE, ModelLayers.MULE_SADDLE, DonkeyRenderer.Type.MULE, DonkeyRenderer.Type.MULE_BABY)
                : new DonkeyRenderer<>(context, EquipmentClientInfo.LayerType.DONKEY_SADDLE, ModelLayers.DONKEY_SADDLE, DonkeyRenderer.Type.DONKEY, DonkeyRenderer.Type.DONKEY_BABY);
    }

    @Override
    protected CreatureGeoRenderer<E, DonkeyRenderState> createBaby(EntityRendererProvider.Context context) {
        return new ChestedHorseGeoRenderer<>(context, mule, true);
    }

    @Override
    protected DonkeyRenderState newState() {
        return new DonkeyRenderState();
    }

    @Override
    protected void extractSpecies(E horse, DonkeyRenderState state, float partialTick) {
        super.extractSpecies(horse, state, partialTick);
        state.hasChest = horse.hasChest();
    }

    @Override
    protected Identifier texture(DonkeyRenderState state) {
        String name = (mule ? "mule" : "donkey") + (isBaby ? "_baby" : "");
        return CreatureTextures.INSTANCE.get(Identifier.withDefaultNamespace("textures/entity/horse/" + name + ".png"),
                isBaby ? AnimalTextureEdit.Kind.DONKEY_BABY : AnimalTextureEdit.Kind.HORSE);
    }

    @Override
    protected void speciesBones(DonkeyRenderState state, BakedGeoModel model, BoneSnapshots snapshots, CreatureAnimState st) {
        hide(model, snapshots, !state.hasChest, "right_chest", "left_chest");
    }
}
