package noppes.npcs.rework.guns;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/** M24: one gun as assets/rwguns/guns.json describes it. Same file on both sides; no Java for another gun. */
public final class GunSpec {
    /** A bolt, rocket or grenade that flies; null for a bullet that is there at once. */
    public static final class Shot { public float speed, drop, blast; public boolean smoke; public String model; public int color; }

    public final int index;
    public final String id, name, type, ammo, anim, cycle, sound, scope;
    public final float damage, head, spreadHip, spreadAim, rangeFull, rangeEnd, rangeLeft, kickUp, kickSide, kickBack, zoom, aimTime, move, spin, wall;
    public final int rpm, magazine, pellets, pierce, slow, burn, perItem;
    public final boolean auto, pixel, ray, turn;
    /** A beam that no block stops; behind the first one it does only "wall" of its damage. */
    public final boolean through;
    /** The sound of what turns or hums in it while the trigger is held. */
    public final String loop;
    /** Seconds for the whole reload, for each round when they go in one by one. */
    public final float reload;
    public final Shot shot;
    /** Beam: colour inside and outside, half width in blocks, ticks it stays (all of them in full light, then it is gone); null for a bullet's streak. */
    public final int[] beam;
    public final float beamWidth, beamLife;
    public final int flash;
    public final String[] craft;
    public final Anim reloadAnim, cycleAnim;

    private GunSpec(int index, JsonObject o) {
        this.index = index;
        id = o.get("id").getAsString(); name = o.get("name").getAsString(); type = o.get("type").getAsString(); ammo = o.get("ammo").getAsString();
        sound = o.get("sound").getAsString(); scope = text(o, "scope", null); cycle = text(o, "cycle", null);
        anim = text(o, "anim", type.equals("pistol") ? "pistol" : "mag");
        damage = num(o, "dmg", 1); head = num(o, "head", damage); rpm = (int) num(o, "rpm", 60); auto = flag(o, "auto"); magazine = (int) num(o, "mag", 1);
        reload = num(o, "reload", 2); pellets = (int) num(o, "pellets", 1); zoom = num(o, "zoom", 1); aimTime = num(o, "aim", 0.2F); move = num(o, "move", 1);
        spin = num(o, "spin", 0); wall = num(o, "wall", 0); pierce = (int) num(o, "pierce", 0); slow = (int) num(o, "slow", 0); burn = (int) num(o, "burn", 0);
        pixel = flag(o, "pixel"); ray = flag(o, "ray"); turn = flag(o, "turn"); through = flag(o, "through"); loop = text(o, "loop", "spin");
        JsonArray a = o.getAsJsonArray("spread"); spreadHip = a.get(0).getAsFloat(); spreadAim = a.get(1).getAsFloat();
        a = o.getAsJsonArray("range"); rangeFull = a.get(0).getAsFloat(); rangeEnd = a.get(1).getAsFloat(); rangeLeft = a.get(2).getAsFloat();
        a = o.getAsJsonArray("kick"); kickUp = a.get(0).getAsFloat(); kickSide = a.get(1).getAsFloat(); kickBack = a.get(2).getAsFloat();
        flash = color(text(o, "flash", "FFC860"));
        if (o.has("beam")) { a = o.getAsJsonArray("beam"); beam = new int[] {color(a.get(0).getAsString()), color(a.get(1).getAsString())}; beamWidth = a.get(2).getAsFloat(); beamLife = a.get(3).getAsFloat(); }
        else { beam = null; beamWidth = beamLife = 0; }
        if (o.has("shot")) {
            JsonObject s = o.getAsJsonObject("shot");
            shot = new Shot();
            shot.speed = num(s, "speed", 2); shot.drop = num(s, "drop", 0); shot.blast = num(s, "blast", 0); shot.smoke = flag(s, "smoke"); shot.model = text(s, "model", "bolt"); shot.color = color(text(s, "color", "FFFFFF"));
        } else { shot = null; }
        perItem = (int) num(o, "per", ammo.equals("cell") ? auto ? 25 : 4 : !ammo.equals("bullet") ? 1 : type.equals("sniper") ? 1 : type.equals("pistol") ? 2 : type.equals("heavy") ? 10 : 5);
        a = o.getAsJsonArray("craft");
        craft = new String[] {a.get(0).getAsString(), a.get(1).getAsString(), a.get(2).getAsString()};
        reloadAnim = ANIMS.get(anim); cycleAnim = "pump".equals(cycle) || "bolt".equals(cycle) ? ANIMS.get("cycle_" + cycle) : null;
        if (reloadAnim == null) { throw new IllegalStateException("no animation " + anim + " for " + id); }
    }

