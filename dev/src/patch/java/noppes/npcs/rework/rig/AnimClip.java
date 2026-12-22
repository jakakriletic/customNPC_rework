package noppes.npcs.rework.rig;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/**
 * One clip of an .animation.json written by tools/anim/compile.py.
 * Loaded on both sides: the server reads `length` and `events` to time the
 * attacks, the client also samples the bone tracks.
 */
public final class AnimClip {
    public final String name;
    public final float length;
    public final boolean loop;
    /** Blocks travelled per full cycle for walk clips (0 = not distance driven). */
    public final float stride;
    public final List<AnimEvent> events;
    private final List<Track> tracks = new ArrayList<>();
    /**
     * Bones that turn without end: degrees per second (x, y, z). Taken from the idle clip and driven by the
     * NPC's age alone, so walking, a changed speed or a new clip never makes a whirling weapon jump.
     */
    public final Map<String, float[]> spin;

    AnimClip(String name, JsonObject json) {
        this.name = name;
        this.length = json.has("animation_length") ? json.get("animation_length").getAsFloat() : 1;
        this.loop = json.has("loop") && json.get("loop").getAsBoolean();
        this.stride = json.has("stride") ? json.get("stride").getAsFloat() : 0;
        List<AnimEvent> list = new ArrayList<>();
        if (json.has("events")) {
            for (JsonElement e : json.getAsJsonArray("events")) list.add(new AnimEvent(e.getAsJsonObject()));
        }
        list.sort((a, b) -> Float.compare(a.time, b.time));
        this.events = Collections.unmodifiableList(list);
        Map<String, float[]> turning = new java.util.LinkedHashMap<>();
        if (json.has("spin")) {
            for (Map.Entry<String, JsonElement> e : json.getAsJsonObject("spin").entrySet()) {
                float[] rate = new float[3];
                for (int i = 0; i < 3; i++) {
                    rate[i] = e.getValue().getAsJsonArray().get(i).getAsFloat();
                    if (!(Math.abs(rate[i]) <= 7200)) throw new IllegalArgumentException("spin of " + e.getKey());
                }
                turning.put(e.getKey(), rate);
            }
        }
        this.spin = Collections.unmodifiableMap(turning);
        if (json.has("bones")) {
            for (Map.Entry<String, JsonElement> bone : json.getAsJsonObject("bones").entrySet()) {
                for (Map.Entry<String, JsonElement> ch : bone.getValue().getAsJsonObject().entrySet()) {
                    int offset = ch.getKey().equals("rotation") ? Pose.ROT
                            : ch.getKey().equals("position") ? Pose.POS
                            : ch.getKey().equals("scale") ? Pose.SCALE : -1;
                    if (offset >= 0) tracks.add(new Track(bone.getKey(), offset, ch.getValue().getAsJsonObject()));
                }
            }
        }
    }

    /** Names of the bones this clip moves. */
    public java.util.Set<String> bones() {
        java.util.Set<String> out = new java.util.TreeSet<>();
        for (Track t : tracks) out.add(t.bone);
        return out;
    }

    public int lengthTicks() {
        return Math.round(length * 20);
    }

    /** Writes this clip's values at time t (seconds) into the pose. */
    public Pose sample(float t, Pose out) {
        if (loop && length > 0) {
            t %= length;
            if (t < 0) t += length;
        }
        for (Track track : tracks) track.sample(t, out.edit(track.bone));
        return out;
    }

    boolean rotates(String bone) {
        for (Track track : tracks) {
            if (track.offset == Pose.ROT && track.bone.equals(bone)) return true;
        }
        return false;
    }

    /**
     * Adds the endless turning of this (idle) clip to a pose. time: the NPC's age in seconds.
     */
    public void turn(Pose pose, float time) {
        for (Map.Entry<String, float[]> e : spin.entrySet()) {
            float[] v = pose.edit(e.getKey());
            for (int i = 0; i < 3; i++) v[Pose.ROT + i] += angle(e.getValue()[i], time);
        }
    }

