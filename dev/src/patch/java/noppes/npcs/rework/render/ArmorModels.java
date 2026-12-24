package noppes.npcs.rework.render;

import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.client.renderer.entity.layers.LayerBipedArmor;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import noppes.npcs.CustomNpcs;

/**
 * M19: Epic Knights builds a new helmet model on every getArmorModel, so each knight in each frame compiled a dozen display
 * lists that nobody frees: a thousand men had 4 FPS until the memory was full. Its model depends only on the item, and
 * everything the item sets on it is set again by the armour layer before drawing, so one model per item is the same picture.
 */
public final class ArmorModels {
    private static final ModelBiped[] ASK = new ModelBiped[0];
    private static final Map<Item, ModelBiped[]> KEPT = new IdentityHashMap<Item, ModelBiped[]>();

    private ArmorModels() { }

    /** What {@code item.getArmorModel} says; may be null like there. Render thread only. */
    public static ModelBiped of(EntityLivingBase wearer, ItemStack stack, EntityEquipmentSlot slot, ModelBiped standard) {
        Item item = stack.getItem();
        ModelBiped[] kept = KEPT.get(item);
        if (kept == null) {
            kept = CustomNpcs.RwArmorModels == 1 && builds(item.getClass().getName()) ? new ModelBiped[EntityEquipmentSlot.values().length] : ASK;
            KEPT.put(item, kept);
        }
        if (kept == ASK) { return item.getArmorModel(wearer, stack, slot, standard); }
        ModelBiped m = kept[slot.ordinal()];
        if (m == null) {
            m = item.getArmorModel(wearer, stack, slot, standard);
            if (m != standard) { kept[slot.ordinal()] = m; }
        }
        return m;
    }

    /** Mods whose code was read: a new model each time, the same for every wearer and stack. */
    static boolean builds(String itemClass) { return itemClass.startsWith("com.magistuarmory.item."); }

    /** The vanilla armour layer of an NPC, asking {@link #of}. */
    public static final class Layer extends LayerBipedArmor {
        private final LayerBipedArmor given;

        /** RenderCustomNpc gives its own two models to the layer it made, after adding it: they are asked from there. */
        public Layer(RenderLivingBase<?> renderer, LayerBipedArmor given) { super(renderer); this.given = given; }

        @Override
        public ModelBiped getModelFromSlot(EntityEquipmentSlot slot) { return given == null ? super.getModelFromSlot(slot) : given.getModelFromSlot(slot); }

        @Override
        protected ModelBiped getArmorModelHook(EntityLivingBase wearer, ItemStack stack, EntityEquipmentSlot slot, ModelBiped standard) {
            ModelBiped m = of(wearer, stack, slot, standard);
            return m == null ? standard : m;
        }
    }
}
