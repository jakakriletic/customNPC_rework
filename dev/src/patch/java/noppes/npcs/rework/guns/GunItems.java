package noppes.npcs.rework.guns;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.EnumEnchantmentType;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.item.crafting.Ingredient;
import net.minecraft.item.crafting.ShapedRecipes;
import net.minecraft.item.crafting.ShapelessRecipes;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.util.EnumHelper;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.EntityEntry;
import net.minecraftforge.fml.common.registry.EntityEntryBuilder;

/** Guns, what goes into them, the enchantment and the recipes. A dedicated server has them only together with Varied Commodities, like the grappling hook. */
public final class GunItems {
    /** More damage: 15 % for every level. */
    public static final float PER_LEVEL = 0.15F;
    private static final String ID = "customnpcs";
    private static final Map<String, GunItem> GUNS = new HashMap<String, GunItem>();
    private static final Map<String, Item> AMMO = new HashMap<String, Item>();
    private static final String[][] AMMO_NAMES = {{"shell", "Shotgun Shell"}, {"rocket", "Rocket"}, {"grenade", "40 mm Grenade"}, {"cell", "Energy Cell"}};
    public static Enchantment caliber;
    private static final EnumEnchantmentType TYPE = EnumHelper.addEnchantmentType("RW_GUN", i -> i instanceof GunItem);

    static final CreativeTabs TAB = new CreativeTabs("rwguns") {
        @Override public ItemStack getTabIconItem() { return new ItemStack(gun("m4a1")); }
        @Override public String getTranslatedTabLabel() { return "Varied Commodities: Guns"; }
    }.setRelevantEnchantmentTypes(TYPE);

    private GunItems() { }

    public static Item gun(String id) { GunItem i = GUNS.get(id); return i == null ? Items.AIR : i; }
    public static Item ammo(String id) {
        Item i = AMMO.get(id);
        if (i == null) { i = Item.getByNameOrId("variedcommodities:bullet"); AMMO.put(id, i == null ? i = Items.GUNPOWDER : i); }
        return i;
    }
    public static java.util.Collection<GunItem> guns() { return GUNS.values(); }
    public static Map<String, Item> ownAmmo() { Map<String, Item> m = new java.util.LinkedHashMap<String, Item>(); for (String[] n : AMMO_NAMES) { if (AMMO.containsKey(n[0])) { m.put(n[0], AMMO.get(n[0])); } } return m; }
    static String ammoName(GunSpec g) { return new ItemStack(ammo(g.ammo)).getDisplayName() + (g.perItem > 1 ? " (" + g.perItem + " in one)" : ""); }

    /** What the enchantment makes of the damage. */
    public static float power(ItemStack s) { return caliber == null ? 1 : 1 + PER_LEVEL * EnchantmentHelper.getEnchantmentLevel(caliber, s); }

    private static final class Caliber extends Enchantment {
        Caliber() { super(Rarity.UNCOMMON, TYPE, new EntityEquipmentSlot[] {EntityEquipmentSlot.MAINHAND}); setRegistryName(ID, "high_caliber"); setName("rwguns.high_caliber"); }
        @Override public int getMaxLevel() { return 5; }
        @Override public int getMinEnchantability(int level) { return 1 + (level - 1) * 10; }
        @Override public int getMaxEnchantability(int level) { return getMinEnchantability(level) + 20; }
        @SuppressWarnings("deprecation") @Override public String getTranslatedName(int level) { return "High Caliber " + net.minecraft.util.text.translation.I18n.translateToLocal("enchantment.level." + level); }
    }

    private static boolean here() { return FMLCommonHandler.instance().getSide().isClient() || Loader.isModLoaded("variedcommodities") || Boolean.TRUE.equals(net.minecraft.launchwrapper.Launch.blackboard.get("fml.deobfuscatedEnvironment")); }

