package noppes.npcs.rework.render.scene;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.RenderItem;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.client.renderer.entity.RwRenderAccess;
import net.minecraft.client.renderer.entity.layers.LayerArrow;
import net.minecraft.client.renderer.entity.layers.LayerBipedArmor;
import net.minecraft.client.renderer.entity.layers.LayerCustomHead;
import net.minecraft.client.renderer.entity.layers.LayerElytra;
import net.minecraft.client.renderer.entity.layers.LayerEntityOnShoulder;
import net.minecraft.client.renderer.entity.layers.LayerHeldItem;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import noppes.npcs.entity.EntityNPCInterface;

/**
 * M17: held items and armour. An item model is recorded once per model and tint instead of being rebuilt quad
 * by quad for every NPC and frame. Also decides which equipment may be captured at all: code of other mods can
 * call GL directly, which the capture would not see, so only known kinds are taken.
 */
public final class SceneItems {
    private static final class Entry {
        List<BakedQuad>[] quads;
        int[] tints;
        int[] colors;
        int color;
        boolean plain;
        SceneRec rec;
        Entry other;
    }

    private static final int SIDES = 7;
    private static final Map<IBakedModel, Entry> MODELS = new IdentityHashMap<IBakedModel, Entry>();
    private static final Map<Class<?>, Boolean> CLEAN = new HashMap<Class<?>, Boolean>();
    private static final Map<Class<?>, Boolean> OWN_ARMOR_MODEL = new HashMap<Class<?>, Boolean>();
    private static MethodHandle renderModel;
    private static boolean broken, original;
    static long itemsCached, itemsBuilt;

    private SceneItems() {
    }

    static void clear() {
        MORPHS.clear();
        MODELS.clear();
    }

    // ---- RenderItem.renderModel(IBakedModel, int, ItemStack) ----

    /** Hook at the head of the method: true when the model was drawn from its record. */
    public static boolean renderModel(final RenderItem ri, final IBakedModel model, final int color, final ItemStack stack) {
        if (original || broken || !SceneGl.capturing()) {
            return false;
        }
        Entry first = MODELS.get(model);
        boolean plain = stack.isEmpty();
        for (Entry e = first; e != null; e = e.other) {
            if (e.color == color && e.plain == plain && same(e, model, stack)) {
                if (e.rec == null) {
                    return false;
                }
                ++itemsCached;
                e.rec.replay(SceneGl.stack);
                return true;
            }
        }
        if (first != null && depth(first) >= 16) {
            // A model that never repeats itself (or many dyes): start over.
            MODELS.remove(model);
            first = null;
        }
        if (MODELS.size() > 4096) {
            MODELS.clear();
            first = null;
        }
        Entry e = new Entry();
        e.color = color;
        e.plain = plain;
        e.quads = quads(model);
        e.tints = tints(e.quads, color, plain);
        e.colors = colors(e.tints, stack);
        SceneRec r = SceneGl.record(new Runnable() {
            @Override
            public void run() {
                original = true;
                try {
                    handle().invoke(ri, model, color, stack);
                } catch (RuntimeException x) {
                    throw x;
                } catch (Throwable x) {
                    throw new IllegalStateException(x);
                } finally {
                    original = false;
                }
            }
        });
        ++itemsBuilt;
        // A glowing model takes the light of its holder into the recording: repeat only within this draw.
        boolean keep = r.bad == null && !r.light;
        e.rec = keep ? r : null;
        e.other = first;
        MODELS.put(model, e);
        if (!keep) {
            return false;
        }
        r.replay(SceneGl.stack);
        return true;
    }

    private static MethodHandle handle() throws IllegalAccessException {
        if (renderModel == null) {
            try {
                renderModel = MethodHandles.lookup().unreflect(ReflectionHelper.findMethod(RenderItem.class, "renderModel",
                        "func_191967_a", IBakedModel.class, int.class, ItemStack.class));
            } catch (RuntimeException x) {
                broken = true;
                throw x;
            }
        }
        return renderModel;
    }

