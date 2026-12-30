package noppes.npcs.rework.slave;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import noppes.npcs.CustomNpcs;

/** In the hand it shows all previews; a click calls the menu of the crew; sneaking, a click on the ground says where the mine goes. */
public final class WhistleItem extends Item {
    static WhistleItem item;

    WhistleItem() {
        setRegistryName("customnpcs", "slave_whistle");
        setUnlocalizedName("slave_whistle");
        setMaxStackSize(1);
        setCreativeTab(CreativeTabs.TOOLS);
    }

    public static boolean is(ItemStack s) { return item != null && !s.isEmpty() && s.getItem() == item; }
    public static boolean held(EntityPlayer p) { return is(p.getHeldItemMainhand()) || is(p.getHeldItemOffhand()); }

    @Override public String getItemStackDisplayName(ItemStack s) { return Slaves.t("Piščalka za sužnje", "Slave Whistle"); }

    @Override public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand hand) {
        if (!w.isRemote && CustomNpcs.RwSlaves != 1) { Slaves.tell(p, Slaves.t("Sužnji so izklopljeni.", "Slaves are switched off.")); }
        else if (!w.isRemote) { blow(w, p); Net.open((EntityPlayerMP) p, Crews.of(p.getUniqueID())); }
        return new ActionResult<ItemStack>(EnumActionResult.SUCCESS, p.getHeldItem(hand));
    }

    @Override public EnumActionResult onItemUse(EntityPlayer p, World w, BlockPos at, EnumHand hand, EnumFacing f, float x, float y, float z) {
        if (!p.isSneaking() || CustomNpcs.RwSlaves != 1) { return EnumActionResult.PASS; }
        if (!w.isRemote) {
            Crew c = Crews.of(p.getUniqueID());
            c.name = p.getName();
            if (c.dim != w.provider.getDimension()) { Slaves.tell(p, Slaves.t("Tvoji sužnji so v drugi dimenziji.", "Your slaves are in another dimension.")); return EnumActionResult.SUCCESS; }
            if (c.home() == null) { Slaves.tell(p, Slaves.t("Najprej postavi skrinjo za sužnje.", "Put down a slave chest first.")); return EnumActionResult.SUCCESS; }
            c.mine.wish = at.up();
            blow(w, p);
            Slaves.tell(p, Slaves.t("Rudnik bo tukaj.", "The mine will be here."));
        }
        return EnumActionResult.SUCCESS;
    }

    private static void blow(World w, EntityPlayer p) { w.playSound(null, p.posX, p.posY, p.posZ, SoundEvents.BLOCK_NOTE_FLUTE, SoundCategory.PLAYERS, 1.2F, 1.6F); }
}
