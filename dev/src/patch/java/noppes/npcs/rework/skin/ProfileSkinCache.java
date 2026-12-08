package noppes.npcs.rework.skin;

import com.google.common.collect.Iterables;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import com.mojang.authlib.properties.Property;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.LongSupplier;

/** M12.5 (RwSkinProfileCache=1): profile -> textures for skinType 1 NPCs.
 * Vanilla SkinManager keys by id+name only and expires after ACCESS, so a
 * per-frame caller keeps an empty or old result forever. Here the key also
 * holds the textures payload (a changed profile is a new key at once) and an
 * empty result is retried at most RETRY_NANOS after it was written. */
public final class ProfileSkinCache {
    public static final long RETRY_NANOS = 15_000_000_000L;
    public static final int CAPACITY = 256;
    private static ProfileSkinCache client;
    private final Function<GameProfile, Map<MinecraftProfileTexture.Type, MinecraftProfileTexture>> decoder;
    private final LongSupplier clock;
    private final LinkedHashMap<Key, Slot> entries = new LinkedHashMap<Key, Slot>(64, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Key, Slot> eldest) { return size() > CAPACITY; }
    };
    private long loads, lastLoadNanos, maxLoadNanos;

    public ProfileSkinCache(Function<GameProfile, Map<MinecraftProfileTexture.Type, MinecraftProfileTexture>> decoder, LongSupplier clock) {
        this.decoder = decoder;
        this.clock = clock;
    }

    /** Render thread only. Same local, unsigned decode as the vanilla loader. */
    public static ProfileSkinCache client() {
        if (client == null) {
            client = new ProfileSkinCache(p -> net.minecraft.client.Minecraft.getMinecraft().getSessionService().getTextures(p, false), System::nanoTime);
        }
        return client;
    }

    public Map<MinecraftProfileTexture.Type, MinecraftProfileTexture> lookup(GameProfile profile) {
        Key key = new Key(profile);
        long now = clock.getAsLong();
        Slot e = entries.get(key);
        if (e != null && (!e.textures.isEmpty() || now - e.written < RETRY_NANOS)) {
            return e.textures;
        }
        Map<MinecraftProfileTexture.Type, MinecraftProfileTexture> textures;
        long start = System.nanoTime();
        try {
            Map<MinecraftProfileTexture.Type, MinecraftProfileTexture> m = decoder.apply(profile);
            textures = m == null || m.isEmpty() ? Collections.emptyMap() : Collections.unmodifiableMap(new HashMap<>(m));
        } catch (Throwable t) {
            textures = Collections.emptyMap();
        }
        lastLoadNanos = System.nanoTime() - start;
        maxLoadNanos = Math.max(maxLoadNanos, lastLoadNanos);
        loads++;
        entries.put(key, new Slot(textures, clock.getAsLong()));
        return textures;
    }

    public long loads() { return loads; }
    public long lastLoadNanos() { return lastLoadNanos; }
    public long maxLoadNanos() { return maxLoadNanos; }
    public int size() { return entries.size(); }

    private static final class Slot {
        final Map<MinecraftProfileTexture.Type, MinecraftProfileTexture> textures;
        final long written;
        Slot(Map<MinecraftProfileTexture.Type, MinecraftProfileTexture> textures, long written) { this.textures = textures; this.written = written; }
    }

    private static final class Key {
        final UUID id;
        final String name, value, signature;
        final int hash;
        Key(GameProfile p) {
            Property t = Iterables.getFirst(p.getProperties().get("textures"), null);
            id = p.getId();
            name = p.getName();
            value = t == null ? null : t.getValue();
            signature = t == null ? null : t.getSignature();
            hash = Objects.hash(id, name, value, signature);
        }
        @Override public int hashCode() { return hash; }
        @Override public boolean equals(Object o) {
            if (!(o instanceof Key)) { return false; }
            Key k = (Key) o;
            return hash == k.hash && Objects.equals(id, k.id) && Objects.equals(name, k.name)
                && Objects.equals(value, k.value) && Objects.equals(signature, k.signature);
        }
    }
}
