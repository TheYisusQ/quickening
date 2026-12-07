package dev.quickening.wildlife.client.anim;

import com.mojang.blaze3d.platform.NativeImage;
import dev.quickening.wildlife.QuickeningWildlifeMod;
import dev.quickening.wildlife.anim.CowTextureEdit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Textura de la vaca animada, compuesta en tiempo de ejecucion: se lee la textura de la variante
 * (la de Minecraft o la de un paquete de recursos), se le aplican los cambios de
 * {@link CowTextureEdit} y se registra como textura dinamica. Asi el mod no lleva pixeles de Mojang.
 *
 * <p>Cada textura se compone la primera vez que hace falta y se rehace al recargar los recursos.
 */
public final class CowTextures implements ResourceManagerReloadListener {
    public static final CowTextures INSTANCE = new CowTextures();

    private final Map<Identifier, Identifier> composed = new HashMap<>();

    private CowTextures() {}

    /** La textura editada para la textura original {@code source} (de adulta o de cria). Solo en el hilo de render. */
    public Identifier get(Identifier source, boolean baby) {
        Identifier id = composed.get(source);
        if (id == null) {
            id = compose(source, baby);
            composed.put(source, id);
        }
        return id;
    }

    @Override
    public void onResourceManagerReload(ResourceManager manager) {
        var textures = Minecraft.getInstance().getTextureManager();
        for (Identifier id : composed.values()) {
            if (!id.equals(MissingTextureAtlasSprite.getLocation())) textures.release(id);
        }
        composed.clear();
    }

    private static Identifier compose(Identifier source, boolean baby) {
        Minecraft mc = Minecraft.getInstance();
        try (InputStream in = mc.getResourceManager().open(source); NativeImage original = NativeImage.read(in)) {
            int scale = Math.max(1, original.getWidth() / 64);
            int height = Math.max(original.getHeight(), CowTextureEdit.MIN_HEIGHT * scale);
            NativeImage out = new NativeImage(original.getWidth(), height, true);
            for (int y = 0; y < original.getHeight(); y++) {
                for (int x = 0; x < original.getWidth(); x++) out.setPixel(x, y, original.getPixel(x, y));
            }
            CowTextureEdit.apply(pixels(original), pixels(out), baby);
            Identifier id = Identifier.fromNamespaceAndPath(QuickeningWildlifeMod.MOD_ID,
                    "dynamic/cow/" + source.getNamespace() + "/" + source.getPath());
            mc.getTextureManager().register(id, new DynamicTexture(id::toString, out));
            return id;
        } catch (Exception e) {
            QuickeningWildlifeMod.LOGGER.error("No se pudo componer la textura de vaca a partir de {}", source, e);
            return MissingTextureAtlasSprite.getLocation();
        }
    }

    private static CowTextureEdit.Pixels pixels(NativeImage image) {
        return new CowTextureEdit.Pixels() {
            public int width() { return image.getWidth(); }
            public int height() { return image.getHeight(); }
            public int get(int x, int y) { return image.getPixel(x, y); }
            public void set(int x, int y, int argb) { image.setPixel(x, y, argb); }
        };
    }
}
