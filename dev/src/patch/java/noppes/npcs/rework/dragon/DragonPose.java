package noppes.npcs.rework.dragon;

import noppes.npcs.rework.rig.Pose;

/**
 * M28: how the dragon holds himself, worked out anew for every picture: nothing here is a recorded clip. Angles in degrees, seen from himself:
 * x up, y to the left, z the right side up. No game classes, so a preview can draw it too.
 */
public final class DragonPose {
    public static final int NECK = 7, TAIL = 11;
    /** What he does with his body besides moving. */
    public static final int NONE = 0, BITE = 1, CLAW = 2, TAIL_SWEEP = 3, ROAR = 4, STOMP = 5, BUFFET = 6, SNATCH = 7;
    /** Length of each in ticks. */
    public static final int[] LENGTH = {0, 18, 20, 26, 46, 24, 26, 20};
    /** The tick at which it strikes. */
    public static final int[] STRIKES = {0, 8, 9, 13, 12, 11, 12, 8};

    /** 1 in the air, 0 on his feet. */
    public float fly;
    /** 1 wings open, 0 folded. */
    public float open;
    /** Beat of the wings (radians) and how strong it is. */
    public float beat, flap;
    /** 1 falling on somebody with wings laid back; 1 standing in the air. */
    public float dive, hover;
    /** Nose up; right side up. */
    public float pitch, roll;
    /** Steps (radians) and how far they reach, 0..1. */
    public float step, stride;
    /** 1 asleep; 1 dead. */
    public float sleep, dead;
    /** Where the head looks, against the body. */
    public float headYaw, headPitch;
    public float jaw, light, breath;
    /** Seconds, for whatever breathes and trembles. */
    public float time;
    public int act;
    /** 0..1 through the act. */
    public float at;
    /** Bend of every joint behind the turn of his body: he flies like a rope. */
    public final float[] neckYaw = new float[NECK], neckPitch = new float[NECK], tailYaw = new float[TAIL], tailPitch = new float[TAIL];

    private static final float[] NECK_STANDS = {20, 19, 14, 3, -13, -21, -22}, NECK_FLIES = {9, 8, 3, -2, -5, -6, -7}, NECK_HOVERS = {17, 19, 10, -9, -22, -26, -25}, NECK_SLEEPS = {-7, -6, -3, 0, 4, 5, 7};
    private static final float[] TAIL_STANDS = {10, 7, 3, 0, -3, -4, -5, -4, -3, -2, -1};
    private Pose p;

    /** Between two of his moments. */
    public void between(DragonPose a, DragonPose b, float t) {
        fly = mix(a.fly, b.fly, t); open = mix(a.open, b.open, t); beat = mix(a.beat, b.beat, t); flap = mix(a.flap, b.flap, t); dive = mix(a.dive, b.dive, t); hover = mix(a.hover, b.hover, t);
        pitch = mix(a.pitch, b.pitch, t); roll = mix(a.roll, b.roll, t); step = mix(a.step, b.step, t); stride = mix(a.stride, b.stride, t); sleep = mix(a.sleep, b.sleep, t); dead = mix(a.dead, b.dead, t);
        headYaw = mix(a.headYaw, b.headYaw, t); headPitch = mix(a.headPitch, b.headPitch, t); jaw = mix(a.jaw, b.jaw, t); light = mix(a.light, b.light, t); breath = mix(a.breath, b.breath, t);
        time = mix(a.time, b.time, t); act = b.act; at = a.act == b.act && a.at <= b.at ? mix(a.at, b.at, t) : b.at;
        for (int i = 0; i < NECK; i++) { neckYaw[i] = mix(a.neckYaw[i], b.neckYaw[i], t); neckPitch[i] = mix(a.neckPitch[i], b.neckPitch[i], t); }
        for (int i = 0; i < TAIL; i++) { tailYaw[i] = mix(a.tailYaw[i], b.tailYaw[i], t); tailPitch[i] = mix(a.tailPitch[i], b.tailPitch[i], t); }
    }

