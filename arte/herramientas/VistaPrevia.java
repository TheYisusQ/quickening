import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Vista de comprobacion de un .bbmodel (sin dependencias: basta el JDK).
 *
 * <p>Uso: {@code java arte/herramientas/VistaPrevia.java <modelo.bbmodel> <salida.png> <giro> <cabeceo> [escala]}
 *
 * <p>Cada cara usa la textura de su indice (las capas extra, lana o montura, son la segunda) y los
 * cubos inflados se dibujan agrandados.
 *
 * <p>Dibuja cada pixel de textura de cada cara como un cuadrado, con la rotacion de los huesos
 * (orden Z-Y-X, como GeckoLib y Blockbench). Ordena por profundidad (pintor), sin luces.
 */
public final class VistaPrevia {
    public static void main(String[] args) throws Exception {
        String json = Files.readString(Path.of(args[0]));
        Map<String, Object> d = Json.obj(new Json(json).value());
        double yaw = Math.toRadians(Double.parseDouble(args[2]));
        double pitch = Math.toRadians(Double.parseDouble(args[3]));
        double scale = args.length > 4 ? Double.parseDouble(args[4]) : 22;

        Map<String, Object> res = Json.obj(d.get("resolution"));
        int tw = Json.num(res.get("width")).intValue(), th = Json.num(res.get("height")).intValue();
        // Una o mas texturas (la segunda, si la hay, es la de la capa extra: lana o montura)
        List<BufferedImage> texs = new ArrayList<>();
        for (Object to : Json.arr(d.get("textures"))) {
            String src = (String) Json.obj(to).get("source");
            texs.add(ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(src.substring(src.indexOf(',') + 1)))));
        }

        Map<String, Map<String, Object>> groups = new HashMap<>();
        for (Object g : Json.arr(d.get("groups"))) groups.put((String) Json.obj(g).get("uuid"), Json.obj(g));
        Map<String, List<Map<String, Object>>> chain = new HashMap<>();
        walk(Json.arr(d.get("outliner")), new ArrayList<>(), groups, chain);

        List<double[]> polys = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();
        for (Object eo : Json.arr(d.get("elements"))) {
            Map<String, Object> e = Json.obj(eo);
            double[] f = vec(e.get("from")), t = vec(e.get("to"));
            double inf = e.get("inflate") == null ? 0 : Json.num(e.get("inflate")).doubleValue();
            for (int n = 0; n < 3; n++) { f[n] -= inf; t[n] += inf; }
            for (Map.Entry<String, Object> fe : Json.obj(e.get("faces")).entrySet()) {
                Map<String, Object> face = Json.obj(fe.getValue());
                if (face.get("texture") == null) continue;
                BufferedImage tex = texs.get(Math.min(texs.size() - 1, Json.num(face.get("texture")).intValue()));
                double texScale = tex.getWidth() / (double) tw;
                double[] uv = vec(face.get("uv"));
                double[][] g = faceGeo(f, t, fe.getKey());
                double nu = Math.abs(uv[2] - uv[0]), nv = Math.abs(uv[3] - uv[1]);
                double su = uv[2] >= uv[0] ? 1 : -1, sv = uv[3] >= uv[1] ? 1 : -1;
                int stepsU = Math.max(1, (int) Math.round(nu)), stepsV = Math.max(1, (int) Math.round(nv));
                for (int i = 0; i < stepsU; i++) {
                    for (int j = 0; j < stepsV; j++) {
                        int tu = (int) Math.floor((uv[0] + su * (i + 0.5) * nu / stepsU) * texScale);
                        int tv = (int) Math.floor((uv[1] + sv * (j + 0.5) * nv / stepsV) * texScale);
                        if (tu < 0 || tv < 0 || tu >= tex.getWidth() || tv >= tex.getHeight()) continue;
                        int c = tex.getRGB(tu, tv);
                        if ((c >>> 24) == 0) continue;
                        double[] poly = new double[9];
                        int[][] corners = {{i, j}, {i + 1, j}, {i + 1, j + 1}, {i, j + 1}};
                        double depth = 0;
                        for (int k = 0; k < 4; k++) {
                            double[] p = new double[3];
                            for (int n = 0; n < 3; n++)
                                p[n] = g[0][n] + g[1][n] * corners[k][0] / stepsU + g[2][n] * corners[k][1] / stepsV;
                            List<Map<String, Object>> ch = chain.getOrDefault((String) e.get("uuid"), List.of());
                            for (int m = ch.size() - 1; m >= 0; m--) p = rotate(p, ch.get(m));
                            double x = p[0], y = p[1], z = p[2];
                            double x2 = x * Math.cos(yaw) - z * Math.sin(yaw), z2 = x * Math.sin(yaw) + z * Math.cos(yaw);
                            double y2 = y * Math.cos(pitch) - z2 * Math.sin(pitch), z3 = y * Math.sin(pitch) + z2 * Math.cos(pitch);
                            poly[k * 2] = 400 - x2 * scale;
                            poly[k * 2 + 1] = 700 - y2 * scale;
                            depth += z3 / 4;
                        }
                        poly[8] = depth;
                        polys.add(poly);
                        colors.add(c);
                    }
                }
            }
        }
        Integer[] order = new Integer[polys.size()];
        for (int i = 0; i < order.length; i++) order[i] = i;
        java.util.Arrays.sort(order, (a, b) -> Double.compare(polys.get(b)[8], polys.get(a)[8]));
        BufferedImage im = new BufferedImage(800, 900, BufferedImage.TYPE_INT_ARGB);
        Graphics2D gr = im.createGraphics();
        gr.setColor(new Color(90, 140, 200));
        gr.fillRect(0, 0, 800, 900);
        gr.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        for (int idx : order) {
            double[] p = polys.get(idx);
            Polygon poly = new Polygon();
            for (int k = 0; k < 4; k++) poly.addPoint((int) Math.round(p[k * 2]), (int) Math.round(p[k * 2 + 1]));
            gr.setColor(new Color(colors.get(idx), true));
            gr.fillPolygon(poly);
            gr.drawPolygon(poly);
        }
        ImageIO.write(im, "png", new File(args[1]));
    }

    private static void walk(List<Object> nodes, List<Map<String, Object>> parents, Map<String, Map<String, Object>> groups,
                             Map<String, List<Map<String, Object>>> chain) {
        for (Object n : nodes) {
            if (n instanceof Map<?, ?> m) {
                List<Map<String, Object>> next = new ArrayList<>(parents);
                next.add(groups.get((String) m.get("uuid")));
                walk(Json.arr(m.get("children")), next, groups, chain);
            } else {
                chain.put((String) n, parents);
            }
        }
    }

    /** Rotacion del hueso alrededor de su origen: v' = Rz * Ry * Rx * v. */
    private static double[] rotate(double[] p, Map<String, Object> g) {
        double[] o = vec(g.get("origin"));
        double[] r = g.get("rotation") == null ? new double[3] : vec(g.get("rotation"));
        double x = p[0] - o[0], y = p[1] - o[1], z = p[2] - o[2];
        double a = Math.toRadians(r[0]), b = Math.toRadians(r[1]), c = Math.toRadians(r[2]);
        double y1 = y * Math.cos(a) - z * Math.sin(a), z1 = y * Math.sin(a) + z * Math.cos(a);
        double x2 = x * Math.cos(b) + z1 * Math.sin(b), z2 = -x * Math.sin(b) + z1 * Math.cos(b);
        double x3 = x2 * Math.cos(c) - y1 * Math.sin(c), y3 = x2 * Math.sin(c) + y1 * Math.cos(c);
        return new double[] {x3 + o[0], y3 + o[1], z2 + o[2]};
    }

    /** Esquina donde empieza la UV, eje u y eje v de cada cara (convenio de Blockbench). */
    private static double[][] faceGeo(double[] f, double[] t, String k) {
        double x0 = f[0], y0 = f[1], z0 = f[2], x1 = t[0], y1 = t[1], z1 = t[2];
        return switch (k) {
            case "north" -> new double[][] {{x1, y1, z0}, {x0 - x1, 0, 0}, {0, y0 - y1, 0}};
            case "south" -> new double[][] {{x0, y1, z1}, {x1 - x0, 0, 0}, {0, y0 - y1, 0}};
            case "east" -> new double[][] {{x1, y1, z1}, {0, 0, z0 - z1}, {0, y0 - y1, 0}};
            case "west" -> new double[][] {{x0, y1, z0}, {0, 0, z1 - z0}, {0, y0 - y1, 0}};
            case "up" -> new double[][] {{x1, y1, z0}, {x0 - x1, 0, 0}, {0, 0, z1 - z0}};
            default -> new double[][] {{x1, y0, z1}, {x0 - x1, 0, 0}, {0, 0, z0 - z1}};
        };
    }

    private static double[] vec(Object o) {
        List<Object> l = Json.arr(o);
        double[] v = new double[l.size()];
        for (int i = 0; i < v.length; i++) v[i] = Json.num(l.get(i)).doubleValue();
        return v;
    }

    /** Lector de JSON minimo (objetos, listas, textos, numeros, true/false/null). */
    private static final class Json {
        private final String s;
        private int i;

        Json(String s) { this.s = s; }

        @SuppressWarnings("unchecked") static Map<String, Object> obj(Object o) { return (Map<String, Object>) o; }
        @SuppressWarnings("unchecked") static List<Object> arr(Object o) { return (List<Object>) o; }
        static Number num(Object o) { return (Number) o; }

        Object value() {
            ws();
            char c = s.charAt(i);
            if (c == '{') {
                Map<String, Object> m = new java.util.LinkedHashMap<>();
                i++; ws();
                if (s.charAt(i) == '}') { i++; return m; }
                while (true) {
                    ws(); String k = (String) value(); ws(); i++; // ':'
                    m.put(k, value()); ws();
                    if (s.charAt(i++) == '}') return m;
                }
            }
            if (c == '[') {
                List<Object> l = new ArrayList<>();
                i++; ws();
                if (s.charAt(i) == ']') { i++; return l; }
                while (true) {
                    l.add(value()); ws();
                    if (s.charAt(i++) == ']') return l;
                }
            }
            if (c == '"') {
                StringBuilder sb = new StringBuilder();
                i++;
                while (s.charAt(i) != '"') {
                    char ch = s.charAt(i++);
                    if (ch == '\\') {
                        char e = s.charAt(i++);
                        switch (e) {
                            case 'n' -> sb.append('\n');
                            case 't' -> sb.append('\t');
                            case 'u' -> { sb.append((char) Integer.parseInt(s.substring(i, i + 4), 16)); i += 4; }
                            default -> sb.append(e);
                        }
                    } else sb.append(ch);
                }
                i++;
                return sb.toString();
            }
            if (s.startsWith("true", i)) { i += 4; return Boolean.TRUE; }
            if (s.startsWith("false", i)) { i += 5; return Boolean.FALSE; }
            if (s.startsWith("null", i)) { i += 4; return null; }
            Matcher m = NUM.matcher(s).region(i, s.length());
            if (!m.lookingAt()) throw new IllegalStateException("JSON no valido en " + i);
            i = m.end();
            return Double.parseDouble(m.group());
        }

        private void ws() { while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++; }

        private static final Pattern NUM = Pattern.compile("-?\\d+(\\.\\d+)?([eE][+-]?\\d+)?");
    }
}
