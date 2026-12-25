package noppes.npcs.rework.hook;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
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
import net.minecraft.world.World;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.EntityEntry;
import net.minecraftforge.fml.common.registry.EntityEntryBuilder;

/**
 * M22.4: the grappling hook, a weapon of Varied Commodities. A press throws it; while the button is held the rope reels in, let go it swings,
 * sneaking lets it out, a jump lets go of it. On an enemy it pulls him over (off his horse too); thrown while sneaking it takes the thrower to him.
 * A dedicated server registers it only together with Varied Commodities: clients without the item could not join otherwise.
 */
public final class HookItem extends Item {
    public static final ResourceLocation ID = new ResourceLocation("customnpcs", "grappling_hook");
    public static HookItem item;

    private HookItem() {
        setRegistryName(ID);
        setUnlocalizedName("grappling_hook");
        setMaxStackSize(1);
        setMaxDamage(384);
        CreativeTabs tab = CreativeTabs.TOOLS;
        try { tab = (CreativeTabs) Class.forName("noppes.vc.VCTabs").getField("WEAPONS").get(null); } catch (ReflectiveOperationException | LinkageError none) { }
        setCreativeTab(tab);
        addPropertyOverride(new ResourceLocation("cast"), (stack, world, holder) -> holder != null && Hooks.of(holder) != null && Hooks.in(holder) == stack ? 1 : 0);
    }

    public static boolean is(ItemStack s) { return item != null && !s.isEmpty() && s.getItem() == item; }

    @Override public String getItemStackDisplayName(ItemStack stack) { return "Grappling Hook"; }
    @Override public int getMaxItemUseDuration(ItemStack stack) { return 72000; }
    /** Both hands on the rope, for those who look on. */
    @Override public net.minecraft.item.EnumAction getItemUseAction(ItemStack s) { return Hooks.keys != null && Hooks.keys.before(s) ? net.minecraft.item.EnumAction.NONE : net.minecraft.item.EnumAction.BOW; }
    @Override public boolean canContinueUsing(ItemStack a, ItemStack b) { return is(a) && is(b); }
    @Override public boolean getIsRepairable(ItemStack a, ItemStack b) { return b.getItem() == Items.IRON_INGOT; }
    @Override public int getItemEnchantability() { return 14; }
    @Override public boolean isFull3D() { return true; }

    @Override public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack s = player.getHeldItem(hand);
        EntityHook h = Hooks.of(player);
        if (h != null && h.holds() && player.isSneaking() && player.onGround) { if (!world.isRemote) { h.release(); } return new ActionResult<ItemStack>(EnumActionResult.SUCCESS, s); }
        // On the ground a new press is a new throw; in the air it reels in.
        if (h == null || h.state() == EntityHook.BACK || player.onGround && h.held > 8) {
            if (!world.isRemote) { EntityHook.shoot(player, player.getLookVec()); s.damageItem(1, player); }
            player.getCooldownTracker().setCooldown(this, 5);
            player.swingArm(hand);
        }
        player.setActiveHand(hand);
        return new ActionResult<ItemStack>(EnumActionResult.SUCCESS, s);
    }

    @Override public boolean shouldCauseReequipAnimation(ItemStack a, ItemStack b, boolean slot) { return slot || a.getItem() != b.getItem(); }

    public static final class Registration {
        private static boolean here() { return FMLCommonHandler.instance().getSide().isClient() || Loader.isModLoaded("variedcommodities") || Boolean.TRUE.equals(net.minecraft.launchwrapper.Launch.blackboard.get("fml.deobfuscatedEnvironment")); }

        @SubscribeEvent public void items(RegistryEvent.Register<Item> event) {
            if (here()) { event.getRegistry().register(item = new HookItem()); }
        }
        @SubscribeEvent public void entities(RegistryEvent.Register<EntityEntry> event) {
            event.getRegistry().register(EntityEntryBuilder.create().entity(EntityHook.class).id(ID, 98).name("customnpcs.grappling_hook").tracker(160, 2, true).build());
        }
        /** Two claws, a tripwire hook to hold them and three strings. */
        @SubscribeEvent public void recipes(RegistryEvent.Register<IRecipe> event) {
            if (item == null) { return; }
            Ingredient i = Ingredient.fromItem(Items.IRON_INGOT), h = Ingredient.fromStacks(new ItemStack(Blocks.TRIPWIRE_HOOK)), s = Ingredient.fromItem(Items.STRING), o = Ingredient.EMPTY;
            event.getRegistry().register(new ShapedRecipes("", 3, 3, NonNullList.from(o, i, o, i, o, h, o, s, s, s), new ItemStack(item)).setRegistryName(ID));
        }
        @SubscribeEvent public void missing(RegistryEvent.MissingMappings<Item> event) {
            for (RegistryEvent.MissingMappings.Mapping<Item> m : event.getAllMappings()) { if (ID.equals(m.key)) { m.ignore(); } }
        }
    }
}
