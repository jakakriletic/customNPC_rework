package noppes.npcs.rework.slave;

import java.util.Random;
import java.util.UUID;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.item.crafting.Ingredient;
import net.minecraft.item.crafting.ShapedRecipes;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.registry.GameRegistry;
import noppes.npcs.CustomNpcs;
import noppes.npcs.LogWriter;
import noppes.npcs.entity.EntityCustomNpc;

/** M26: slaves. One gives them chests and previews, they do the rest: a mine, wood, and towns down to the last lamp. */
public final class Slaves {
    static BlockSlaveChest chest;
    static BlockScaffold scaffold;
    static BlockCampfire campfire;
    private static boolean installed;

    private Slaves() { }

    /** Before the registries are filled. */
    public static void install() {
        if (installed) { return; }
        installed = true;
        MinecraftForge.EVENT_BUS.register(new Slaves());
        if (CustomNpcs.RwSlaves == 1) { Net.install(); }
    }

    /** M47: set while one of a crew that speaks English is at it, whatever the tongue of the server. */
    static boolean foreign;
    static boolean tongue(Crew c) { boolean was = foreign; foreign = c != null && c.estate != null && c.estate.english; return was; }
    static boolean en() { return foreign || "en".equalsIgnoreCase(CustomNpcs.RwSmartLanguage); }
    public static String t(String sl, String en) { return en() ? en : sl; }
    static void tell(EntityPlayer p, String s) { p.sendMessage(new TextComponentString("§6" + s)); }
    static void tell(UUID who, String s) {
        net.minecraft.server.MinecraftServer m = FMLCommonHandler.instance().getMinecraftServerInstance();
        EntityPlayerMP p = m == null ? null : m.getPlayerList().getPlayerByUUID(who);
        LogWriter.info("RWSLAVE to " + (p == null ? "nobody" : p.getName()) + ": " + s);
        if (p != null) { tell(p, s); }
    }

    // ---- registries

    private static boolean here() { return noppes.npcs.rework.core.Entries.here(CustomNpcs.RwSlaves == 1); }

    @SubscribeEvent public void blocks(RegistryEvent.Register<Block> e) {
        if (!here()) { return; }
        e.getRegistry().register(chest = new BlockSlaveChest());
        e.getRegistry().register(scaffold = new BlockScaffold());
        e.getRegistry().register(campfire = new BlockCampfire());
        GameRegistry.registerTileEntity(TileSlaveChest.class, new ResourceLocation("customnpcs", "slave_chest"));
    }
    @SubscribeEvent public void items(RegistryEvent.Register<Item> e) {
        if (!here()) { return; }
        e.getRegistry().register(new ItemBlock(chest) { @Override public String getItemStackDisplayName(ItemStack s) { return t("Skrinja sužnjev", "Slave Chest"); } }.setRegistryName(chest.getRegistryName()));
        e.getRegistry().register(new ItemBlock(scaffold) { @Override public String getItemStackDisplayName(ItemStack s) { return t("Gradbeni oder", "Scaffold"); } }.setRegistryName(scaffold.getRegistryName()));
        e.getRegistry().register(new ItemBlock(campfire) { @Override public String getItemStackDisplayName(ItemStack s) { return t("Ogenj sužnjev", "Slaves' Fire"); } }.setRegistryName(campfire.getRegistryName()));
        e.getRegistry().register(WhistleItem.item = new WhistleItem());
        if (CustomNpcs.RwSlaves != 1) { chest.setCreativeTab(null); WhistleItem.item.setCreativeTab(null); }
    }
    @SubscribeEvent public void recipes(RegistryEvent.Register<IRecipe> e) {
        if (!here()) { return; }
        Ingredient o = Ingredient.EMPTY, i = Ingredient.fromItem(Items.IRON_INGOT), g = Ingredient.fromItem(Items.GOLD_INGOT), s = Ingredient.fromItem(Items.STRING), c = Ingredient.fromItem(Item.getItemFromBlock(Blocks.CHEST));
        recipe(e, "slave_whistle", 3, new ItemStack(WhistleItem.item), o, s, o, g, i, i, o, i, o);
        recipe(e, "slave_chest", 3, new ItemStack(chest), i, i, i, i, c, i, i, i, i);
    }
    private static void recipe(RegistryEvent.Register<IRecipe> e, String name, int w, ItemStack out, Ingredient... in) {
        ShapedRecipes r = new ShapedRecipes("", w, in.length / w, NonNullList.from(Ingredient.EMPTY, in), out) {
            /** On a client without slaves the recipe is only known, so that he can join; it makes nothing. */
            @Override public boolean matches(net.minecraft.inventory.InventoryCrafting grid, net.minecraft.world.World w) { return CustomNpcs.RwSlaves == 1 && super.matches(grid, w); }
        };
        r.setRegistryName("customnpcs", name);
        e.getRegistry().register(r);
    }

