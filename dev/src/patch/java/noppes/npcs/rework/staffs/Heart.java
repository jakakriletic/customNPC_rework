package noppes.npcs.rework.staffs;

import java.util.List;

import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.EnumAction;
import net.minecraft.item.EnumRarity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.item.crafting.Ingredient;
import net.minecraft.item.crafting.ShapedRecipes;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** M44: the Heart of Wizard, which is eaten and then beats in the breast of who ate it, and the elixir that raises its level (creative only). */
public final class Heart extends Item {
    public static final ResourceLocation HEART = new ResourceLocation("customnpcs", "heart_of_wizard"), ELIXIR = new ResourceLocation("customnpcs", "elixir_of_wizardry");
    public static Heart heart, elixir;
    private final boolean food;

    private Heart(ResourceLocation id, boolean food) {
        this.food = food;
        setRegistryName(id);
        setUnlocalizedName(id.getResourcePath());
        setMaxStackSize(food ? 1 : 16);
        CreativeTabs tab = CreativeTabs.COMBAT;
        try { tab = (CreativeTabs) Class.forName("noppes.vc.VCTabs").getField("WEAPONS").get(null); } catch (ReflectiveOperationException | LinkageError none) { }
        setCreativeTab(tab);
    }

    @Override public String getItemStackDisplayName(ItemStack s) { return food ? "Heart of Wizard" : "Elixir of Wizardry"; }
    @Override public EnumRarity getRarity(ItemStack s) { return EnumRarity.EPIC; }
    @Override public int getMaxItemUseDuration(ItemStack s) { return food ? 40 : 32; }
    @Override public EnumAction getItemUseAction(ItemStack s) { return food ? EnumAction.EAT : EnumAction.DRINK; }

    private static String no(EntityPlayer p, boolean food) {
        Wizard w = Wizard.of(p);
        if (w == null) { return null; }
        if (food) { return w.heart ? "There already beats a Heart of Wizard in your breast" : null; }
        return !w.heart ? "Only a Heart of Wizard can grow. Eat one first" : w.level >= Wizard.TOP ? "Your heart cannot grow any more" : null;
    }

    @Override public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand hand) {
        String no = no(p, food);
        if (no != null) { if (!w.isRemote) { p.sendStatusMessage(new TextComponentString(no), true); } return new ActionResult<ItemStack>(EnumActionResult.FAIL, p.getHeldItem(hand)); }
        p.setActiveHand(hand);
        return new ActionResult<ItemStack>(EnumActionResult.SUCCESS, p.getHeldItem(hand));
    }

    @Override public ItemStack onItemUseFinish(ItemStack s, World w, EntityLivingBase e) {
        if (!(e instanceof EntityPlayer) || no((EntityPlayer) e, food) != null) { return s; }
        EntityPlayer p = (EntityPlayer) e;
        if (!w.isRemote) {
            Wizard z = Wizard.of(p);
            if (food) {
                z.takeIn(p, s);
                Staffs.tellNews((EntityPlayerMP) p, Staffs.NEW_HEART, z.level);
                Staffs.sound(w, p.getPositionVector(), SoundEvents.ITEM_TOTEM_USE, 0.45F, 1.35F);
                Staffs.sound(w, p.getPositionVector(), SoundEvents.EVOCATION_ILLAGER_CAST_SPELL, 0.7F, 0.8F);
            } else { int up = z.learn(z.next() - z.xp); if (up > 0) { Staffs.rises((EntityPlayerMP) p, z); } }
        }
        if (food || !p.capabilities.isCreativeMode) { s.shrink(1); }
        if (!food && !p.capabilities.isCreativeMode) { ItemStack b = new ItemStack(Items.GLASS_BOTTLE); if (s.isEmpty()) { return b; } if (!p.inventory.addItemStackToInventory(b)) { p.dropItem(b, false); } }
        return s;
    }

    @SideOnly(Side.CLIENT) @Override public void addInformation(ItemStack s, World w, List<String> l, ITooltipFlag f) {
        if (food) {
            int[] n = Wizard.inside(s);
            l.add(TextFormatting.LIGHT_PURPLE + Wizard.rank(n[0]) + ", level " + n[0]);
            l.add(TextFormatting.GRAY + "Eat it to become a wizard. It gives you mana");
            l.add(TextFormatting.GRAY + "and grows with every spell you cast.");
            l.add(TextFormatting.DARK_GRAY + "You see it on your breast in the inventory.");
        } else {
            l.add(TextFormatting.GRAY + "Raises your Heart of Wizard by one level.");
            l.add(TextFormatting.DARK_PURPLE + "Creative only");
        }
    }
    @SideOnly(Side.CLIENT) @Override public boolean hasEffect(ItemStack s) { return !food; }

    public static final class Registration {
        private static boolean here() { return FMLCommonHandler.instance().getSide().isClient() || Loader.isModLoaded("variedcommodities") || Boolean.TRUE.equals(net.minecraft.launchwrapper.Launch.blackboard.get("fml.deobfuscatedEnvironment")); }

        @SubscribeEvent public void items(RegistryEvent.Register<Item> e) { if (here()) { e.getRegistry().registerAll(heart = new Heart(HEART, true), elixir = new Heart(ELIXIR, false)); } }

        /** A golden apple as its flesh, mana round it, an eye of ender and fire of a blaze to make it beat. */
        @SubscribeEvent public void recipes(RegistryEvent.Register<IRecipe> e) {
            if (heart == null) { return; }
            Item mana = Item.REGISTRY.getObject(Staffs.MANA);
            Ingredient m = Ingredient.fromItem(mana == null ? Items.GHAST_TEAR : mana), g = Ingredient.fromItem(Items.GOLDEN_APPLE), p = Ingredient.fromItem(Items.ENDER_EYE), b = Ingredient.fromItem(Items.BLAZE_POWDER), d = Ingredient.fromItem(Items.DIAMOND);
            e.getRegistry().register(new ShapedRecipes("", 3, 3, NonNullList.from(Ingredient.EMPTY, m, p, m, d, g, d, m, b, m), new ItemStack(heart)).setRegistryName(HEART));
        }
        @SubscribeEvent public void missing(RegistryEvent.MissingMappings<Item> e) { for (RegistryEvent.MissingMappings.Mapping<Item> m : e.getAllMappings()) { if (HEART.equals(m.key) || ELIXIR.equals(m.key)) { m.ignore(); } } }
    }
}
