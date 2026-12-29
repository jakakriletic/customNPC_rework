package noppes.npcs.rework.battle.client;

import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ITickableSound;
import net.minecraft.client.audio.PositionedSound;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.audio.ISound;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import noppes.npcs.CustomNpcs;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.battle.BattleNet;
import noppes.npcs.rework.battle.Tempo;

/**
 * What a battle sounds like. The game has 28 channels: a thousand men hitting each other would use them up in one tick.
 * So one hears the blows near one's ear one by one, a few per tick, and all the rest as the din of the crowd: three
 * endless sounds (close, far, running men) whose loudness follows how many fight and how far away they are.
 */
final class BattleSounds {
    private static final Random RND = new Random();
    /** Blows that are heard one by one: at most this many per tick and within this many blocks. */
    private static final int PER_TICK = 2;
    /** Places among the 28 of the game: for our single sounds, and for the game's own sounds of the fighters. */
    private static final int OURS = 13, THEIRS = 6;
    private static final int[] ends = new int[OURS], theirs = new int[THEIRS];
    private static int stepAt;

    /** Takes a place for so many ticks; false: all are taken. */
    private static boolean place(int[] places, int ticks) {
        for (int i = 0; i < places.length; i++) { if (places[i] <= BattleClient.ticks) { places[i] = BattleClient.ticks + ticks; return true; } }
        return false;
    }
    private static int lasts(String name) {
        switch (name) {
            case "swing": case "hit": return 7;
            case "swing_heavy": case "shield": case "hit_hard": return 12;
            case "clang": case "drop": case "fall": return 20;
            default: return 32;
        }
    }
    private static final double NEAR = 22;
    private static int left, voices, others, volleyAt, hornAt, gladAt;
    private static Loop din, far, rush;
    private static double fight, distant, running;
    private static double fx, fy, fz;

    private BattleSounds() { }

    private static float loud() { return Math.max(0, Math.min(200, CustomNpcs.RwBattleSound)) / 100f; }

    /** An endless sound that follows the listener's side of the battle. */
    private static final class Loop extends PositionedSound implements ITickableSound {
        double want; boolean done; private float now = 0.001f;
        Loop(String name) { super(new ResourceLocation("rwbattle", name), SoundCategory.HOSTILE); repeat = true; repeatDelay = 0; volume = 0.001f; pitch = 1; attenuationType = ISound.AttenuationType.NONE; }
        @Override public boolean isDonePlaying() { return done; }
        @Override public void update() {
            now += ((float) want * loud() - now) * 0.06f;
            volume = Math.max(0.0005f, now);
            Entity e = Minecraft.getMinecraft().getRenderViewEntity();
            if (e != null) {
                // From the direction of the battle, but always as loud as it should be: placed two blocks away.
                double dx = fx - e.posX, dy = fy - e.posY, dz = fz - e.posZ, d = Math.max(0.1, Math.sqrt(dx * dx + dy * dy + dz * dz)), k = Math.min(2, d * 0.1) / d;
                xPosF = (float) (e.posX + dx * k); yPosF = (float) (e.posY + e.getEyeHeight() + dy * k); zPosF = (float) (e.posZ + dz * k);
            }
            if (want < 0.004 && now < 0.006f) { done = true; }
        }
    }

    private static Loop loop(Loop l, String name, double want) {
        if (l != null && (l.done || !Minecraft.getMinecraft().getSoundHandler().isSoundPlaying(l) && l.now > 0.02f)) { l.done = true; l = null; }
        if (l == null) {
            if (want < 0.02) { return null; }
            l = new Loop(name);
            Minecraft.getMinecraft().getSoundHandler().playSound(l);
        }
        l.want = want;
        return l;
    }

    static boolean playing() { return din != null || far != null || rush != null; }

    static void stop() {
        for (Loop l : new Loop[] {din, far, rush}) { if (l != null) { l.done = true; } }
        din = far = rush = null;
        SWINGS.clear();
    }

    static void tick() {
        left = PER_TICK; others = 2;
        if (voices > 0 && BattleClient.ticks % 5 == 0) { voices--; }
        Entity me = Minecraft.getMinecraft().getRenderViewEntity();
        if (me == null || loud() == 0) { stop(); return; }
        swings();
        if (BattleClient.ticks % 5 == 0) {
            double near = 0, away = 0, run = 0, x = 0, y = 0, z = 0, w = 0;
            for (Posture p : BattleClient.MEN.values()) {
                int kind = BattleNet.kind(p.stance);
                if (p.stance < 0 || kind == BattleNet.NONE) { continue; }
                Entity e = BattleClient.world.getEntityByID(p.id);
                // Too far to be sent by the server: it is part of the far din, from where the others are.
                double d = e == null ? 90 : e.getDistance(me);
                double k = 1 / (1 + d * d / 260);
                if (kind == BattleNet.RUN || kind == BattleNet.RIDE) { run += k; }
                if (p.move != null || kind == BattleNet.GUARD) { near += kind == BattleNet.GUARD ? k : k * 0.5; away += 1 / (1 + d / 60); }
                if (e != null) { x += e.posX * k; y += e.posY * k; z += e.posZ * k; w += k; }
            }
            if (w > 0) { fx = x / w; fy = y / w; fz = z / w; }
            fight = near; distant = away; running = run;
        }
        boolean gui = BattleClient.MEN.isEmpty();
        din = loop(din, "din", gui || fight < 1.2 ? 0 : 0.75 * (1 - Math.exp(-fight / 14)));
        far = loop(far, "din_far", gui || distant < 8 ? 0 : 0.85 * (1 - Math.exp(-distant / 110)));
        rush = loop(rush, "rush", gui || running < 1.5 ? 0 : 0.8 * (1 - Math.exp(-running / 12)));
        // Now and then somebody near shouts.
        if (fight > 2 && RND.nextInt(16) == 0) { near(RND.nextInt(5) == 0 ? "pain" : "cry", 0.55f, 12); }
        // A horn somewhere in the thick of it.
        if (distant > 45 && BattleClient.ticks - hornAt > 700 && RND.nextInt(500) == 0) { hornAt = BattleClient.ticks; far("horn_long", fx, fy, fz, 0.8f); }
    }

