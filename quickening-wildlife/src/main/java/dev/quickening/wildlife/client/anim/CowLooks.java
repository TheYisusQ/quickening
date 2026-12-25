package dev.quickening.wildlife.client.anim;

import com.geckolib.cache.model.BakedGeoModel;
import com.geckolib.cache.model.GeoBone;
import com.geckolib.cache.model.ModelProperties;
import dev.quickening.wildlife.QuickeningWildlifeMod;
import dev.quickening.wildlife.cattle.CowMesh;
import dev.quickening.wildlife.cattle.CowShape;
import dev.quickening.wildlife.cattle.TailPhysics;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * El aspecto de cada vaca que se ve: su geometria y su textura ({@link CowShape}), hechas en otro hilo
 * la primera vez y guardadas mientras se usen. Todo lo demas, solo en el hilo de render.
 */
public final class CowLooks {
    private CowLooks() {}

    /** Las que se guardan sin mirar si se usan, y cuanto aguanta una sin usar a partir de ahi (ms). */
    private static final int KEEP = 128;
    private static final long UNUSED = 20_000;

    /** Una vaca lista para dibujar. */
    public static final class Look {
        public final CowShape.Key key;
        /** Nombre de su geometria. */
        public final Identifier id;
        /** Donde esta su textura. */
        final CowPages.Place place = new CowPages.Place();
        final BakedGeoModel model;
        final TailPhysics.Rig tail;
        /** Pivotes de {@link TailPhysics#SOLIDS}. */
        final double[][] solids = new double[TailPhysics.SOLIDS.length][];
        /** Ver {@link CreatureGeoRenderer#feet} y {@link CreatureGeoRenderer#hooves}. */
        final float[] feet = new float[8];
        /** Lo que hay que correr el modelo (pixeles) para que las patas de delante queden sobre la posicion del animal. */
        final float shift;
        final float[][] hooves = new float[4][];
        private int[] pixels;
        private long used;

        private Look(CowShape.Key key, Identifier id, String[] legs) {
            this.key = key;
            this.id = id;
            CowShape shape = new CowShape(key);
            model = bake(shape, id, place);
            tail = new TailPhysics.Rig(shape);
            pixels = shape.pixels;
            for (int i = 0; i < solids.length; i++) solids[i] = shape.bones.get(TailPhysics.SOLIDS[i]).pivot;
            shift = (float) -shape.bones.get(legs[0]).pivot[2];
            for (int i = 0; i < 4; i++) {
                double[] a = shape.bones.get(legs[i]).pivot, b = shape.bones.get(legs[i] + "_lower").pivot;
                feet[i * 2] = (float) a[0];
                feet[i * 2 + 1] = (float) a[2] + shift;
                for (CowShape.Cube c : shape.cubes) {
                    if (c.bone.name.equals(legs[i] + "_lower")) {
                        hooves[i] = new float[] {(float) a[0], (float) a[1], (float) a[2] + shift, (float) b[0], (float) b[1], (float) b[2] + shift,
                                (float) c.from[0], (float) c.to[0], (float) c.from[1], (float) c.from[2] + shift, (float) c.to[2] + shift};
                    }
                }
            }
        }
    }

    private static final Map<CowShape.Key, CompletableFuture<Look>> LOOKS = new HashMap<>();
    private static final Map<Identifier, Look> READY = new HashMap<>();
    private static int next;
    private static long lastClean;

    /** El aspecto de esa vaca, o null si aun se esta haciendo. */
    static Look get(CowShape.Key key, String[] legs) {
        long now = System.currentTimeMillis();
        clean(now);
        CompletableFuture<Look> future = LOOKS.get(key);
        if (future == null) {
            Identifier id = Identifier.fromNamespaceAndPath(QuickeningWildlifeMod.MOD_ID, "cow_look/" + next++);
            future = CompletableFuture.supplyAsync(() -> new Look(key, id, legs)).exceptionally(e -> {
                QuickeningWildlifeMod.LOGGER.error("No se pudo hacer el aspecto de la vaca {}", key, e);
                return null;
            });
            LOOKS.put(key, future);
        }
        if (!future.isDone()) return null;
        Look look = future.join();
        if (look == null) return null;
        look.used = now;
        if (look.pixels != null) {
            CowPages.put(look.place, look.pixels);
            look.pixels = null;
            READY.put(look.id, look);
        }
        return look;
    }

    /** Sigue en uso aunque ya se haya pedido otro para ese animal. */
    static void touch(Look look) {
        look.used = System.currentTimeMillis();
    }

    static BakedGeoModel model(Identifier id) {
        Look look = READY.get(id);
        return look == null ? null : look.model;
    }

    private static void clean(long now) {
        if (now - lastClean < 5000) return;
        lastClean = now;
        if (LOOKS.size() <= KEEP) return;
        for (Iterator<CompletableFuture<Look>> it = LOOKS.values().iterator(); it.hasNext(); ) {
            CompletableFuture<Look> future = it.next();
            if (!future.isDone()) continue;
            Look look = future.join();
            if (look == null) continue;
            if (now - look.used < UNUSED) continue;
            // Hecho pero nunca pedido otra vez: se cuenta desde ahora
            if (look.used == 0) {
                look.used = now;
                continue;
            }
            it.remove();
            if (READY.remove(look.id) != null) CowPages.free(look.place);
        }
    }

    // --- Geometria de GeckoLib ------------------------------------------------------------------------

    private static BakedGeoModel bake(CowShape shape, Identifier id, CowPages.Place place) {
        List<CowMesh.Part> parts = new CowMesh(shape).parts;
        List<GeoBone> top = new ArrayList<>();
        for (CowMesh.Part part : parts) if (part.parent == null) top.add(bone(part, null, parts, place));
        return new CowModel(top.toArray(GeoBone[]::new), new ModelProperties(id, "geometry.cow", null, null, null, CowShape.SIZE, CowShape.SIZE));
    }

    private static GeoBone bone(CowMesh.Part part, GeoBone parent, List<CowMesh.Part> parts, CowPages.Place place) {
        List<CowMesh.Part> own = parts.stream().filter(p -> p.parent == part).toList();
        GeoBone[] children = new GeoBone[own.size()];
        GeoBone out = new CowBone(parent, part, children, place);
        for (int i = 0; i < children.length; i++) children[i] = bone(own.get(i), out, parts, place);
        return out;
    }
}
