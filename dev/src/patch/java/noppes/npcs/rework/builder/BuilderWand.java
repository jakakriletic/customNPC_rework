package noppes.npcs.rework.builder;

import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.network.FMLEventChannel;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import noppes.npcs.CustomNpcs;

public final class BuilderWand extends Item {
    static final String NAME = "Jaka's Builder Wand";
    static final String CHANNEL = "rwbuild";
    static final int RANGE = 64;
    static BuilderWand item;
    static FMLEventChannel channel;
    static Runnable menu;

    private BuilderWand() {
        setRegistryName("customnpcs", "jakas_builder_wand");
        setUnlocalizedName("jakas_builder_wand");
        setMaxStackSize(1);
        setCreativeTab(CreativeTabs.TOOLS);
    }

    public static void install() {
        Registration events = new Registration();
        MinecraftForge.EVENT_BUS.register(events);
        if (CustomNpcs.RwBuilderWand!=1) { return; }
        channel = NetworkRegistry.INSTANCE.newEventDrivenChannel(CHANNEL);
        channel.register(events);
    }

    public static boolean held(EntityPlayer p) { return holding(p); }

    static boolean holding(EntityPlayer p) {
        return p!=null && item!=null && p.getHeldItemMainhand().getItem()==item;
    }

    @Override public String getItemStackDisplayName(ItemStack stack) { return NAME; }

