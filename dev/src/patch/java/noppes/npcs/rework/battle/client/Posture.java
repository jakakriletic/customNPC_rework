package noppes.npcs.rework.battle.client;

import noppes.npcs.rework.battle.BattleNet;
import noppes.npcs.rework.battle.Tempo;

/** One man in a battle as the client sees him: his stance, the move he makes, and the angles of this frame. */
final class Posture {
    final int id;
    /** What was sent last, and when (client ticks). */
    int stance = -1, heard;
    Baked hold, move;
    float moveAt;
    private float changedAt = -100, fade = 4;
    /** Angles when the last change came: the new ones grow out of them. */
    private final float[] from = new float[Baked.SIZE], now = new float[Baked.SIZE], tmp = new float[Baked.SIZE];
    private int frame = -1;
    /** How much of the battle is in him, 0 = plain NPC. */
    float weight;

    // ---- ready for the models: radians and pixels
    /** Pivot (3) and angles (3) of body, right arm, left arm. */
    final float[] body = new float[6], armR = new float[6], armL = new float[6], neck = new float[3];
    float headX, headY, headZ, legRX, legRY, legRZ, legLX, legLY, legLZ, sink;
    boolean armRSays, armLSays;
    /** Number of the arms that are a pike; degrees above level, to his right, pixels thrust forward. */
    static final int PIKE = 6;
    final float[] pike = {88, 0, 0};
    private float pikeAt = -1;

    /** His own measure: the same as on the server. */
    private final float tempo;

    Posture(int id) { this.id = id; tempo = Tempo.of(id); }

    float[] angles() { return now; }

    private void change(float time, float fade) {
        if (frame >= 0) { System.arraycopy(now, 0, from, 0, from.length); } else { java.util.Arrays.fill(from, 0); }
        changedAt = time; this.fade = fade;
    }

    void stance(int code, Baked clip, float time) {
        if (code == stance) { return; }
        stance = code;
        if (clip == hold) { return; }
        if (move == null || into(time) < 0) { change(time, 6); }
        hold = clip;
    }

    void move(Baked clip, float time) {
        change(time, clip.kind.equals("hurt") || clip.kind.equals("block") ? 1.6f : 3f);
        move = clip; moveAt = time;
    }

    /** Seconds into his move, or -1. */
    float into(float time) { return move == null || (time - moveAt) * tempo > move.length * 20 ? -1 : (time - moveAt) / 20 * tempo; }

    boolean over(float time) { return stance <= 7 && move == null && time - changedAt > 6; }

    /** Angles of this frame; time in client ticks with the part of a tick. */
    void compute(int frame, float time) {
        if (frame == this.frame) { return; }
        if (hold != null) { hold.sample(time / 20 * tempo + id * 0.377f, now); } else { java.util.Arrays.fill(now, 0); }
        float in = into(time);
        if (move != null && in < 0) { move = null; }
        if (move != null) {
            move.sample(in, tmp);
            // Behind a shield one strikes past its edge: it stays before him, unless it is the weapon itself.
            if ((stance & 7) == 1 && tmp[Baked.SAYS + Baked.ARM_L] > 0 && now[Baked.SAYS + Baked.ARM_L] > 0 && !move.sound.equals("bash") && (move.kind.equals("attack") || move.kind.equals("charge"))) {
                for (int c = Baked.ARM_L * 3; c < Baked.ARM_L * 3 + 3; c++) { tmp[c] += (now[c] - tmp[c]) * 0.75f; }
            }
            // The last quarter of a second belongs to the stance again.
            float left = (move.length - in) / 0.25f, w = left >= 1 ? 1 : left * left * (3 - 2 * left);
            if (move.kind.equals("cheer") && in < 0.25f) { w = Math.min(w, in / 0.25f); }
            mix(now, tmp, w, now);
        }
        float k = (time - changedAt) / fade;
        if (k < 1) { k = Math.max(0, k); mix(from, now, k * k * (3 - 2 * k), now); }
        this.frame = frame;
        ready();
        if ((stance & 7) == PIKE) { pike(time, in); }
    }

