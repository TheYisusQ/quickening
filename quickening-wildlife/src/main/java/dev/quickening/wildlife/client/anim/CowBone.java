package dev.quickening.wildlife.client.anim;

import com.geckolib.cache.model.GeoBone;
import com.geckolib.cache.model.GeoLocator;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.quickening.wildlife.cattle.CowMesh;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Hueso de una vaca. Dibuja las caras de {@link CowMesh} de una vez: coloca cada punto una sola vez y no
 * crea ningun objeto por fotograma, que con los cubos de GeckoLib es casi todo lo que cuesta un animal.
 */
final class CowBone extends GeoBone {
    private final float[] points, uvs, normals;
    private final int[] corners;
    private final CowPages.Place place;
    /** Los puntos ya colocados (solo en el hilo de render). */
    private final float[] placed;

    CowBone(GeoBone parent, CowMesh.Part part, GeoBone[] children, CowPages.Place place) {
        super(parent, part.name, children, new GeoLocator[0], (float) part.pivot[0], (float) part.pivot[1], (float) part.pivot[2],
                (float) Math.toRadians(part.rotation[0]), (float) Math.toRadians(part.rotation[1]), (float) Math.toRadians(part.rotation[2]));
        points = part.points;
        uvs = part.uvs;
        normals = part.normals;
        corners = part.corners;
        this.place = place;
        placed = new float[points.length];
    }

    @Override
    public <R extends GeoRenderState> void render(RenderPassInfo<R> info, PoseStack poseStack, VertexConsumer out, int light, int overlay, int color) {
        // Un parpado abierto del todo no tiene alto
        if (frameSnapshot != null && (frameSnapshot.isHidden() || Math.abs(frameSnapshot.getScaleY()) < 0.005f)) return;
        Matrix4f m = poseStack.last().pose();
        Matrix3f n = poseStack.last().normal();
        float m00 = m.m00(), m01 = m.m01(), m02 = m.m02(), m10 = m.m10(), m11 = m.m11(), m12 = m.m12();
        float m20 = m.m20(), m21 = m.m21(), m22 = m.m22(), m30 = m.m30(), m31 = m.m31(), m32 = m.m32();
        float[] p = points, to = placed;
        for (int i = 0; i < p.length; i += 3) {
            float x = p[i], y = p[i + 1], z = p[i + 2];
            to[i] = m00 * x + m10 * y + m20 * z + m30;
            to[i + 1] = m01 * x + m11 * y + m21 * z + m31;
            to[i + 2] = m02 * x + m12 * y + m22 * z + m32;
        }
        float n00 = n.m00(), n01 = n.m01(), n02 = n.m02(), n10 = n.m10(), n11 = n.m11(), n12 = n.m12(), n20 = n.m20(), n21 = n.m21(), n22 = n.m22();
        float u0 = place.u, v0 = place.v, size = CowPages.SHARE;
        for (int q = 0; q < corners.length / 4; q++) {
            float x = normals[q * 3], y = normals[q * 3 + 1], z = normals[q * 3 + 2];
            float nx = n00 * x + n10 * y + n20 * z, ny = n01 * x + n11 * y + n21 * z, nz = n02 * x + n12 * y + n22 * z;
            float unit = 1f / (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            nx *= unit;
            ny *= unit;
            nz *= unit;
            for (int i = q * 4; i < q * 4 + 4; i++) {
                int at = corners[i] * 3;
                out.addVertex(to[at], to[at + 1], to[at + 2], color, u0 + uvs[i * 2] * size, v0 + uvs[i * 2 + 1] * size, overlay, light, nx, ny, nz);
            }
        }
    }
}
