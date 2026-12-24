package dev.quickening.wildlife.client.anim;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.quickening.wildlife.QuickeningWildlifeMod;
import dev.quickening.wildlife.cattle.CowShape;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * Las texturas de las vacas, juntas en paginas de {@link #SIDE} x {@link #SIDE}. Todas las que comparten
 * pagina se dibujan en la misma orden a la grafica; con una textura suelta cada una pedia la suya.
 */
final class CowPages {
    private CowPages() {}

    static final int SIDE = 8;
    /** Parte de la pagina que ocupa cada una. */
    static final float SHARE = 1f / SIDE;

    /** El sitio de una vaca: su pagina y donde empieza (0-1). */
    static final class Place {
        float u, v;
        private Page page;
        private int slot;

        /** La textura de su pagina, o null si ya no tiene sitio. */
        Identifier page() {
            return page == null ? null : page.id;
        }
    }

    private static final class Page {
        final Identifier id;
        final DynamicTexture texture;
        final boolean[] taken = new boolean[SIDE * SIDE];
        int count;

        Page(int number) {
            id = Identifier.fromNamespaceAndPath(QuickeningWildlifeMod.MOD_ID, "cow_page/" + number);
            texture = new DynamicTexture(id::toString, SIDE * CowShape.SIZE, SIDE * CowShape.SIZE, true);
            Minecraft.getInstance().getTextureManager().register(id, texture);
        }
    }

    private static final List<Page> PAGES = new ArrayList<>();
    private static int next;

    /** Sube la textura a un sitio libre. */
    static void put(Place place, int[] pixels) {
        Page page = null;
        for (Page p : PAGES) if (page == null && p.count < p.taken.length) page = p;
        if (page == null) PAGES.add(page = new Page(next++));
        int slot = 0;
        while (page.taken[slot]) slot++;
        page.taken[slot] = true;
        page.count++;
        place.page = page;
        place.slot = slot;
        place.u = slot % SIDE * SHARE;
        place.v = slot / SIDE * SHARE;
        int size = CowShape.SIZE;
        try (NativeImage image = new NativeImage(size, size, false)) {
            for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) image.setPixel(x, y, pixels[y * size + x]);
            RenderSystem.getDevice().createCommandEncoder().writeToTexture(page.texture.getTexture(), image, 0, 0, slot % SIDE * size, slot / SIDE * size);
        }
    }

    static void free(Place place) {
        Page page = place.page;
        if (page == null) return;
        place.page = null;
        page.taken[place.slot] = false;
        if (--page.count == 0) {
            PAGES.remove(page);
            Minecraft.getInstance().getTextureManager().release(page.id);
        }
    }
}
