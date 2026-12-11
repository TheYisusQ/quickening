import java.lang.reflect.*;
import java.util.*;

/**
 * Vuelca la geometria de los modelos de Minecraft 26.3 que usa la tanda de animales (sus LayerDefinition)
 * a JSON, para quickening-wildlife/tools/geo_vanilla.py. No copia nada: lee las clases del juego.
 *
 * Uso (classpath: el jar de Minecraft que prepara ModDevGradle y sus librerias, ver cp.txt de quien lo use):
 *   java -cp <classpath> arte/herramientas/VolcarModelos.java > capas.json
 * El JSON deriva de Mojang: no va al repositorio (solo los geo.json que salen de el, como el resto de modelos).
 */
public class VolcarModelos {
    static Object get(Object o, String f) throws Exception {
        Class<?> c = o.getClass();
        while (c != null) {
            try { Field fl = c.getDeclaredField(f); fl.setAccessible(true); return fl.get(o); } catch (NoSuchFieldException e) { c = c.getSuperclass(); }
        }
        throw new NoSuchFieldException(f);
    }
    static String v3(Object v) throws Exception {
        Class<?> c = Class.forName("org.joml.Vector3fc");
        return "[" + c.getMethod("x").invoke(v) + "," + c.getMethod("y").invoke(v) + "," + c.getMethod("z").invoke(v) + "]";
    }
    static void part(StringBuilder sb, String name, Object p) throws Exception {
        Object pose = get(p, "partPose");
        sb.append("{\"name\":\"").append(name).append("\",\"pose\":[");
        String[] pf = {"x","y","z","xRot","yRot","zRot","xScale","yScale","zScale"};
        for (int i = 0; i < pf.length; i++) sb.append(i > 0 ? "," : "").append(get(pose, pf[i]));
        sb.append("],\"cubes\":[");
        List<?> cubes = (List<?>) get(p, "cubes");
        for (int i = 0; i < cubes.size(); i++) {
            Object c = cubes.get(i);
            Object g = get(c, "grow"), uv = get(c, "texCoord"), ts = get(c, "texScale");
            sb.append(i > 0 ? "," : "").append("{\"o\":").append(v3(get(c, "origin"))).append(",\"d\":").append(v3(get(c, "dimensions")))
              .append(",\"g\":[").append(get(g,"growX")).append(",").append(get(g,"growY")).append(",").append(get(g,"growZ")).append("]")
              .append(",\"m\":").append(get(c, "mirror"))
              .append(",\"uv\":[").append(uv.getClass().getMethod("u").invoke(uv)).append(",").append(uv.getClass().getMethod("v").invoke(uv)).append("]")
              .append(",\"ts\":[").append(ts.getClass().getMethod("u").invoke(ts)).append(",").append(ts.getClass().getMethod("v").invoke(ts)).append("]")
              .append(",\"faces\":\"").append(get(c, "visibleFaces")).append("\"}");
        }
        sb.append("],\"children\":[");
        Map<?, ?> ch = (Map<?, ?>) get(p, "children");
        int i = 0;
        for (var e : ch.entrySet()) { if (i++ > 0) sb.append(","); part(sb, (String) e.getKey(), e.getValue()); }
        sb.append("]}");
    }
    static Object call(String cls, String m, Object... args) throws Exception {
        Class<?> c = Class.forName("net.minecraft.client.model." + cls);
        for (Method mm : c.getDeclaredMethods()) {
            if (mm.getName().equals(m) && mm.getParameterCount() == args.length) { mm.setAccessible(true); return mm.invoke(null, args); }
        }
        throw new NoSuchMethodException(cls + "." + m);
    }
    static Object none() throws Exception { return Class.forName("net.minecraft.client.model.geom.builders.CubeDeformation").getField("NONE").get(null); }
    static Object grow(float f) throws Exception { return Class.forName("net.minecraft.client.model.geom.builders.CubeDeformation").getConstructor(float.class).newInstance(f); }
    static Object create(Object mesh) throws Exception {
        Class<?> ld = Class.forName("net.minecraft.client.model.geom.builders.LayerDefinition");
        Class<?> md = Class.forName("net.minecraft.client.model.geom.builders.MeshDefinition");
        return ld.getMethod("create", md, int.class, int.class).invoke(null, mesh, 64, 64);
    }
    static void out(StringBuilder sb, String id, Object layer) throws Exception {
        Object mesh = get(layer, "mesh"), mat = get(layer, "material");
        if (sb.length() > 1) sb.append(",");
        sb.append("\"").append(id).append("\":{\"tex\":[").append(get(mat, "xTexSize")).append(",").append(get(mat, "yTexSize")).append("],\"root\":");
        part(sb, "root", get(mesh, "root"));
        sb.append("}");
    }
    public static void main(String[] a) throws Exception {
        StringBuilder sb = new StringBuilder("{");
        String an = "animal.";
        out(sb, "cow", call(an + "cow.CowModel", "createBodyLayer"));
        out(sb, "cow_baby", call(an + "cow.BabyCowModel", "createBodyLayer"));
        out(sb, "goat", call(an + "goat.GoatModel", "createBodyLayer"));
        out(sb, "goat_baby", call(an + "goat.BabyGoatModel", "createBodyLayer"));
        out(sb, "horse", create(call(an + "equine.AbstractEquineModel", "createBodyMesh", none())));
        out(sb, "horse_baby", create(call(an + "equine.BabyHorseModel", "createBabyMesh", none())));
        out(sb, "horse_saddle", call(an + "equine.EquineSaddleModel", "createSaddleLayer"));
        out(sb, "donkey", call(an + "equine.DonkeyModel", "createBodyLayer", 0.87f));
        out(sb, "mule", call(an + "equine.DonkeyModel", "createBodyLayer", 0.92f));
        out(sb, "donkey_baby", call(an + "equine.BabyDonkeyModel", "createBabyLayer"));
        out(sb, "donkey_saddle", call(an + "equine.DonkeyModel", "createSaddleLayer", 0.87f));
        out(sb, "llama", call(an + "llama.LlamaModel", "createBodyLayer", none()));
        out(sb, "llama_decor", call(an + "llama.LlamaModel", "createBodyLayer", grow(0.5f)));
        out(sb, "llama_baby", call(an + "llama.BabyLlamaModel", "createBodyLayer", none()));
        out(sb, "llama_baby_decor", call(an + "llama.BabyLlamaModel", "createBodyLayer", grow(0.2f)));
        out(sb, "camel", call(an + "camel.AdultCamelModel", "createBodyLayer"));
        out(sb, "camel_baby", call(an + "camel.BabyCamelModel", "createBodyLayer"));
        out(sb, "camel_saddle", call(an + "camel.CamelSaddleModel", "createSaddleLayer"));
        sb.append("}");
        System.out.println(sb);
    }
}
