package dev.quickening.wildlife.client.anim;

import dev.quickening.wildlife.anim.AnimalTextureEdit;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.SheepRenderer;
import net.minecraft.client.renderer.entity.state.SheepRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.item.DyeColor;

import java.util.List;
import java.util.Set;

/**
 * Oveja animada (modelos {@code sheep} y {@code sheep_baby}). Ver {@link CreatureGeoRenderer}.
 *
 * <p>Capas como las de Minecraft: la lana (huesos {@code wool_*}, tenida del color de la oveja, o del
 * arcoiris si se llama jeb_; no se dibuja si esta esquilada) y, en las adultas de color, la subcapa
 * (los cubos del cuerpo con la textura de debajo de la lana, tenida).
 */
public final class SheepGeoRenderer extends CreatureGeoRenderer<Sheep, SheepRenderState> {
    private static final Identifier SKIN = Identifier.withDefaultNamespace("textures/entity/sheep/sheep.png");
    private static final Identifier SKIN_BABY = Identifier.withDefaultNamespace("textures/entity/sheep/sheep_baby.png");
    private static final Identifier WOOL = Identifier.withDefaultNamespace("textures/entity/sheep/sheep_wool.png");
    private static final Identifier WOOL_BABY = Identifier.withDefaultNamespace("textures/entity/sheep/sheep_wool_baby.png");
    private static final Identifier UNDERCOAT = Identifier.withDefaultNamespace("textures/entity/sheep/sheep_wool_undercoat.png");
    /** Huesos con cubos del cuerpo (los de la subcapa). */
    private static final Set<String> BODY = Set.of("head", "body", "right_hind_leg", "left_hind_leg", "right_front_leg", "left_front_leg");

    public SheepGeoRenderer(EntityRendererProvider.Context context) {
        this(context, false);
    }

    private SheepGeoRenderer(EntityRendererProvider.Context context, boolean baby) {
        super(context, "sheep", baby, baby ? null : new SheepRenderer(context));
        withRenderLayer(new PartLayer<>(this, BODY::contains, this::undercoat));
        withRenderLayer(new PartLayer<>(this, PartLayer.prefixed("wool_"), this::wool));
    }

    @Override
    protected CreatureGeoRenderer<Sheep, SheepRenderState> createBaby(EntityRendererProvider.Context context) {
        return new SheepGeoRenderer(context, true);
    }

    @Override
    protected SheepRenderState newState() {
        return new SheepRenderState();
    }

    @Override
    protected void extractSpecies(Sheep sheep, SheepRenderState state, float partialTick) {
        state.isSheared = sheep.isSheared();
        state.woolColor = sheep.getColor();
        state.isJebSheep = sheep.getCustomName() != null && "jeb_".equals(net.minecraft.ChatFormatting.stripFormatting(sheep.getCustomName().getString()));
        state.headEatAngleScale = sheep.getHeadEatAngleScale(partialTick);
        state.headEatPositionScale = sheep.getHeadEatPositionScale(partialTick);
    }

    @Override
    protected Identifier texture(SheepRenderState state) {
        return CreatureTextures.INSTANCE.get(isBaby ? SKIN_BABY : SKIN, isBaby ? AnimalTextureEdit.Kind.SHEEP_BABY : AnimalTextureEdit.Kind.SHEEP);
    }

    private List<PartLayer.Pass> wool(SheepRenderState state) {
        if (state.isSheared) return List.of();
        Identifier tex = CreatureTextures.INSTANCE.get(isBaby ? WOOL_BABY : WOOL, isBaby ? AnimalTextureEdit.Kind.SHEEP_WOOL_BABY : AnimalTextureEdit.Kind.SHEEP_WOOL);
        return List.of(new PartLayer.Pass(getRenderType(state, tex), state.getWoolColor(), true));
    }

    private List<PartLayer.Pass> undercoat(SheepRenderState state) {
        if (isBaby || !(state.isJebSheep || state.woolColor != DyeColor.WHITE)) return List.of();
        Identifier tex = CreatureTextures.INSTANCE.get(UNDERCOAT, AnimalTextureEdit.Kind.SHEEP_UNDERCOAT);
        return List.of(new PartLayer.Pass(getRenderType(state, tex), state.getWoolColor(), true));
    }
}