    /** It comes down slowly with the rank; a thrust and a parry are added to that. */
    private void pike(float time, float in) {
        int c = Baked.HAND_R * 3;
        float up = 88, side = 0;
        if (hold != null) { hold.sample(time / 20 * tempo + id * 0.377f, tmp); if (tmp[Baked.SAYS + Baked.HAND_R] > 0) { up = tmp[c]; side = tmp[c + 1]; } }
        float k = pikeAt < 0 ? 1 : 1 - (float) Math.exp(-Math.max(0, time - pikeAt) / 5);
        pikeAt = time;
        calm[0] += (up - calm[0]) * k; calm[1] += (side - calm[1]) * k;
        pike[0] = calm[0]; pike[1] = calm[1]; pike[2] = 0;
        if (move != null && in >= 0 && move.name.startsWith("pike")) { move.sample(in, tmp); pike[0] += tmp[c]; pike[1] += tmp[c + 1]; pike[2] = tmp[c + 2]; }
    }
    private final float[] calm = {88, 0};

    /** out = a towards b by w; a bone only one of them moves comes and goes by its share. */
    private static void mix(float[] a, float[] b, float w, float[] out) {
        for (int bone = 0; bone < 9; bone++) {
            float sa = a[Baked.SAYS + bone], sb = b[Baked.SAYS + bone];
            for (int c = bone * 3; c < bone * 3 + 3; c++) {
                float va = a[c], vb = b[c];
                boolean additive = bone == Baked.LEG_R || bone == Baked.LEG_L || bone == Baked.ROOT || bone == Baked.HEAD;
                if (!additive) { if (sa == 0) { va = vb; } else if (sb == 0) { vb = va; } }
                if (bone == Baked.ROOT) { while (vb - va > 180) { va += 360; } while (vb - va < -180) { va -= 360; } }
                out[c] = va + (vb - va) * w;
            }
            out[Baked.SAYS + bone] = sa + (sb - sa) * w;
        }
        for (int c = Baked.POS; c < Baked.POS + 3; c++) { out[c] = a[c] + (b[c] - a[c]) * w; }
    }

    private static final float RAD = (float) (Math.PI / 180), WAIST = 12;

    /** Shoulders and neck ride on the torso that bends at the waist; the vanilla model has them nailed to the world. */
    private void ready() {
        float[] t = Turn.matrix(now[3] * RAD, now[4] * RAD, now[5] * RAD, Turn.A);
        body[0] = -WAIST * t[1]; body[1] = WAIST - WAIST * t[4]; body[2] = -WAIST * t[7];
        body[3] = now[3] * RAD; body[4] = now[4] * RAD; body[5] = now[5] * RAD;
        neck[0] = body[0]; neck[1] = body[1]; neck[2] = body[2];
        arm(t, -5, Baked.ARM_R, armR); arm(t, 5, Baked.ARM_L, armL);
        legRX = now[15] * RAD; legRY = now[16] * RAD; legRZ = now[17] * RAD;
        legLX = now[18] * RAD; legLY = now[19] * RAD; legLZ = now[20] * RAD;
        // Legs apart: the hips come down until the longer one stands.
        float r = (float) (Math.cos(legRX) * Math.cos(legRZ)), l = (float) (Math.cos(legLX) * Math.cos(legLZ));
        sink = 12 * (1 - Math.max(0.2f, Math.max(r, l)));
        headX = now[6] * RAD; headY = now[7] * RAD; headZ = now[8] * RAD;
    }

    private void arm(float[] t, float side, int bone, float[] out) {
        out[0] = t[0] * side - 10 * t[1]; out[1] = WAIST + t[3] * side - 10 * t[4]; out[2] = t[6] * side - 10 * t[7];
        float[] a = Turn.matrix(now[bone * 3] * RAD, now[bone * 3 + 1] * RAD, now[bone * 3 + 2] * RAD, Turn.B);
        Turn.angles(Turn.times(t, a, Turn.C), out, 3);
    }
}
