package noppes.npcs.rework.general;

import java.util.List;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.item.crafting.Ingredient;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.common.crafting.CraftingHelper;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import noppes.npcs.CustomNpcs;
import noppes.npcs.LogWriter;

/**
 * M29: the standard of a general. A right click lets the eagle fly, and he leads his army from above. Registered as the army staff is: on every
 * client, on a dedicated server only with RwArmies, so that an original client can still join a server without it.
 */
public final class GeneralStaff extends Item {
    private static final ResourceLocation ID = new ResourceLocation("customnpcs", "general_staff");
    public static GeneralStaff item;

    private GeneralStaff() {
        setRegistryName(ID); setUnlocalizedName("general_staff"); setMaxStackSize(1);
        setCreativeTab(net.minecraft.creativetab.CreativeTabs.TOOLS);
    }

    private static boolean here() { return noppes.npcs.rework.core.Entries.here(CustomNpcs.RwArmies >= 1); }

    public static final class Registration {
        @SubscribeEvent public void items(RegistryEvent.Register<Item> e) { if (here()) { item = new GeneralStaff(); e.getRegistry().register(item); } }
        @SubscribeEvent public void recipes(RegistryEvent.Register<IRecipe> e) {
            // Wherever the item is, so also on every client: Forge compares the recipes when a player joins,
            // and a server with RwArmies=1 turns away a client that lacks this one. With 0 it makes nothing.
            if (item == null) { return; }
            e.getRegistry().register(new net.minecraftforge.oredict.ShapedOreRecipe(ID, new ItemStack(item), CraftingHelper.parseShaped("FGF", "WSW", " S ",
                    'F', Items.FEATHER, 'G', Blocks.GOLD_BLOCK, 'W', Ingredient.fromStacks(new ItemStack(Blocks.WOOL, 1, 14)), 'S', Items.STICK)) {
                @Override public boolean matches(net.minecraft.inventory.InventoryCrafting grid, net.minecraft.world.World w) { return CustomNpcs.RwArmies >= 1 && super.matches(grid, w); }
            }.setRegistryName(ID));
        }
        @SubscribeEvent public void missing(RegistryEvent.MissingMappings<Item> e) { for (RegistryEvent.MissingMappings.Mapping<Item> m : e.getAllMappings()) { if (ID.equals(m.key)) { m.ignore(); } } }
        @SubscribeEvent(receiveCanceled = true) public void one(PlayerInteractEvent.EntityInteract e) { if (with(e)) { fly(e); e.setCanceled(true); e.setCancellationResult(EnumActionResult.SUCCESS); } }
        @SubscribeEvent public void one(PlayerInteractEvent.EntityInteractSpecific e) { if (with(e)) { fly(e); e.setCanceled(true); e.setCancellationResult(EnumActionResult.SUCCESS); } }
        @SubscribeEvent public void block(PlayerInteractEvent.RightClickBlock e) { if (with(e)) { fly(e); e.setCanceled(true); e.setCancellationResult(EnumActionResult.SUCCESS); } }
        private static boolean with(PlayerInteractEvent e) { return CustomNpcs.RwArmies >= 1 && e.getHand() == EnumHand.MAIN_HAND && !e.getItemStack().isEmpty() && e.getItemStack().getItem() == item; }
        private static void fly(PlayerInteractEvent e) { if (e.getWorld().isRemote) { open(); } }
    }

    private static void open() {
        try { Class.forName("noppes.npcs.rework.general.client.GeneralClient").getMethod("use").invoke(null); }
        catch (ReflectiveOperationException e) { LogWriter.error("RWGENERAL open", e); }
    }

    /** He has it with him; whoever put it away cannot command from the air. */
    static boolean carried(EntityPlayer p) {
        if (item == null) { return false; }
        for (ItemStack s : p.inventory.mainInventory) { if (!s.isEmpty() && s.getItem() == item) { return true; } }
        return !p.getHeldItemOffhand().isEmpty() && p.getHeldItemOffhand().getItem() == item;
    }

    @Override public String getItemStackDisplayName(ItemStack stack) { return "General Staff"; }
    @Override public net.minecraft.item.EnumRarity getRarity(ItemStack stack) { return net.minecraft.item.EnumRarity.EPIC; }
    @Override public boolean isFull3D() { return true; }
    @Override @SideOnly(Side.CLIENT) public void addInformation(ItemStack stack, World world, List<String> tip, ITooltipFlag flag) {
        tip.add("\u00a77Right-click: the eagle rises, and you lead your army from above.");
        if (CustomNpcs.RwArmies < 1) { tip.add("\u00a7cNeeds RwArmies=1 in the CustomNPCs config."); }
    }
    @Override public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        if (hand == EnumHand.MAIN_HAND && world.isRemote && CustomNpcs.RwArmies >= 1) { open(); }
        return new ActionResult<ItemStack>(EnumActionResult.SUCCESS, player.getHeldItem(hand));
    }
}
