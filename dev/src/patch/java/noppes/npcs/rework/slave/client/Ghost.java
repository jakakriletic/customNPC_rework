package noppes.npcs.rework.slave.client;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.HashMap;
import java.util.Map;

import javax.annotation.Nullable;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockRendererDispatcher;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.renderer.vertex.VertexFormat;
import net.minecraft.init.Biomes;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.Biome;
import noppes.npcs.rework.slave.Plan;
import org.lwjgl.opengl.GL11;

/** A plan as the client draws it: one display list for every lot, only with the blocks that are still missing. */
final class Ghost {
    final Plan plan;
    private final Map<Long, IBlockState> cells = new HashMap<Long, IBlockState>();
    private final Part[] parts;
    private final boolean whole;

    private static final class Part { int list; long sum = Long.MIN_VALUE; int left; long looked = -1000; }

    /** whole: with everything, for the picture in the menu. */
    Ghost(Plan plan, boolean whole) {
        this.plan = plan;
        this.whole = whole;
        for (int i = 0; i < plan.at.length; i++) { cells.put(plan.at[i], plan.state(i)); }
        parts = new Part[plan.lots.size()];
        for (int i = 0; i < parts.length; i++) { parts[i] = new Part(); }
    }

    void clear() { for (Part p : parts) { if (p.list != 0) { GL11.glDeleteLists(p.list, 1); } p.list = 0; p.sum = Long.MIN_VALUE; p.looked = -1000; } }

    int left(int lot) { return parts[lot].left; }

