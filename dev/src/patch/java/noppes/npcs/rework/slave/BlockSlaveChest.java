package noppes.npcs.rework.slave;

import net.minecraft.block.BlockContainer;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.InventoryHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Belongs to whoever puts it down; his slaves bring everything here and take what they build with. */
public final class BlockSlaveChest extends BlockContainer {
    public static final PropertyDirection FACING = BlockHorizontal.FACING;

    BlockSlaveChest() {
        super(Material.WOOD);
        setRegistryName("customnpcs", "slave_chest");
        setUnlocalizedName("slave_chest");
        setSoundType(SoundType.WOOD);
        setHardness(2.5F);
        setResistance(10);
        setCreativeTab(net.minecraft.creativetab.CreativeTabs.DECORATIONS);
        setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH));
    }

    @Override public EnumBlockRenderType getRenderType(IBlockState s) { return EnumBlockRenderType.MODEL; }
    @Override public TileEntity createNewTileEntity(World w, int meta) { return new TileSlaveChest(); }
    @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, FACING); }
    @Override public int getMetaFromState(IBlockState s) { return s.getValue(FACING).getHorizontalIndex(); }
    @SuppressWarnings("deprecation") @Override public IBlockState getStateFromMeta(int m) { return getDefaultState().withProperty(FACING, EnumFacing.getHorizontal(m & 3)); }
    @SuppressWarnings("deprecation") @Override public IBlockState withRotation(IBlockState s, Rotation r) { return s.withProperty(FACING, r.rotate(s.getValue(FACING))); }
    @SuppressWarnings("deprecation") @Override public IBlockState withMirror(IBlockState s, Mirror m) { return s.withRotation(m.toRotation(s.getValue(FACING))); }
    @Override public IBlockState getStateForPlacement(World w, BlockPos p, EnumFacing f, float x, float y, float z, int meta, EntityLivingBase who, EnumHand hand) { return getDefaultState().withProperty(FACING, who.getHorizontalFacing().getOpposite()); }

    @Override public void onBlockPlacedBy(World w, BlockPos p, IBlockState s, EntityLivingBase who, ItemStack stack) {
        TileEntity t = w.getTileEntity(p);
        if (w.isRemote || !(t instanceof TileSlaveChest) || !(who instanceof EntityPlayer)) { return; }
        ((TileSlaveChest) t).own(who.getUniqueID());
        Crew c = Crews.of(who.getUniqueID());
        c.name = who.getName();
        Slaves.tell((EntityPlayer) who, Slaves.t("Skrinja sužnjev: " + c.chests.size() + ". skupna zaloga. Sužnje daj z ", "Slave chest: one store of " + c.chests.size() + ". Get slaves with ") + Slaves.t("piščalko.", "the whistle."));
    }

    @Override public boolean onBlockActivated(World w, BlockPos p, IBlockState s, EntityPlayer who, EnumHand hand, EnumFacing f, float x, float y, float z) {
        if (WhistleItem.is(who.getHeldItem(hand))) { return false; }
        if (!w.isRemote) { TileEntity t = w.getTileEntity(p); if (t instanceof TileSlaveChest) { who.displayGUIChest((TileSlaveChest) t); } }
        return true;
    }

    @Override public void breakBlock(World w, BlockPos p, IBlockState s) {
        TileEntity t = w.getTileEntity(p);
        if (t instanceof TileSlaveChest) { InventoryHelper.dropInventoryItems(w, p, (TileSlaveChest) t); if (((TileSlaveChest) t).owner != null) { Crews.of(((TileSlaveChest) t).owner).gone(p); } }
        super.breakBlock(w, p, s);
    }
}
