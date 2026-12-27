import com.google.gson.*; import java.awt.image.BufferedImage; import java.io.*; import java.util.*; import javax.imageio.ImageIO;
import noppes.npcs.rework.dragon.DragonPose; import noppes.npcs.rework.rig.Pose;
/** Preview of the dragon without the game: the same maths as GeoMesh. Args: pack folder, output png. */
public class Predogled {
    static double[] mul(double[] a, double[] b) { double[] r = new double[12]; for (int i = 0; i < 3; i++) for (int j = 0; j < 4; j++) { double v = j == 3 ? a[i * 4 + 3] : 0; for (int k = 0; k < 3; k++) v += a[i * 4 + k] * b[k * 4 + j]; r[i * 4 + j] = v; } return r; }
    static double[] tr(double x, double y, double z) { return new double[] {1, 0, 0, x, 0, 1, 0, y, 0, 0, 1, z}; }
    static double[] rot(int ax, double deg) { double c = Math.cos(Math.toRadians(deg)), s = Math.sin(Math.toRadians(deg)); return ax == 0 ? new double[] {1, 0, 0, 0, 0, c, -s, 0, 0, s, c, 0} : ax == 1 ? new double[] {c, 0, s, 0, 0, 1, 0, 0, -s, 0, c, 0} : new double[] {c, -s, 0, 0, s, c, 0, 0, 0, 0, 1, 0}; }
    static double[] scl(double x, double y, double z) { return new double[] {x, 0, 0, 0, 0, y, 0, 0, 0, 0, z, 0}; }
    static double[] v(JsonObject o, String k) { double[] r = new double[3]; if (o.has(k)) for (int i = 0; i < 3; i++) r[i] = o.getAsJsonArray(k).get(i).getAsDouble(); return r; }
    static Map<String, JsonObject> bones = new LinkedHashMap<>(); static Map<String, List<String>> kids = new HashMap<>(); static BufferedImage tex; static int[] tx; static int tw, th;
    static final String[] FN = {"north", "south", "east", "west", "up", "down"};
    static final int[][][] FC = {{{1,1,0},{0,1,0},{0,0,0},{1,0,0}},{{0,1,1},{1,1,1},{1,0,1},{0,0,1}},{{1,1,1},{1,1,0},{1,0,0},{1,0,1}},{{0,1,0},{0,1,1},{0,0,1},{0,0,0}},{{0,1,0},{1,1,0},{1,1,1},{0,1,1}},{{0,0,1},{1,0,1},{1,0,0},{0,0,0}}};
    int W, H; int[] px; double[] zb; double[] cam; double scale, cx, cy; double low = 1e9;
    void bone(String n, double[] m, Pose p, int pass) {
        JsonObject b = bones.get(n); float[] c = p.get(n); double[] pv = v(b, "pivot"), r = v(b, "rotation"); pv[0] = -pv[0]; double x = c[6], y = c[7], z = c[8];
        String mode = b.has("render") ? b.get("render").getAsString() : ""; if (mode.equals("add") && x < .01) return;
        m = mul(m, tr(-c[3], c[4], c[5])); m = mul(m, tr(pv[0], pv[1], pv[2])); m = mul(m, rot(2, r[2] + c[2])); m = mul(m, rot(1, -r[1] - c[1])); m = mul(m, rot(0, -r[0] - c[0])); m = mul(m, scl(x, y, z)); m = mul(m, tr(-pv[0], -pv[1], -pv[2]));
        if (b.has("cubes") && mode.equals("add") == (pass == 1)) for (JsonElement e : b.getAsJsonArray("cubes")) cube(e.getAsJsonObject(), m, mode);
        for (String k : kids.getOrDefault(n, Collections.<String>emptyList())) bone(k, m, p, pass);
    }
    void cube(JsonObject c, double[] m, String mode) {
        double[] o = v(c, "origin"), s = v(c, "size"), lo = {-(o[0] + s[0]), o[1], o[2]}, hi = {-o[0], o[1] + s[1], o[2] + s[2]};
        if (c.has("rotation")) { double[] r = v(c, "rotation"), p = v(c, "pivot"); m = mul(m, tr(-p[0], p[1], p[2])); m = mul(m, rot(2, r[2])); m = mul(m, rot(1, -r[1])); m = mul(m, rot(0, -r[0])); m = mul(m, tr(p[0], -p[1], -p[2])); }
        JsonObject uv = c.getAsJsonObject("uv");
        for (int f = 0; f < 6; f++) { if (!uv.has(FN[f])) continue; JsonObject u = uv.getAsJsonObject(FN[f]); double u0 = u.getAsJsonArray("uv").get(0).getAsDouble(), v0 = u.getAsJsonArray("uv").get(1).getAsDouble(), us = u.getAsJsonArray("uv_size").get(0).getAsDouble(), vs = u.getAsJsonArray("uv_size").get(1).getAsDouble();
            double[][] q = new double[4][]; for (int k = 0; k < 4; k++) { int[] w = FC[f][k]; double a = w[0] == 1 ? hi[0] : lo[0], b = w[1] == 1 ? hi[1] : lo[1], d = w[2] == 1 ? hi[2] : lo[2]; double[] t = {m[0]*a+m[1]*b+m[2]*d+m[3], m[4]*a+m[5]*b+m[6]*d+m[7], m[8]*a+m[9]*b+m[10]*d+m[11]}; low = Math.min(low, t[1]);
                double X = cam[0]*t[0]+cam[1]*t[1]+cam[2]*t[2], Y = cam[4]*t[0]+cam[5]*t[1]+cam[6]*t[2], Z = cam[8]*t[0]+cam[9]*t[1]+cam[10]*t[2]; q[k] = new double[] {cx + X * scale, cy - Y * scale, Z, k == 0 || k == 3 ? u0 : u0 + us, k < 2 ? v0 : v0 + vs, t[0], t[1], t[2]}; }
            double ax = q[1][5]-q[0][5], ay = q[1][6]-q[0][6], az = q[1][7]-q[0][7], bx = q[3][5]-q[0][5], by = q[3][6]-q[0][6], bz = q[3][7]-q[0][7], nx = ay*bz-az*by, ny = az*bx-ax*bz, nz = ax*by-ay*bx, l = Math.sqrt(nx*nx+ny*ny+nz*nz); double light = mode.isEmpty() ? .62 + .38 * Math.max(-.6, -(ny * .85 + nx * .25 - nz * .3) / (l + 1e-9)) : 1;
            tri(q[0], q[1], q[2], light, mode); tri(q[0], q[2], q[3], light, mode); }
    }
    void tri(double[] a, double[] b, double[] c, double light, String mode) {
        double d = (b[1]-c[1])*(a[0]-c[0])+(c[0]-b[0])*(a[1]-c[1]); if (Math.abs(d) < 1e-9) return;
        int x0 = (int) Math.max(0, Math.min(a[0], Math.min(b[0], c[0]))), x1 = (int) Math.min(W - 1, Math.max(a[0], Math.max(b[0], c[0])) + 1), y0 = (int) Math.max(0, Math.min(a[1], Math.min(b[1], c[1]))), y1 = (int) Math.min(H - 1, Math.max(a[1], Math.max(b[1], c[1])) + 1);
        for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) { double px_ = x + .5, py = y + .5, i = ((b[1]-c[1])*(px_-c[0])+(c[0]-b[0])*(py-c[1]))/d, j = ((c[1]-a[1])*(px_-c[0])+(a[0]-c[0])*(py-c[1]))/d, k = 1-i-j; if (i < 0 || j < 0 || k < 0) continue;
            double z = i*a[2]+j*b[2]+k*c[2]; int at = y * W + x; if (z <= zb[at]) continue; int u = (int) Math.min(tw - 1, Math.max(0, i*a[3]+j*b[3]+k*c[3])), w = (int) Math.min(th - 1, Math.max(0, i*a[4]+j*b[4]+k*c[4])); int t = tx[w * tw + u], al = t >>> 24;
            if (mode.equals("add")) { int o = px[at]; px[at] = add(o >> 16 & 255, t >> 16 & 255, al) << 16 | add(o >> 8 & 255, t >> 8 & 255, al) << 8 | add(o & 255, t & 255, al); continue; }
            if (al < 26) continue; zb[at] = z; px[at] = sh(t >> 16 & 255, light) << 16 | sh(t >> 8 & 255, light) << 8 | sh(t & 255, light); }
    }
    static int add(int o, int t, int a) { return Math.min(255, o + t * a / 255); } static int sh(int v, double l) { return (int) Math.min(255, v * l); }
    static BufferedImage draw(DragonPose d, double yaw, double tilt, int w, int h, double sc, double oy, String name) {
        Predogled r = new Predogled(); r.W = w; r.H = h; r.px = new int[w * h]; r.zb = new double[w * h]; Arrays.fill(r.zb, -1e9); for (int y = 0; y < h; y++) Arrays.fill(r.px, y * w, y * w + w, 0x7f9db8 + (y * 40 / h) * 0x010101);
        r.cam = mul(rot(0, tilt), rot(1, yaw)); r.scale = sc; r.cx = w / 2.0; r.cy = h * .62 + oy; Pose p = new Pose(); d.apply(p); double[] one = tr(0, 0, 0);
        for (int pass = 0; pass < 2; pass++) r.bone("root", one, p, pass);
        BufferedImage i = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB); i.setRGB(0, 0, w, h, r.px, 0, w); java.awt.Graphics g = i.getGraphics(); g.setColor(java.awt.Color.BLACK); g.drawString(name + String.format("  low %.1f", r.low), 6, 14); return i;
    }
    public static void main(String[] a) throws Exception {
        JsonObject g = new JsonParser().parse(new FileReader(a[0] + "/model.geo.json")).getAsJsonObject().getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
        for (JsonElement e : g.getAsJsonArray("bones")) { JsonObject b = e.getAsJsonObject(); String n = b.get("name").getAsString(); bones.put(n, b); if (b.has("parent")) kids.computeIfAbsent(b.get("parent").getAsString(), k -> new ArrayList<>()).add(n); }
        tex = ImageIO.read(new File(a[0] + "/texture.png")); tw = tex.getWidth(); th = tex.getHeight(); tx = tex.getRGB(0, 0, tw, th, null, 0, tw);
        List<BufferedImage> l = new ArrayList<>(); int w = 620, h = 400; String only = a.length > 2 ? a[2] : "";
        if (only.isEmpty() || only.contains("a")) { DragonPose d = air(); l.add(draw(d, 145, 18, w, h, 3, 0, "glide front")); d = air(); d.flap = 1; d.beat = 1.4F; l.add(draw(d, 200, 10, w, h, 3, 0, "beat up")); d.beat = -1.4F; l.add(draw(d, 200, 10, w, h, 3, 0, "beat down"));
            d = air(); l.add(draw(d, 0, 89, w, h, 2.3, -40, "from above")); d = air(); d.dive = 1; d.pitch = -35; l.add(draw(d, 110, 10, w, h, 3, 0, "dive")); d = air(); d.hover = 1; d.flap = 1; d.beat = .8F; d.breath = 1; d.light = 1; d.headPitch = -35; l.add(draw(d, 125, 5, w, h, 2.7, 60, "hover breath")); }
        if (only.isEmpty() || only.contains("g")) { DragonPose d = new DragonPose(); d.time = 3; l.add(draw(d, 140, 12, w, h, 3.4, 40, "stands")); l.add(draw(d, 90, 4, w, h, 3, 60, "stands side")); l.add(draw(d, 0, 60, w, h, 2.6, 0, "stands above")); d.stride = 1; d.step = .8F; l.add(draw(d, 115, 8, w, h, 3.2, 40, "walks")); d = new DragonPose(); d.sleep = 1; l.add(draw(d, 140, 25, w, h, 3.2, 0, "sleeps")); d = new DragonPose(); d.act = DragonPose.ROAR; d.at = .5F; d.open = 1; l.add(draw(d, 140, 8, w, h, 2.8, 60, "roars")); }
        if (only.contains("t")) { int[] acts = {1, 2, 3, 5, 6, 7}; float[] ats = {.5F, .5F, .65F, .34F, .4F, .5F}; for (int i = 0; i < 6; i++) { DragonPose d = acts[i] == 7 ? air() : new DragonPose(); d.act = acts[i]; d.at = ats[i]; if (acts[i] == 6 || acts[i] == 5) d.open = 1; l.add(draw(d, 125, 12, w, h, 3, 40, "act " + acts[i])); } }
        if (only.contains("h")) { DragonPose d = new DragonPose(); d.jaw = .7F; for (double y : new double[] {150, 100, 180, 30, 140, 200}) { l.add(draw(d, y, 10, w, h, 9, 330, "head")); } }
        BufferedImage o = new BufferedImage(w * 3, h * ((l.size() + 2) / 3), BufferedImage.TYPE_INT_RGB); for (int i = 0; i < l.size(); i++) o.getGraphics().drawImage(l.get(i), i % 3 * w, i / 3 * h, null); ImageIO.write(o, "png", new File(a[1]));
    }
    static DragonPose air() { DragonPose d = new DragonPose(); d.fly = 1; d.open = 1; d.time = 2; return d; }
}