    public static final class Registration {
        @SubscribeEvent public void items(RegistryEvent.Register<Item> e) {
            if (!here()) { return; }
            for (GunSpec g : GunSpec.ALL) { GunItem i = new GunItem(g); GUNS.put(g.id, i); e.getRegistry().register(i); }
            for (final String[] n : AMMO_NAMES) {
                Item i = new Item() { @Override public String getItemStackDisplayName(ItemStack s) { return n[1]; } }.setRegistryName(ID, "gun_" + n[0]).setUnlocalizedName("rwguns.ammo." + n[0]).setCreativeTab(TAB);
                AMMO.put(n[0], i);
                e.getRegistry().register(i);
            }
        }
        @SubscribeEvent public void enchantments(RegistryEvent.Register<Enchantment> e) { if (here()) { e.getRegistry().register(caliber = new Caliber()); } }
        @SubscribeEvent public void entities(RegistryEvent.Register<EntityEntry> e) {
            e.getRegistry().register(EntityEntryBuilder.create().entity(EntityGunShot.class).id(new ResourceLocation(ID, "gun_shot"), 99).name("customnpcs.gun_shot").tracker(192, 10, true).build());
        }
        @SubscribeEvent public void recipes(RegistryEvent.Register<IRecipe> e) {
            if (GUNS.isEmpty()) { return; }
            for (GunSpec g : GunSpec.ALL) { shaped(e, g.id, new ItemStack(gun(g.id)), g.craft); }
            shaped(e, "gun_bullets", new ItemStack(ammo("bullet"), 16), " I ", "IUI", " U ");
            shaped(e, "gun_shell", new ItemStack(ammo("shell"), 8), " F ", "FUF", " I ");
            shaped(e, "gun_grenade", new ItemStack(ammo("grenade"), 4), " I ", "IUI", "GUG");
            shaped(e, "gun_rocket", new ItemStack(ammo("rocket"), 2), " I ", "ITI", "IUI");
            shaped(e, "gun_cell", new ItemStack(ammo("cell"), 4), "IRI", "RYR", "IRI");
        }
        /** A gun that is gone is only gone; one of the old Pixel Gun mod becomes ours. */
        @SubscribeEvent public void missing(RegistryEvent.MissingMappings<Item> e) {
            for (RegistryEvent.MissingMappings.Mapping<Item> m : e.getAllMappings()) {
                if (m.key.getResourceDomain().equals("pixelgun")) { GunItem g = GUNS.get(m.key.getResourcePath()); if (g != null) { m.remap(g); } }
                else if (m.key.getResourceDomain().equals(ID) && (GunSpec.of(m.key.getResourcePath()) != null || m.key.getResourcePath().startsWith("gun_"))) { m.ignore(); }
            }
        }
        @SubscribeEvent public void gone(RegistryEvent.MissingMappings<Enchantment> e) { for (RegistryEvent.MissingMappings.Mapping<Enchantment> m : e.getAllMappings()) { if (m.key.getResourceDomain().equals(ID)) { m.ignore(); } } }

        private static void shaped(RegistryEvent.Register<IRecipe> e, String id, ItemStack out, String... rows) {
            NonNullList<Ingredient> l = NonNullList.create();
            for (String r : rows) { for (char c : r.toCharArray()) { l.add(what(c)); } }
            e.getRegistry().register(new ShapedRecipes("", 3, 3, l, out).setRegistryName(ID, id));
        }
        private static Ingredient what(char c) {
            switch (c) {
                case ' ': return Ingredient.EMPTY;
                case 'I': return Ingredient.fromItem(Items.IRON_INGOT);
                case 'B': return Ingredient.fromStacks(new ItemStack(Blocks.IRON_BLOCK));
                case 'G': return Ingredient.fromItem(Items.GOLD_INGOT);
                case 'R': return Ingredient.fromItem(Items.REDSTONE);
                case 'W': return Ingredient.fromStacks(new ItemStack(Blocks.PLANKS, 1, 32767));
                case 'L': return Ingredient.fromItem(Items.LEATHER);
                case 'D': return Ingredient.fromItem(Items.DIAMOND);
                case 'E': return Ingredient.fromItem(Items.EMERALD);
                case 'U': return Ingredient.fromItem(Items.GUNPOWDER);
                case 'T': return Ingredient.fromStacks(new ItemStack(Blocks.TNT));
                case 'P': return Ingredient.fromStacks(new ItemStack(Blocks.GLASS_PANE));
                case 'O': return Ingredient.fromStacks(new ItemStack(Blocks.OBSIDIAN));
                case 'Q': return Ingredient.fromItem(Items.QUARTZ);
                case 'Y': return Ingredient.fromItem(Items.GLOWSTONE_DUST);
                case 'F': return Ingredient.fromItem(Items.PAPER);
                case 'S': return Ingredient.fromStacks(new ItemStack(Blocks.SAND, 1, 32767));
                case 'C': return Ingredient.fromStacks(new ItemStack(Items.DYE, 1, 2));
                case 'Z': return Ingredient.fromItem(Items.BLAZE_POWDER);
                case 'H': return Ingredient.fromStacks(new ItemStack(Blocks.ICE));
                default: throw new IllegalArgumentException("recipe " + c);
            }
        }
    }
}
