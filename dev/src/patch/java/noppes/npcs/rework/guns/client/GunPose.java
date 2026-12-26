package noppes.npcs.rework.guns.client;

import java.util.HashMap;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import noppes.npcs.rework.guns.GunSpec;
import noppes.npcs.rework.guns.GunSpec.Anim;

/** Where the gun, its parts and both hands are in the first person. The same sums as tools/orozje/drza.mjs, which draws them without the game. */
final class GunPose {
    /** What poses.json says of one gun. */
    static final class Hold {
        float scale, aim, sway, low = 1;
        float[] hip, run, left, right, fist;
        String third;
        private void read(JsonObject o) {
            if (o.has("scale")) { scale = o.get("scale").getAsFloat(); }
            if (o.has("aim")) { aim = o.get("aim").getAsFloat(); }
            if (o.has("sway")) { sway = o.get("sway").getAsFloat(); }
            if (o.has("low")) { low = o.get("low").getAsFloat(); }
            if (o.has("hip")) { hip = floats(o.getAsJsonArray("hip")); }
            if (o.has("run")) { run = floats(o.getAsJsonArray("run")); }
            if (o.has("left")) { left = floats(o.getAsJsonArray("left")); }
            if (o.has("right")) { right = floats(o.getAsJsonArray("right")); }
            if (o.has("fist")) { fist = floats(o.getAsJsonArray("fist")); }
            if (o.has("third")) { third = o.get("third").getAsString(); }
        }
    }
    static final class Gun { Hold hold = new Hold(); Map<String, float[]> points; float[] point(String n) { float[] p = points.get(n); return p != null ? p : points.get("support"); } }

    private static final Map<String, Gun> GUNS = new HashMap<String, Gun>();
    private static float arm, reach;
    private static float[] right, left;
    /**
     * The camera for gun and hands stands so far behind the eye and looks through a longer lens: seen from the eye itself the stock beside the cheek would be
     * drawn ten times as large as the muzzle, and gun and arms would look pulled out of shape.
     */
    static float back, zoom;
    private static final Map<String, float[]> FIST = new HashMap<String, float[]>();

    static float[] floats(JsonArray a) { float[] f = new float[a.size()]; for (int i = 0; i < f.length; i++) { f[i] = a.get(i).getAsFloat(); } return f; }
    static {
        JsonObject poses = GunSpec.json("poses"), points = GunSpec.json("points"), types = poses.getAsJsonObject("types"), own = poses.getAsJsonObject("guns"), a = poses.getAsJsonObject("arm");
        back = poses.getAsJsonObject("view").get("back").getAsFloat(); zoom = poses.getAsJsonObject("view").get("zoom").getAsFloat();
        arm = a.get("scale").getAsFloat(); reach = a.get("reach").getAsFloat(); right = floats(a.getAsJsonArray("right")); left = floats(a.getAsJsonArray("left"));
        for (Map.Entry<String, JsonElement> e : a.getAsJsonObject("hold").entrySet()) { FIST.put(e.getKey(), floats(e.getValue().getAsJsonArray())); }
        for (Map.Entry<String, JsonElement> e : points.entrySet()) {
            Gun g = new Gun();
            g.points = new HashMap<String, float[]>();
            for (Map.Entry<String, JsonElement> p : e.getValue().getAsJsonObject().entrySet()) { if (!p.getKey().equals("box")) { g.points.put(p.getKey(), floats(p.getValue().getAsJsonArray())); } }
            GunSpec s = GunSpec.of(e.getKey());
            if (s != null) { g.hold.read(types.getAsJsonObject(s.type)); if (own.has(s.id)) { g.hold.read(own.getAsJsonObject(s.id)); } }
            GUNS.put(e.getKey(), g);
        }
    }
    static Gun of(String id) { return GUNS.get(id); }

    // ---- what goes in
    float ads, run, u, open, bolt, turn, barrels, blend = 1;
    boolean empty;
    Anim anim;
    /** Added to the hold last: x, y, z, pitch, yaw, roll. */
    final float[] extra = new float[6];
    // ---- what comes out
    float[] gun, leftHand, rightHand, leftArm = left, rightArm = right;
    final Map<String, float[]> parts = new HashMap<String, float[]>();
    String prop;
    float scale;
    static float armScale() { return arm; }

    private static final float[] NONE = new float[6], GUN = {0, 0, 0, 0, 1}, ONE = {1}, ZERO = {0};

