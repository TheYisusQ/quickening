package dev.quickening.wildlife.client.anim;

import com.mojang.blaze3d.platform.NativeImage;
import dev.quickening.wildlife.QuickeningWildlifeMod;
import dev.quickening.wildlife.anim.AnimalTextureEdit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Texturas de los animales animados, compuestas en tiempo de ejecucion: se lee la textura de
 * Minecraft (o la de un paquete de recursos), se le aplican los cambios de {@link AnimalTextureEdit}
 * y se registra como textura dinamica. Asi el mod no lleva pixeles de Mojang.
 *
 * <p>Cada textura se compone la primera vez que hace falta y se rehace al recargar los recursos.
 */
public final class CreatureTextures implements ResourceManagerReloadListener {
    public static final CreatureTextures INSTANCE = new CreatureTextures();

    private record Key(Identifier source, Identifier overlay, AnimalTextureEdit.Kind kind) {}

    private final Map<Key, Identifier> composed = new HashMap<>();

    private CreatureTextures() {}

    /** La textura editada para la original {@code source}, con los cambios de {@code kind}. Solo en el hilo de render. */
    public Identifier get(Identifier source, AnimalTextureEdit.Kind kind) {
        return get(source, null, kind);
    }

    /**
     * Como {@link #get(Identifier, AnimalTextureEdit.Kind)}, con {@code overlay} (las marcas del
     * caballo, del mismo tamano) pintada encima antes de los cambios. null: sin nada encima.
     */
    public Identifier get(Identifier source, Identifier overlay, AnimalTextureEdit.Kind kind) {
        Key key = new Key(source, overlay, kind);
        Identifier id = composed.get(key);
        if (id == null) {
            id = compose(source, overlay, kind);
            composed.put(key, id);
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

    private static Identifier compose(Identifier source, Identifier overlay, AnimalTextureEdit.Kind kind) {
        Minecraft mc = Minecraft.getInstance();
        try (InputStream in = mc.getResourceManager().open(source); NativeImage original = NativeImage.read(in)) {
            if (overlay != null) {
                try (InputStream oin = mc.getResourceManager().open(overlay); NativeImage over = NativeImage.read(oin)) {
                    for (int y = 0; y < original.getHeight(); y++) {
                        for (int x = 0; x < original.getWidth(); x++) {
                            // Encima, mezclando por su alfa (el tamano de la de abajo manda)
                            int o = over.getPixel(Math.min(over.getWidth() - 1, x * over.getWidth() / original.getWidth()),
                                    Math.min(over.getHeight() - 1, y * over.getHeight() / original.getHeight()));
                            int a = (o >>> 24) & 0xFF;
                            if (a == 0) continue;
                            int b = original.getPixel(x, y);
                            original.setPixel(x, y, a == 255 ? o : mix(b, o, a));
                        }
                    }
                }
            }
            int[] size = AnimalTextureEdit.outputSize(kind, original.getWidth(), original.getHeight());
            NativeImage out = new NativeImage(size[0], size[1], true);
            for (int y = 0; y < original.getHeight(); y++) {
                for (int x = 0; x < original.getWidth(); x++) out.setPixel(x, y, original.getPixel(x, y));
            }
            AnimalTextureEdit.apply(kind, pixels(original), pixels(out));
            String path = "dynamic/" + kind.name().toLowerCase(Locale.ROOT) + "/" + source.getNamespace() + "/" + source.getPath();
            if (overlay != null) path += "/" + overlay.getNamespace() + "/" + overlay.getPath();
            Identifier id = Identifier.fromNamespaceAndPath(QuickeningWildlifeMod.MOD_ID, path);
            mc.getTextureManager().register(id, new DynamicTexture(id::toString, out));
            return id;
        } catch (Exception e) {
            QuickeningWildlifeMod.LOGGER.error("No se pudo componer la textura {} a partir de {}", kind, source, e);
            return MissingTextureAtlasSprite.getLocation();
        }
    }

    /** b con o encima (alfa a de 0 a 255); el alfa del resultado es el mayor. */
    private static int mix(int b, int o, int a) {
        int out = Math.max(a, (b >>> 24) & 0xFF) << 24;
        for (int sh = 0; sh < 24; sh += 8) {
            int cb = (b >> sh) & 0xFF, co = (o >> sh) & 0xFF;
            out |= ((cb * (255 - a) + co * a) / 255) << sh;
        }
        return out;
    }

    private static AnimalTextureEdit.Pixels pixels(NativeImage image) {
        return new AnimalTextureEdit.Pixels() {
            public int width() { return image.getWidth(); }
            public int height() { return image.getHeight(); }
            public int get(int x, int y) { return image.getPixel(x, y); }
            public void set(int x, int y, int argb) { image.setPixel(x, y, argb); }
        };
    }
}