    /**
     * Before an action clip is laid over the pose: a turning bone that the action also turns is given an
     * equal angle from which the fade goes on in the turning direction, both into the action and out of it.
     * at: seconds into the action, time: the NPC's age in seconds, fadeIn and fadeOut: lengths of the fades.
     */
    public void meet(AnimClip action, Pose pose, float at, float time, float fadeIn, float fadeOut) {
        if (spin.isEmpty()) return;
        Pose target = null;
        for (Map.Entry<String, float[]> e : spin.entrySet()) {
            if (!action.rotates(e.getKey())) continue;
            if (target == null) target = new Pose();
            boolean leaving = at > action.length - fadeOut;
            float from = leaving ? action.length - fadeOut : 0;
            target.bones.clear();
            action.sample(leaving ? action.length : 0, target);
            for (int i = 0; i < 3; i++) {
                float rate = e.getValue()[i];
                if (rate == 0) continue;
                float goal = target.get(e.getKey())[Pose.ROT + i];
                float start = angle(rate, time - at + from);
                // it goes on turning while it fades in, so it has to start that much farther back
                float lead = leaving ? 0 : rate * fadeIn;
                pose.edit(e.getKey())[Pose.ROT + i] = meeting(start, goal - lead, rate, leaving) + rate * (at - from);
            }
        }
    }

    /** start plus whole turns: just behind goal (arriving) or just ahead of it (leaving), seen along rate. */
    static float meeting(float start, float goal, float rate, boolean leaving) {
        float ahead = (start - goal) % 360;
        if (rate > 0 != leaving) {
            if (ahead > 0) ahead -= 360;    // turning up into it, or turning down out of it
        } else if (ahead < 0) {
            ahead += 360;
        }
        return goal + ahead;
    }

    private static float angle(float rate, float time) {
        return (float) ((double) rate * time % 360);
    }

    /** Sample one baked root-space marker without allocating a complete pose on the server. */
    boolean samplePosition(String bone, float t, float[] out) {
        for (Track track : tracks) {
            if (track.offset == Pose.POS && track.bone.equals(bone)) {
                track.sample(loop && length > 0 ? t % length : t, out);
                return true;
            }
        }
        return false;
    }

    /** Events with from < time <= to (a loop wraps around). */
    public void eventsBetween(float from, float to, List<AnimEvent> out) {
        if (to <= from) return;
        if (loop && length > 0 && to - from < length) {
            float a = from % length, b = to % length;
            if (a < 0) a += length;
            if (b < 0) b += length;
            if (a <= b) collect(a, b, out);
            else {
                collect(a, length, out);
                collect(-1, b, out);
            }
            return;
        }
        collect(from, to, out);
    }

    private void collect(float from, float to, List<AnimEvent> out) {
        for (AnimEvent e : events) {
            if (e.time > from && e.time <= to) out.add(e);
        }
    }

    private static final class Track {
        final String bone;
        final int offset;
        final float[] times;
        final float[][] values;
        final String[] easing;

        Track(String bone, int offset, JsonObject keys) {
            this.bone = bone;
            this.offset = offset;
            List<Map.Entry<String, JsonElement>> entries = new ArrayList<>(keys.entrySet());
            entries.sort((a, b) -> Float.compare(Float.parseFloat(a.getKey()), Float.parseFloat(b.getKey())));
            times = new float[entries.size()];
            values = new float[entries.size()][3];
            easing = new String[entries.size()];
            for (int i = 0; i < entries.size(); i++) {
                times[i] = Float.parseFloat(entries.get(i).getKey());
                JsonElement v = entries.get(i).getValue();
                JsonElement vec = v.isJsonObject() ? v.getAsJsonObject().get("vector") : v;
                for (int a = 0; a < 3; a++) values[i][a] = vec.getAsJsonArray().get(a).getAsFloat();
                if (v.isJsonObject() && v.getAsJsonObject().has("easing")) {
                    easing[i] = v.getAsJsonObject().get("easing").getAsString();
                }
            }
        }

        void sample(float t, float[] out) {
            int n = times.length;
            float[] v;
            if (t <= times[0]) v = values[0];
            else if (t >= times[n - 1]) v = values[n - 1];
            else {
                int low = 0, i = n - 1;     // the first key at or after t
                while (i - low > 1) {
                    int mid = (low + i) >>> 1;
                    if (times[mid] < t) low = mid; else i = mid;
                }
                float span = times[i] - times[i - 1];
                float k = span <= 0 ? 1 : Easing.apply(easing[i], (t - times[i - 1]) / span);
                float[] a = values[i - 1], b = values[i];
                out[offset] = a[0] + (b[0] - a[0]) * k;
                out[offset + 1] = a[1] + (b[1] - a[1]) * k;
                out[offset + 2] = a[2] + (b[2] - a[2]) * k;
                return;
            }
            out[offset] = v[0];
            out[offset + 1] = v[1];
            out[offset + 2] = v[2];
        }
    }
}