    private static float[] key(Anim a, String k, float u, float[] d) {
        Anim.Track t = a == null ? null : a.tracks.get(k);
        if (t == null) { return d; }
        if (u <= t.at[0]) { return t.v[0]; }
        for (int i = 1; i < t.at.length; i++) { if (u < t.at[i]) { return Mat.mix(t.v[i - 1], t.v[i], Mat.smooth((u - t.at[i - 1]) / (t.at[i] - t.at[i - 1]))); } }
        return t.v[t.v.length - 1];
    }

    private Gun g;
    private float[] magAt, rocketAt;

    void compute(GunSpec s) {
        g = of(s.id);
        Hold k = g.hold;
        scale = k.scale;
        float[] grip = g.point("grip"), sight = g.points.get("sight");
        if (sight == null) { sight = new float[] {0, 4, 0}; }
        float[] aim = {-(sight[0] - grip[0]) * scale, -(sight[1] - grip[1]) * scale, -k.aim + (sight[2] - grip[2]) * scale, 0, 0, 0};
        float[] h = Mat.mix(Mat.mix(k.hip, k.run, run), aim, ads);
        float[] q = key(anim, "gun", u, NONE);
        for (int i = 0; i < 6; i++) { h[i] += (q[i] + (anim != null && anim.hold != null ? anim.hold[i] * open : 0)) * (i < 3 ? k.low : 1) * blend + extra[i]; }
        gun = Mat.mul(Mat.move(h[0], h[1], h[2]), Mat.turn(1, h[4]), Mat.turn(0, h[3]), Mat.turn(2, h[5]), Mat.scale(scale), Mat.move(-grip[0], -grip[1], grip[2]));
        parts.clear();
        float b = Math.max(bolt, key(anim, "bolt", u, ZERO)[0]);
        parts.put("slide", Mat.move(0, 0, b * 4));
        parts.put("bolt", s.anim.equals("revolver") ? Mat.about(g.point("bolt"), Mat.turn(0, -35 * b)) : "bolt".equals(s.cycle) ? Mat.mul(Mat.move(0, 0, Math.max(0, b - 0.25F) / 0.75F * 6.5F), Mat.turn(2, -Math.min(1, b * 4) * 62)) : Mat.move(0, 0, b * 4));
        float[] m = key(anim, "mag", u, GUN);
        magAt = g.points.containsKey("mag") ? Mat.about(g.point("mag"), Mat.move(m[0], m[1], -m[2]), Mat.turn(0, m[3])) : Mat.ID;
        parts.put("mag", m[4] < 0.5F ? null : magAt);
        parts.put("belt", key(anim, "belt", u, ONE)[0] < 0.5F || empty && anim == null ? null : Mat.ID);
        parts.put("cover", g.points.containsKey("cover") ? Mat.about(g.point("cover"), Mat.turn(0, -68 * key(anim, "cover", u, ZERO)[0])) : Mat.ID);
        parts.put("pump", Mat.move(0, 0, key(anim, "pump", u, ZERO)[0] * 7));
        float[] c = g.points.get("cyl");
        if (c != null) {
            float o = anim != null && "cyl".equals(anim.open) ? open : key(anim, "cyl", u, ZERO)[0];
            parts.put("cyl", Mat.mul(Mat.about(new float[] {c[0] - (s.type.equals("launcher") ? 4.6F : 1.9F), c[1] - 1.8F, c[2]}, Mat.turn(2, 78 * o)), Mat.about(c, Mat.turn(2, turn))));
        }
        float[] r = key(anim, "rocket", u, new float[] {0, 0, 0, empty ? 0 : 1});
        rocketAt = Mat.move(r[0], r[1], -r[2]);
        parts.put("rocket", r[3] < 0.5F ? null : rocketAt);
        float[] w = g.points.get("barrels");
        if (w != null) { parts.put("barrels", Mat.about(w, Mat.turn(2, barrels))); }
        leftArm = k.left != null ? k.left : left; rightArm = k.right != null ? k.right : right;
        leftHand = hand("left"); rightHand = hand("right");
        if (blend < 1) { leftHand = Mat.mix(on(true, "support", NONE), leftHand, blend); rightHand = Mat.mix(on(false, "grip", NONE), rightHand, blend); }
        leftHand = near(leftHand, leftArm); rightHand = near(rightHand, rightArm);
        // An arm cannot grow: where its end would be seen the gun comes down with the hand.
        if (anim != null) {
            float low = Math.max(seen(leftHand, along(leftHand, leftArm)), seen(rightHand, along(rightHand, rightArm)));
            if (low > 0) { gun[7] -= low; leftHand = new float[] {leftHand[0], leftHand[1] - low, leftHand[2]}; rightHand = new float[] {rightHand[0], rightHand[1] - low, rightHand[2]}; }
        }
        prop = null;
        if (anim != null) { for (int i = 0; i + 1 < anim.propAt.length; i += 2) { if (u >= anim.propAt[i] && u < anim.propAt[i + 1]) { prop = anim.prop; } } }
    }

