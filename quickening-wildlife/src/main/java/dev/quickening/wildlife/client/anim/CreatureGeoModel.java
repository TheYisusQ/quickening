package dev.quickening.wildlife.client.anim;

import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.base.GeoRenderState;
import dev.quickening.wildlife.QuickeningWildlifeMod;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.resources.Identifier;

/**
 * Modelo de un animal animado: {@code geckolib/models/entity/<nombre>.geo.json} y
 * {@code geckolib/animations/entity/<nombre>.animation.json} ({@code cow} la vaca adulta,
 * {@code cow_baby} la cria...). Una variante puede tener otra geometria con los mismos huesos (el
 * cerdo frio, {@code pig_cold}): el renderizador la deja en el estado de render ({@link #MODEL}),
 * igual que la textura compuesta de la variante ({@link CreatureTextures}).
 */
public final class CreatureGeoModel extends GeoModel<CreatureAnimatable> {
    public static final DataTicket<Identifier> TEXTURE = DataTicket.create("quickening_wildlife_texture", Identifier.class);
    public static final DataTicket<Identifier> MODEL = DataTicket.create("quickening_wildlife_model", Identifier.class);
    private final Identifier model;

    public CreatureGeoModel(String name) {
        this.model = id(name);
    }

    public static Identifier id(String name) {
        return Identifier.fromNamespaceAndPath(QuickeningWildlifeMod.MOD_ID, "entity/" + name);
    }

    @Override
    public Identifier getModelResource(GeoRenderState renderState) {
        return renderState == null ? model : renderState.getOrDefaultGeckolibData(MODEL, model);
    }

    @Override
    public Identifier getTextureResource(GeoRenderState renderState) {
        return renderState.getOrDefaultGeckolibData(TEXTURE, MissingTextureAtlasSprite.getLocation());
    }

    @Override
    public Identifier getAnimationResource(CreatureAnimatable animatable) {
        return model;
    }
}
