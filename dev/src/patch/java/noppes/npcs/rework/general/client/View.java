package noppes.npcs.rework.general.client;

import java.nio.FloatBuffer;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import org.lwjgl.opengl.GL11;

/** M29: from the world to the screen and back, with the matrices of the picture that has just been drawn. Screen: 0..1 from the left and from the top. */
final class View {
    private final FloatBuffer buf = GLAllocation.createDirectFloatBuffer(16);
    private final float[] m = new float[16], p = new float[16];
    private final double[] c = new double[16];
    double cx, cy, cz;
    boolean ready;
    /** Result of {@link #project}: place on the screen and depth in blocks. */
    double sx, sy, depth;

    void take(Entity eye) {
        buf.clear(); GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, buf); buf.get(m);
        buf.clear(); GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, buf); buf.get(p);
        for (int col = 0; col < 4; col++) { for (int row = 0; row < 4; row++) { double s = 0; for (int k = 0; k < 4; k++) { s += p[k * 4 + row] * m[col * 4 + k]; } c[col * 4 + row] = s; } }
        cx = eye.posX; cy = eye.posY; cz = eye.posZ;
        ready = true;
    }

    /** False behind the viewer. */
    boolean project(double x, double y, double z) {
        x -= cx; y -= cy; z -= cz;
        double w = c[3] * x + c[7] * y + c[11] * z + c[15];
        if (w < 0.1) { return false; }
        sx = 0.5 + (c[0] * x + c[4] * y + c[8] * z + c[12]) / w / 2; sy = 0.5 - (c[1] * x + c[5] * y + c[9] * z + c[13]) / w / 2; depth = w;
        return true;
    }

    /** Direction of the ray through a point of the screen. */
    double[] ray(double u, double v) {
        // The projection is a frustum round the z axis, the modelview a turn: its transpose turns back.
        double ex = (2 * u - 1 + p[8]) / p[0], ey = (1 - 2 * v + p[9]) / p[5], ez = -1;
        double x = m[0] * ex + m[1] * ey + m[2] * ez, y = m[4] * ex + m[5] * ey + m[6] * ez, z = m[8] * ex + m[9] * ey + m[10] * ez, l = Math.sqrt(x * x + y * y + z * z);
        return new double[] {x / l, y / l, z / l};
    }

    /** Where the ground is under that point of the screen, or null: trees do not count, water does. */
    double[] ground(double u, double v) {
        World w = Minecraft.getMinecraft().world;
        double[] d = ray(u, v);
        int x = MathHelper.floor(cx), y = MathHelper.floor(cy), z = MathHelper.floor(cz), qx = d[0] > 0 ? 1 : -1, qy = d[1] > 0 ? 1 : -1, qz = d[2] > 0 ? 1 : -1;
        double tx = Math.abs(1 / d[0]), ty = Math.abs(1 / d[1]), tz = Math.abs(1 / d[2]), ax = tx * (d[0] > 0 ? x + 1 - cx : cx - x), ay = ty * (d[1] > 0 ? y + 1 - cy : cy - y), az = tz * (d[2] > 0 ? z + 1 - cz : cz - z), t = 0;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int i = 0; i < 700 && t < 320; i++) {
            if (ax <= ay && ax <= az) { t = ax; ax += tx; x += qx; } else if (ay <= az) { t = ay; ay += ty; y += qy; } else { t = az; az += tz; z += qz; }
            if (y < 16 * noppes.npcs.rework.core.Floor.section()) { return null; }
            if (y > 255) { continue; }
            at.setPos(x, y, z);
            if (!w.isBlockLoaded(at, false)) { return null; }
            IBlockState s = w.getBlockState(at);
            if (solid(s) || s.getMaterial().isLiquid()) { double hx = cx + d[0] * t, hz = cz + d[2] * t; return new double[] {hx, feet(w, hx, hz, y + 1), hz}; }
        }
        return null;
    }

    private static boolean solid(IBlockState s) { Material m = s.getMaterial(); return m.blocksMovement() && m != Material.LEAVES && m != Material.CACTUS; }

    /** Where a man would stand in this column, near this height. */
    static double feet(World w, double x, double z, double near) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(MathHelper.floor(x), 0, MathHelper.floor(z));
        int top = Math.min(254, MathHelper.floor(near) + 6);
        if (!w.isBlockLoaded(at, false)) { return near; }
        int air = 0;
        for (int y = top; y > 16 * noppes.npcs.rework.core.Floor.section() && y > near - 16; y--) {
            at.setY(y);
            IBlockState s = w.getBlockState(at);
            if (solid(s) || s.getMaterial().isLiquid()) { if (air >= 2) { double h = solid(s) ? s.getBoundingBox(w, at).maxY : 0.9; return y + h; } air = 0; } else { air++; }
        }
        return near;
    }
}
