package noppes.npcs.rework.slave;

import java.util.Random;

import javax.annotation.Nullable;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.EnumPushReaction;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** M28: the fire the slaves sit at in the evening. It burns nothing and is gone in the morning. */
public final class BlockCampfire extends Block {
    private static final AxisAlignedBB LOW = new AxisAlignedBB(0.06, 0, 0.06, 0.94, 0.3, 0.94);

    BlockCampfire() {
        super(Material.WOOD);
        setRegistryName("customnpcs", "slave_campfire");
        setUnlocalizedName("slave_campfire");
        setHardness(0.3F);
        setSoundType(SoundType.WOOD);
        setLightOpacity(0);
        setLightLevel(0.95F);
        setTickRandomly(true);
    }
    @SuppressWarnings("deprecation") @Override public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return LOW; }
    @Nullable @SuppressWarnings("deprecation") @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return LOW; }
    @SuppressWarnings("deprecation") @Override public boolean isOpaqueCube(IBlockState s) { return false; }
    @SuppressWarnings("deprecation") @Override public boolean isFullCube(IBlockState s) { return false; }
    @SuppressWarnings("deprecation") @Override public BlockFaceShape getBlockFaceShape(IBlockAccess w, IBlockState s, BlockPos p, EnumFacing f) { return BlockFaceShape.UNDEFINED; }
    @Override public BlockRenderLayer getBlockLayer() { return BlockRenderLayer.CUTOUT; }
    @Override public Item getItemDropped(IBlockState s, Random r, int fortune) { return Items.AIR; }
    @SuppressWarnings("deprecation") @Override public EnumPushReaction getMobilityFlag(IBlockState s) { return EnumPushReaction.DESTROY; }

    /** Nobody's any more: it goes out. */
    @Override public void randomTick(World w, BlockPos p, IBlockState s, Random r) { if (!w.isRemote && !Crews.fire(w, p)) { w.setBlockToAir(p); } }

    @SideOnly(Side.CLIENT) @Override public void randomDisplayTick(IBlockState s, World w, BlockPos p, Random r) {
        double x = p.getX() + 0.5, y = p.getY(), z = p.getZ() + 0.5;
        for (int i = 0; i < 2; i++) { w.spawnParticle(EnumParticleTypes.SMOKE_LARGE, x + (r.nextDouble() - 0.5) * 0.4, y + 0.9, z + (r.nextDouble() - 0.5) * 0.4, 0, 0.04, 0); }
        w.spawnParticle(EnumParticleTypes.FLAME, x + (r.nextDouble() - 0.5) * 0.6, y + 0.4 + r.nextDouble() * 0.4, z + (r.nextDouble() - 0.5) * 0.6, 0, 0.02, 0);
        if (r.nextInt(5) == 0) { w.spawnParticle(EnumParticleTypes.LAVA, x, y + 0.5, z, 0, 0, 0); }
        if (r.nextInt(6) == 0) { w.playSound(x, y + 0.5, z, SoundEvents.BLOCK_FIRE_AMBIENT, SoundCategory.BLOCKS, 0.8F + r.nextFloat() * 0.6F, 0.6F + r.nextFloat() * 0.6F, false); }
    }
}
