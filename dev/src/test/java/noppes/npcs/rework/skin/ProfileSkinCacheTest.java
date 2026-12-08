package noppes.npcs.rework.skin;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import com.mojang.authlib.properties.Property;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.Test;
import static org.junit.Assert.*;

public class ProfileSkinCacheTest {
    private static final UUID ID = UUID.fromString("0000a125-0000-4000-8000-000000000001");
    private final AtomicLong now = new AtomicLong(1_000_000_000L);
    private final Map<String, Map<MinecraftProfileTexture.Type, MinecraftProfileTexture>> skins = new HashMap<>();
    private int decodes;
    private RuntimeException fail;
    private final ProfileSkinCache cache = new ProfileSkinCache(p -> {
        decodes++;
        if (fail != null) { throw fail; }
        Property t = p.getProperties().get("textures").isEmpty() ? null : p.getProperties().get("textures").iterator().next();
        return t == null ? new HashMap<>() : skins.get(t.getValue());
    }, now::get);

    private static GameProfile profile(String payload, String signature) {
        GameProfile p = new GameProfile(ID, "m125");
        if (payload != null) { p.getProperties().put("textures", new Property("textures", payload, signature)); }
        return p;
    }
    private void skin(String payload, String url) {
        skins.put(payload, Collections.singletonMap(MinecraftProfileTexture.Type.SKIN, new MinecraftProfileTexture(url, null)));
    }

    @Test public void positiveIsDecodedOnceAndKeptWhileAccessed() {
        skin("a", "http://textures.minecraft.net/texture/a");
        for (int i = 0; i < 100; i++) {
            assertEquals("a", cache.lookup(profile("a", null)).get(MinecraftProfileTexture.Type.SKIN).getHash());
            now.addAndGet(1_000_000_000L);
        }
        assertEquals(1, decodes);
    }

    @Test public void emptyResultIsRetriedNoLaterThanFifteenSecondsAfterWriteDespiteEveryFrameAccess() {
        GameProfile p = profile(null, null);
        assertTrue(cache.lookup(p).isEmpty());
        for (int frame = 0; frame < 899; frame++) { now.addAndGet(ProfileSkinCache.RETRY_NANOS / 900); assertTrue(cache.lookup(p).isEmpty()); }
        assertEquals(1, decodes);
        now.set(1_000_000_000L + ProfileSkinCache.RETRY_NANOS);
        cache.lookup(p);
        assertEquals(2, decodes);
    }

    @Test public void changedPayloadIsANewKeyAtOnceAndOldIsNotReturned() {
        GameProfile empty = profile(null, null);
        assertTrue(cache.lookup(empty).isEmpty());
        skin("a", "http://textures.minecraft.net/texture/a");
        skin("b", "http://textures.minecraft.net/texture/b");
        assertEquals("a", cache.lookup(profile("a", null)).get(MinecraftProfileTexture.Type.SKIN).getHash());
        assertEquals("b", cache.lookup(profile("b", null)).get(MinecraftProfileTexture.Type.SKIN).getHash());
        assertEquals("b", cache.lookup(profile("b", "sig")).get(MinecraftProfileTexture.Type.SKIN).getHash());
        assertEquals(4, decodes);
    }

    @Test public void decoderFailureIsEmptyAndRetried() {
        fail = new IllegalStateException("session not ready");
        GameProfile p = profile("a", null);
        assertTrue(cache.lookup(p).isEmpty());
        fail = null;
        skin("a", "http://textures.minecraft.net/texture/a");
        now.addAndGet(ProfileSkinCache.RETRY_NANOS - 1);
        assertTrue(cache.lookup(p).isEmpty());
        now.addAndGet(1);
        assertFalse(cache.lookup(p).isEmpty());
        assertEquals(2, decodes);
    }

    @Test public void entriesAreBoundedAndResultsImmutable() {
        for (int i = 0; i < ProfileSkinCache.CAPACITY + 50; i++) { skin("p" + i, "http://textures.minecraft.net/texture/p" + i); cache.lookup(profile("p" + i, null)); }
        assertEquals(ProfileSkinCache.CAPACITY, cache.size());
        try { cache.lookup(profile("p1", null)).clear(); fail("mutable"); } catch (UnsupportedOperationException expected) { }
    }
}
