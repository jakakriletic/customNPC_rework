package noppes.npcs.rework.soul.client;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.Vec3d;
import noppes.npcs.LogWriter;
import org.lwjgl.openal.AL;
import org.lwjgl.openal.AL10;

/** Voices in space, sentence after sentence, straight through the sound card the game already holds open. */
final class Speech {
    private Speech() { }
    private static final class Mouth { int source, who; boolean far; Vec3d at; }
    private static final Map<Integer, Mouth> ALL = new HashMap<Integer, Mouth>();
    private static boolean hush;
    /** For tests: how much was heard. */
    static int played;

    static void play(int who, short[] s, int rate, float pitch, boolean far, Vec3d at) {
        if (s.length == 0 || !AL.isCreated()) { return; }
        try {
            AL10.alGetError();
            Mouth m = ALL.get(who);
            if (m == null) {
                m = new Mouth();
                m.source = AL10.alGenSources();
                m.who = who;
                if (AL10.alGetError() != AL10.AL_NO_ERROR) { return; }
                AL10.alSourcef(m.source, AL10.AL_REFERENCE_DISTANCE, 7);
                AL10.alSourcef(m.source, AL10.AL_ROLLOFF_FACTOR, 1);
                ALL.put(who, m);
            }
            m.far = far; m.at = at;
            AL10.alSourcef(m.source, AL10.AL_PITCH, Math.max(0.5F, Math.min(2, pitch)));
            ByteBuffer b = ByteBuffer.allocateDirect(s.length * 2).order(ByteOrder.nativeOrder());
            b.asShortBuffer().put(s);
            int buf = AL10.alGenBuffers();
            AL10.alBufferData(buf, AL10.AL_FORMAT_MONO16, b, rate);
            AL10.alSourceQueueBuffers(m.source, buf);
            place(m);
            if (AL10.alGetSourcei(m.source, AL10.AL_SOURCE_STATE) != AL10.AL_PLAYING) { sweep(m); AL10.alSourcePlay(m.source); }
            int bad = AL10.alGetError();
            if (bad != AL10.AL_NO_ERROR) { LogWriter.info("RWSOUL voice: sound card says " + bad); }
            played += s.length;
        } catch (RuntimeException | UnsatisfiedLinkError bad) { LogWriter.info("RWSOUL voice: " + bad); }
    }
    private static void place(Mouth m) {
        Minecraft mc = Minecraft.getMinecraft();
        Entity e = mc.world == null ? null : mc.world.getEntityByID(m.who);
        if (e != null) { m.at = e.getPositionEyes(1); m.far = false; }
        float v = mc.gameSettings.getSoundLevel(SoundCategory.MASTER) * mc.gameSettings.getSoundLevel(SoundCategory.VOICE);
        AL10.alSourcei(m.source, AL10.AL_SOURCE_RELATIVE, m.far ? AL10.AL_TRUE : AL10.AL_FALSE);
        if (m.far) { AL10.alSource3f(m.source, AL10.AL_POSITION, 0, 0, 0); } else { AL10.alSource3f(m.source, AL10.AL_POSITION, (float) m.at.x, (float) m.at.y, (float) m.at.z); }
        // Whoever speaks himself hears the other more softly.
        AL10.alSourcef(m.source, AL10.AL_GAIN, Math.min(1, v * (m.far ? 0.6F : 1)) * (hush ? 0.25F : 1));
    }
    private static void sweep(Mouth m) { for (int n = AL10.alGetSourcei(m.source, AL10.AL_BUFFERS_PROCESSED); n > 0 && AL10.alGetSourcei(m.source, AL10.AL_BUFFERS_QUEUED) > 1; n--) { AL10.alDeleteBuffers(AL10.alSourceUnqueueBuffers(m.source)); } }

    static void tick() {
        if (ALL.isEmpty() || !AL.isCreated()) { return; }
        for (Iterator<Mouth> i = ALL.values().iterator(); i.hasNext(); ) {
            Mouth m = i.next();
            place(m);
            if (AL10.alGetSourcei(m.source, AL10.AL_SOURCE_STATE) == AL10.AL_STOPPED) { end(m); i.remove(); }
        }
        AL10.alGetError();
    }
    private static void end(Mouth m) {
        AL10.alSourceStop(m.source);
        for (int n = AL10.alGetSourcei(m.source, AL10.AL_BUFFERS_QUEUED); n > 0; n--) { AL10.alDeleteBuffers(AL10.alSourceUnqueueBuffers(m.source)); }
        AL10.alDeleteSources(m.source);
    }
    static void stop(int who) { Mouth m = ALL.remove(who); if (m != null && AL.isCreated()) { end(m); AL10.alGetError(); } }
    static void hush(boolean on) { hush = on; }
    static boolean speaks(int who) { return ALL.containsKey(who); }
    static void clear() { if (AL.isCreated()) { for (Mouth m : ALL.values()) { end(m); } } ALL.clear(); }
}
