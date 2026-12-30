package noppes.npcs.rework.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Proxy;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.block.Block;
import net.minecraft.init.Bootstrap;
import net.minecraft.item.Item;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.registry.EntityEntry;
import net.minecraftforge.registries.IForgeRegistry;
import net.minecraftforge.registries.IForgeRegistryEntry;
import noppes.npcs.CustomNpcs;
import org.junit.After;
import org.junit.Test;

/** "Fatally missing registry entries": a client has every entry the mod can register, whatever its settings are. */
public class EntriesTest {
    private static final String[] HANDLERS = {"slave.Slaves", "builder.BuilderWand$Registration", "commandstaff.CommandStaff$Registration",
            "army.ArmyStaff$Registration", "general.GeneralStaff$Registration", "rig.RigSounds", "rig.RigCreatures"};
    private static final Class<?>[] ORDER = {Block.class, Item.class, IRecipe.class, SoundEvent.class, EntityEntry.class};
    private final int[] was = {CustomNpcs.RwAnimCore, CustomNpcs.RwArmies, CustomNpcs.RwCommandStaff, CustomNpcs.RwBuilderWand, CustomNpcs.RwSlaves};

    static { Bootstrap.register(); }
    @After public void back() { set(was[0], was[1], was[2], was[3], was[4]); Entries.client = null; }
    private static void set(int core, int armies, int staff, int wand, int slaves) {
        CustomNpcs.RwAnimCore = core; CustomNpcs.RwArmies = armies; CustomNpcs.RwCommandStaff = staff; CustomNpcs.RwBuilderWand = wand; CustomNpcs.RwSlaves = slaves;
    }

    @Test public void aClientHasAllOfThemWithEverythingOff() throws Exception {
        Entries.client = false;
        set(1, 1, 1, 1, 1);
        Set<String> server = all();
        for (String s : new String[] {"Item customnpcs:slave_whistle", "Block customnpcs:slave_chest", "IRecipe customnpcs:slave_chest", "Item customnpcs:jakas_builder_wand",
                "IRecipe customnpcs:general_staff", "EntityEntry customnpcs:behemoth", "EntityEntry customnpcs:ice_dragon"}) { assertTrue(s + " in " + server, server.contains(s)); }
        assertTrue("sounds: " + server, server.stream().filter(s -> s.startsWith("SoundEvent rwrig:")).count() >= 40);
        Entries.client = true;
        set(0, 0, 0, 0, 0);
        assertEquals(server, all());
    }

    /** An original client can still join a server on which all this is off. */
    @Test public void aServerWithEverythingOffHasNone() throws Exception {
        Entries.client = false;
        set(0, 0, 0, 0, 0);
        assertEquals(new TreeSet<String>(), all());
    }

    /** The two that are hung on the bus by the mod itself hang there behind Entries, not behind the setting. */
    @Test public void theModHangsThemUpForEveryClient() throws Exception {
        String s = new String(Files.readAllBytes(Paths.get("src/patch/java/noppes/npcs/CustomNpcs.java")), StandardCharsets.UTF_8).replace("\r", "");
        int at = s.indexOf("if (noppes.npcs.rework.core.Entries.here(RwAnimCore == 1)) {");
        String block = s.substring(at, s.indexOf("\n        }", at));
        assertTrue(block, block.contains("RigSounds()") && block.contains("RigCreatures()"));
    }

    private static Set<String> all() throws Exception {
        Set<String> out = new TreeSet<String>();
        for (String h : HANDLERS) {
            // On a server without the switch these two are not on the bus at all.
            if (h.startsWith("rig.") && !Entries.here(CustomNpcs.RwAnimCore == 1)) { continue; }
            Class<?> c = Class.forName("noppes.npcs.rework." + h);
            Constructor<?> k = c.getDeclaredConstructor();
            k.setAccessible(true);
            Object o = k.newInstance();
            for (Class<?> kind : ORDER) {
                for (Method m : c.getDeclaredMethods()) {
                    if (m.getParameterCount() != 1 || m.getParameterTypes()[0] != RegistryEvent.Register.class) { continue; }
                    Type t = ((ParameterizedType) m.getGenericParameterTypes()[0]).getActualTypeArguments()[0];
                    if (t == kind) { m.setAccessible(true); m.invoke(o, new RegistryEvent.Register(new ResourceLocation("test"), registry(kind, out))); }
                }
            }
        }
        return out;
    }

    private static IForgeRegistry<?> registry(final Class<?> kind, final Set<String> out) {
        return (IForgeRegistry<?>) Proxy.newProxyInstance(EntriesTest.class.getClassLoader(), new Class<?>[] {IForgeRegistry.class}, new InvocationHandler() {
            @Override public Object invoke(Object p, Method m, Object[] a) {
                if (m.getName().equals("register")) { out.add(kind.getSimpleName() + " " + ((IForgeRegistryEntry<?>) a[0]).getRegistryName()); return null; }
                if (m.getName().equals("registerAll")) { for (Object o : (Object[]) a[0]) { out.add(kind.getSimpleName() + " " + ((IForgeRegistryEntry<?>) o).getRegistryName()); } return null; }
                if (m.getName().equals("getRegistrySuperType")) { return kind; }
                throw new UnsupportedOperationException(m.getName());
            }
        });
    }
}
