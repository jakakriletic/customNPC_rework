package si.ladja.xaerofleet.diorama;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.player.EntityPlayer;
import xaero.map.element.MapElementReader;
import xaero.map.graphics.MapRenderHelper;
import xaero.map.gui.GuiMap;

/** What {@code DioramaTransformer} calls from inside Xaero's map. Every one gives Xaero's own result on the flat map. */
public final class DioramaHooks {
    private static final Map<Class<?>, Method[]> HEIGHTS = new HashMap<>();
    /** Highlights Xaero draws into its frame buffer, where the model would hide them: drawn after it. */
    private static final List<int[]> MARKS = new ArrayList<>();
    private static final List<float[]> MARK_COLOURS = new ArrayList<>();

    private DioramaHooks() { }

    /** Before Xaero looks up which block the cursor is on; the first thing it does in a frame. */
    public static int pickZ(int z, GuiMap gui) {
        MARKS.clear();
        MARK_COLOURS.clear();
        return DioramaMap.pickZ(z, gui);
    }

    /** Xaero marks the chunk at the cursor, and the chunks selected for an export. */
    public static void highlight(int cameraX, int cameraZ, int left, int right, int top, int bottom,
                                 float r0, float g0, float b0, float a0, float r1, float g1, float b1, float a1) {
        if (DioramaMap.showing()) {
            int up = (int) Math.round(DioramaMap.cursorRise());
            MARKS.add(new int[] {cameraX, cameraZ, left, right, top - up, bottom - up});
            MARK_COLOURS.add(new float[] {r0, g0, b0, a0, r1, g1, b1, a1});
        } else {
            MapRenderHelper.renderDynamicHighlight(cameraX, cameraZ, left, right, top, bottom, r0, g0, b0, a0, r1, g1, b1, a1);
        }
    }

    /** Xaero's map is on the screen; waypoints, players and arrows come next. */
    public static void draw(GuiMap gui) {
        DioramaMap.draw(gui);
        if (!DioramaMap.showing()) return;
        for (int i = 0; i < MARKS.size(); i++) {
            int[] m = MARKS.get(i);
            float[] c = MARK_COLOURS.get(i);
            GlStateManager.pushMatrix();
            GlStateManager.translate(m[0] - DioramaMap.cameraX(gui), m[1] - DioramaMap.cameraZ(gui), 0);
            MapRenderHelper.renderDynamicHighlight(m[0], m[1], m[2], m[3], m[4], m[5], c[0], c[1], c[2], c[3], c[4], c[5], c[6], c[7]);
            GlStateManager.popMatrix();
        }
        GlStateManager.enableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.enableAlpha();
        GlStateManager.color(1F, 1F, 1F, 1F);
    }

    /** z (from the camera) of the player's arrow; arrows at the edge of the screen stay there. */
    public static double arrowZ(double x, double z, GuiMap gui) {
        EntityPlayer p = Minecraft.getMinecraft().player;
        if (p == null || !DioramaMap.showing()) return z;
        double dz = z + DioramaMap.cameraZ(gui) - p.posZ;
        if (Math.abs(x + DioramaMap.cameraX(gui) - p.posX) > 0.01 || dz < -0.01 || dz > 24 / DioramaMap.scale(gui)) return z;
        return z - DioramaMap.rise(p.posY);
    }

    /** z (from the camera) of a footprint on the ground. */
    public static double dotZ(double x, double z, GuiMap gui) {
        if (!DioramaMap.showing()) return z;
        double cx = DioramaMap.cameraX(gui), cz = DioramaMap.cameraZ(gui);
        return DioramaMap.groundV(x + cx, z + cz) - cz;
    }

    /** z of a waypoint or player on the map: at its own height, or on the ground where it has none. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static double renderZ(Object of, Object element, Object context, float partial) {
        MapElementReader reader = (MapElementReader) of;
        double z = reader.getRenderZ(element, context, partial);
        if (!DioramaMap.showing()) return z;
        double y = height(element);
        return Double.isNaN(y) ? DioramaMap.groundV(reader.getRenderX(element, context, partial), z) : z - DioramaMap.rise(y);
    }

    private static double height(Object element) {
        Method[] m = HEIGHTS.computeIfAbsent(element.getClass(), c -> new Method[] {method(c, "getY"), method(c, "isyIncluded")});
        if (m[0] == null) return Double.NaN;
        try {
            if (m[1] != null && !(Boolean) m[1].invoke(element)) return Double.NaN;
            return ((Number) m[0].invoke(element)).doubleValue();
        } catch (ReflectiveOperationException | RuntimeException e) {
            return Double.NaN;
        }
    }

    private static Method method(Class<?> c, String name) {
        try {
            Method m = c.getMethod(name);
            m.setAccessible(true);
            return m;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }
}