    private static String text(JsonObject o, String k, String d) { return o.has(k) ? o.get(k).getAsString() : d; }
    private static float num(JsonObject o, String k, float d) { return o.has(k) ? o.get(k).getAsFloat() : d; }
    private static boolean flag(JsonObject o, String k) { return o.has(k) && o.get(k).getAsBoolean(); }
    private static int color(String s) { return Integer.parseInt(s, 16); }

    public boolean single() { return reloadAnim.single; }
    public boolean scoped() { return scope != null; }
    /** Milliseconds between two shots. */
    public double gap() { return 60000.0 / rpm; }
    /** What is left of the damage that far away, 0..1. */
    public float left(double distance) { return distance <= rangeFull ? 1 : distance >= rangeEnd ? rangeLeft : (float) (1 + (rangeLeft - 1) * (distance - rangeFull) / (rangeEnd - rangeFull)); }

    /** Keyframes of the hands, one entry of anims.json. */
    public static final class Anim {
        public static final class Track { public float[] at; public float[][] v; public String[] point; }
        public final Map<String, Track> tracks = new java.util.HashMap<String, Track>();
        public final boolean single;
        public final float in, out, fill, cut, time, wait;
        public final String open, prop;
        public final float[] hold, propAt, soundAt;
        public final String[] sound;

        Anim(JsonObject o) {
            single = flag(o, "single"); in = num(o, "in", 0); out = num(o, "out", 0); fill = num(o, "fill", 1); cut = num(o, "cut", 1); time = num(o, "time", 0); wait = num(o, "wait", 0); open = text(o, "open", null);
            hold = o.has("hold") ? floats(o.getAsJsonArray("hold"), 0) : null;
            if (o.has("prop")) { JsonArray a = o.getAsJsonArray("prop"); prop = a.get(0).getAsString(); propAt = floats(a, 1); } else { prop = null; propAt = new float[0]; }
            JsonArray s = o.has("sound") ? o.getAsJsonArray("sound") : new JsonArray();
            soundAt = new float[s.size()]; sound = new String[s.size()];
            for (int i = 0; i < sound.length; i++) { soundAt[i] = s.get(i).getAsJsonArray().get(0).getAsFloat(); sound[i] = s.get(i).getAsJsonArray().get(1).getAsString(); }
            for (String k : new String[] {"gun", "mag", "bolt", "pump", "cyl", "cover", "belt", "rocket", "left", "right"}) {
                if (!o.has(k)) { continue; }
                JsonArray a = o.getAsJsonArray(k);
                Track t = new Track();
                boolean hand = k.equals("left") || k.equals("right");
                t.at = new float[a.size()]; t.v = new float[a.size()][]; t.point = hand ? new String[a.size()] : null;
                for (int i = 0; i < t.at.length; i++) { JsonArray e = a.get(i).getAsJsonArray(); t.at[i] = e.get(0).getAsFloat(); if (hand) { t.point[i] = e.get(1).getAsString(); } t.v[i] = floats(e, hand ? 2 : 1); }
                tracks.put(k, t);
            }
        }
        private static float[] floats(JsonArray a, int from) { float[] f = new float[a.size() - from]; for (int i = 0; i < f.length; i++) { f[i] = a.get(i + from).getAsFloat(); } return f; }

        /** Seconds a reload takes; with a round still in the chamber the last part is left out. */
        public float length(float reload, boolean empty) { return empty || cut >= 1 ? reload : reload * (cut + 0.13F); }
    }

    public static JsonObject json(String name) {
        try (InputStream in = GunSpec.class.getResourceAsStream("/assets/rwguns/" + name + ".json"); Reader r = new InputStreamReader(in, StandardCharsets.UTF_8)) { return new JsonParser().parse(r).getAsJsonObject(); }
        catch (java.io.IOException e) { throw new IllegalStateException("rwguns/" + name, e); }
    }

    private static final Map<String, Anim> ANIMS = new LinkedHashMap<String, Anim>();
    public static final List<GunSpec> ALL;
    private static final Map<String, GunSpec> BY_ID = new LinkedHashMap<String, GunSpec>();
    static {
        for (Map.Entry<String, JsonElement> e : json("anims").entrySet()) { if (e.getValue().isJsonObject()) { ANIMS.put(e.getKey(), new Anim(e.getValue().getAsJsonObject())); } }
        List<GunSpec> l = new ArrayList<GunSpec>();
        for (JsonElement e : json("guns").getAsJsonArray("guns")) { GunSpec g = new GunSpec(l.size(), e.getAsJsonObject()); l.add(g); BY_ID.put(g.id, g); }
        ALL = Collections.unmodifiableList(l);
    }
    public static GunSpec of(String id) { return BY_ID.get(id); }
    public static GunSpec of(int index) { return index >= 0 && index < ALL.size() ? ALL.get(index) : null; }
}
