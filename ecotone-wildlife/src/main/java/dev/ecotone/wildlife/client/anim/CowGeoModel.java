package dev.ecotone.wildlife.client.anim;

import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.base.GeoRenderState;
import dev.ecotone.wildlife.EcotoneWildlifeMod;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.resources.Identifier;

/**
 * Modelo de la vaca: {@code geckolib/models/entity/cow.geo.json} y
 * {@code geckolib/animations/entity/cow.animation.json}. La textura es la compuesta de la variante
 * ({@link CowTextures}), que el renderizador deja en el estado de render.
 */
public final class CowGeoModel extends GeoModel<CowAnimatable> {
    public static final DataTicket<Identifier> TEXTURE = DataTicket.create("ecotone_wildlife_texture", Identifier.class);
    private static final Identifier MODEL = Identifier.fromNamespaceAndPath(EcotoneWildlifeMod.MOD_ID, "entity/cow");

    @Override
    public Identifier getModelResource(GeoRenderState renderState) {
        return MODEL;
    }

    @Override
    public Identifier getTextureResource(GeoRenderState renderState) {
        return renderState.getOrDefaultGeckolibData(TEXTURE, MissingTextureAtlasSprite.getLocation());
    }

    @Override
    public Identifier getAnimationResource(CowAnimatable animatable) {
        return MODEL;
    }
}