    @SubscribeEvent public void missing(RegistryEvent.MissingMappings<Block> e) { for (RegistryEvent.MissingMappings.Mapping<Block> m : e.getAllMappings()) { if (ours(m.key)) { m.ignore(); } } }
    @SubscribeEvent public void missingItem(RegistryEvent.MissingMappings<Item> e) { for (RegistryEvent.MissingMappings.Mapping<Item> m : e.getAllMappings()) { if (ours(m.key)) { m.ignore(); } } }
    private static boolean ours(ResourceLocation k) { return k.getResourceDomain().equals("customnpcs") && k.getResourcePath().startsWith("slave_"); }

    // ---- the day

    @SubscribeEvent public void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.START || CustomNpcs.RwSlaves != 1) { return; }
        net.minecraft.server.MinecraftServer s = FMLCommonHandler.instance().getMinecraftServerInstance();
        Crews.load();
        Crews.tick();
        Net.tick(s);
        noppes.npcs.rework.smart.Tickets.forSlaves(s);
        noppes.npcs.rework.smart.Claude.look();
    }
    /** M28: with the whistle in his hand the master only drives them on; a blow is felt by those who are people. */
    @SubscribeEvent public void struck(net.minecraftforge.event.entity.living.LivingAttackEvent e) {
        if (e.getEntity().world.isRemote || !(e.getEntity() instanceof noppes.npcs.entity.EntityNPCInterface) || !RoleSlave.on((noppes.npcs.entity.EntityNPCInterface) e.getEntity())) { return; }
        net.minecraft.entity.Entity by = e.getSource().getTrueSource();
        Worker m = Worker.of(e.getEntity());
        if (m == null || by == null) { return; }
        if (by instanceof EntityPlayer && WhistleItem.is(((EntityPlayer) by).getHeldItemMainhand()) && by.getUniqueID().equals(m.crew.owner)) {
            e.setCanceled(true);
            e.getEntity().world.playSound(null, by.posX, by.posY, by.posZ, net.minecraft.init.SoundEvents.BLOCK_NOTE_FLUTE, net.minecraft.util.SoundCategory.PLAYERS, 1.2F, 2F);
            for (Worker o : m.crew.workers) { if (o.life() != null && o.npc.getDistanceSq(m.npc) < 64) { o.life().hurry(o == m ? 400 : 240); } }
            if (m.life() != null) { m.life().say("whip_fear", 0.8F); }
            return;
        }
        if (m.life() != null && e.getEntityLiving().hurtResistantTime <= 10) { m.life().struck(by); }
    }

    @SubscribeEvent public void save(WorldEvent.Save e) { if (!e.getWorld().isRemote && e.getWorld().provider.getDimension() == 0) { Crews.save(); } }
    public static void stopping() { Crews.save(); }
    public static void stopped() { Crews.forget(); Net.forget(); }

    /** A single building for the slaves, from the builder wand. */
    public static String gift(EntityPlayerMP p, String name, java.util.List<java.util.Map.Entry<BlockPos, net.minecraft.block.state.IBlockState>> cells, int floor) {
        if (CustomNpcs.RwSlaves != 1) { return t("Sužnji so izklopljeni", "Slaves are switched off"); }
        Crew c = Crews.of(p.getUniqueID());
        if (c.members.isEmpty() && !Net.may(p)) { return t("Nimaš še sužnjev.", "You have no slaves yet."); }
        c.name = p.getName();
        // The first layer of these is a floor laid on the ground.
        Plan q = Terrain.of(p.world, name, cells, floor + 1);
        Orders.take(c, p.world, q);
        return t("Načrt za sužnje · potrdi ga s piščalko", "A plan for the slaves · confirm it with the whistle");
    }

    // ---- new ones

    private static final String[] NAMES = {"Amar", "Bako", "Chidi", "Dabo", "Ekon", "Faro", "Gamba", "Hasan", "Idris", "Jabari", "Kofi", "Lamin", "Musa", "Nuru", "Omari", "Paki", "Rashid", "Sefu", "Tano", "Uzo", "Wekesa", "Yaro", "Zuberi", "Kwame", "Abena", "Imani", "Zola", "Amara", "Nia", "Safiya", "Eshe", "Halima", "Kesi", "Lulu", "Marjani", "Subira"};

    static EntityCustomNpc spawn(World w, double x, double y, double z, UUID owner) {
        Random r = w.rand;
        EntityCustomNpc npc = new EntityCustomNpc(w);
        int n = r.nextInt(NAMES.length);
        boolean woman = n >= 24;
        npc.display.setName(NAMES[n]);
        npc.display.setSkinTexture("rwslave:textures/entity/slave/" + (woman ? "woman_" + two(r.nextInt(16)) : "skin_" + two(r.nextInt(32))) + ".png");
        if (woman) { npc.modelData.setEntityName("noppes.npcs.entity.EntityNpcAlex"); }
        npc.setLocationAndAngles(x, y, z, r.nextFloat() * 360, 0);
        npc.ais.setStartPos(new BlockPos(x, y, z));
        npc.advanced.setRole(RoleSlave.ID);
        RoleSlave role = (RoleSlave) npc.roleInterface;
        role.setUp();
        Estate e = Crews.of(owner).estate;
        if (e != null) { folk(npc, e, Crews.of(owner)); }
        role.own(owner);
        role.human = Crews.of(owner).human;
        npc.setHealth(npc.getMaxHealth());
        npc.updateHitbox();
        w.spawnEntity(npc);
        // Known from the first moment: his chunk is kept, and a server without players does not put him to sleep.
        Crews.of(owner).note(npc);
        npc.updateClient = true;
        return npc;
    }
    /** Names and faces of a people of their own; everybody a different one as long as there are enough. */
    private static void folk(EntityCustomNpc npc, Estate e, Crew c) {
        java.util.List<String> all = new java.util.ArrayList<String>(e.men);
        all.addAll(e.women);
        if (all.isEmpty()) { return; }
        for (Crew.Member m : c.members.values()) { if (all.size() > 1) { all.remove(m.name); } }
        String name = all.get(0);
        boolean woman = e.women.contains(name);
        java.util.List<String> skins = woman ? e.womanSkins : e.manSkins;
        npc.display.setName(name);
        npc.display.setTitle(e.title);
        if (!skins.isEmpty()) { npc.display.setSkinTexture(skins.get((woman ? e.women : e.men).indexOf(name) % skins.size())); }
        // An empty name is that of no entity: the common body of a man.
        npc.modelData.setEntityName(woman ? "noppes.npcs.entity.EntityNpcAlex" : "");
        if (e.faction >= 0) { npc.setFaction(e.faction); }
    }
    private static String two(int i) { return i < 10 ? "0" + i : "" + i; }

    /** n new ones around a place. */
    static int spawn(Crew c, World w, BlockPos at, int n) {
        int k = 0;
        for (int i = 0; i < n; i++) {
            double a = i * 2.4, r = 1.5 + i * 0.3;
            BlockPos p = Floor.near(w, new BlockPos(at.getX() + Math.cos(a) * r, at.getY(), at.getZ() + Math.sin(a) * r), 3);
            if (p == null) { p = new BlockPos(at.getX(), Floor.ground(w, at.getX(), at.getZ()), at.getZ()); }
            if (c.chests.isEmpty() && c.workers.isEmpty()) { c.dim = w.provider.getDimension(); }
            spawn(w, p.getX() + 0.5, p.getY(), p.getZ() + 0.5, c.owner);
            k++;
        }
        Net.changed(c);
        return k;
    }
}
