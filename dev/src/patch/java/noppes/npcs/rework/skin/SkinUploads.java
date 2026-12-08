package noppes.npcs.rework.skin;

/** Render-frame allowance, separate from wall-clock or the number of binds. */
public final class SkinUploads {
    public static final int COUNT = 2;
    public static final long BYTES = 32L * 1024 * 1024;
    private int count;
    private long bytes;
    public void beginFrame() { count = 0; bytes = 0; }
    public boolean take(long size) {
        if (size <= 0 || count >= COUNT || size > BYTES - bytes) { return false; }
        count++; bytes += size; return true;
    }
    public int count() { return count; }
    public long bytes() { return bytes; }
}
