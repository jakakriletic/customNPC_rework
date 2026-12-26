package noppes.npcs.rework.slave;

import java.util.List;
import java.util.Random;

import javax.annotation.Nullable;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.EnumPushReaction;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/** The slaves' scaffold: poles one climbs in, and decks one walks on. It belongs to a site; what no crew knows of falls apart by itself. */
public final class BlockScaffold extends Block {
    public static final PropertyBool DECK = PropertyBool.create("deck");
    private static final AxisAlignedBB TOP = new AxisAlignedBB(0, 0.875, 0, 1, 1, 1);

    BlockScaffold() {
        super(Material.WOOD);
        setRegistryName("customnpcs", "slave_scaffold");
        setUnlocalizedName("slave_scaffold");
        setHardness(0.2F);
        setSoundType(SoundType.WOOD);
        setLightOpacity(0);
        setTickRandomly(true);
        setDefaultState(blockState.getBaseState().withProperty(DECK, false));
    }

    @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, DECK); }
    @Override public int getMetaFromState(IBlockState s) { return s.getValue(DECK) ? 1 : 0; }
    @SuppressWarnings("deprecation") @Override public IBlockState getStateFromMeta(int m) { return getDefaultState().withProperty(DECK, (m & 1) == 1); }

    /** From below one climbs through a deck; it only carries who is above it and does not sneak. */
    @SuppressWarnings("deprecation") @Override public void addCollisionBoxToList(IBlockState s, World w, BlockPos p, AxisAlignedBB box, List<AxisAlignedBB> to, @Nullable Entity e, boolean actual) {
        if (e == null || e.posY < p.getY() + 0.99 || e.isSneaking()) { return; }
        addCollisionBoxToList(p, box, to, TOP);
    }
    @Nullable @SuppressWarnings("deprecation") @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return TOP; }
    @Override public boolean isLadder(IBlockState s, IBlockAccess w, BlockPos p, EntityLivingBase e) { return true; }
    @Override public boolean isPassable(IBlockAccess w, BlockPos p) { return true; }
    @SuppressWarnings("deprecation") @Override public boolean isOpaqueCube(IBlockState s) { return false; }
    @SuppressWarnings("deprecation") @Override public boolean isFullCube(IBlockState s) { return false; }
    @SuppressWarnings("deprecation") @Override public BlockFaceShape getBlockFaceShape(IBlockAccess w, IBlockState s, BlockPos p, EnumFacing f) { return BlockFaceShape.UNDEFINED; }
    @Override public BlockRenderLayer getBlockLayer() { return BlockRenderLayer.CUTOUT; }
    @Override public Item getItemDropped(IBlockState s, Random r, int fortune) { return Items.AIR; }
    @SuppressWarnings("deprecation") @Override public EnumPushReaction getMobilityFlag(IBlockState s) { return EnumPushReaction.DESTROY; }
    @Override public boolean isReplaceable(IBlockAccess w, BlockPos p) { return false; }

    @Override public void randomTick(World w, BlockPos p, IBlockState s, Random r) { if (!w.isRemote && !Crews.scaffold(w, p)) { w.destroyBlock(p, false); } }
}
