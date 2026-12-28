package noppes.npcs.rework.staffs.client;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import noppes.npcs.rework.staffs.Staffs;

/** The ground leaps in a ring that runs outwards from where something heavy came down. */
final class Quake {
    private static final class Wave { BlockPos p; IBlockState s; double far; }
    private final List<Wave> wave = new ArrayList<Wave>();
    private final Vec3d spot;
    private final double high, late;
    private final int r;

    Quake(World w, Vec3d spot, int r, double high) {
        this.spot = spot; this.high = high; this.r = r; late = r <= 4 ? 1.35 : 0.95;
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                double far = Math.sqrt(x * x + z * z);
                if (far > r + 0.3) { continue; }
                double g = Staffs.ground(w, Math.floor(spot.x) + x + 0.5, spot.y + 1.2, Math.floor(spot.z) + z + 0.5, 4.4);
                if (Double.isNaN(g)) { continue; }
                BlockPos q = new BlockPos(Math.floor(spot.x) + x + 0.5, g - 0.05, Math.floor(spot.z) + z + 0.5);
                IBlockState s = w.getBlockState(q);
                if (!s.isFullCube() || s.getRenderType() != EnumBlockRenderType.MODEL || !w.isAirBlock(q.up()) && w.getBlockState(q.up()).isFullCube()) { continue; }
                Wave c = new Wave();
                c.p = q; c.s = s.getActualState(w, q); c.far = far;
                wave.add(c);
            }
        }
    }
    /** @param a ticks since it came down */
    void draw(Paint p, double a) {
        if (a < 0 || a > r * late + 7) { return; }
        for (Wave c : wave) {
            double k = (a - c.far * late) / 6;
            if (k <= 0 || k >= 1) { continue; }
            double up = Math.sin(k * Math.PI) * high * (1 - c.far * 0.65 / r), lean = Math.sin(k * Math.PI) * 13 / Math.max(1, c.far);
            p.model(c.s, Frame.at(c.p.getX() + 0.5, c.p.getY() + 0.5 + up, c.p.getZ() + 0.5).turn((c.p.getZ() + 0.5 - spot.z) * lean, 0).turn((spot.x - c.p.getX() - 0.5) * lean, 2).size(0.999), c.p, p.light(c.p.getX() + 0.5, c.p.getY() + 1.2, c.p.getZ() + 0.5), 1);
        }
    }
}