    private static int depth(Entry e) {
        int n = 0;
        for (; e != null; e = e.other) {
            ++n;
        }
        return n;
    }

    @SuppressWarnings("unchecked")
    private static List<BakedQuad>[] quads(IBakedModel model) {
        List<BakedQuad>[] q = new List[SIDES];
        for (int i = 0; i < SIDES; ++i) {
            q[i] = side(model, i);
        }
        return q;
    }

    private static List<BakedQuad> side(IBakedModel model, int i) {
        return model.getQuads((IBlockState) null, i < 6 ? EnumFacing.VALUES[i] : null, 0L);
    }

    /** Same lists of quads as when recorded, and the same tint colours. */
    private static boolean same(Entry e, IBakedModel model, ItemStack stack) {
        for (int i = 0; i < SIDES; ++i) {
            if (side(model, i) != e.quads[i]) {
                return false;
            }
        }
        for (int i = 0; i < e.tints.length; ++i) {
            if (tint(stack, e.tints[i]) != e.colors[i]) {
                return false;
            }
        }
        return true;
    }

    private static int tint(ItemStack stack, int index) {
        return Minecraft.getMinecraft().getItemColors().colorMultiplier(stack, index);
    }

    private static int[] tints(List<BakedQuad>[] quads, int color, boolean plain) {
        java.util.BitSet used = new java.util.BitSet();
        if (color == -1 && !plain) {
            for (List<BakedQuad> list : quads) {
                for (BakedQuad q : list) {
                    if (q.hasTintIndex() && q.getTintIndex() >= 0) {
                        used.set(q.getTintIndex());
                    }
                }
            }
        }
        return used.stream().toArray();
    }

    private static int[] colors(int[] tints, ItemStack stack) {
        int[] c = new int[tints.length];
        for (int i = 0; i < c.length; ++i) {
            c[i] = tint(stack, tints[i]);
        }
        return c;
    }

    // ---- what may be captured ----

    private static boolean known(Class<?> c) {
        String n = c.getName();
        return n.startsWith("net.minecraft.") || n.startsWith("net.minecraftforge.") || n.startsWith("noppes.npcs.");
    }

    static boolean item(ItemStack stack, EntityLivingBase holder) {
        if (stack.isEmpty()) {
            return true;
        }
        IBakedModel model = Minecraft.getMinecraft().getRenderItem().getItemModelWithOverrides(stack, holder.world, holder);
        if (!known(model.getClass())) {
            return SceneGl.refuse("item model " + model.getClass().getName());
        }
        return !model.isBuiltInRenderer() || known(stack.getItem().getTileEntityItemStackRenderer().getClass())
                || SceneGl.refuse("item renderer " + stack.getItem().getTileEntityItemStackRenderer().getClass().getName());
    }

    static boolean head(ItemStack stack, EntityLivingBase holder) {
        if (stack.isEmpty()) {
            return true;
        }
        return item(stack, holder);
    }

    static boolean armor(ItemStack stack, EntityLivingBase wearer, EntityEquipmentSlot slot, ModelBiped standard) {
        if (stack.isEmpty() || !(stack.getItem() instanceof net.minecraft.item.ItemArmor)) {
            return true;
        }
        Item item = stack.getItem();
        Boolean own = OWN_ARMOR_MODEL.get(item.getClass());
        if (own == null) {
            own = overrides(item.getClass());
            OWN_ARMOR_MODEL.put(item.getClass(), own);
        }
        if (!own) {
            return true;
        }
        ModelBiped model = noppes.npcs.rework.render.ArmorModels.of(wearer, stack, slot, standard);
        return model == null || model == standard || clean(model);
    }

    private static boolean overrides(Class<?> c) {
        try {
            return c.getMethod("getArmorModel", EntityLivingBase.class, ItemStack.class, EntityEquipmentSlot.class,
                    ModelBiped.class).getDeclaringClass() != Item.class;
        } catch (NoSuchMethodException x) {
            return true;
        }
    }

