package local.pq;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.Collections;
import java.util.Map;
import net.minecraftforge.client.event.ModelBakeEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** Test helper for the packaged client: leaves the world without closing the game, reloads resources with one LOTR model taken away. Orders: qa/pq.txt. */
@Mod(modid = "pqtest", name = "pqtest", version = "1", clientSideOnly = true, acceptableRemoteVersions = "*")
public final class PqMod {
    private static final String ICE = "customnpcs:lotr/ice_scimitar_uruk";
    private int poll;
    private boolean take;

    @Mod.EventHandler public void pre(FMLPreInitializationEvent e) { MinecraftForge.EVENT_BUS.register(this); }

    static void out(String s) {
        try { Files.write(new File("qa/pq-izhod.txt").toPath(), Collections.singletonList(s), StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND); }
        catch (Exception x) { throw new IllegalStateException(x); }
    }
    static Object get(Object o, Class<?> c, String f) throws Exception { Field x = c.getDeclaredField(f); x.setAccessible(true); return x.get(o); }
    static Object mc() throws Exception { return Class.forName("net.minecraft.client.Minecraft").getMethod("func_71410_x").invoke(null); }
    static Object call(Object o, String name, Object... a) throws Exception {
        for (Method m : o.getClass().getMethods()) { if (m.getName().equals(name) && m.getParameterCount() == a.length) { return m.invoke(o, a); } }
        throw new NoSuchMethodException(name);
    }

    @SubscribeEvent public void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END || ++poll % 5 != 0) { return; }
        File f = new File("qa/pq.txt");
        if (!f.isFile()) { return; }
        try {
            String s = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8).trim();
            if (!f.delete()) { return; }
            Object mc = mc();
            if (s.equals("leave")) {
                Object w = get(mc, mc.getClass(), "field_71441_e");
                call(w, "func_72882_A");
                mc.getClass().getMethod("func_71403_a", Class.forName("net.minecraft.client.multiplayer.WorldClient")).invoke(mc, (Object) null);
                call(mc, "func_147108_a", Class.forName("net.minecraft.client.gui.GuiMainMenu").newInstance());
            } else if (s.startsWith("reload")) {
                take = s.endsWith("missing");
                call(mc, "func_110436_a");
                take = false;
            }
            Object set = get(mc, mc.getClass(), "field_71474_y");
            Class<?> far = Class.forName("noppes.npcs.rework.far.FarRender");
            out("OK " + s + " looks=" + ((Map<?, ?>) get(null, far, "L2_STATE")).size() + " keptWorld=" + (get(null, far, "l2World") != null)
                    + " world=" + (get(mc, mc.getClass(), "field_71441_e") != null) + " player=" + (get(mc, mc.getClass(), "field_71439_g") != null)
                    + " frame=" + get(null, far, "frameNo") + " packs=" + get(set, set.getClass(), "field_151453_l"));
        } catch (Exception x) { out("ERR " + x + " " + x.getCause()); }
    }

    private static Object model(Object reg, String id) throws Exception {
        Object key = Class.forName("net.minecraft.client.renderer.block.model.ModelResourceLocation").getConstructor(String.class).newInstance(id + "#inventory");
        return call(reg, "func_82594_a", key);
    }
    private static Object registry(ModelBakeEvent e) throws Exception { return ModelBakeEvent.class.getMethod("getModelRegistry").invoke(e); }

    @SubscribeEvent(priority = EventPriority.HIGHEST) public void before(ModelBakeEvent e) {
        if (!take) { return; }
        try {
            Object reg = registry(e);
            Class<?> c = reg.getClass();
            while (!c.getName().endsWith("RegistrySimple")) { c = c.getSuperclass(); }
            Map<?, ?> all = (Map<?, ?>) get(reg, c, "field_82596_a");
            boolean gone = all.keySet().removeIf(k -> k.toString().equals(ICE + "_hand#inventory"));
            out("TAKEN " + gone + " " + reg.getClass().getName() + " left=" + model(reg, ICE + "_hand"));
        } catch (Exception x) { out("ERR bake " + x); }
    }
    @SubscribeEvent(priority = EventPriority.LOWEST) public void after(ModelBakeEvent e) {
        try {
            Object reg = registry(e);
            Object a = model(reg, "customnpcs:lotr/anduril"), i = model(reg, ICE);
            out("BAKED anduril=" + (a == null ? null : a.getClass().getName()) + " ice=" + (i == null ? null : i.getClass().getName()));
        } catch (Exception x) { out("ERR bake2 " + x); }
    }
}
