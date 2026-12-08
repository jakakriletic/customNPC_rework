package noppes.npcs.rework.diag;

import com.google.gson.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Properties;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.*;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import noppes.npcs.CustomNpcs;
import noppes.npcs.client.renderer.RenderCustomNpc;
import noppes.npcs.entity.EntityCustomNpc;
import noppes.npcs.rework.far.FarCompat;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

/** Additional, opt-in M12.6 environment/file checks. Existing functional probes
 * retain their exact assertions. This observer never sets shader/far policy. */
public final class PackagedSkinProbe {
    private final Properties job;
    private final File out;
    private boolean done;
    private PackagedSkinProbe(Properties p) { job = p; out = new File(p.getProperty("out") + ".environment.json"); }
    static void installIfRequested(String path) throws Exception {
        Properties p = new Properties();
        try (Reader r = new InputStreamReader(new FileInputStream(path), StandardCharsets.UTF_8)) { p.load(r); }
        if (p.containsKey("packagedSkin")) { MinecraftForge.EVENT_BUS.register(new PackagedSkinProbe(p)); }
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST) public void render(TickEvent.RenderTickEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        if (done || e.phase != TickEvent.Phase.END || mc.world == null || mc.player == null || mc.player.ticksExisted < 20) { return; }
        done = true;
        JsonObject p = new JsonObject(); String error = "";
        try {
            require(GL11.glGetError() == 0, "incoming GL clean");
            String mode = job.getProperty("packagedSkin");
            boolean optifine = !mode.equals("forge"), shader = mode.equals("bsl");
            require(FarCompat.optifine() == optifine, "actual OptiFine state");
            require(FarCompat.shaderPack() == shader, "actual shader pack state");
            if (optifine) {
                String version = String.valueOf(Class.forName("Config").getField("VERSION").get(null));
                require(version.equals("OptiFine_1.12.2_HD_U_G5"), "pinned OptiFine runtime version"); p.addProperty("optifineVersion", version);
            }
            if (shader) {
                java.lang.reflect.Field f = Class.forName("net.optifine.shaders.Shaders").getDeclaredField("currentShaderName");
                f.setAccessible(true); String name = String.valueOf(f.get(null));
                require(name.equals("BSL_v7.1.04.zip"), "pinned BSL runtime name"); p.addProperty("shaderName", name);
                require(CustomNpcs.RwFarShaders == 0 && FarCompat.mode(0) == FarCompat.OFF, "default shader far-render fallback remains active");
            }
            p.addProperty("mode", mode); p.addProperty("optifine", optifine); p.addProperty("shader", shader);
            p.addProperty("glRenderer", GL11.glGetString(GL11.GL_RENDERER));
            file(mc, p);
            require(GL11.glGetError() == 0, "file proof restores GL clean");
        } catch (Exception | LinkageError x) { x.printStackTrace(); error = x.toString(); }
        p.addProperty("success", error.isEmpty()); p.addProperty("error", error);
        try (Writer w = Files.newBufferedWriter(out.toPath(), StandardCharsets.UTF_8)) { new GsonBuilder().setPrettyPrinting().create().toJson(p, w); }
        catch (IOException x) { x.printStackTrace(); }
        System.out.println("M126 ENV success=" + error.isEmpty());
        // PowerShell requires this sidecar AND the unchanged scenario's complete proof.
    }
    private static void require(boolean ok, String s) { if (!ok) { throw new IllegalStateException(s); } }
    /** Real renderer file selection and full GPU level-0 pixels vs packaged PNG,
     * at 0/1/0 for both M12 switches. No substituted texture or network fixture. */
    private static void file(Minecraft mc, JsonObject p) throws Exception {
        int pipeline = CustomNpcs.RwSkinPipeline, profile = CustomNpcs.RwSkinProfileCache;
        int binding = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        EntityCustomNpc n = new EntityCustomNpc(mc.world); n.display.skinType = 0;
        ResourceLocation want = new ResourceLocation(n.display.getSkinTexture());
        BufferedImage source;
        try (InputStream in = mc.getResourceManager().getResource(want).getInputStream()) { source = ImageIO.read(in); }
        require(source != null, "bundled file PNG");
        RenderCustomNpc r = (RenderCustomNpc)mc.getRenderManager().getEntityRenderObject(n);
        int texture = -1;
        try {
            for (int mode : new int[]{0, 1, 0}) {
                CustomNpcs.RwSkinPipeline = mode; CustomNpcs.RwSkinProfileCache = mode; n.textureLocation = null;
                ResourceLocation got = r.getEntityTexture(n); require(want.equals(got), "file renderer key at " + mode);
                mc.getTextureManager().bindTexture(got);
                int id = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
                if (texture < 0) { texture = id; } else { require(texture == id, "same file texture owner"); }
                int w = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
                int h = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
                require(w == source.getWidth() && h == source.getHeight(), "file GPU dimensions");
                ByteBuffer b = BufferUtils.createByteBuffer(w * h * 4);
                GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, b);
                for (int y = 0; y < h; y++) { for (int x = 0; x < w; x++) {
                    int i = 4 * (y * w + x), argb = ((b.get(i + 3) & 255) << 24) | ((b.get(i) & 255) << 16)
                        | ((b.get(i + 1) & 255) << 8) | (b.get(i + 2) & 255);
                    require(argb == source.getRGB(x, y), "file GPU pixel " + x + "," + y + " mode " + mode);
                } }
            }
            p.addProperty("file", want.toString()); p.addProperty("fileWidth", source.getWidth()); p.addProperty("fileHeight", source.getHeight());
            p.addProperty("fileModes", "0/1/0"); p.addProperty("filePixelsEqual", true);
        } finally { CustomNpcs.RwSkinPipeline = pipeline; CustomNpcs.RwSkinProfileCache = profile; GlStateManager.bindTexture(binding); }
    }
}