    private static final double[][] CHAIN = {{0, 26, 2}, {0, 28.5, -11}, {0, 28.5, -18}, {0, 28.5, -25}, {0, 28.5, -32}, {0, 28.5, -39}, {0, 28.5, -46}, {0, 28.5, -53}, {0, 28.5, -60}};
    private static final String[] LINKS = {"body", "neck1", "neck2", "neck3", "neck4", "neck5", "neck6", "neck7", "head"};
    /** A point given on the head at rest (pixels, he looks to -z), where it is in this pose. */
    public static double[] onHead(Pose p, double x, double y, double z) {
        for (int i = LINKS.length - 1; i >= 0; i--) {
            float[] c = p.get(LINKS[i]); double[] v = CHAIN[i];
            x -= v[0]; y -= v[1]; z -= v[2];
            double a = Math.toRadians(-c[Pose.ROT]), s = Math.sin(a), k = Math.cos(a), t = y * k - z * s; z = y * s + z * k; y = t;
            a = Math.toRadians(-c[Pose.ROT + 1]); s = Math.sin(a); k = Math.cos(a); t = x * k + z * s; z = -x * s + z * k; x = t;
            a = Math.toRadians(c[Pose.ROT + 2]); s = Math.sin(a); k = Math.cos(a); t = x * k - y * s; y = x * s + y * k; x = t;
            x += v[0] - c[Pose.POS]; y += v[1] + c[Pose.POS + 1]; z += v[2] + c[Pose.POS + 2];
        }
        return new double[] {x, y, z};
    }

    private static float mix(float a, float b, float t) { return a + (b - a) * t; }
    private static float sin(double a) { return (float) Math.sin(a); }
    private static float cos(double a) { return (float) Math.cos(a); }
    public static float ease(float t) { t = Math.max(0, Math.min(1, t)); return t * t * (3 - 2 * t); }
    /** 0 before a and after d, 1 between b and c. */
    public static float hill(float t, float a, float b, float c, float d) { return t <= a || t >= d ? 0 : t < b ? ease((t - a) / (b - a)) : t <= c ? 1 : ease((d - t) / (d - c)); }

    private void turn(String bone, float x, float y, float z) { float[] a = p.edit(bone); a[Pose.ROT] -= x; a[Pose.ROT + 1] -= y; a[Pose.ROT + 2] += z; }
    private void move(String bone, float x, float y, float z) { float[] a = p.edit(bone); a[Pose.POS] -= x; a[Pose.POS + 1] += y; a[Pose.POS + 2] += z; }
    private void size(String bone, float x, float y, float z) { float[] a = p.edit(bone); a[Pose.SCALE] = x; a[Pose.SCALE + 1] = y; a[Pose.SCALE + 2] = z; }

