package noppes.npcs.rework.skin;

import java.awt.image.BufferedImage;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import noppes.npcs.rework.far.ImpostorBaker;

/** One GL owner for one TextureManager URL key. The mode is fixed at creation. */
@SideOnly(Side.CLIENT)
public final class ManagedSkin extends SimpleTexture {
    public final String url;
    private final ResourceLocation key;
    private SkinLoader.Ticket ticket;
    private boolean fallbackLoaded, validUpload, deleted, suspended, loading, revalidate;
    public long generation, uploadNs, uploadedBytes;

    public ManagedSkin(String url, ResourceLocation key) {
        super(DefaultPlayerSkin.getDefaultSkinLegacy()); this.url = url; this.key = key;
    }

    @Override public void loadTexture(IResourceManager resources) throws IOException {
        thread(); SkinClient.track(this);
        // Resource reload must not put Steve over a valid upload. Fetch/decode a
        // fresh generation asynchronously; until it succeeds keep the previous GL image.
        // TextureManager registers the key only AFTER loadTexture returns.
        // SimpleTexture calls our virtual delete/get ID while loading Steve.
        loading = true;
        boolean reload = fallbackLoaded;
        try {
            if (!fallbackLoaded) { super.loadTexture(resources); fallbackLoaded = true; }
        } finally { loading = false; }
        SkinClient.loader().cancel(ticket); ticket = null; deleted = false; suspended = false; generation++;
        // M12.3 (Q587): like the original re-download on F3+T, a resource reload
        // asks the server; a still valid disk entry costs only a 304.
        revalidate = reload;
        admit();
    }
    private void admit() {
        if (!deleted && ticket == null) {
            ticket = SkinClient.loader().admit(url, revalidate);
            if (ticket != null) { revalidate = false; }
        }
    }
    /** A new NPC/world can reuse the TextureManager key without binding it yet (L3). */
    public void request() { thread(); suspended = false; admit(); }
    /** Also called at frame START: invisible/GUI-only requests cannot fill the
     * ready budget forever while preventing all other URLs from progressing. */
    void advance() {
        thread(); if (deleted) { return; }
        // Forge's TextureManager.deleteTexture removes the key, then asks for
        // its ID and calls TextureUtil directly (bypassing deleteGlTexture).
        // Also retire replaced owners, including invisible/suspended objects.
        if (Minecraft.getMinecraft().getTextureManager().getTexture(key) != this) {
            deleteGlTexture(); return;
        }
        if (suspended) { return; } admit();
        BufferedImage image = SkinClient.loader().ready(ticket);
        if (image == null) { return; }
        long size = 4L * image.getWidth() * image.getHeight();
        if (!SkinClient.uploads.take(size)) { return; }
        int oldBinding = org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL11.GL_TEXTURE_BINDING_2D);
        long start = System.nanoTime();
        try {
            TextureUtil.uploadTextureImage(super.getGlTextureId(), image);
            validUpload = true; uploadedBytes = size;
            SkinClient.loader().uploaded(ticket);
            // All dependent L2/L3 looks, including an already baked fallback.
            ImpostorBaker.skinUploaded(url);
        } finally {
            uploadNs += System.nanoTime() - start;
            GlStateManager.bindTexture(oldBinding);
        }
    }
    @Override public int getGlTextureId() {
        thread();
        if (loading) { return super.getGlTextureId(); }
        suspended = false; advance();
        // A retained deleted object must neither allocate a fresh GL name nor
        // delete a recycled name. TextureManager's final delete of 0 is a no-op.
        return deleted ? 0 : super.getGlTextureId();
    }
    @Override public void deleteGlTexture() {
        thread(); SkinClient.loader().cancel(ticket); ticket = null; deleted = true;
        generation++; validUpload = false; fallbackLoaded = false;
        super.deleteGlTexture();
    }
    void disconnect() {
        thread(); SkinClient.loader().cancel(ticket); ticket = null;
        // The TextureManager may keep the object across worlds. Mark it for an
        // asynchronous new generation on its next use, keep its valid GL upload.
        generation++; suspended = true;
    }
    public SkinLoader.Ticket ticket() { return ticket; }
    public boolean pending() { return !deleted && (ticket == null || ticket.pending()); }
    public boolean hasUpload() { return validUpload; }
    private static void thread() {
        if (!Minecraft.getMinecraft().isCallingFromMinecraftThread()) { throw new IllegalStateException("Skin GL owner is the client thread"); }
    }
}