    /** Looks at the lot again when it is time, and draws its list anew when something was built. True when that took some work. */
    boolean refresh(World w, int n, long time) {
        Part p = parts[n];
        if (p.sum != Long.MIN_VALUE && (whole || time - p.looked < 20 + n % 10)) { return false; }
        p.looked = time;
        Plan.Lot l = plan.lots.get(n);
        long sum = 1;
        int left = 0;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int i = l.from; i < l.to; i++) { if (missing(w, i, at)) { sum = sum * 31 + i; left++; } }
        if (sum == p.sum) { return false; }
        p.sum = sum;
        p.left = left;
        compile(w, l, p);
        return true;
    }

    private boolean missing(World w, int i, BlockPos.MutableBlockPos at) {
        IBlockState s = plan.state(i);
        if (s.getBlock() == Blocks.AIR) { return false; }
        if (whole) { return true; }
        long v = plan.at[i];
        BlockPos b = BlockPos.fromLong(v);
        IBlockState now = w.getBlockState(at.setPos(b));
        return now.getBlock() != s.getBlock() && !(s.isFullCube() && now.isFullCube() && l(i).kind.equals("shaft"));
    }
    private Plan.Lot l(int i) { for (Plan.Lot l : plan.lots) { if (i >= l.from && i < l.to) { return l; } } return plan.lots.get(0); }

    private void compile(World w, Plan.Lot l, Part p) {
        if (p.list == 0) { p.list = GL11.glGenLists(1); }
        BlockRendererDispatcher d = Minecraft.getMinecraft().getBlockRendererDispatcher();
        BufferBuilder b = new BufferBuilder(1 << 16);
        b.begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK);
        b.setTranslation(-l.x0, -l.y0, -l.z0);
        View view = new View();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        java.util.List<BlockPos> boxes = new java.util.ArrayList<BlockPos>();
        for (int i = l.from; i < l.to; i++) {
            if (!missing(w, i, at)) { continue; }
            IBlockState s = plan.state(i);
            BlockPos q = plan.pos(i);
            EnumBlockRenderType t = s.getRenderType();
            if (t != EnumBlockRenderType.MODEL && t != EnumBlockRenderType.LIQUID) { boxes.add(q); continue; }
            try { d.renderBlock(s, q, view, b); } catch (RuntimeException odd) { boxes.add(q); }
        }
        b.setTranslation(0, 0, 0);
        b.finishDrawing();
        GL11.glNewList(p.list, GL11.GL_COMPILE);
        GL11.glBegin(GL11.GL_QUADS);
        VertexFormat f = b.getVertexFormat();
        int step = f.getNextOffset(), color = f.getColorOffset(), uv = f.getUvOffsetById(0);
        ByteBuffer m = b.getByteBuffer().order(ByteOrder.nativeOrder());
        for (int i = 0, o = 0; i < b.getVertexCount(); i++, o += step) {
            GL11.glColor4ub(m.get(o + color), m.get(o + color + 1), m.get(o + color + 2), (byte) 255);
            GL11.glTexCoord2f(m.getFloat(o + uv), m.getFloat(o + uv + 4));
            GL11.glVertex3f(m.getFloat(o), m.getFloat(o + 4), m.getFloat(o + 8));
        }
        for (BlockPos q : boxes) { box(d, q, l); }
        GL11.glEnd();
        GL11.glEndList();
    }

    /** Chests, beds and banners have no model of their own; a plain box stands for them. */
    private void box(BlockRendererDispatcher d, BlockPos q, Plan.Lot l) {
        IBlockState s = cells.get(q.toLong());
        if (s.getRenderType() == EnumBlockRenderType.INVISIBLE) { return; }
        TextureAtlasSprite t = d.getModelForState(s).getParticleTexture();
        AxisAlignedBB a;
        try { a = s.getBoundingBox(new View(), q); } catch (RuntimeException odd) { a = new AxisAlignedBB(0.1, 0, 0.1, 0.9, 0.9, 0.9); }
        double[] x = {q.getX() - l.x0 + a.minX, q.getX() - l.x0 + a.maxX}, y = {q.getY() - l.y0 + a.minY, q.getY() - l.y0 + a.maxY}, z = {q.getZ() - l.z0 + a.minZ, q.getZ() - l.z0 + a.maxZ};
        int[][] c = {{0, 1, 5, 4}, {2, 6, 7, 3}, {0, 2, 3, 1}, {4, 5, 7, 6}, {0, 4, 6, 2}, {1, 3, 7, 5}};
        float[] shade = {0.5F, 1, 0.8F, 0.8F, 0.6F, 0.6F};
        for (int k = 0; k < 6; k++) {
            GL11.glColor4f(shade[k], shade[k], shade[k], 1);
            for (int i = 0; i < 4; i++) { int v = c[k][i]; GL11.glTexCoord2f(i == 1 || i == 2 ? t.getMaxU() : t.getMinU(), i < 2 ? t.getMaxV() : t.getMinV()); GL11.glVertex3d(x[v & 1], y[v >> 1 & 1], z[v >> 2]); }
        }
    }

    void draw(int lot) { if (parts[lot].list != 0 && parts[lot].left > 0) { GL11.glCallList(parts[lot].list); } }

    /** The world as it would be, seen in full light. */
    private final class View implements IBlockAccess {
        @Nullable @Override public TileEntity getTileEntity(BlockPos p) { return null; }
        @Override public int getCombinedLight(BlockPos p, int l) { return 15 << 20 | 15 << 4; }
        @Override public IBlockState getBlockState(BlockPos p) { IBlockState s = cells.get(p.toLong()); return s == null ? Blocks.AIR.getDefaultState() : s; }
        @Override public boolean isAirBlock(BlockPos p) { return getBlockState(p).getBlock() == Blocks.AIR; }
        @Override public Biome getBiome(BlockPos p) { World w = Minecraft.getMinecraft().world; return w == null ? Biomes.PLAINS : w.getBiome(p); }
        @Override public int getStrongPower(BlockPos p, EnumFacing f) { return 0; }
        @Override public WorldType getWorldType() { return WorldType.DEFAULT; }
        @Override public boolean isSideSolid(BlockPos p, EnumFacing f, boolean other) { return getBlockState(p).isSideSolid(this, p, f); }
    }
}
