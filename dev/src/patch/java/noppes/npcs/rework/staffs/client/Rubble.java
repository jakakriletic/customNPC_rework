package noppes.npcs.rework.staffs.client;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import noppes.npcs.rework.staffs.Staffs;

/** Pieces of blocks that fly, fall, roll and lie. */
final class Rubble {
    private static final class Piece { double x, y, z, px, py, pz, mx, my, mz, size, turn, spin; int life; IBlockState s; boolean lies; }
    private final List<Piece> pieces = new ArrayList<Piece>();

    /** @param size half of its side */
    void add(Vec3d at, Vec3d v, double size, IBlockState s, int life) {
        Piece q = new Piece();
        q.x = q.px = at.x; q.y = q.py = at.y; q.z = q.pz = at.z; q.mx = v.x; q.my = v.y; q.mz = v.z;
        q.size = size; q.s = s; q.spin = 14 + Motes.R.nextInt(22); q.turn = Motes.R.nextInt(360); q.life = life;
        pieces.add(q);
    }
    boolean isEmpty() { return pieces.isEmpty(); }
    boolean tick(World w) {
        for (Iterator<Piece> i = pieces.iterator(); i.hasNext(); ) {
            Piece q = i.next();
            if (--q.life <= 0) { i.remove(); continue; }
            q.px = q.x; q.py = q.y; q.pz = q.z;
            if (q.lies) { continue; }
            q.my -= 0.045; q.turn += q.spin;
            if (q.my < 0) {
                double g = Staffs.ground(w, q.x + q.mx, q.y + 0.2, q.z + q.mz, 0.2 - q.my + q.size);
                if (!Double.isNaN(g)) { q.y = g + q.size * 0.9; if (q.my > -0.13) { q.lies = true; continue; } q.my *= -0.38; q.mx *= 0.55; q.mz *= 0.55; q.spin *= 0.5; }
            }
            if (Staffs.wall(w, new Vec3d(q.x, q.y, q.z), new Vec3d(q.x + q.mx, q.y, q.z + q.mz)) != null) { q.mx *= -0.3; q.mz *= -0.3; }
            q.x += q.mx; q.y += q.my; q.z += q.mz;
        }
        return !pieces.isEmpty();
    }
    void draw(Paint p) {
        for (Piece q : pieces) {
            double k = Math.min(1, q.life / 9.0) * q.size * 2, t = q.lies ? 1 : p.t;
            Frame f = Frame.at(q.px + (q.x - q.px) * t, q.py + (q.y - q.py) * t, q.pz + (q.z - q.pz) * t).turn(q.turn * 0.6, 1).turn(q.lies ? Math.round(q.turn / 90) * 90 : q.turn + q.spin * t, 0).size(k);
            p.model(q.s, f, new BlockPos(q.x, q.y, q.z), p.light(f.x, f.y + 0.3, f.z), 1);
        }
    }
}