    /** From a random man near the listener. */
    private static void near(String name, float volume, double r) {
        Entity me = Minecraft.getMinecraft().getRenderViewEntity();
        Posture best = null;
        int n = 0;
        for (Posture p : BattleClient.MEN.values()) {
            Entity e = BattleClient.world.getEntityByID(p.id);
            if (e != null && e.getDistanceSq(me) < r * r && RND.nextInt(++n) == 0) { best = p; }
        }
        if (best != null && voices < 5) { voices++; play(name, BattleClient.world.getEntityByID(best.id), volume, 0.92f + RND.nextFloat() * 0.16f); }
    }

    private static void play(String name, Entity at, float volume, float pitch) {
        if (loud() == 0 || !place(ends, lasts(name))) { return; }
        Minecraft.getMinecraft().getSoundHandler().playSound(new PositionedSoundRecord(new ResourceLocation("rwbattle", name), SoundCategory.HOSTILE,
                volume * loud(), pitch, false, 0, ISound.AttenuationType.LINEAR, (float) at.posX, (float) at.posY + 1, (float) at.posZ));
    }

    /** Heard across the whole field: from its direction, fading slowly. */
    private static void far(String name, double x, double y, double z, float volume) {
        Entity me = Minecraft.getMinecraft().getRenderViewEntity();
        if (me == null || loud() == 0) { return; }
        double dx = x - me.posX, dy = y - me.posY, dz = z - me.posZ, d = Math.max(0.1, Math.sqrt(dx * dx + dy * dy + dz * dz)), k = Math.min(d, 6) / d;
        float v = volume * loud() * (float) (1 / (1 + d * d / 6400));
        Minecraft.getMinecraft().getSoundHandler().playSound(new PositionedSoundRecord(new ResourceLocation("rwbattle", name), SoundCategory.HOSTILE, v, 1, false, 0,
                ISound.AttenuationType.NONE, (float) (me.posX + dx * k), (float) (me.posY + dy * k), (float) (me.posZ + dz * k)));
    }

    /** One of the few blows that are heard by themselves. */
    private static boolean mine(Entity e, double r) {
        Entity me = Minecraft.getMinecraft().getRenderViewEntity();
        if (me == null || left <= 0) { return false; }
        double d = e.getDistanceSq(me);
        if (d > r * r || d > 36 && RND.nextInt(3) != 0) { return false; }
        left--;
        return true;
    }

    /** Blows under way: the air is cut when the blade comes down, not when the arm goes back. */
    private static final java.util.ArrayList<Object[]> SWINGS = new java.util.ArrayList<Object[]>();

    static void move(EntityNPCInterface npc, Baked m) {
        boolean swing = m.sound.equals("swing") || m.sound.equals("thrust") || m.sound.equals("punch") || m.sound.equals("kick") || m.sound.equals("swing_heavy") || m.sound.equals("bash");
        int wait = swing ? Math.round(Math.max(0, m.hit - 0.17f) * 20 / Tempo.of(npc.getEntityId())) : 0;
        if (wait > 0) { if (SWINGS.size() < 400) { SWINGS.add(new Object[] {npc, m, BattleClient.ticks + wait}); } } else { heard(npc, m); }
    }

    private static void swings() {
        for (int i = SWINGS.size() - 1; i >= 0; i--) {
            Object[] s = SWINGS.get(i);
            if ((Integer) s[2] > BattleClient.ticks) { continue; }
            SWINGS.remove(i);
            EntityNPCInterface npc = (EntityNPCInterface) s[0];
            // Hit or thrown down before he came to it: no swing.
            if (npc.isEntityAlive() && npc.rwFighter instanceof Posture && ((Posture) npc.rwFighter).move == s[1]) { heard(npc, (Baked) s[1]); }
        }
    }