    /** An arm has its length: no further from the shoulder than it reaches. */
    private static float[] near(float[] h, float[] s) {
        float x = h[0] - s[0], y = h[1] - s[1], z = h[2] - s[2], n = (float) Math.sqrt(x * x + y * y + z * z);
        return n <= reach ? h : new float[] {s[0] + x * reach / n, s[1] + y * reach / n, s[2] + z * reach / n};
    }

    private float[] hand(String side) {
        boolean l = side.equals("left");
        Anim.Track t = anim == null ? null : anim.tracks.get(side);
        if (t == null) { return on(l, l ? "support" : "grip", NONE); }
        if (u <= t.at[0]) { return on(l, t.point[0], t.v[0]); }
        for (int i = 1; i < t.at.length; i++) { if (u < t.at[i]) { return Mat.mix(on(l, t.point[i - 1], t.v[i - 1]), on(l, t.point[i], t.v[i]), Mat.smooth((u - t.at[i - 1]) / (t.at[i] - t.at[i - 1]))); } }
        return on(l, t.point[t.v.length - 1], t.v[t.v.length - 1]);
    }

    private float[] on(boolean l, String n, float[] o) {
        if (n.equals("off")) { return new float[] {l ? -0.22F : 0.3F, -0.62F, -0.2F}; }
        if (n.equals("rack")) { float[] b = g.points.get("bolt"); n = (b != null && b[0] > 0.5F) != l ? "bolt" : l ? "support" : "grip"; }
        float[] p = g.point(n), v = {p[0] + o[0], p[1] + o[1], p[2] + o[2]};
        float[] m = n.equals("mag") ? magAt : n.equals("rocket") ? rocketAt : n.equals("support") || n.equals("grip") ? null : parts.get(n);
        float[] q = Mat.of(m == null ? gun : Mat.mul(gun, m), v), f = n.equals("grip") && g.hold.fist != null ? g.hold.fist : FIST.get(n);
        // The point is on the gun; the fist is as thick as an arm, so its middle is beside it.
        if (f != null) { float e = 2 * arm / scale, x = l ? -f[0] : f[0]; for (int r = 0; r < 3; r++) { q[r] += (gun[r * 4] * x + gun[r * 4 + 1] * f[1] - gun[r * 4 + 2] * f[2]) * e; } }
        return q;
    }

    /** Pixels from the middle of the fist to the end of the arm: ten, and up to four more of the sleeve for a hand far from the eye. */
    static float armEnd(float[] hand) { return 10 + 4 * Mat.smooth((-hand[2] - 0.6F) / 0.3F); }

    /** Which way an arm lies: to its shoulder, but as much steeper as it takes for its end to be below the picture. */
    static float[] along(float[] hand, float[] shoulder) {
        float[] y = lie(hand, shoulder, 0);
        if (seen(hand, y) <= -0.01F) { return y; }
        float a = 0, b = 3;
        for (int i = 0; i < 14; i++) { float m = (a + b) / 2; if (seen(hand, lie(hand, shoulder, m)) > -0.01F) { a = m; } else { b = m; } }
        return lie(hand, shoulder, b);
    }
    private static float[] lie(float[] hand, float[] s, float k) {
        float x = s[0] - hand[0], y = s[1] - hand[1] - k, z = s[2] - hand[2], n = (float) Math.sqrt(x * x + y * y + z * z);
        return new float[] {x / n, y / n, z / n};
    }
    /** How high the lower edge of the picture is at that depth (the hand is always drawn at 70 degrees). */
    static float edge(float z) { return 0.70F / zoom * (z - back); }
    /** How far the upper edge of the arm's end is above the lower edge of the picture. */
    private static float seen(float[] hand, float[] y) {
        float end = armEnd(hand), flat = (float) Math.sqrt(y[1] * y[1] + y[2] * y[2]);
        return hand[1] + y[1] * end * arm + 2.3F * arm * Math.abs(y[2]) / flat - edge(hand[2] + y[2] * end * arm - 2.3F * arm * Math.abs(y[1]) / flat);
    }
}
