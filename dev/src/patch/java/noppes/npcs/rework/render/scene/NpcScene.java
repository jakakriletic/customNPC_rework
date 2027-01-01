package noppes.npcs.rework.render.scene;

import java.lang.reflect.Field;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.layers.LayerBipedArmor;
import net.minecraft.client.renderer.entity.layers.LayerCustomHead;
import net.minecraft.client.renderer.entity.layers.LayerHeldItem;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraftforge.client.MinecraftForgeClient;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.EventBus;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.IEventListener;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import noppes.npcs.CustomNpcs;
import noppes.npcs.client.renderer.RenderCustomNpc;
import noppes.npcs.client.renderer.RenderNPCInterface;
import noppes.npcs.entity.EntityCustomNpc;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.far.FarCompat;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

/**
 * M17 (RwNpcScene=1): all NPCs of a frame in a few draw calls. The original sent the driver about a hundred
 * small calls per armed NPC, and with an army in view the frame time was almost entirely those calls. Here the
 * original render code runs as before, but only on the CPU ({@link SceneGl}); at the end of the entity pass the
 * whole army is drawn together ({@link SceneProgram}).
 *
 * <p>Per NPC nothing changes in what is drawn: pose, layers, equipment, eyes, tint, hurt colour, light, fog and
 * name come from the same code. What the capture does not know (layers of other mods, enchanted items, speech
 * bubbles) is drawn the original way in between. The whole feature steps aside for shader packs, OptiFine, old
 * GL, or after any failure. Render thread only.
 */
public final class NpcScene {
    /** RenderEntitiesPatch and SceneTapPatch report here; both are needed. */
    public static final String PROP_PATCH = "rwcore.patch.scene";

    private static final FloatBuffer MATRIX = BufferUtils.createFloatBuffer(16);
    private static final FloatBuffer BASE = BufferUtils.createFloatBuffer(16), CHECK = BufferUtils.createFloatBuffer(16);
    private static final float[] base = new float[AffineStack.SIZE];
    private static final int[] frameState = new int[SceneGl.STATES];

    private static boolean active, installed, failed;
    private static volatile boolean resetPending;
    private static final Map<String, Long> REFUSED = new LinkedHashMap<String, Long>();

    // Speech bubbles are translucent: drawn after the army, not before it.
    private static final List<Object[]> LATER = new ArrayList<Object[]>();

    // Counters for the harness.
    public static long frames, npcs, npcsOriginal, unitsLive, instancesDrawn, bucketsDrawn, flushNanos;
    public static int lastInstances, lastBuckets, lastCommands;
    /** Harness control only: moves the whole scene sideways (blocks). */
    public static float testShift;

    private NpcScene() {
    }

    // ---- frame ----

    /** Before the entity loop of RenderGlobal.renderEntities (coremod). */
    public static void enter() {
        active = false;
        if (CustomNpcs.RwNpcScene != 1 || failed || MinecraftForgeClient.getRenderPass() != 0) {
            return;
        }
        open();
    }

