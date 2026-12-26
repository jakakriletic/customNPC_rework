package noppes.npcs.rework.guns;

import java.util.List;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** A gun in the hand. A stack without a count of rounds is a full one. */
public final class GunItem extends Item {
    public final GunSpec spec;

    GunItem(GunSpec spec) {
        this.spec = spec;
        setRegistryName("customnpcs", spec.id);
        setUnlocalizedName("rwguns." + spec.id);
        setMaxStackSize(1);
        setCreativeTab(GunItems.TAB);
    }

    public static GunSpec of(ItemStack s) { return !s.isEmpty() && s.getItem() instanceof GunItem ? ((GunItem) s.getItem()).spec : null; }
    /** The gun he shoots with: only the main hand holds one. */
    public static GunSpec in(EntityLivingBase e) { return of(e.getHeldItemMainhand()); }

    public static int rounds(ItemStack s) { NBTTagCompound t = s.getTagCompound(); return t != null && t.hasKey("rwRounds") ? t.getInteger("rwRounds") : of(s).magazine; }
    static void rounds(ItemStack s, int n) { tag(s).setInteger("rwRounds", n); }
    static int loose(ItemStack s) { NBTTagCompound t = s.getTagCompound(); return t == null ? 0 : t.getInteger("rwLoose"); }
    static void loose(ItemStack s, int n) { if (n > 0) { tag(s).setInteger("rwLoose", n); } else if (s.hasTagCompound()) { s.getTagCompound().removeTag("rwLoose"); } }
    private static NBTTagCompound tag(ItemStack s) { if (!s.hasTagCompound()) { s.setTagCompound(new NBTTagCompound()); } return s.getTagCompound(); }

    @Override public String getItemStackDisplayName(ItemStack s) { return spec.name; }
    @Override public boolean isEnchantable(ItemStack s) { return true; }
    @Override public int getItemEnchantability() { return 14; }
    @Override public boolean isFull3D() { return true; }
    @Override public boolean shouldCauseReequipAnimation(ItemStack a, ItemStack b, boolean slot) { return slot || a.getItem() != b.getItem(); }
    // The left button shoots: no arm that swings, nothing is hit or dug with a gun.
    @Override public boolean onEntitySwing(EntityLivingBase e, ItemStack s) { return e instanceof EntityPlayer; }
    @Override public boolean onLeftClickEntity(ItemStack s, EntityPlayer p, Entity e) { return true; }
    @Override public boolean canDestroyBlockInCreative(World w, BlockPos pos, ItemStack s, EntityPlayer p) { return false; }
    @Override public boolean onBlockStartBreak(ItemStack s, BlockPos pos, EntityPlayer p) { return true; }
    @Override public float getDestroySpeed(ItemStack s, IBlockState b) { return 0; }

    @SideOnly(Side.CLIENT) @Override public void addInformation(ItemStack s, World w, List<String> l, ITooltipFlag f) {
        float k = GunItems.power(s);
        String d = num(spec.damage * k), g = TextFormatting.GRAY.toString(), v = TextFormatting.WHITE.toString();
        if (spec.pellets > 1) { d = spec.pellets + " x " + d; }
        l.add(g + "Damage " + (k > 1 ? TextFormatting.GREEN : TextFormatting.WHITE) + d + (spec.shot != null && spec.shot.blast > 0 ? " (explodes)" : g + ", head " + v + num(spec.head * k)));
        l.add(g + "Rounds " + v + rounds(s) + "/" + spec.magazine + g + ", " + GunItems.ammoName(spec));
        l.add(g + "" + v + spec.rpm + g + " rounds a minute");
    }
    static String num(float f) { return f == (int) f ? "" + (int) f : String.format(java.util.Locale.ROOT, "%.1f", f); }
}
