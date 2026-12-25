package noppes.npcs.rework.render.scene;

import java.lang.reflect.Method;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;

/**
 * M17: layers of other mods run as ordinary GL, one interruption per NPC. Armourer's Workshop puts its own layers
 * on every creature: one for skins, and one in place of the held items. Without a skin on the wearer or on the
 * item the first draws nothing and the second does exactly what vanilla does; only then they run in the capture.
 */
final class ForeignLayers {
    private static final String AW = "moe.plushie.armourers_workshop.";
    private static final int OTHER = 0, SKINS = 1, HELD = 2;
    private static final Map<Class<?>, Integer> KINDS = new IdentityHashMap<Class<?>, Integer>();
    private static boolean bound, usable;
    private static Method get, types, slots, descriptor, ofStack;

    // The skin layer and the item layer of one NPC follow each other.
    private static long bareFor = -1L;
    private static int bareId;
    private static boolean bare;
    /** NPCs without a skin and when to look again (nanoseconds): a new skin shows half a second later at the latest. */
    private static final it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap BARE = new it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap();

    private ForeignLayers() {
    }

    /** The skin layer of an NPC without a skin: it only looks through all kinds and slots once more and draws nothing. */
    static boolean nothing(LayerRenderer<?> layer, EntityLivingBase e) {
        Integer kind = usable ? KINDS.get(layer.getClass()) : null;
        if (kind == null || kind != SKINS) { return false; }
        try { return bare(e); } catch (ReflectiveOperationException | RuntimeException ex) { return false; }
    }

    /** True when the layer is known to need nothing beyond the vanilla calls for this entity. */
    static boolean plain(LayerRenderer<?> layer, EntityLivingBase e) {
        Class<?> c = layer.getClass();
        Integer kind = KINDS.get(c);
        if (kind == null) {
            String n = c.getName();
            // Exact classes: some of the others move the matrix through GL11 even without a skin.
            kind = n.equals(AW + "common.addons.AddonCustomNPCS$SkinLayerRendererCustomNPC")
                    || n.equals(AW + "client.render.entity.SkinLayerRendererBibed") ? SKINS
                    : n.equals(AW + "client.render.entity.SkinLayerRendererHeldItem") ? HELD : OTHER;
            KINDS.put(c, kind);
            if (n.equals(AW + "common.addons.AddonCustomNPCS$SkinLayerRendererCustomNPC")) { idle(layer); }
            if (kind != OTHER && !bound) {
                bound = true;
                usable = bind(c.getClassLoader());
            }
        }
        if (kind == OTHER || !usable) {
            return false;
        }
        try {
            if (!bare(e)) {
                return SceneGl.refuse("Armourer's Workshop skin on an NPC");
            }
            if (kind == SKINS) {
                return true;
            }
            ItemStack main = e.getHeldItemMainhand(), off = e.getHeldItemOffhand();
            if (!main.isEmpty() && ofStack.invoke(null, main) != null || !off.isEmpty() && ofStack.invoke(null, off) != null) {
                return SceneGl.refuse("Armourer's Workshop skin on a held item");
            }
            return SceneItems.item(main, e) && SceneItems.item(off, e);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            usable = false;
            return false;
        }
    }

    /**
     * M20: this layer also listens to the end of drawing of every creature. There it looks up our class by name
     * (Class.forName, the dearest single call in a battle) and in this version then does nothing: both branches return.
     */
    private static void idle(Object layer) {
        net.minecraftforge.fml.common.ModContainer aw = net.minecraftforge.fml.common.Loader.instance().getIndexedModList().get("armourers_workshop");
        if (aw != null && "1.12.2-0.51.0".equals(aw.getVersion())) {
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(layer);
        }
    }

    private static boolean bare(Entity e) throws ReflectiveOperationException {
        if (bareFor != NpcScene.npcs || bareId != e.getEntityId()) {
            long now = System.nanoTime(), until = BARE.get(e.getEntityId());
            if (until - now > 0L && until - now < 600000000L) { bare = true; } else {
                bare = skinless(e);
                if (BARE.size() > 4096) { BARE.clear(); }
                if (bare) { BARE.put(e.getEntityId(), now + 400000000L + (e.getEntityId() * 7919 & 63) * 2000000L); } else { BARE.remove(e.getEntityId()); }
            }
            bareFor = NpcScene.npcs;
            bareId = e.getEntityId();
        }
        return bare;
    }

    private static boolean skinless(Entity e) throws ReflectiveOperationException {
        Object skins = get.invoke(null, e);
        if (skins == null) {
            return true;
        }
        Object[] all = (Object[]) types.invoke(skins);
        for (int t = 0; t < all.length; ++t) {
            int n = (Integer) slots.invoke(skins, all[t]);
            for (int i = 0; i < n; ++i) {
                if (descriptor.invoke(skins, all[t], i) != null) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean bind(ClassLoader loader) {
        try {
            Class<?> cap = Class.forName(AW + "api.common.capability.IEntitySkinCapability", false, loader);
            Class<?> type = Class.forName(AW + "api.common.skin.type.ISkinType", false, loader);
            get = Class.forName(AW + "common.capability.entityskin.EntitySkinCapability", false, loader).getMethod("get", Entity.class);
            types = cap.getMethod("getValidSkinTypes");
            slots = cap.getMethod("getSlotCountForSkinType", type);
            descriptor = cap.getMethod("getSkinDescriptor", type, int.class);
            ofStack = Class.forName(AW + "utils.SkinNBTHelper", false, loader).getMethod("getSkinDescriptorFromStack", ItemStack.class);
            return true;
        } catch (ReflectiveOperationException | LinkageError e) {
            System.out.println("RWSCENE Armourer's Workshop layers stay separate: " + e);
            return false;
        }
    }
}