    /** Also used by the image check, which draws outside the world pass. */
    public static boolean open() {
        active = false;
        if (!installed) {
            install();
        }
        if (failed || !"1".equals(System.getProperty(PROP_PATCH))) {
            return refuse("patch");
        }
        if (resetPending) {
            reset();
        }
        if (FarCompat.optifine()) {
            return refuse("optifine");
        }
        String why = SceneProgram.frame();
        if (why == null) {
            why = SceneState.available() ? SceneState.frame() : "state mirror";
        }
        if (why != null) {
            return refuse(why);
        }
        if (!SceneProgram.create()) {
            failed = true;
            return refuse("program");
        }
        SceneBatch.reset();
        SceneShadow.drop();
        LATER.clear();
        SceneState.settle();
        listeners();
        if (SceneMeshes.trim()) {
            SceneBatch.forget();
        } else if (SceneBatch.batches > 30000) {
            SceneBatch.forget();
        }
        BASE.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, BASE);
        if (!AffineStack.read(BASE, base) || !SceneState.read(frameState)) {
            return refuse("matrix or texture unit");
        }
        if (testShift != 0.0f) {
            base[3] += testShift;
        }
        SceneGl.atlas = Minecraft.getMinecraft().getTextureMapBlocks().getGlTextureId();
        active = true;
        ++frames;
        return true;
    }

    private static boolean refuse(String why) {
        Long n = REFUSED.get(why);
        if (n == null) {
            System.out.println("RWSCENE frame drawn the original way: " + why);
        }
        REFUSED.put(why, n == null ? 1L : n + 1L);
        return false;
    }

    /** After the entity loop, before the block entities (coremod, through FarRender). */
    public static void flush() {
        if (!active) {
            return;
        }
        active = false;
        SceneGl.off();
        long t = System.nanoTime();
        if (SceneBatch.count > 0 || SceneShadow.any()) {
            lastInstances = SceneBatch.count;
            lastBuckets = SceneBatch.activeCount;
            instancesDrawn += SceneBatch.count;
            bucketsDrawn += SceneBatch.activeCount;
            try {
                int[] now = SceneGl.st;
                boolean known = SceneState.read(now);
                SceneProgram.send();
                lastCommands = SceneBatch.commandCount;
                SceneProgram.draw(false);
                if (SceneShadow.any()) {
                    SceneState.apply(known ? now : frameState);
                    SceneShadow.draw();
                }
                SceneProgram.draw(true);
                SceneState.apply(known ? now : frameState);
            } catch (RuntimeException e) {
                System.out.println("RWSCENE draw failed, original renderer from now on: " + e);
                e.printStackTrace();
                failed = true;
            } finally {
                SceneBatch.reset();
                SceneShadow.drop();
            }
        } else {
            lastInstances = lastBuckets = lastCommands = 0;
        }
        flushNanos += System.nanoTime() - t;
        for (int i = 0; i < LATER.size(); ++i) {
            later(LATER.get(i));
        }
        LATER.clear();
        SceneState.settle();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void later(Object[] o) {
        SceneState.light((Integer) o[5]);
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
        ((RenderNPCInterface) o[0]).renderName((EntityNPCInterface) o[1], (Double) o[2], (Double) o[3], (Double) o[4]);
    }

    // ---- one NPC (RenderNPCInterface) ----

    /** Whether this NPC takes part at all; decided before anything of it is drawn. */
    public static boolean accepts(RenderNPCInterface<?> renderer, EntityNPCInterface npc) {
        if (!active) {
            return false;
        }
        if (renderer.getClass() != RenderCustomNpc.class || !(npc instanceof EntityCustomNpc) || npc.world != Minecraft.getMinecraft().world) {
            return false;
        }
        Entity morph = ((EntityCustomNpc) npc).modelData.getEntity(npc);
        return morph == null || SceneItems.morph(morph);
    }

    /** The creature an NPC is drawn as, or null for the player model. */
    public static EntityLivingBase morph(EntityNPCInterface npc) {
        return ((EntityCustomNpc) npc).modelData.getEntity(npc);
    }

    public static boolean capturable(EntityLivingBase morph) {
        return SceneItems.morphLayers(morph);
    }

    /**
     * RenderManager.renderEntityStatic sends the light level of every entity to GL (RenderCallsPatch leads the
     * call here). For an NPC of the scene the value alone is enough.
     */
    public static void light(int unit, float x, float y, Entity e) {
        if (active && e instanceof EntityCustomNpc && unit == OpenGlHelper.lightmapTexUnit) {
            Render<Entity> r = Minecraft.getMinecraft().getRenderManager().getEntityRenderObject(e);
            if (r instanceof RenderNPCInterface && accepts((RenderNPCInterface<?>) r, (EntityNPCInterface) e)) {
                SceneState.lightAhead(x, y);
                return;
            }
        }
        OpenGlHelper.setLightmapTextureCoords(unit, x, y);
        if (active && unit == OpenGlHelper.lightmapTexUnit) {
            SceneState.lightReal(x, y);
        }
    }

    /** Something is about to be drawn the original way: GL gets the light level it expects. */
    public static void settle() {
        if (active) {
            SceneState.settle();
        }
    }

    public static void shadow(EntityNPCInterface npc, double x, double y, double z, float size, float strength, float pt) {
        SceneShadow.add(npc.world, npc, x, y, z, size, strength, pt);
    }

    // Handlers of the public render events may move the NPC. Those of the mods below do it through
    // GlStateManager, which the tap sees; for any other mod the real matrix is read back after the event.
    private static final String[] TAPPED = {"noppes.", "moe.plushie.armourers_workshop.", "com.flansmod.", "com.elytradev."};
    private static final RenderLivingEvent.Pre<?> PRE = new RenderLivingEvent.Pre<EntityNPCInterface>(null, null, 0.0f, 0.0, 0.0, 0.0);
    private static IEventListener[] known;
    private static int bus = -1;
    private static boolean strict = true;

    private static void listeners() {
        try {
            if (bus < 0) {
                Field f = EventBus.class.getDeclaredField("busID");
                f.setAccessible(true);
                bus = f.getInt(MinecraftForge.EVENT_BUS);
            }
            IEventListener[] now = PRE.getListenerList().getListeners(bus);
            if (now == known) {
                return;
            }
            known = now;
            strict = false;
            StringBuilder other = new StringBuilder();
            for (IEventListener l : now) {
                if (l instanceof EventPriority) {
                    continue;
                }
                String name = String.valueOf(l);
                boolean tapped = false;
                for (String p : TAPPED) {
                    tapped |= name.startsWith("ASM: " + p);
                }
                if (!tapped) {
                    strict = true;
                    other.append(' ').append(name);
                }
            }
            if (strict) {
                System.out.println("RWSCENE render event handlers checked by matrix:" + other);
            }
        } catch (ReflectiveOperationException e) {
            strict = true;
        }
    }

    /** Around the public render events: a handler that moves the NPC does so on the real matrix. */
    public static void watch() {
        if (strict) {
            SceneState.settle();
        }
        SceneGl.watch();
    }

    public static boolean endWatch() {
        boolean touched = SceneGl.endWatch();
        if (!touched && strict) {
            CHECK.clear();
            GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, CHECK);
            for (int i = 0; i < 16; ++i) {
                touched |= CHECK.get(i) != BASE.get(i);
            }
        }
        return touched;
    }

    /** Capture starts: GL calls no longer reach the driver until {@link #end}. */
    public static boolean begin() {
        if (!SceneState.read(SceneGl.st)) {
            ++npcsOriginal;
            return false;
        }
        SceneGl.begin(base);
        ++npcs;
        return true;
    }

    public static void end() {
        SceneGl.off();
        SceneState.captured(SceneGl.st[SceneGl.LIGHTMAP]);
    }

    public static boolean capturing() {
        return SceneGl.capturing();
    }

    public static void beginUnit(int unit, int overlay) {
        SceneGl.beginUnit(unit, overlay);
    }

    public static boolean endUnit() {
        return SceneGl.endUnit();
    }

    /** An exception left the unit half done. */
    public static void dropUnit() {
        if (SceneGl.capturing()) {
            SceneGl.rollback();
        }
    }

    /** The next unit is drawn the original way: matrix and state go to GL. */
    public static void live() {
        SceneGl.off();
        ++unitsLive;
        GL11.glPushMatrix();
        MATRIX.clear();
        SceneGl.stack.get(MATRIX);
        GL11.glLoadMatrix(MATRIX);
        SceneState.apply(SceneGl.st);
    }

    public static void endLive() {
        GL11.glPopMatrix();
        int light = SceneGl.st[SceneGl.LIGHTMAP], normal = SceneGl.st[SceneGl.NORMAL];
        SceneState.read(SceneGl.st);
        SceneGl.st[SceneGl.NORMAL] = normal;
        SceneState.light(light);
        SceneGl.st[SceneGl.LIGHTMAP] = light;
        SceneGl.resume();
    }

    /** The hurt tint of RenderLivingBase.setBrightness. */
    public static int hurtOverlay() {
        return SceneGl.pack(1.0f, 0.0f, 0.0f, 0.3f);
    }

    /** RenderLivingBase.unsetBrightness leaves white as the current colour. */
    public static void white() {
        SceneGl.put(SceneGl.COLOR, -1);
    }

    /** Whether the capture knows everything this layer does for this NPC. */
    public static boolean nothing(LayerRenderer<?> layer, EntityLivingBase e) { return ForeignLayers.nothing(layer, e); }

    public static boolean capturable(LayerRenderer<?> layer, EntityNPCInterface npc, ModelBiped model) {
        Class<?> c = layer.getClass();
        if (c == noppes.npcs.rework.render.LegionKit.class) { return true; }
        if (c == LayerHeldItem.class || c == noppes.npcs.rework.battle.client.BattleHeldLayer.class) {
            return SceneItems.item(npc.getHeldItemMainhand(), npc) && SceneItems.item(npc.getHeldItemOffhand(), npc);
        }
        if (c == LayerBipedArmor.class || c == noppes.npcs.rework.render.ArmorModels.Layer.class) {
            return SceneItems.armor(npc.getItemStackFromSlot(EntityEquipmentSlot.CHEST), npc, EntityEquipmentSlot.CHEST, model)
                    && SceneItems.armor(npc.getItemStackFromSlot(EntityEquipmentSlot.LEGS), npc, EntityEquipmentSlot.LEGS, model)
                    && SceneItems.armor(npc.getItemStackFromSlot(EntityEquipmentSlot.FEET), npc, EntityEquipmentSlot.FEET, model)
                    && SceneItems.armor(npc.getItemStackFromSlot(EntityEquipmentSlot.HEAD), npc, EntityEquipmentSlot.HEAD, model);
        }
        if (c == noppes.npcs.rework.render.StandardLayer.class) { return noppes.npcs.rework.render.StandardLayer.of(npc).isEmpty(); }
        if (c == LayerCustomHead.class) {
            return SceneItems.head(npc.getItemStackFromSlot(EntityEquipmentSlot.HEAD), npc);
        }
        return c.getName().startsWith("noppes.npcs.client.layer.") || ForeignLayers.plain(layer, npc)
                || SceneGl.refuse("layer " + c.getName());
    }

    /** Name label in the capture; false = the caller leaves it for after the army. */
    public static boolean textUsable(FontRenderer fr) {
        return SceneText.usable(fr);
    }

    public static void text(FontRenderer fr, String text, int color) {
        SceneText.drawCentered(fr, text, color);
    }

    public static void nameLater(RenderNPCInterface<?> renderer, EntityNPCInterface npc, double x, double y, double z) {
        LATER.add(new Object[] {renderer, npc, x, y, z, SceneGl.st[SceneGl.LIGHTMAP]});
    }

    /** An eyelid takes 150 ms: sixteen steps keep the pieces few and look the same. */
    public static float step(float f) {
        return SceneGl.capturing() ? Math.round(f * 16.0f) / 16.0f : f;
    }

    // ---- life cycle ----

    private static void install() {
        installed = true;
        ((IReloadableResourceManager) Minecraft.getMinecraft().getResourceManager()).registerReloadListener(m -> resetPending = true);
        MinecraftForge.EVENT_BUS.register(new Listener());
    }

    /** Forge's server-world events come from another thread; the render thread does the work. */
    public static final class Listener {
        @SubscribeEvent
        public void unload(WorldEvent.Unload e) {
            if (e.getWorld().isRemote) {
                resetPending = true;
            }
        }
    }

    private static void reset() {
        resetPending = false;
        failed = false;
        SceneBatch.forget();
        SceneMeshes.clear();
        SceneItems.clear();
        SceneText.clear();
    }

    // ---- harness ----

    public static boolean ready() {
        return !failed && "1".equals(System.getProperty(PROP_PATCH));
    }

    public static boolean failed() {
        return failed;
    }

    public static int meshes() {
        return SceneMeshes.live();
    }

    public static int meshVertices() {
        return SceneMeshes.vertices();
    }

    public static long drawCalls() {
        return SceneProgram.calls;
    }

    public static String refusedText() {
        return text(REFUSED);
    }

    public static String abortText() {
        return text(SceneGl.ABORTS);
    }

    public static String listText() {
        return "listov=" + SceneGl.listsRecorded + ",neponovljivih=" + SceneGl.listsBad + ",predmetov=" + SceneItems.itemsBuilt
                + ",predmetovIzZapisa=" + SceneItems.itemsCached;
    }

    private static String text(Map<String, Long> m) {
        StringBuilder b = new StringBuilder();
        for (Map.Entry<String, Long> e : m.entrySet()) {
            b.append(b.length() == 0 ? "" : ",").append(e.getKey()).append('=').append(e.getValue());
        }
        return b.length() == 0 ? "none" : b.toString();
    }
}