    public void apply(Pose pose) {
        p = pose;
        float ground = 1 - fly, awake = 1 - sleep, alive = 1 - dead;
        float bite = act == BITE ? 1 : 0, claw = act == CLAW ? 1 : 0, sweep = act == TAIL_SWEEP ? 1 : 0, roar = act == ROAR ? hill(at, 0, .22F, .75F, 1) : 0;
        float stomp = act == STOMP ? 1 : 0, snatch = act == SNATCH ? hill(at, 0, .35F, .6F, 1) : 0;
        float buffet = act == BUFFET ? 1 : 0;
        float calm = sin(time * 1.7) * alive;

        // ---- body
        float lift = -sin(beat) * flap * fly * 3.4F;
        float rear = stomp * (hill(at, 0, .3F, .38F, .5F) * 26 - hill(at, .42F, .5F, .55F, .8F) * 7) + buffet * hill(at, 0, .25F, .7F, 1) * 20 + roar * 9 * ground;
        float up = pitch * fly + hover * 27 + rear;
        turn("body", up, 0, roll * fly + dead * ground * 14);
        move("body", 0, lift - sleep * 15F * ground - 1.4F * ground * awake - dead * 14 * ground + calm * .35F * ground + sin(step * 2) * .7F * stride * ground + rear * .16F, 0);
        if (ground > 0) { turn("body", 0, sin(step) * 2.5F * stride * ground, cos(step) * 2 * stride * ground); }
        turn("hips", -hover * 8 - rear * .5F + sin(beat - .6) * flap * fly * 3, -sin(step) * 4 * stride * ground, 0);
        turn("body", sweep * 0, sweep * (hill(at, 0, .3F, .35F, .55F) * -24 + hill(at, .4F, .6F, .7F, 1) * 30), 0);

        // ---- neck: a bow that keeps the head level, then the joints that lag behind, then where he looks
        float thrust = bite * (hill(at, 0, .25F, .3F, .42F) * -1 + hill(at, .3F, .46F, .55F, 1) * 1.25F);
        for (int i = 0; i < NECK; i++) {
            float f = (i + 1F) / NECK, rest = mix(NECK_FLIES[i], NECK_HOVERS[i], hover);
            float stand = mix(NECK_STANDS[i], NECK_SLEEPS[i], Math.max(sleep, dead));
            float x = mix(stand, rest, fly) - (up - pitch * fly) / NECK * .85F - pitch * fly / NECK * .3F, y = neckYaw[i];
            x += neckPitch[i] * fly + (headPitch / NECK) * (.55F + .9F * f) * awake * alive;
            y += headYaw / NECK * (.7F + .6F * f) * awake * alive;
            x += -NECK_STANDS[i] * .75F * Math.max(0, thrust) * (.4F + ground * .6F) + NECK_STANDS[i] * .5F * Math.max(0, -thrust);
            x += roar * (i < 4 ? 5 : -1) + sin(time * 34 + i) * roar * .5F;
            x += sin(time * 1.7 - i * .5) * .9F * alive + sin(beat - .5 - i * .35) * flap * fly * 2.6F;
            y += sin(time * .7 - i * .45) * 1.6F * alive * awake * (1 - breath) + sleep * 21 + dead * 9;
            y += sin(time * 9 - i * .6) * breath * .7F;
            turn("neck" + (i + 1), x, y, sleep * ground * 0);
        }
        turn("head", -breath * 4 + thrust * 6 + roar * 6, headYaw * .12F * awake + sin(time * 26) * roar * 2, -neckYaw[NECK - 1] + bite * hill(at, .3F, .5F, .6F, 1) * 12 + dead * 25);
        float gape = Math.max(Math.max(jaw, breath * .92F), Math.max(roar, bite * hill(at, .05F, .3F, .42F, .52F)));
        turn("jaw", -gape * 34 - calm * .8F - dead * 9, 0, 0);
        float eye = alive * (sleep > .5F ? .12F : 1) * (sin(time * .83) > .992F ? .1F : 1);
        size("eyes", 1, eye < .3F ? Math.max(.02F, eye) : 1, eye <= 0 ? .02F : 1);

        // ---- the cold rises through his throat before he breathes it
        for (int i = 0; i < NECK; i++) {
            float at = light * (NECK + 3) - i, l = Math.max(0, Math.min(1, at));
            float beatIt = 1 + .05F * sin(time * 30 - i);
            size("light" + (i + 1), l < .02F ? 0 : (.96F + .05F * l) * beatIt, l < .02F ? 0 : (.96F + .05F * l) * beatIt, l < .02F ? 0 : l);
        }

        // ---- tail
        for (int i = 0; i < TAIL; i++) {
            float k = i / (TAIL - 1F);
            float x = mix(TAIL_STANDS[i] * (1 - sleep * .6F) - (i == 0 ? sleep * -4 : 0), 1.2F, fly) - hover * (i < 5 ? 5 : -3) + (i < 3 ? pitch * -.1F * fly : 0) - rear * (i < 4 ? .27F : -.05F) * ground;
            float y = tailYaw[i] + sin(time * 1.15 - i * .42) * (2 + 3.4F * k) * alive * (1 - sleep * .8F) + sin(step - i * .5) * 4 * stride * ground;
            y += sleep * 17 + dead * 5;
            y += sweep * (hill(at, 0, .3F, .36F, .55F) * -10 + hill(at, .38F, .58F, .72F, 1) * 19);
            x += tailPitch[i] * fly + sin(beat - 1.1 - i * .32) * flap * fly * 2.8F + sweep * hill(at, .1F, .4F, .7F, 1) * (i < 3 ? -3 : 1);
            turn("tail" + (i + 1), x, y, 0);
        }

        // ---- legs
        float tuck = fly * (1 - hover * .55F) * (1 - snatch);
        for (int s = -1; s <= 1; s += 2) {
            String q = s > 0 ? "_r" : "_l";
            float a = step + (s > 0 ? 0 : (float) Math.PI), front = sin(a) * stride * ground, raise = Math.max(0, cos(a)) * stride * ground, behind = sin(a + Math.PI) * stride * ground, raise2 = Math.max(0, cos(a + Math.PI)) * stride * ground;
            float hit = claw * (s > 0 ? 1 : 0), wind = hit * hill(at, 0, .28F, .36F, .48F), blow = hit * hill(at, .36F, .5F, .6F, 1);
            float hang = snatch * 1F + hover * .3F;
            turn("arm" + q, front * 27 - tuck * 62 + hang * 28 + wind * 50 - 14 * ground * awake + blow * 38 - rear * .9F * ground + stomp * hill(at, 0, .3F, .38F, .5F) * 42 - sleep * 62, 0, s * (wind * 34 - blow * 12 + sleep * 16) + dead * s * 30);
            turn("fore" + q, raise * -34 + 22 * ground * awake + tuck * 100 - hang * 10 + wind * -46 - blow * 14 - stomp * hill(at, 0, .3F, .38F, .5F) * 40 + sleep * 145 - dead * 40, 0, 0);
            turn("hand" + q, raise * -12 - 8 * ground * awake - tuck * 62 + hang * -38 - front * 20 + wind * 40 + blow * 26 - sleep * 85, 0, 0);
            turn("leg" + q, behind * 25 - tuck * 66 - hover * 24 + hang * 12 - rear * .9F * ground + 24 * ground * awake + sleep * 64, 0, s * (sleep * 12 + dead * 26));
            turn("shin" + q, -raise2 * 30 - 46 * ground * awake - tuck * 34 - hover * 12 + sleep * -148 + fly * 20, 0, 0);
            turn("foot" + q, raise2 * 22 + 22 * ground * awake - behind * 18 - tuck * 46 - hover * 40 + sleep * 84, 0, 0);
        }

        // ---- wings
        float spread = open, folded = 1 - spread;
        float fan = buffet * hill(at, 0, .15F, .85F, 1), k = flap * fly + fan, b = beat + fan * at * 18;
        for (int s = -1; s <= 1; s += 2) {
            String q = s > 0 ? "_r" : "_l";
            float upstroke = Math.max(0, cos(b)) * k, tremble = sin(time * 13 + s) * .7F * fly * (1 - flap);
            // Down hard, up with the elbow bent; the outer parts follow later.
            float one = sin(b) * (sin(b) > 0 ? 44 : 34) * k + (1 - k) * (11 + 2.5F * sin(time * 1.3)) * fly + hover * 8 + roar * 26 * ground * spread;
            float two = sin(b - .95) * 30 * k - (1 - k) * 5 * fly - roar * 10 * ground * spread, three = sin(b - 1.75) * 26 * k - (1 - k) * 5 * fly;
            float back = dive * 44 + upstroke * 9 - hover * 6 * sin(b);
            float roost = ground * (1 - folded);
            turn("wing" + q, 0, -s * (back * spread + folded * 62 - roost * 4), s * (one * spread + folded * 34 + roost * 16 + tremble - dead * 24 - sleep * 14));
            turn("elbow" + q, 0, s * (spread * (dive * 34 + upstroke * 16) + folded * 137), s * (two * spread + folded * 4 - dead * 12));
            turn("wrist" + q, 0, -s * (spread * (dive * 52 + upstroke * 15) + folded * 159), s * (three * spread * .7F));
            for (int i = 1; i <= 4; i++) {
                // Folded and in a dive the fingers close like a fan, one over the other.
                float shut = Math.max(folded, dive * .52F);
                float to = new float[] {0, 22, 44, 66}[i - 1];
                turn("finger" + i + q, 0, s * to * shut, s * three * spread * (.55F - .07F * i));
                if (i < 4) { float thin = 1 - shut * .8F; size("finger" + i + q, 1, 1, thin); }
            }
            size("skin1" + q, 1, 1, 1 - .72F * folded);
            size("skin2" + q, 1 - .1F * folded, 1, 1 - .84F * folded - .3F * dive);
        }
    }
}
