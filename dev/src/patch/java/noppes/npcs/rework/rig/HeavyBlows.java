package noppes.npcs.rework.rig;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Map;

/** Adapt stock attacks on both sides when reading raw packs, including older installations.
 * The wire still carries the original data. No edits to worlds, saved NPCs or pack files. */
public final class HeavyBlows {
    private HeavyBlows() {}

    // Existing clones carry their own dust timers. Only match the original Teptac table.
    private static final String OLD = "var LANDS = { smash: [15], pound: [10, 21, 33], quake: [18], trample: [13], leap: [23] };";
    private static final String NEW = "var LANDS = { smash: [20], pound: [23], quake: [24], trample: [13], leap: [23] };";

    public static String legacyTimers(String code) {
        return code.contains(OLD) && code.contains("teptac_rage") ? code.replace(OLD, NEW) : code;
    }

    static void apply(String model, JsonObject clips) {
        if ("mysterious_man".equals(model) && clips.has("cast_bolt") && clips.has("cast_volley")) {
            // Old clone scripts can still request the volley by name.
            clips.add("cast_volley", clips.get("cast_bolt"));
        }
        boolean knight = "gorgon".equals(model);
        if (!knight && !"teptac".equals(model)) { return; }
        // Old impact, new impact, end of lift, new duration, damage multiplier.
        if (knight) {
            strike(clips, "pound", 1.68, 1.05, 1.50, 2.15, 2.25);
            strike(clips, "smash", .68, .90, .50, 1.80, 1.95);
            strike(clips, "sweep", .58, .80, .46, 1.65, 1.40);
            strike(clips, "upper", .62, .85, .50, 1.85, 1.55);
            strike(clips, "leap", 1.05, 1.05, .65, 2.10, 2.15);
        } else {
            strike(clips, "pound", 1.65, 1.15, 1.42, 2.35, 2.20);
            strike(clips, "smash", .75, 1.00, .56, 1.95, 1.95);
            strike(clips, "quake", .90, 1.20, .62, 2.20, 1.60);
            strike(clips, "sweep", .68, .90, .55, 1.85, 1.35);
            strike(clips, "leap", 1.15, 1.15, .75, 2.30, 2.15);
        }
    }

    private static void strike(JsonObject clips, String name, double hit, double impact,
                               double raised, double length, double damage) {
        if (!clips.has(name)) { return; }
        JsonObject clip = clips.getAsJsonObject(name);
        if (!clip.has("events") || !clip.has("bones") || !clip.has("animation_length")) { return; }
        double end = clip.get("animation_length").getAsDouble();
        JsonArray events = clip.getAsJsonArray("events");
        boolean pound = "pound".equals(name);
        int hits = 0;
        double last = -1;
        for (JsonElement element : events) {
            JsonObject e = element.getAsJsonObject();
            if ("hit".equals(e.get("type").getAsString())) { hits++; last = e.get("t").getAsDouble(); }
        }
        if (last != hit || end <= hit || end >= length || (pound ? hits < 2 : hits != 1)) { return; }

        // Keep the anticipation and follow-through long. The downward stroke and airborne
        // part of a leap keep their real speed. For pound keep only the final overhead arc.
        for (Map.Entry<String, JsonElement> bone : clip.getAsJsonObject("bones").entrySet()) {
            for (Map.Entry<String, JsonElement> channel : bone.getValue().getAsJsonObject().entrySet()) {
                if (!channel.getValue().isJsonObject()) { continue; }
                JsonObject track = new JsonObject();
                for (Map.Entry<String, JsonElement> frame : channel.getValue().getAsJsonObject().entrySet()) {
                    double t = Double.parseDouble(frame.getKey());
                    if (pound && t > 0 && t < raised) { continue; }
                    track.add(Double.toString(time(t, raised, hit, impact, end, length)), frame.getValue());
                }
                channel.setValue(track);
            }
        }
        JsonArray kept = new JsonArray();
        for (JsonElement element : events) {
            JsonObject e = element.getAsJsonObject();
            double t = e.get("t").getAsDouble();
            if (pound && t > .15 && t < hit) { continue; }
            e.addProperty("t", time(t, raised, hit, impact, end, length));
            switch (e.get("type").getAsString()) {
                case "hit":
                    e.addProperty("damage", damage);
                    amplify(e, "knockback", 1.22);
                    if (pound) { e.addProperty("id", "pound"); }
                    break;
                case "sound":
                    if (t >= raised) { amplify(e, "pitch", .85); }
                    break;
                case "camera_shake": amplify(e, "strength", 1.15); break;
                default: break;
            }
            kept.add(e);
        }
        clip.add("events", kept);
        clip.addProperty("animation_length", length);
    }

    private static double time(double t, double raised, double hit, double impact, double end, double length) {
        if (t <= raised) { return t * (raised + impact - hit) / raised; }
        if (t <= hit) { return impact - (hit - t); }
        return impact + (t - hit) * (length - impact) / (end - hit);
    }

    private static void amplify(JsonObject e, String key, double factor) {
        if (e.has(key)) { e.addProperty(key, factor * e.get(key).getAsDouble()); }
    }
}