    private static void heard(EntityNPCInterface npc, Baked m) {
        float p = 0.9f + RND.nextFloat() * 0.2f;
        switch (m.sound) {
            case "swing": case "thrust": case "punch": case "kick": if (mine(npc, 9)) { play("swing", npc, 0.4f, m.sound.equals("thrust") ? p * 1.15f : p); } break;
            case "swing_heavy": case "bash":
                if (mine(npc, 12)) { play("swing_heavy", npc, 0.55f, p); }
                if (voices < 5 && RND.nextInt(3) == 0 && npc.getDistanceSq(Minecraft.getMinecraft().getRenderViewEntity()) < 300) { voices++; play("cry", npc, 0.6f, p); }
                break;
            case "draw":
                if (BattleClient.ticks > volleyAt) { volleyAt = BattleClient.ticks + 24; pending = npc; pendingAt = BattleClient.ticks + 18; }
                break;
            case "shout": if (voices < 5 && mine(npc, 18)) { voices++; play("cry", npc, 0.8f, p); } break;
            case "beat": if (mine(npc, 20)) { play("shield", npc, 0.6f, p); } break;
            // The joy of one man is seen, not heard; the crowd is heard once and softly.
            default: break;
        }
    }
    private static Entity pending;
    private static int pendingAt;

    static void happened(Entity e, int code) {
        float p = 0.9f + RND.nextFloat() * 0.2f;
        if (code == BattleNet.HIT) { if (mine(e, NEAR)) { play(RND.nextInt(5) < 2 ? "clang" : "hit", e, 0.5f, p); } }
        else if (code == BattleNet.HIT_HARD) { if (mine(e, NEAR)) { play("hit_hard", e, 0.8f, p); } }
        else if (code == BattleNet.WARDED) {
            Posture q = BattlePose.of(e);
            if (mine(e, NEAR + 6)) { play(q != null && (q.stance & 7) == 1 ? "shield" : "clang", e, 0.8f, p); }
        } else if (code >= BattleNet.FELL) {
            if (voices < 6 && mine(e, NEAR)) { voices++; play("death", e, 0.8f, p); }
            if (mine(e, 14)) { play("fall", e, 0.7f, p); }
        }
        if (pending != null && BattleClient.ticks >= pendingAt) { far("volley", pending.posX, pending.posY, pending.posZ, 0.7f); pending = null; }
    }

    static void dropped(double x, double y, double z) {
        Entity me = Minecraft.getMinecraft().getRenderViewEntity();
        if (me == null || left <= 0 || me.getDistanceSq(x, y, z) > 100 || !place(ends, 20)) { return; }
        left--;
        Minecraft.getMinecraft().getSoundHandler().playSound(new PositionedSoundRecord(new ResourceLocation("rwbattle", "drop"), SoundCategory.HOSTILE, 0.45f * loud(), 0.9f + RND.nextFloat() * 0.2f,
                false, 0, ISound.AttenuationType.LINEAR, (float) x, (float) y, (float) z));
    }

    static void horn(int kind, float x, float y, float z) {
        hornAt = BattleClient.ticks;
        if (kind == BattleNet.VICTORY) {
            // Owner, 29. 12. 2026: the celebration must not shout into one's ears. One soft horn far away, a murmur of the crowd, and then two minutes nothing.
            if (BattleClient.ticks < gladAt) { return; }
            gladAt = BattleClient.ticks + 2400;
            far("horn_victory", x, y, z, 0.22f);
            far("cheer", x, y, z, 0.14f);
            return;
        }
        far(kind == BattleNet.CHARGE ? "horn_charge" : "horn_retreat", x, y, z, 1.2f);
        if (kind == BattleNet.CHARGE) { far("warcry", x, y, z, 1.1f); }
    }

    /** The NPCs' own hurt, death and attack sounds: a few per tick are enough, the crowd is in the din. */
    static void other(PlaySoundEvent e) {
        if (BattleClient.MEN.size() < 24 || e.getSound() == null || loud() == 0) { return; }
        ResourceLocation id = e.getSound().getSoundLocation();
        SoundCategory c = e.getSound().getCategory();
        if (id.getResourceDomain().equals("rwbattle") || c == SoundCategory.PLAYERS || c == SoundCategory.MASTER || c == SoundCategory.MUSIC || c == SoundCategory.RECORDS || c == SoundCategory.BLOCKS) { return; }
        String s = id.getResourcePath();
        if (!(s.contains("hurt") || s.contains("death") || s.contains("attack") || s.contains("arrow") || s.contains("bow") || s.contains("step") || s.contains("gallop") || s.contains("human") || s.contains("break") || s.contains("horse"))) { return; }
        Entity me = Minecraft.getMinecraft().getRenderViewEntity();
        if (me == null) { return; }
        double d = me.getDistanceSq(e.getSound().getXPosF(), e.getSound().getYPosF(), e.getSound().getZPosF());
        if (s.contains("step") || s.contains("gallop")) {
            // The tread of the crowd is a sound of its own; one hears only who walks right beside one.
            if (d > 36 || BattleClient.ticks < stepAt) { e.setResultSound(null); } else { stepAt = BattleClient.ticks + 5; }
            return;
        }
        if (d > 20 * 20 || others <= 0 || d > 64 && RND.nextInt(3) != 0 || !place(theirs, 16)) { e.setResultSound(null); return; }
        others--;
    }
}