    private static final Map<RenderLivingBase<?>, Boolean> MORPHS = new java.util.IdentityHashMap<RenderLivingBase<?>, Boolean>();

    /** An NPC drawn as another creature: its renderer and model must leave GL to the helpers the tap sees. */
    static boolean morph(Entity e) {
        Render<?> render = Minecraft.getMinecraft().getRenderManager().getEntityRenderObject(e);
        if (!(render instanceof RenderLivingBase)) {
            return false;
        }
        RenderLivingBase<?> r = (RenderLivingBase<?>) render;
        Boolean ok = MORPHS.get(r);
        if (ok == null) {
            ok = !(e instanceof EntityNPCInterface) && cleanClass(r.getClass()) && cleanClass(r.getMainModel().getClass());
            for (ModelRenderer part : r.getMainModel().boxList) {
                ok &= cleanClass(part.getClass());
            }
            MORPHS.put(r, ok);
        }
        return ok;
    }

    /** The layers of that creature, drawn as one unit. */
    static boolean morphLayers(EntityLivingBase e) {
        RenderLivingBase<?> r = (RenderLivingBase<?>) (Render<?>) Minecraft.getMinecraft().getRenderManager().getEntityRenderObject(e);
        for (LayerRenderer<?> layer : RwRenderAccess.layers(r)) {
            if (!known(layer.getClass())) {
                if (ForeignLayers.plain(layer, e)) {
                    continue;
                }
                return SceneGl.refuse("layer " + layer.getClass().getName());
            }
            if (layer instanceof LayerArrow || layer instanceof LayerEntityOnShoulder) {
                return false;
            }
            if (layer instanceof LayerHeldItem) {
                if (!item(e.getHeldItemMainhand(), e) || !item(e.getHeldItemOffhand(), e)) {
                    return false;
                }
            } else if (layer instanceof LayerCustomHead) {
                if (!head(e.getItemStackFromSlot(EntityEquipmentSlot.HEAD), e)) {
                    return false;
                }
            } else if (layer instanceof LayerElytra) {
                if (e.getItemStackFromSlot(EntityEquipmentSlot.CHEST).getItem() == Items.ELYTRA) {
                    return false;
                }
            } else if (layer instanceof LayerBipedArmor) {
                if (!(r.getMainModel() instanceof ModelBiped)) {
                    return false;
                }
                for (EntityEquipmentSlot s : ARMOR) {
                    if (!armor(e.getItemStackFromSlot(s), e, s, (ModelBiped) r.getMainModel())) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private static final EntityEquipmentSlot[] ARMOR = {EntityEquipmentSlot.CHEST, EntityEquipmentSlot.LEGS, EntityEquipmentSlot.FEET,
        EntityEquipmentSlot.HEAD};

    /** A model of another mod is taken only when neither it nor its parts mention LWJGL themselves. */
    private static boolean clean(ModelBiped model) {
        if (!cleanClass(model.getClass())) {
            return false;
        }
        for (ModelRenderer part : model.boxList) {
            if (!cleanClass(part.getClass())) {
                return false;
            }
        }
        return true;
    }

    private static boolean cleanClass(Class<?> c) {
        Boolean ok = CLEAN.get(c);
        if (ok == null) {
            ok = true;
            for (Class<?> k = c; ok && k != null && k != Object.class && !known(k); k = k.getSuperclass()) {
                ok = !mentionsGl(k);
            }
            CLEAN.put(c, ok);
            if (!ok) {
                System.out.println("RWSCENE armour model draws by itself, original kept: " + c.getName());
            }
        }
        return ok;
    }

    private static boolean mentionsGl(Class<?> c) {
        String file = c.getName().substring(c.getName().lastIndexOf('.') + 1) + ".class";
        try (InputStream in = c.getResourceAsStream(file)) {
            if (in == null) {
                return true;
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            for (int n; (n = in.read(buffer)) > 0;) {
                out.write(buffer, 0, n);
            }
            return out.toString("ISO-8859-1").contains("org/lwjgl/opengl/");
        } catch (java.io.IOException x) {
            return true;
        }
    }
}
