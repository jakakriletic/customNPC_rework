package noppes.npcs.rework.staffs.client;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldVertexBufferUploader;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import noppes.npcs.rework.staffs.Staffs;
import org.lwjgl.opengl.GL11;

/** A picture that lies on the ground, over steps and slabs as well. */
final class Mark {
    private final ResourceLocation picture;
    private final double x, y, z, half;
    /** x0 z0 x1 z1 y of each piece. */
    private final List<double[]> pieces = new ArrayList<double[]>();
    double turn;
    float shown, alpha;
    int light, tint = 0xFFFFFF;
    double ox, oy, oz;
    /** Whether the picture shines by itself. */
    boolean bright = true;

    Mark(World w, String picture, double x, double y, double z, double half) {
        this.picture = new ResourceLocation("rwstaffs", "textures/fx/" + picture + ".png");
        this.x = x; this.y = y; this.z = z; this.half = half;
        for (int i = MathHelper.floor(x - half); i <= MathHelper.floor(x + half); i++) {
            for (int k = MathHelper.floor(z - half); k <= MathHelper.floor(z + half); k++) {
                double top = top(w, i, y, k);
                if (Double.isNaN(top)) { continue; }
                pieces.add(new double[] {Math.max(i, x - half), Math.max(k, z - half), Math.min(i + 1, x + half), Math.min(k + 1, z + half), top});
            }
        }
    }
    /** What one stands on in this column, a carpet or thin snow on it counted. */
    static double top(World w, int i, double y, int k) {
        double g = Staffs.ground(w, i + 0.5, y + 1.6, k + 0.5, 3.4);
        if (Double.isNaN(g)) { return g; }
        BlockPos p = new BlockPos(i, MathHelper.floor(g + 0.01), k);
        IBlockState s = w.getBlockState(p);
        if (s.getMaterial() == net.minecraft.block.material.Material.SNOW || s.getMaterial() == net.minecraft.block.material.Material.CARPET) { AxisAlignedBB b = s.getBoundingBox(w, p); if (b.maxY < 0.6 && b.maxX - b.minX > 0.9) { g = Math.max(g, p.getY() + b.maxY); } }
        return g + 0.008;
    }

    void show(WorldVertexBufferUploader up) {
        if (pieces.isEmpty()) { return; }
        Minecraft.getMinecraft().getTextureManager().bindTexture(picture);
        // The first pixel is written with full alpha, the last with a little more than half of it.
        GlStateManager.alphaFunc(GL11.GL_GREATER, (1 - 0.47F * shown) * alpha);
        BufferBuilder b = Tessellator.getInstance().getBuffer();
        b.begin(GL11.GL_QUADS, DefaultVertexFormats.PARTICLE_POSITION_TEX_COLOR_LMAP);
        double r = Math.toRadians(turn), s = Math.sin(r) / (2 * half), c = Math.cos(r) / (2 * half);
        World w = Minecraft.getMinecraft().world;
        for (double[] p : pieces) {
            int l = bright ? light : w.getCombinedLight(new BlockPos(p[0] + 0.01, p[4] + 0.1, p[1] + 0.01), 0);
            for (int i = 0; i < 4; i++) {
                double px = i == 0 || i == 1 ? p[0] : p[2], pz = i == 0 || i == 3 ? p[1] : p[3], dx = px - x, dz = pz - z;
                b.pos(px - ox, p[4] - oy, pz - oz).tex(0.5 + dx * c - dz * s, 0.5 + dx * s + dz * c).color(tint >> 16 & 255, tint >> 8 & 255, tint & 255, (int) (alpha * 255)).lightmap(l >> 16 & 65535, l & 65535).endVertex();
            }
        }
        Tessellator.getInstance().draw();
    }
    Vec3d at() { return new Vec3d(x, y, z); }
}
