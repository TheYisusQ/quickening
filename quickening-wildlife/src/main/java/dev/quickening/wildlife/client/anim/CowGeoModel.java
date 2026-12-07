package dev.quickening.wildlife.client.anim;

import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.base.GeoRenderState;
import dev.quickening.wildlife.QuickeningWildlifeMod;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.resources.Identifier;

/**
 * Modelo de la vaca: {@code geckolib/models/entity/<nombre>.geo.json} y
 * {@code geckolib/animations/entity/<nombre>.animation.json} ({@code cow} la adulta, {@code cow_baby} la cria). La textura es la compuesta de la variante
 * ({@link CowTextures}), que el renderizador deja en el estado de render.
 */
public final class CowGeoModel extends GeoModel<CowAnimatable> {
    public static final DataTicket<Identifier> TEXTURE = DataTicket.create("quickening_wildlife_texture", Identifier.class);
    private final Identifier model;

    public CowGeoModel(String name) {
        this.model = Identifier.fromNamespaceAndPath(QuickeningWildlifeMod.MOD_ID, "entity/" + name);
    }

    @Override
    public Identifier getModelResource(GeoRenderState renderState) {
        return model;
    }

    @Override
    public Identifier getTextureResource(GeoRenderState renderState) {
        return renderState.getOrDefaultGeckolibData(TEXTURE, MissingTextureAtlasSprite.getLocation());
    }

    @Override
    public Identifier getAnimationResource(CowAnimatable animatable) {
        return model;
    }
}