    @Override public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer p, EnumHand hand) {
        if (hand==EnumHand.MAIN_HAND && world.isRemote && menu!=null) { menu.run(); }
        return new ActionResult<>(EnumActionResult.SUCCESS,p.getHeldItem(hand));
    }

    public static final class Registration {
        @SubscribeEvent public void register(RegistryEvent.Register<Item> event) {
            if (!noppes.npcs.rework.core.Entries.here(CustomNpcs.RwBuilderWand==1)) { return; }
            item = new BuilderWand();
            if (CustomNpcs.RwBuilderWand!=1) { item.setCreativeTab(null); }
            event.getRegistry().register(item);
        }

        @SubscribeEvent public void missing(RegistryEvent.MissingMappings<Item> event) {
            for (RegistryEvent.MissingMappings.Mapping<Item> mapping : event.getAllMappings()) {
                if ("customnpcs:jakas_builder_wand".equals(mapping.key.toString())) { mapping.ignore(); }
            }
        }

        @SubscribeEvent public void block(PlayerInteractEvent.RightClickBlock event) { interact(event); }
        @SubscribeEvent public void entity(PlayerInteractEvent.EntityInteract event) { interact(event); }
        @SubscribeEvent public void at(PlayerInteractEvent.EntityInteractSpecific event) { interact(event); }

        private void interact(PlayerInteractEvent e) {
            if (e.getHand()!=EnumHand.MAIN_HAND || !holding(e.getEntityPlayer())) { return; }
            if (e.getWorld().isRemote && menu!=null) { menu.run(); }
            e.setCancellationResult(EnumActionResult.SUCCESS);
            e.setCanceled(true);
        }

        @SubscribeEvent public void packet(FMLNetworkEvent.ServerCustomPacketEvent event) {
            if (!(event.getHandler() instanceof NetHandlerPlayServer)) { return; }
            ByteBuf in = event.getPacket().payload().duplicate();
            if (in.readableBytes()!=16) { return; }
            int id = in.readUnsignedShort(), flags = in.readUnsignedByte(), dimension = in.readInt();
            BlockPos hit = BlockPos.fromLong(in.readLong());
            int floor = in.readUnsignedByte();
            if (flags>15 || id>=Catalogue.ALL.size()) { return; }
            EntityPlayerMP player = ((NetHandlerPlayServer)event.getHandler()).player;
            if (player.getServer()!=null) {
                player.getServer().addScheduledTask(() -> {
                    if (player.dimension!=dimension || !holding(player) || !player.isEntityAlive()
                            || player.hasDisconnected() || player.getCooldownTracker().hasCooldown(item)) { return; }
                    player.getCooldownTracker().setCooldown(item,12);
                    String result = place(player, Catalogue.ALL.get(id), flags, hit, floor);
                    player.sendStatusMessage(new TextComponentString(result),true);
                });
            }
        }
    }

    static Site survey(World world, Blueprint plan, BlockPos hit, int flags) {
        return new Site(new Site.Ground() {
            public IBlockState at(BlockPos p) { return world.getBlockState(p); }
            public boolean loaded(BlockPos p) {
                return world.isBlockLoaded(p,false) && world.getWorldBorder().contains(p);
            }
        },plan,hit,Rotation.values()[flags & 3],(flags & 4)!=0,world.getHeight(),!world.isRemote);
    }

    private static String place(EntityPlayerMP p, Catalogue.Entry entry, int flags, BlockPos hit, int floor) {
        if ((flags & 8)!=0) {
            if (p.getDistanceSq(hit)>(RANGE+3)*(RANGE+3) || floor<2) { return "Predaleč"; }
            Blueprint plan = new Blueprint(entry);
            Rotation turn = Rotation.values()[flags & 3];
            List<Map.Entry<BlockPos,IBlockState>> cells = new ArrayList<>();
            BlockPos origin = new BlockPos(hit.getX(),floor,hit.getZ());
            plan.blocks.forEach((q,s) -> cells.add(new java.util.AbstractMap.SimpleEntry<>(
                    origin.add(q.rotate(turn)),s.withRotation(turn))));
            return noppes.npcs.rework.slave.Slaves.gift(p,entry.kind.name+" / "+entry.theme.name,cells,floor);
        }
        if (!p.isCreative() || !p.canUseCommand(2,"fill")) { return "Potrebuješ Creative in dovoljenje za /fill"; }
        if (p.getDistanceSq(hit)>(RANGE+3)*(RANGE+3)) { return "Predaleč"; }
        World world = p.world;
        Site site = survey(world,new Blueprint(entry),hit,flags);
        if (site.error!=null) { return site.error; }
        if (site.origin.getY()!=floor || site.changes.isEmpty()) { return "Teren se je spremenil"; }
        List<EntityLivingBase> nearby = world.getEntitiesWithinAABB(EntityLivingBase.class,
                new AxisAlignedBB(site.origin).grow(24,48,24));
        for (Map.Entry<BlockPos,IBlockState> change : site.changes.entrySet()) {
            BlockPos pos = change.getKey();
            if (!world.isBlockModifiable(p,pos) || !p.canPlayerEdit(pos,EnumFacing.UP,p.getHeldItemMainhand())
                    || world.getTileEntity(pos)!=null || world.getBlockState(pos).getBlockHardness(world,pos)<0) {
                return "Zaščiteno območje";
            }
            if (change.getValue().getBlock()!=Blocks.AIR) {
                AxisAlignedBB cell = new AxisAlignedBB(pos);
                for (EntityLivingBase entity : nearby) {
                    if (entity.isEntityAlive() && entity.getEntityBoundingBox().intersects(cell)) {
                        return "Igralec ali bitje na mestu gradnje";
                    }
                }
            }
        }
        return commit(p,site) ? "Zgrajeno · " + entry.kind.name + " / " + entry.theme.name : "Gradnja preklicana";
    }

    // Follow Forge's item placement transaction. Notify neighbours only after the whole build is accepted.
    private static boolean commit(EntityPlayerMP player, Site site) {
        World world = player.world;
        if (world.captureBlockSnapshots || world.restoringBlockSnapshots || !world.capturedBlockSnapshots.isEmpty()) {
            return false;
        }
        List<BlockSnapshot> snapshots = new ArrayList<>();
        boolean accepted = false;
        try {
            world.captureBlockSnapshots = true;
            try {
                for (Map.Entry<BlockPos,IBlockState> change : site.changes.entrySet()) {
                    if (!world.setBlockState(change.getKey(),change.getValue(),3)) { return false; }
                }
            } finally {
                world.captureBlockSnapshots = false;
                snapshots.addAll(world.capturedBlockSnapshots);
                world.capturedBlockSnapshots.clear();
            }
            if (snapshots.isEmpty()) { return false; }
            accepted = !ForgeEventFactory.onPlayerMultiBlockPlace(player,snapshots,EnumFacing.UP,EnumHand.MAIN_HAND).isCanceled();
        } finally {
            if (!accepted) {
                world.restoringBlockSnapshots = true;
                try {
                    for (int i=snapshots.size()-1; i>=0; i--) { snapshots.get(i).restore(true,false); }
                } finally { world.restoringBlockSnapshots = false; }
            }
        }
        if (!accepted) { return false; }
        for (BlockSnapshot snapshot : snapshots) {
            BlockPos pos = snapshot.getPos();
            IBlockState next = world.getBlockState(pos);
            next.getBlock().onBlockAdded(world,pos,next);
            world.markAndNotifyBlock(pos,null,snapshot.getReplacedBlock(),next,snapshot.getFlag());
        }
        return true;
    }
}
