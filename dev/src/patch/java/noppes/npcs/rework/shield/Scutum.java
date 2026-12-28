package noppes.npcs.rework.shield;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemShield;
import net.minecraft.item.ItemStack;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** The long curved shield of a Roman legion. A vanilla shield in the hand of a player; for NPCs see {@link Shields}. */
public final class Scutum extends ItemShield {
    public static final List<Scutum> ALL = new ArrayList<Scutum>();
    public final String kind, title;

    private Scutum(String kind, String title, int uses) {
        this.kind = kind; this.title = title;
        setRegistryName("customnpcs", "scutum_" + kind);
        setUnlocalizedName("scutum_" + kind);
        setMaxDamage(uses);
        setCreativeTab(CreativeTabs.COMBAT);
    }

    @Override public String getItemStackDisplayName(ItemStack stack) { return this.title; }
    @Override public CreativeTabs getCreativeTab() { return CreativeTabs.COMBAT; }
    @Override public boolean isShield(ItemStack stack, net.minecraft.entity.EntityLivingBase holder) { return true; }
    @Override public boolean getIsRepairable(ItemStack shield, ItemStack with) { return with.getItem() == Items.IRON_INGOT; }

    public static final class Registration {
        @SubscribeEvent public void items(RegistryEvent.Register<Item> e) {
            ALL.clear();
            ALL.add(new Scutum("legion", "Scutum of the Legion", 640));
            ALL.add(new Scutum("praetorian", "Praetorian Scutum", 820));
            ALL.add(new Scutum("centurion", "Scutum of the Centurion", 820));
            for (Scutum s : ALL) { e.getRegistry().register(s); }
        }
    }
}
