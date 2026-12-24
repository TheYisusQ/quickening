package dev.quickening.wildlife.client.anim;

import com.geckolib.cache.model.BakedGeoModel;
import com.geckolib.cache.model.GeoBone;
import com.geckolib.cache.model.GeoLocator;
import com.geckolib.cache.model.GeoQuad;
import com.geckolib.cache.model.GeoVertex;
import com.geckolib.cache.model.ModelProperties;
import com.geckolib.cache.model.cuboid.CuboidGeoBone;
import com.geckolib.cache.model.cuboid.GeoCube;
import com.mojang.blaze3d.platform.NativeImage;
import dev.quickening.wildlife.QuickeningWildlifeMod;
import dev.quickening.wildlife.cattle.CowShape;
import dev.quickening.wildlife.cattle.TailPhysics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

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
        /** Nombre de su geometria y de su textura. */
        public final Identifier id;
        final BakedGeoModel model;
        final TailPhysics.Rig tail;
        /** Pivotes de {@link TailPhysics#SOLIDS}. */
        final double[][] solids = new double[TailPhysics.SOLIDS.length][];
        /** Ver {@link CreatureGeoRenderer#feet} y {@link CreatureGeoRenderer#hooves}. */
        final float[] feet = new float[8];
        final float[][] hooves = new float[4][];
        private int[] pixels;
        private long used;

        private Look(CowShape.Key key, Identifier id, String[] legs) {
            this.key = key;
            this.id = id;
            CowShape shape = new CowShape(key);
            model = bake(shape, id);
            tail = new TailPhysics.Rig(shape);
            pixels = shape.pixels;
            for (int i = 0; i < solids.length; i++) solids[i] = shape.bones.get(TailPhysics.SOLIDS[i]).pivot;
            for (int i = 0; i < 4; i++) {
                double[] a = shape.bones.get(legs[i]).pivot, b = shape.bones.get(legs[i] + "_lower").pivot;
                feet[i * 2] = (float) a[0];
                feet[i * 2 + 1] = (float) a[2];
                for (CowShape.Cube c : shape.cubes) {
                    if (c.bone.name.equals(legs[i] + "_lower")) {
                        hooves[i] = new float[] {(float) a[0], (float) a[1], (float) a[2], (float) b[0], (float) b[1], (float) b[2],
                                (float) c.from[0], (float) c.to[0], (float) c.from[1], (float) c.from[2], (float) c.to[2]};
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
            upload(look);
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

    private static void upload(Look look) {
        NativeImage image = new NativeImage(CowShape.SIZE, CowShape.SIZE, true);
        for (int y = 0; y < CowShape.SIZE; y++) {
            for (int x = 0; x < CowShape.SIZE; x++) image.setPixel(x, y, look.pixels[y * CowShape.SIZE + x]);
        }
        look.pixels = null;
        Minecraft.getInstance().getTextureManager().register(look.id, new DynamicTexture(look.id::toString, image));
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
            if (READY.remove(look.id) != null) Minecraft.getInstance().getTextureManager().release(look.id);
        }
    }

    // --- Geometria de GeckoLib ------------------------------------------------------------------------

    private static BakedGeoModel bake(CowShape shape, Identifier id) {
        Map<CowShape.Bone, List<CowShape.Bone>> children = new HashMap<>();
        Map<CowShape.Bone, List<GeoCube>> cubes = new HashMap<>();
        List<CowShape.Bone> top = new ArrayList<>();
        for (CowShape.Bone b : shape.bones.values()) {
            if (b.parent == null) top.add(b);
            else children.computeIfAbsent(b.parent, k -> new ArrayList<>()).add(b);
        }
        for (CowShape.Cube c : shape.cubes) cubes.computeIfAbsent(c.bone, k -> new ArrayList<>()).add(cube(c));
        GeoBone[] bones = new GeoBone[top.size()];
        for (int i = 0; i < bones.length; i++) bones[i] = bone(top.get(i), null, children, cubes);
        return new BakedGeoModel(bones, Map.of(), new ModelProperties(id, "geometry.cow", null, null, null, CowShape.SIZE, CowShape.SIZE));
    }

    private static GeoBone bone(CowShape.Bone b, GeoBone parent, Map<CowShape.Bone, List<CowShape.Bone>> children, Map<CowShape.Bone, List<GeoCube>> cubes) {
        List<CowShape.Bone> own = children.getOrDefault(b, List.of());
        GeoBone[] array = new GeoBone[own.size()];
        GeoBone out = new CuboidGeoBone(parent, b.name, array, cubes.getOrDefault(b, List.of()).toArray(GeoCube[]::new), new GeoLocator[0],
                (float) b.pivot[0], (float) b.pivot[1], (float) b.pivot[2],
                (float) Math.toRadians(b.rotation[0]), (float) Math.toRadians(b.rotation[1]), (float) Math.toRadians(b.rotation[2]));
        for (int i = 0; i < array.length; i++) array[i] = bone(own.get(i), out, children, cubes);
        return out;
    }

    /** Esquinas de cada cara en el orden de GeckoLib (x, y, z; 1 = el lado mayor), segun {@link CowShape.Face}. */
    private static final int[][][] CORNERS = {
            {{1, 1, 0}, {1, 1, 1}, {1, 0, 1}, {1, 0, 0}},
            {{0, 1, 0}, {1, 1, 0}, {1, 0, 0}, {0, 0, 0}},
            {{0, 1, 1}, {0, 1, 0}, {0, 0, 0}, {0, 0, 1}},
            {{1, 1, 1}, {0, 1, 1}, {0, 0, 1}, {1, 0, 1}},
            {{0, 1, 1}, {1, 1, 1}, {1, 1, 0}, {0, 1, 0}},
            {{0, 0, 0}, {1, 0, 0}, {1, 0, 1}, {0, 0, 1}}};
    private static final Direction[] SIDES = {Direction.EAST, Direction.NORTH, Direction.WEST, Direction.SOUTH, Direction.UP, Direction.DOWN};

    private static GeoCube cube(CowShape.Cube c) {
        GeoQuad[] quads = new GeoQuad[6];
        double[][] ends = {c.from, c.to};
        for (CowShape.Face f : CowShape.Face.values()) {
            int n = f.ordinal();
            double[] uv = c.uv[n];
            GeoVertex[] vertices = new GeoVertex[4];
            for (int i = 0; i < 4; i++) {
                int[] at = CORNERS[n][i];
                double x = ends[at[0]][0], y = ends[at[1]][1], z = ends[at[2]][2];
                // La esquina de su trozo de textura que cae en este vertice
                for (int corner = 0; corner < 4; corner++) {
                    int s = corner & 1, t = corner >> 1;
                    double[] p = c.point(f, s, t);
                    if (Math.abs(p[0] - x) + Math.abs(p[1] - y) + Math.abs(p[2] - z) > 1e-6) continue;
                    vertices[i] = new GeoVertex((float) (x / 16), (float) (y / 16), (float) (z / 16),
                            (float) ((uv[0] + s * uv[2]) / CowShape.SIZE), (float) ((uv[1] + t * uv[3]) / CowShape.SIZE));
                }
            }
            Vector3f normal = SIDES[n].step();
            quads[n] = new GeoQuad(vertices, normal.x, normal.y, normal.z, SIDES[n]);
        }
        return new GeoCube(quads, Vec3.ZERO, Vec3.ZERO, new Vec3(c.to[0] - c.from[0], c.to[1] - c.from[1], c.to[2] - c.from[2]));
    }
}
