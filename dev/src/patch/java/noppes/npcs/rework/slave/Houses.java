package noppes.npcs.rework.slave;

import java.util.Random;

import net.minecraft.block.*;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.util.EnumFacing;

import static noppes.npcs.rework.slave.Frame.*;

/** The buildings an architect knows. Local origin: the front left corner on the level of the feet; the front looks to local north. */
final class Houses {
    private Houses() { }

    static final IBlockState AIR = Blocks.AIR.getDefaultState(), GLASS = Blocks.GLASS_PANE.getDefaultState(), LIGHT = Blocks.GLOWSTONE.getDefaultState();

    // ---- parts

    /** Room for a building: whatever hill is in it goes, and a step around it. */
    static void clear(Frame f, int x0, int z0, int x1, int z1, int high) {
        for (int x = x0; x <= x1; x++) { for (int z = z0; z <= z1; z++) {
            int top = Math.min(high, Math.max(f.ground(x, z) + 1, 3));
            for (int y = 0; y <= top; y++) { if (f.get(x, y, z) == null) { net.minecraft.util.math.BlockPos p = f.p(x, y, z); if (f.w.isBlockLoaded(p) && !f.w.isAirBlock(p) && !f.c.taken(p)) { f.c.put(p, AIR); } } }
        } }
    }

    /** A pitched roof over the walls x0..x1, z0..z1 whose beams end at y - 1. Its ridge runs along x or z. */
    static int roof(Frame f, Style s, int x0, int z0, int x1, int z1, int y, boolean alongX, IBlockState gable, boolean window) {
        int a0 = alongX ? z0 : x0, a1 = alongX ? z1 : x1, b0 = alongX ? x0 : z0, b1 = alongX ? x1 : z1, i = -1;
        for (; ; i++) {
            int lo = a0 + i, hi = a1 - i, yy = y + i;
            if (lo > hi) { break; }
            for (int b = b0 - 1; b <= b1 + 1; b++) {
                Block st = b < b0 || b > b1 ? s.edge : s.roof;
                if (lo == hi) { set(f, alongX, lo, yy, b, b < b0 || b > b1 ? s.trim.slab : s.roofSlab); continue; }
                set(f, alongX, lo, yy, b, stairs(st, alongX ? S : E, false));
                set(f, alongX, hi, yy, b, stairs(st, alongX ? N : W, false));
            }
            if (lo == hi) { break; }
            if (i >= 0) { for (int a = lo + 1; a < hi; a++) { set(f, alongX, a, yy, b0, gable); set(f, alongX, a, yy, b1, gable); } }
        }
        int mid = (a0 + a1) / 2;
        if (window && a1 - a0 >= 6) { for (int b : new int[] {b0, b1}) { set(f, alongX, mid, y + 1, b, s.pane()); if (((a1 - a0) & 1) == 1) { set(f, alongX, mid + 1, y + 1, b, s.pane()); } } }
        return y + i;
    }
    private static void set(Frame f, boolean alongX, int a, int y, int b, IBlockState s) { if (alongX) { f.put(b, y, a, s); } else { f.put(a, y, b, s); } }

    /** A flat roof with battlements, where it never rains. */
    static int terrace(Frame f, Style s, int x0, int z0, int x1, int z1, int y) {
        f.box(x0, y - 1, z0, x1, y - 1, z1, s.roofFull);
        for (int x = x0; x <= x1; x++) { for (int z = z0; z <= z1; z++) { if (x == x0 || x == x1 || z == z0 || z == z1) { f.put(x, y, z, (x + z & 1) == 0 || (x == x0 || x == x1) && (z == z0 || z == z1) ? s.wall : slab(s.roofSlab, false)); } } }
        return y + 1;
    }

    private static int[] spots(int l) {
        int n = Math.max(1, (l - 1) / 3);
        int[] p = new int[n];
        for (int k = 0; k < n; k++) { p[k] = (int) Math.round((k + 1.0) * (l - 1) / (n + 1)); }
        return p;
    }

    /** One storey: posts, walls, windows and the beams over it. */
    static void storey(Frame f, Style s, Random r, int x0, int z0, int x1, int z1, int y, IBlockState wall, int door, boolean shutters) {
        f.walls(x0, y, z0, x1, y + 2, z1, wall);
        IBlockState post = s.frame.log, bx = log(post, EnumFacing.Axis.X), bz = log(post, EnumFacing.Axis.Z);
        for (int x = x0; x <= x1; x++) { f.put(x, y + 3, z0, bx); f.put(x, y + 3, z1, bx); }
        for (int z = z0 + 1; z < z1; z++) { f.put(x0, y + 3, z, bz); f.put(x1, y + 3, z, bz); }
        for (int k = 0; k <= 3; k++) { f.put(x0, y + k, z0, post); f.put(x1, y + k, z0, post); f.put(x0, y + k, z1, post); f.put(x1, y + k, z1, post); }
        for (int o : spots(x1 - x0 + 1)) {
            int x = x0 + o;
            if (Math.abs(x - door) > 1) { window(f, s, r, x, y, z0, N, shutters, x - 1 != door && x + 1 != door); }
            window(f, s, r, x, y, z1, S, shutters, true);
        }
        for (int o : spots(z1 - z0 + 1)) { window(f, s, r, x0, y, z0 + o, W, shutters, true); window(f, s, r, x1, y, z0 + o, E, shutters, true); }
    }

    private static void window(Frame f, Style s, Random r, int x, int y, int z, EnumFacing out, boolean shutters, boolean both) {
        f.put(x, y + 1, z, s.pane());
        f.put(x, y + 2, z, s.pane());
        if (s.norse) { return; }
        int ox = x + out.getFrontOffsetX(), oz = z + out.getFrontOffsetZ();
        EnumFacing side = out.rotateY();
        if (shutters) {
            for (int k = -1; k <= 1; k += 2) { for (int h = 1; h <= 2; h++) { int sx = ox + side.getFrontOffsetX() * k, sz = oz + side.getFrontOffsetZ() * k; f.fill(sx, y + h, sz, shutter(Blocks.TRAPDOOR, out)); } }
        }
        // A box of green under some of them.
        if (r.nextInt(3) == 0 && s.theme != Style.Theme.DESERT) { f.fill(ox, y, oz, Blocks.LEAVES.getDefaultState().withProperty(BlockLeaves.DECAYABLE, false).withProperty(BlockLeaves.CHECK_DECAY, false)); }
    }

    /** Floor and foundations; y is the feet level. */
    static void ground(Frame f, Style s, int x0, int z0, int x1, int z1, IBlockState floor) {
        for (int x = x0; x <= x1; x++) { for (int z = z0; z <= z1; z++) {
            boolean rim = x == x0 || x == x1 || z == z0 || z == z1;
            f.put(x, -1, z, rim ? s.base : floor);
            f.footing(x, -2, z, 14, rim ? s.base : st(Blocks.DIRT));
        } }
    }

    static void chimney(Frame f, Style s, int x, int z, int top) {
        IBlockState b = s.theme == Style.Theme.HARBOUR || s.theme == Style.Theme.SOUTH ? Blocks.BRICK_BLOCK.getDefaultState() : Blocks.COBBLESTONE.getDefaultState();
        for (int y = -1; y <= top; y++) { f.put(x, y, z, b); }
        f.footing(x, -2, z, 14, b);
        f.put(x, top + 1, z, st(Blocks.COBBLESTONE_WALL));
    }

    static void lamp(Frame f, int x, int y, int z, Style.Wood w) {
        f.put(x, y, z, st(Blocks.COBBLESTONE_WALL));
        f.put(x, y + 1, z, st(w.fence));
        f.put(x, y + 2, z, st(w.fence));
        lantern(f, x, y + 3, z, w);
    }
    static void lantern(Frame f, int x, int y, int z, Style.Wood w) {
        f.put(x, y, z, LIGHT);
        for (EnumFacing d : EnumFacing.HORIZONTALS) { f.fill(x + d.getFrontOffsetX(), y, z + d.getFrontOffsetZ(), shutter(Blocks.TRAPDOOR, d)); }
        f.put(x, y + 1, z, slab(w.slab, false));
    }

    private static void table(Frame f, Style s, int x, int z, int y) { f.put(x, y, z, st(s.trim.fence)); f.put(x, y + 1, z, st(Blocks.WOODEN_PRESSURE_PLATE)); }
    private static void chair(Frame f, Style s, int x, int z, int y, EnumFacing back) { f.put(x, y, z, stairs(s.trim.stairs, back, false)); }

    /** Up from storey y to the next: stairs along the back wall where there is room, else a ladder. */
    private static void up(Frame f, Style s, int x0, int z0, int x1, int z1, int y, boolean mirror) {
        int w = x1 - x0 + 1, z = z1 - 1;
        if (w >= 9) {
            for (int i = 0; i < 4; i++) {
                int x = mirror ? x0 + 1 + i : x1 - 1 - i;
                f.put(x, y + i, z, stairs(s.trim.stairs, mirror ? E : W, false));
                if (i > 0) { for (int k = 0; k < i; k++) { f.fill(x, y + k, z, s.trim.planks); } }
                if (i < 3) { f.put(x, y + 3, z, AIR); }
            }
        } else { int x = mirror ? x0 + 1 : x1 - 1; for (int i = 0; i < 4; i++) { f.put(x, y + i, z, ladder(N)); } }
    }

    // ---- houses

    /** A dwelling: w x d cells, one to three storeys. */
    static void house(Frame f, Style s, Random r, int w, int d, int floors, boolean jetty) {
        int x1 = w - 1, z1 = d - 1, door = w / 2 + (w > 7 && r.nextBoolean() ? 1 : 0);
        ground(f, s, 0, 0, x1, z1, s.trim.planks);
        boolean shutters = r.nextInt(4) != 0;
        for (int k = 0; k < floors; k++) {
            int y = 4 * k, z0 = jetty && k > 0 ? -1 : 0;
            storey(f, s, r, 0, z0, x1, z1, y, k == 0 ? s.wall : s.upper, k == 0 ? door : -9, shutters);
            f.box(1, y + 3, z0 + 1, x1 - 1, y + 3, z1 - 1, s.trim.planks);
            if (k == 0) { for (int x = 1; x < x1; x++) { for (int z = 0; z <= z1; z += z1) { if (f.get(x, 0, z).equals(s.wall.withRotation(f.r))) { f.put(x, 0, z, s.base); } } } for (int z = 1; z < z1; z++) { for (int x = 0; x <= x1; x += x1) { f.put(x, 0, z, s.base); } } }
            if (jetty && k == 1) {
                for (int x = 0; x <= x1; x++) { f.put(x, 3, -1, log(s.frame.log, EnumFacing.Axis.X)); }
                f.put(0, 2, -1, stairs(s.frame.stairs, S, true)); f.put(x1, 2, -1, stairs(s.frame.stairs, S, true));
            }
        }
        f.door(door, 0, 0, s.trim.door, N, r.nextBoolean());
        f.put(door, 2, 0, s.frame.planks);
        int y = 4 * floors, zf = jetty && floors > 1 ? -1 : 0;
        if (!jetty || floors < 2) { for (int x = door - 1; x <= door + 1; x++) { f.put(x, 3, -1, stairs(s.edge, S, false)); } }
        f.fill(door - 1, 1, -1, torch(N));
        f.fill(door + 1, 1, -1, torch(N));
        int top;
        if (s.flat) { top = terrace(f, s, 0, zf, x1, z1, y); }
        else { top = roof(f, s, 0, zf, x1, z1, y, w > d - zf, s.upper, true); }
        if (!s.flat) { boolean side = w <= d - zf; chimney(f, s, side ? r.nextBoolean() ? -1 : w : w - 2, side ? d / 2 + 1 : d, top); }
        // Inside.
        for (int k = 0; k + 1 < floors; k++) { up(f, s, 0, 0, x1, z1, 4 * k, (k & 1) == 1); }
        if (s.flat) { int k = floors - 1; up(f, s, 0, 0, x1, z1, 4 * k, (k & 1) == 1); }
        living(f, s, r, 0, 0, x1, z1, 0, door);
        for (int k = 1; k < floors; k++) { sleeping(f, s, r, 0, 0, x1, z1, 4 * k); }
        if (floors == 1) { f.bed(1, 0, z1 - 2, S); }
        clear(f, -1, zf - 1, w, d, y + 2);
    }

    private static void living(Frame f, Style s, Random r, int x0, int z0, int x1, int z1, int y, int door) {
        f.put(x1 - 1, y, z0 + 1, st(Blocks.CRAFTING_TABLE));
        if (z1 - z0 > 4) { f.put(x1 - 1, y, z0 + 2, Blocks.FURNACE.getDefaultState().withProperty(BlockFurnace.FACING, W)); }
        int tx = x0 + 2, tz = z0 + 2;
        if (Math.abs(tx - door) > 0) { table(f, s, tx, tz, y); if (tx - 1 > x0) { chair(f, s, tx - 1, tz, y, W); } }
        IBlockState rug = Style.carpet(s.colour);
        for (int x = Math.max(x0 + 2, door - 1); x <= Math.min(x1 - 2, door + 1); x++) { for (int z = z0 + 3; z <= Math.min(z1 - 2, z0 + 4); z++) { f.fill(x, y, z, rug); } }
        f.fill(x0 + 1, y + 1, z1 - 1, torch(N));
        f.fill(x1 - 1, y + 2, z0 + 1, torch(S));
    }
    private static void sleeping(Frame f, Style s, Random r, int x0, int z0, int x1, int z1, int y) {
        f.bed(x0 + 1, y, z0 + 2, N);
        if (x1 - x0 > 6) { f.bed(x0 + 3, y, z0 + 2, N); }
        f.fill(x1 - 1, y, z0 + 1, st(Blocks.BOOKSHELF));
        f.fill(x1 - 1, y + 1, z0 + 1, st(Blocks.BOOKSHELF));
        IBlockState rug = Style.carpet(s.colour);
        for (int x = x0 + 2; x <= x1 - 2; x++) { f.fill(x, y, z0 + 3, rug); }
        f.fill(x0 + 2, y + 1, z0 + 1, torch(S));
    }

    /** The inn: two storeys, a long bar, tables and a balcony over the door. 11 x 9. */
    static void tavern(Frame f, Style s, Random r) {
        int w = 13, d = 10, x1 = w - 1, z1 = d - 1, door = 6;
        ground(f, s, 0, 0, x1, z1, s.trim.planks);
        for (int k = 0; k < 2; k++) {
            storey(f, s, r, 0, 0, x1, z1, 4 * k, k == 0 ? s.wall : s.upper, k == 0 ? door : -9, true);
            f.box(1, 4 * k + 3, 1, x1 - 1, 4 * k + 3, z1 - 1, s.trim.planks);
            for (int z = 0; z <= z1; z += z1) { for (int h = 0; h < 3; h++) { f.put(4, 4 * k + h, z, s.frame.log); f.put(8, 4 * k + h, z, s.frame.log); } }
        }
        f.door(door, 0, 0, s.trim.door, N, false);
        f.put(door, 2, 0, s.frame.planks);
        // The balcony on two posts.
        for (int x = 4; x <= 8; x++) { for (int z = -2; z <= -1; z++) { f.put(x, 3, z, slab(s.trim.slab, true)); } f.put(x, 4, -2, st(s.trim.fence)); }
        f.put(4, 4, -1, st(s.trim.fence)); f.put(8, 4, -1, st(s.trim.fence));
        for (int y = 0; y < 3; y++) { f.put(4, y, -2, st(s.trim.fence)); f.put(8, y, -2, st(s.trim.fence)); }
        f.footing(4, -1, -2, 8, s.base); f.footing(8, -1, -2, 8, s.base);
        f.door(door, 4, 0, s.trim.door, N, false);
        f.put(door, 6, 0, s.frame.planks);
        int top = s.flat ? terrace(f, s, 0, 0, x1, z1, 8) : roof(f, s, 0, 0, x1, z1, 8, true, s.upper, true);
        if (!s.flat) { chimney(f, s, 2, d, top); chimney(f, s, 10, d, top); }
        // Bar and tables.
        for (int x = 1; x <= 4; x++) { f.put(x, 0, 4, s.trim.planks); f.put(x, 1, 4, Style.carpet(EnumDyeColor.BROWN)); }
        f.put(1, 0, 6, log(s.frame.log, EnumFacing.Axis.Z)); f.put(1, 0, 7, log(s.frame.log, EnumFacing.Axis.Z)); f.put(1, 1, 6, log(s.frame.log, EnumFacing.Axis.Z)); f.put(1, 1, 7, st(Blocks.BOOKSHELF));
        for (int x = 8; x <= 10; x += 2) { for (int z = 2; z <= 5; z += 3) { table(f, s, x, z, 0); chair(f, s, x, z + 1, 0, S); chair(f, s, x, z - 1, 0, N); } }
        f.put(11, 0, 1, Blocks.FURNACE.getDefaultState().withProperty(BlockFurnace.FACING, W));
        up(f, s, 0, 0, x1, z1, 0, false);
        for (int x = 1; x <= 5; x += 2) { f.bed(x, 4, 6, S); f.fill(x + 1, 4, 7, st(Blocks.CHEST)); }
        f.bed(10, 4, 2, N); f.bed(8, 4, 2, N);
        for (int y = 0; y <= 4; y += 4) { f.fill(5, y + 1, 1, torch(S)); f.fill(7, y + 1, 1, torch(S)); f.fill(3, y + 1, z1 - 1, torch(N)); }
        f.fill(door - 1, 1, -1, torch(N)); f.fill(door + 1, 1, -1, torch(N));
        // The sign over the door: a keg.
        f.put(3, 2, -2, log(Style.OAK.log, EnumFacing.Axis.Z));
        clear(f, -1, -3, w, d, 12);
    }

    /** A warehouse with a hoist over its gate. 9 x 12. */
    static void warehouse(Frame f, Style s, Random r) {
        int w = 9, d = 12, x1 = w - 1, z1 = d - 1;
        ground(f, s, 0, 0, x1, z1, s.trim.planks);
        f.walls(0, 0, 0, x1, 1, z1, s.base);
        f.walls(0, 2, 0, x1, 4, z1, s.frame.planks);
        for (int z = 0; z <= z1; z += z1 == z ? 99 : z + 4 > z1 && z != z1 ? z1 - z : 4) { for (int y = 0; y <= 5; y++) { f.put(0, y, z, s.frame.log); f.put(x1, y, z, s.frame.log); } }
        for (int x = 0; x <= x1; x++) { f.put(x, 5, 0, log(s.frame.log, EnumFacing.Axis.X)); f.put(x, 5, z1, log(s.frame.log, EnumFacing.Axis.X)); }
        for (int z = 1; z < z1; z++) { f.put(0, 5, z, log(s.frame.log, EnumFacing.Axis.Z)); f.put(x1, 5, z, log(s.frame.log, EnumFacing.Axis.Z)); }
        for (int z = 2; z < z1; z += 4) { f.put(0, 3, z, GLASS); f.put(x1, 3, z, GLASS); }
        for (int x = 3; x <= 5; x++) { for (int y = 0; y <= 3; y++) { f.put(x, y, 0, y == 3 ? s.frame.planks : AIR); } }
        f.put(3, 0, 0, st(s.trim.gate).withProperty(BlockFenceGate.FACING, N)); f.put(4, 0, 0, st(s.trim.gate).withProperty(BlockFenceGate.FACING, N)); f.put(5, 0, 0, st(s.trim.gate).withProperty(BlockFenceGate.FACING, N));
        int top = s.flat ? terrace(f, s, 0, 0, x1, z1, 6) : roof(f, s, 0, 0, x1, z1, 6, false, s.frame.planks, false);
        if (!s.flat) {
            // Loft gate, beam and rope.
            f.put(4, 6, 0, st(s.trim.gate).withProperty(BlockFenceGate.FACING, N)); f.put(4, 7, 0, AIR);
            for (int z = -2; z <= 0; z++) { f.put(4, 8, z, log(s.frame.log, EnumFacing.Axis.Z)); }
            for (int y = 5; y <= 7; y++) { f.put(4, y, -2, st(s.trim.fence)); }
            f.put(4, 4, -2, st(Blocks.HAY_BLOCK));
        }
        crates(f, s, r, 1, 0, 2, 2, z1 - 1); crates(f, s, r, x1 - 2, 0, 2, x1 - 1, z1 - 1);
        for (int z = 3; z < z1; z += 4) { f.fill(1, 2, z + 1, torch(E)); f.fill(x1 - 1, 2, z + 1, torch(W)); }
        clear(f, -1, -1, w, d, 9);
    }

    static void crates(Frame f, Style s, Random r, int x0, int y, int z0, int x1, int z1) {
        for (int x = x0; x <= x1; x++) { for (int z = z0; z <= z1; z++) {
            int k = r.nextInt(7);
            if (k > 3) { continue; }
            IBlockState b = k == 0 ? st(Blocks.HAY_BLOCK) : k == 1 ? s.trim.planks : k == 2 ? log(s.frame.log, r.nextBoolean() ? EnumFacing.Axis.X : EnumFacing.Axis.Z) : Style.wool(EnumDyeColor.BROWN);
            f.fill(x, y, z, b);
            if (r.nextInt(3) == 0) { f.fill(x, y + 1, z, s.trim.planks); }
        } }
    }

    /** A smithy: a house with an open forge beside it. 11 x 8. */
    static void smithy(Frame f, Style s, Random r) {
        Frame h = f;
        ground(h, s, 0, 0, 5, 7, s.trim.planks);
        storey(h, s, r, 0, 0, 5, 7, 0, s.base, 2, true);
        f.box(1, 3, 1, 4, 3, 6, s.trim.planks);
        h.door(2, 0, 0, s.trim.door, N, false);
        if (s.flat) { terrace(f, s, 0, 0, 5, 7, 4); } else { roof(f, s, 0, 0, 5, 7, 4, false, s.upper, true); }
        living(f, s, r, 0, 0, 5, 7, 0, 2);
        f.bed(1, 0, 5, S);
        // The forge under a lean-to.
        for (int x = 6; x <= 10; x++) { for (int z = 1; z <= 6; z++) { f.put(x, -1, z, st(Blocks.STONEBRICK)); f.footing(x, -2, z, 10, x == 10 || z == 1 || z == 6 ? s.base : st(Blocks.DIRT)); } }
        for (int z = 1; z <= 6; z += 5) { for (int y = 0; y <= 2; y++) { f.put(10, y, z, s.frame.log); } }
        for (int x = 6; x <= 11; x++) { for (int z = 0; z <= 7; z++) { if (f.empty(x, 3, z)) { f.put(x, 3, z, x == 11 || z == 0 || z == 7 ? slab(s.roofSlab, false) : s.roofFull); } } }
        for (int y = 0; y <= 2; y++) { for (int x = 7; x <= 9; x++) { f.put(x, y, 6, st(Blocks.BRICK_BLOCK)); } }
        f.put(8, 0, 6, st(Blocks.MAGMA)); f.put(8, 1, 6, st(Blocks.IRON_BARS));
        f.put(7, 0, 5, Blocks.FURNACE.getDefaultState().withProperty(BlockFurnace.FACING, N)); f.put(9, 0, 5, Blocks.FURNACE.getDefaultState().withProperty(BlockFurnace.FACING, N));
        for (int y = 3; y <= 7; y++) { f.put(8, y, 6, st(Blocks.BRICK_BLOCK)); }
        f.put(8, 8, 6, st(Blocks.COBBLESTONE_WALL));
        f.put(8, 0, 3, Blocks.ANVIL.getDefaultState().withProperty(BlockAnvil.FACING, E));
        f.put(9, 0, 2, st(Blocks.CAULDRON));
        f.put(6, 0, 2, st(Blocks.CRAFTING_TABLE));
        f.fill(9, 2, 5, torch(N));
        clear(f, -1, -1, 11, 8, 9);
    }

    /** A chapel with a steeple over the door. 7 x 14. */
    static void chapel(Frame f, Style s, Random r) {
        IBlockState stone = s.theme == Style.Theme.DESERT ? s.wall : st(Blocks.STONEBRICK), wall = s.theme == Style.Theme.DESERT || s.theme == Style.Theme.NORDIC ? s.wall : Style.clay(EnumDyeColor.WHITE);
        ground(f, s, 0, 0, 8, 14, stone);
        f.walls(0, 0, 4, 8, 4, 14, wall);
        f.walls(0, 5, 4, 8, 5, 14, stone);
        for (int z = 4; z <= 14; z += 5) { for (int y = 0; y <= 4; y++) { f.put(0, y, z, stone); f.put(8, y, z, stone); } }
        EnumDyeColor[] cs = {EnumDyeColor.RED, EnumDyeColor.YELLOW, EnumDyeColor.BLUE, EnumDyeColor.LIGHT_BLUE};
        for (int z = 6; z <= 12; z++) { if (z == 9) { continue; } if ((z & 1) == 0) { for (int y = 1; y <= 3; y++) { IBlockState g = Blocks.STAINED_GLASS_PANE.getDefaultState().withProperty(BlockStainedGlassPane.COLOR, cs[(z / 2 + y) % 4]); f.put(0, y, z, g); f.put(8, y, z, g); } } }
        for (int y = 2; y <= 4; y++) { f.put(4, y, 14, Blocks.STAINED_GLASS_PANE.getDefaultState().withProperty(BlockStainedGlassPane.COLOR, cs[y % 4])); }
        if (s.flat) { terrace(f, s, 0, 4, 8, 14, 6); } else { roof(f, s, 0, 4, 8, 14, 6, false, wall, false); }
        // The tower: 5 x 5 over the porch.
        for (int y = 0; y <= 12; y++) { f.walls(2, y, 0, 6, y, 4, y % 6 == 5 ? stone : wall); for (int x = 2; x <= 6; x += 4) { for (int z = 0; z <= 4; z += 4) { f.put(x, y, z, stone); } } }
        for (int y = 0; y <= 12; y++) { f.box(3, y, 1, 5, y, 3, AIR); }
        f.box(3, 8, 1, 5, 8, 3, s.trim.planks);
        for (int y = 9; y <= 11; y++) { for (EnumFacing d : EnumFacing.HORIZONTALS) { f.put(4 + d.getFrontOffsetX() * 2, y, 2 + d.getFrontOffsetZ() * 2, y == 11 ? stone : y == 9 ? st(s.trim.fence) : AIR); } }
        f.put(4, 11, 2, st(s.trim.fence)); f.put(4, 10, 2, st(Blocks.GOLD_BLOCK)); f.put(4, 12, 2, s.trim.planks);
        // The spire.
        IBlockState full = s.roofFull;
        for (int i = 0; i < 4; i++) { int y = 13 + i; if (i == 3) { break; } for (int x = 1 + i; x <= 7 - i; x++) { f.put(x, y, -1 + i, stairs(s.roof, S, false)); f.put(x, y, 5 - i, stairs(s.roof, N, false)); } for (int z = i; z <= 4 - i; z++) { f.put(1 + i, y, z, stairs(s.roof, E, false)); f.put(7 - i, y, z, stairs(s.roof, W, false)); } }
        f.put(4, 16, 2, full); f.put(4, 17, 2, st(Blocks.COBBLESTONE_WALL)); f.put(4, 18, 2, st(s.trim.fence)); f.put(4, 19, 2, st(s.trim.fence)); f.put(3, 19, 2, st(s.trim.fence)); f.put(5, 19, 2, st(s.trim.fence)); f.put(4, 20, 2, st(s.trim.fence));
        f.door(4, 0, 0, s.trim.door, N, false);
        f.put(4, 0, 4, AIR); f.put(4, 1, 4, AIR); f.put(4, 2, 4, AIR);
        for (int y = 0; y <= 8; y++) { f.put(5, y, 3, ladder(N)); }
        f.put(5, 0, 4, stone);
        // Pews and altar.
        for (int z = 6; z <= 10; z += 2) { for (int x = 1; x <= 3; x++) { f.put(x, 0, z, stairs(s.trim.stairs, N, false)); f.put(8 - x, 0, z, stairs(s.trim.stairs, N, false)); } }
        for (int z = 5; z <= 12; z++) { f.fill(4, 0, z, Style.carpet(EnumDyeColor.RED)); }
        f.put(4, 0, 12, st(Blocks.QUARTZ_BLOCK)); f.put(3, 0, 12, stairs(Blocks.QUARTZ_STAIRS, E, true)); f.put(5, 0, 12, stairs(Blocks.QUARTZ_STAIRS, W, true));
        f.fill(3, 1, 12, torch(EnumFacing.UP)); f.fill(5, 1, 12, torch(EnumFacing.UP));
        for (int z = 5; z <= 13; z += 4) { f.fill(1, 2, z, torch(E)); f.fill(7, 2, z, torch(W)); }
        f.fill(3, 1, -1, torch(N)); f.fill(5, 1, -1, torch(N));
        clear(f, -1, -1, 9, 15, 16);
    }

    /** A round tower with a light: 9 x 9, about 20 high. */
    static void lighthouse(Frame f, Style s, Random r) {
        int h = 17;
        EnumDyeColor c = Style.one(r, EnumDyeColor.RED, EnumDyeColor.BLUE, EnumDyeColor.RED, EnumDyeColor.BLACK);
        for (int x = 0; x <= 8; x++) { for (int z = 0; z <= 8; z++) {
            double q = Math.sqrt((x - 4) * (x - 4) + (z - 4) * (z - 4));
            if (q <= 4.4) { f.put(x, -1, z, st(Blocks.STONEBRICK)); f.footing(x, -2, z, 16, st(q > 3.3 ? Blocks.COBBLESTONE : Blocks.DIRT)); }
            for (int y = 0; y <= h; y++) {
                double out = y < 2 ? 4.4 : 3.5, in = y < 2 ? 3.2 : 2.4;
                if (q <= out && q > in) { f.put(x, y, z, y < 2 ? st(Blocks.STONEBRICK) : Style.concrete((y - 2) / 3 % 2 == 0 ? EnumDyeColor.WHITE : c)); }
                else if (q <= in && y % 5 == 4 && y < h) { f.put(x, y, z, Style.SPRUCE.planks); }
            }
            // Gallery, lamp and cap.
            if (q <= 4.5) { f.put(x, h + 1, z, q > 3.6 ? slab(Style.stone(BlockStoneSlab.EnumType.SMOOTHBRICK), true) : st(Blocks.STONEBRICK)); if (q > 3.6) { f.put(x, h + 2, z, st(Blocks.IRON_BARS)); } }
            for (int y = h + 2; y <= h + 4; y++) { if (q <= 2.4 && q > 1.5) { f.put(x, y, z, st(Blocks.GLASS)); } }
            if (q <= 1) { f.put(x, h + 3, z, LIGHT); }
            if (q == 0) { f.put(x, h + 2, z, st(Blocks.STONEBRICK)); }
            if (q <= 3.3) { f.put(x, h + 5, z, slab(Style.stone(BlockStoneSlab.EnumType.BRICK), false)); }
            if (q <= 2.3) { f.put(x, h + 5, z, st(Blocks.BRICK_BLOCK)); }
            if (q <= 1.1) { f.put(x, h + 6, z, q == 0 ? st(Blocks.BRICK_BLOCK) : slab(Style.stone(BlockStoneSlab.EnumType.BRICK), false)); }
        } }
        f.put(4, h + 7, 4, st(Blocks.COBBLESTONE_WALL));
        // The door in the thick foot.
        for (int z = 0; z <= 1; z++) { f.put(4, 0, z, AIR); f.put(4, 1, z, AIR); }
        f.door(4, 0, 0, Blocks.SPRUCE_DOOR, N, false);
        f.put(4, 2, 0, stairs(Blocks.STONE_BRICK_STAIRS, S, false));
        for (int y = 0; y <= h + 1; y++) { f.put(4, y, 6, ladder(N)); }
        for (int y = 6; y < h; y += 5) { f.put(1, y, 4, GLASS); f.put(7, y, 4, GLASS); f.put(4, y, 1, GLASS); }
        for (int y = 2; y < h; y += 5) { f.fill(2, y, 4, torch(E)); f.fill(6, y, 4, torch(W)); }
        f.put(2, 0, 3, st(Blocks.CHEST)); f.put(6, 0, 3, st(Blocks.CRAFTING_TABLE));
        clear(f, -1, -1, 9, 9, 6);
    }

    /** A watchtower: 5 x 5, stone below, timber above. */
    static void watchtower(Frame f, Style s, Random r) {
        ground(f, s, 0, 0, 4, 4, s.base);
        f.walls(0, 0, 0, 4, 7, 4, s.base);
        for (int x = 0; x <= 4; x += 4) { for (int z = 0; z <= 4; z += 4) { for (int y = 0; y <= 11; y++) { f.put(x, y, z, s.frame.log); } } }
        for (int y : new int[] {3, 5}) { f.put(2, y, 0, st(Blocks.IRON_BARS)); f.put(0, y, 2, st(Blocks.IRON_BARS)); f.put(4, y, 2, st(Blocks.IRON_BARS)); }
        for (int x = -1; x <= 5; x++) { for (int z = -1; z <= 5; z++) { if (x < 0 || x > 4 || z < 0 || z > 4) { f.put(x, 8, z, slab(s.trim.slab, true)); f.put(x, 9, z, st(s.trim.fence)); if ((x + z & 1) == 0 && (x < 0 || x > 4) != (z < 0 || z > 4)) { f.put(x, 7, z, stairs(s.trim.stairs, x < 0 ? E : x > 4 ? W : z < 0 ? S : N, true)); } } else { f.put(x, 8, z, s.trim.planks); } } }
        if (s.flat) { terrace(f, s, 0, 0, 4, 4, 13); f.box(0, 12, 0, 4, 12, 4, s.roofFull); }
        else { for (int i = -1; i <= 2; i++) { int y = 13 + i, a = i, b = 4 - i; if (a == b) { f.put(2, y, 2, s.roofFull); f.put(2, y + 1, 2, st(Blocks.COBBLESTONE_WALL)); break; } for (int x = a; x <= b; x++) { f.put(x, y, a, stairs(s.roof, S, false)); f.put(x, y, b, stairs(s.roof, N, false)); } for (int z = a + 1; z < b; z++) { f.put(a, y, z, stairs(s.roof, E, false)); f.put(b, y, z, stairs(s.roof, W, false)); } } }
        for (int x = 1; x <= 3; x++) { f.put(x, 12, 0, log(s.frame.log, EnumFacing.Axis.X)); f.put(x, 12, 4, log(s.frame.log, EnumFacing.Axis.X)); f.put(0, 12, x, log(s.frame.log, EnumFacing.Axis.Z)); f.put(4, 12, x, log(s.frame.log, EnumFacing.Axis.Z)); }
        for (int x = 0; x <= 4; x += 4) { for (int z = 0; z <= 4; z += 4) { f.put(x, 12, z, s.frame.log); } }
        f.door(2, 0, 0, s.trim.door, N, false);
        for (int y = 0; y <= 8; y++) { f.put(2, y, 3, ladder(N)); }
        f.fill(1, 2, 2, torch(E)); f.fill(1, 10, 2, torch(EnumFacing.UP));
        f.put(2, 11, 2, LIGHT); f.put(2, 12, 2, st(s.trim.fence));
        f.fill(1, 1, -1, torch(N)); f.fill(3, 1, -1, torch(N));
        clear(f, -1, -1, 5, 5, 8);
    }

    /** A windmill: a tapering tower of 9 x 9 with four sails. */
    static void windmill(Frame f, Style s, Random r) {
        for (int y = -1; y <= 11; y++) {
            int i = y < 4 ? 0 : y < 8 ? 1 : 2;
            IBlockState b = y < 4 ? s.base : s.theme == Style.Theme.DESERT ? s.wall : Style.clay(EnumDyeColor.WHITE);
            for (int x = i; x <= 8 - i; x++) { for (int z = i; z <= 8 - i; z++) {
                boolean cut = (x == i || x == 8 - i) && (z == i || z == 8 - i), rim = x == i || x == 8 - i || z == i || z == 8 - i || (x == i + 1 || x == 7 - i) && (z == i + 1 || z == 7 - i);
                if (cut) { continue; }
                if (y == -1) { f.put(x, y, z, rim ? s.base : s.trim.planks); f.footing(x, -2, z, 14, rim ? s.base : st(Blocks.DIRT)); }
                else if (rim) { f.put(x, y, z, b); }
                else if (y == 3 || y == 7) { f.put(x, y, z, s.trim.planks); }
            } }
        }
        f.box(2, 12, 2, 6, 12, 6, s.trim.planks);
        roof(f, s, 2, 2, 6, 6, 13, false, s.upper, false);
        f.door(4, 0, 0, s.trim.door, N, false);
        for (int y = 0; y <= 7; y++) { f.put(4, y, 7 - (y >= 4 ? 1 : 0), ladder(N)); }
        f.put(4, 3, 7, ladder(N)); f.put(4, 3, 6, AIR); f.put(4, 5, 1, GLASS); f.put(1, 5, 4, GLASS); f.put(7, 5, 4, GLASS);
        // Axle and sails in front.
        int cy = 10;
        f.put(4, cy, 2, s.frame.log); f.put(4, cy, 1, log(s.frame.log, EnumFacing.Axis.Z)); f.put(4, cy, 0, log(s.frame.log, EnumFacing.Axis.Z)); f.put(4, cy, -1, log(s.frame.log, EnumFacing.Axis.Z));
        for (int k = 1; k <= 7; k++) {
            f.put(4 + k, cy, -1, st(s.trim.fence)); f.put(4 - k, cy, -1, st(s.trim.fence)); f.put(4, cy + k, -1, st(s.trim.fence)); f.put(4, cy - k, -1, st(s.trim.fence));
            if (k > 1) { IBlockState v = Style.wool(EnumDyeColor.WHITE); f.put(4 + k, cy + 1, -1, v); f.put(4 - k, cy - 1, -1, v); f.put(3, cy + k, -1, v); f.put(5, cy - k, -1, v); }
        }
        f.put(2, 0, 4, st(Blocks.HAY_BLOCK)); f.put(6, 0, 4, st(Blocks.HAY_BLOCK)); f.put(6, 1, 4, st(Blocks.HAY_BLOCK));
        f.fill(2, 1, 5, torch(E)); f.fill(6, 1, 5, torch(W));
        clear(f, -4, -2, 12, 9, 12);
    }

    /** A barn with stalls. 9 x 10. */
    static void barn(Frame f, Style s, Random r) {
        int x1 = 8, z1 = 9;
        for (int x = 0; x <= x1; x++) { for (int z = 0; z <= z1; z++) { boolean rim = x == 0 || x == x1 || z == 0 || z == z1; f.put(x, -1, z, rim ? s.base : (x + z) % 3 == 0 ? st(Blocks.HAY_BLOCK) : Blocks.DIRT.getDefaultState().withProperty(BlockDirt.VARIANT, BlockDirt.DirtType.COARSE_DIRT)); if (rim) { f.footing(x, -2, z, 12, s.base); } } }
        IBlockState wall = s.flat ? s.wall : Style.one(r, Style.clay(EnumDyeColor.RED), s.frame.planks, Style.clay(EnumDyeColor.RED));
        f.walls(0, 0, 0, x1, 3, z1, wall);
        for (int x = 0; x <= x1; x += x1) { for (int z = 0; z <= z1; z += 3) { for (int y = 0; y <= 4; y++) { f.put(x, y, z, s.frame.log); } } }
        for (int x = 0; x <= x1; x++) { f.put(x, 4, 0, log(s.frame.log, EnumFacing.Axis.X)); f.put(x, 4, z1, log(s.frame.log, EnumFacing.Axis.X)); }
        for (int z = 1; z < z1; z++) { if (z % 3 != 0) { f.put(0, 4, z, log(s.frame.log, EnumFacing.Axis.Z)); f.put(x1, 4, z, log(s.frame.log, EnumFacing.Axis.Z)); } }
        for (int x = 3; x <= 5; x++) { for (int y = 0; y < 3; y++) { f.put(x, y, 0, y == 0 ? st(s.trim.gate).withProperty(BlockFenceGate.FACING, N) : AIR); } }
        if (s.flat) { terrace(f, s, 0, 0, x1, z1, 5); } else { roof(f, s, 0, 0, x1, z1, 5, false, wall, true); }
        for (int z = 3; z <= 6; z += 3) { for (int x = 1; x <= 2; x++) { f.put(x, 0, z, st(s.trim.fence)); f.put(x1 - x, 0, z, st(s.trim.fence)); } }
        for (int z = 7; z <= 8; z++) { f.put(1, 0, z, st(Blocks.HAY_BLOCK)); f.put(2, 0, 8, st(Blocks.HAY_BLOCK)); f.put(1, 1, 8, st(Blocks.HAY_BLOCK)); }
        f.put(7, 0, 8, st(Blocks.CAULDRON));
        f.fill(1, 2, 1, torch(E)); f.fill(7, 2, 1, torch(W)); f.fill(4, 2, z1 - 1, torch(N));
        clear(f, -1, -1, 9, 10, 8);
    }

    /** The town hall: three storeys of stone and timber with a clock tower. 13 x 10. */
    static void hall(Frame f, Style s, Random r) {
        int x1 = 12, z1 = 9;
        IBlockState foot = s.theme == Style.Theme.DESERT ? s.base : st(Blocks.STONEBRICK);
        ground(f, s, 0, 0, x1, z1, s.trim.planks);
        for (int k = 0; k < 2; k++) {
            storey(f, s, r, 0, 0, x1, z1, 4 * k, k == 0 ? foot : s.upper, k == 0 ? 6 : -9, k > 0);
            f.box(1, 4 * k + 3, 1, x1 - 1, 4 * k + 3, z1 - 1, s.trim.planks);
        }
        int top = s.flat ? terrace(f, s, 0, 0, x1, z1, 8) : roof(f, s, 0, 0, x1, z1, 8, true, s.upper, true);
        // The tower stands before the middle.
        for (int y = 0; y <= 15; y++) { f.walls(4, y, -2, 8, y, 2, y < 4 ? foot : s.upper); f.box(5, y, -1, 7, y, 1, AIR); for (int x = 4; x <= 8; x += 4) { for (int z = -2; z <= 2; z += 4) { f.put(x, y, z, s.frame.log); } } }
        for (int x = 4; x <= 8; x++) { for (int z = -2; z <= 2; z++) { if (x == 4 || x == 8 || z == -2 || z == 2) { f.footing(x, -1, z, 14, s.base); } f.put(x, -1, z, foot); } }
        for (int y : new int[] {3, 7, 11, 15}) { for (int x = 5; x <= 7; x++) { f.put(x, y, -2, log(s.frame.log, EnumFacing.Axis.X)); if (y > 7) { f.put(x, y, 2, log(s.frame.log, EnumFacing.Axis.X)); } } for (int z = -1; z <= 1; z++) { f.put(4, y, z, log(s.frame.log, EnumFacing.Axis.Z)); f.put(8, y, z, log(s.frame.log, EnumFacing.Axis.Z)); } if (y > 3) { f.box(5, y, -1, 7, y, 1, s.trim.planks); } }
        for (int y = 0; y <= 2; y++) { for (int x = 5; x <= 7; x++) { f.put(x, y, 2, y == 2 || x != 6 ? foot : AIR); } }
        f.box(5, 0, -1, 7, 2, 1, AIR);
        f.door(6, 0, -2, s.trim.door, N, false);
        // Clock faces.
        for (int[] c : new int[][] {{6, -2, 0}, {4, 0, 1}, {8, 0, 1}, {6, 2, 0}}) { for (int a = -1; a <= 1; a++) { for (int b = -1; b <= 1; b++) { f.put(c[0] + (c[2] == 0 ? a : 0), 13 + b, c[1] + (c[2] == 1 ? a : 0), a == 0 && b == 0 ? st(Blocks.GOLD_BLOCK) : st(Blocks.QUARTZ_BLOCK)); } } }
        for (int y = 5; y <= 6; y++) { f.put(6, y, -2, GLASS); } for (int y = 9; y <= 10; y++) { f.put(6, y, -2, GLASS); }
        for (int i = -1; i <= 2; i++) { int y = 17 + i, a = 4 + i, b = 8 - i, c = -2 + i, e = 2 - i; if (a == b) { f.put(6, y, 0, s.roofFull); f.put(6, y + 1, 0, st(Blocks.COBBLESTONE_WALL)); f.put(6, y + 2, 0, st(s.trim.fence)); break; } for (int x = a; x <= b; x++) { f.put(x, y, c, stairs(s.roof, S, false)); f.put(x, y, e, stairs(s.roof, N, false)); } for (int z = c + 1; z < e; z++) { f.put(a, y, z, stairs(s.roof, E, false)); f.put(b, y, z, stairs(s.roof, W, false)); } }
        for (int x = 4; x <= 8; x++) { for (int z = -2; z <= 2; z++) { if (f.empty(x, 16, z)) { f.put(x, 16, z, s.trim.planks); } } }
        for (int y = 4; y <= 11; y++) { f.put(7, y, 1, ladder(N)); }
        for (int y = 4; y <= 11; y++) { if (f.empty(7, y, 2)) { f.put(7, y, 2, s.upper); } }
        up(f, s, 0, 0, x1, z1, 0, false);
        // A long table under the lamps.
        for (int x = 2; x <= 5; x++) { table(f, s, x, 5, 0); chair(f, s, x, 6, 0, S); chair(f, s, x, 4, 0, N); }
        for (int x = 1; x <= 3; x++) { f.put(x, 4, 8, st(Blocks.BOOKSHELF)); f.put(x, 5, 8, st(Blocks.BOOKSHELF)); }
        table(f, s, 3, 5, 4); chair(f, s, 3, 6, 4, S);
        for (int y = 0; y <= 4; y += 4) { f.fill(1, y + 2, 2, torch(E)); f.fill(x1 - 1, y + 2, 2, torch(W)); f.fill(6, y + 2, z1 - 1, torch(N)); f.fill(3, y + 1, 1, torch(S)); }
        f.fill(5, 1, -3, torch(N)); f.fill(7, 1, -3, torch(N));
        clear(f, -1, -3, 13, 10, 12);
    }

    // ---- small things

    static void stall(Frame f, Style s, Random r) {
        EnumDyeColor c = s.colour;
        for (int x = 0; x <= 4; x += 4) { for (int z = 0; z <= 3; z += 3) { for (int y = 0; y < 3; y++) { f.put(x, y, z, st(s.trim.fence)); } } }
        for (int x = 0; x <= 4; x++) { for (int z = -1; z <= 3; z++) { f.put(x, z < 0 ? 2 : 3, z, z < 0 ? Style.carpet(c) : Style.wool((x & 1) == 0 ? c : EnumDyeColor.WHITE)); } }
        for (int x = 0; x <= 4; x++) { f.drop(x, 2, -1); }
        for (int x = 1; x <= 3; x++) { f.put(x, 0, 0, stairs(s.trim.stairs, S, true)); }
        f.put(1, 0, 3, st(Blocks.HAY_BLOCK)); f.put(2, 0, 3, st(Blocks.CHEST)); f.put(3, 0, 3, Style.one(r, st(Blocks.PUMPKIN), st(Blocks.MELON_BLOCK), s.trim.planks));
        f.put(1, 1, 0, Style.carpet(Style.one(r, EnumDyeColor.LIME, EnumDyeColor.ORANGE, EnumDyeColor.RED))); f.put(3, 1, 0, Style.carpet(Style.one(r, EnumDyeColor.YELLOW, EnumDyeColor.PINK, EnumDyeColor.LIGHT_BLUE)));
    }

    static void well(Frame f, Style s) {
        for (int x = -1; x <= 1; x++) { for (int z = -1; z <= 1; z++) { boolean mid = x == 0 && z == 0; for (int y = -3; y <= 0; y++) { f.put(x, y, z, mid ? y < 0 && y > -3 ? st(Blocks.WATER) : y == 0 ? AIR : st(Blocks.COBBLESTONE) : st(Blocks.COBBLESTONE)); } } }
        for (int x = -1; x <= 1; x += 2) { for (int y = 1; y <= 2; y++) { f.put(x, y, 0, st(s.trim.fence)); } }
        for (int x = -1; x <= 1; x++) { f.put(x, 3, -1, stairs(s.roof, S, false)); f.put(x, 3, 1, stairs(s.roof, N, false)); f.put(x, 3, 0, s.roofFull); }
        for (int x = -1; x <= 1; x++) { f.put(x, 4, 0, slab(s.roofSlab, false)); }
        f.put(0, 2, 0, st(s.trim.fence)); f.put(0, 1, 0, st(s.trim.fence));
    }

    /** A basin of 7 x 7 with a column in the middle. */
    static void fountain(Frame f, Style s) {
        IBlockState b = s.theme == Style.Theme.DESERT ? s.roofFull : st(Blocks.STONEBRICK);
        Block st = s.theme == Style.Theme.DESERT ? Blocks.SANDSTONE_STAIRS : Blocks.STONE_BRICK_STAIRS;
        for (int x = -3; x <= 3; x++) { for (int z = -3; z <= 3; z++) {
            int m = Math.max(Math.abs(x), Math.abs(z));
            if (Math.abs(x) == 3 && Math.abs(z) == 3) { continue; }
            f.put(x, -1, z, b);
            boolean rim = m == 3 || Math.abs(x) == 2 && Math.abs(z) == 2;
            f.put(x, 0, z, rim ? m == 3 && Math.abs(x) + Math.abs(z) < 5 ? stairs(st, x == 3 ? W : x == -3 ? E : z == 3 ? N : S, false) : b : x == 0 && z == 0 ? b : st(Blocks.WATER));
        } }
        for (int y = 1; y <= 2; y++) { f.put(0, y, 0, st(Blocks.COBBLESTONE_WALL)); }
        f.put(0, 3, 0, LIGHT);
        for (EnumFacing d : EnumFacing.HORIZONTALS) { f.put(d.getFrontOffsetX(), 3, d.getFrontOffsetZ(), shutter(Blocks.TRAPDOOR, d)); }
        f.put(0, 4, 0, slab(Style.stone(BlockStoneSlab.EnumType.SMOOTHBRICK), false));
    }

    /** A fenced bed of flowers or vegetables, w x d. */
    static void garden(Frame f, Style s, Random r, int w, int d) {
        for (int x = 0; x < w; x++) { for (int z = 0; z < d; z++) {
            boolean rim = x == 0 || x == w - 1 || z == 0 || z == d - 1;
            int g = f.ground(x, z);
            if (g > 1 || g < -1) { continue; }
            if (g > 0) { f.put(x, 0, z, AIR); }
            f.put(x, -1, z, st(Blocks.GRASS)); if (g < 0) { f.footing(x, -2, z, 3, st(Blocks.DIRT)); }
            if (rim) { f.put(x, 0, z, x == w / 2 && z == 0 ? st(s.trim.gate).withProperty(BlockFenceGate.FACING, N) : st(s.trim.fence)); }
            else if (r.nextInt(5) < 3) { f.put(x, 0, z, r.nextInt(4) == 0 ? st(Blocks.YELLOW_FLOWER) : Blocks.RED_FLOWER.getDefaultState().withProperty(Blocks.RED_FLOWER.getTypeProperty(), Style.one(r, BlockFlower.EnumFlowerType.POPPY, BlockFlower.EnumFlowerType.RED_TULIP, BlockFlower.EnumFlowerType.WHITE_TULIP, BlockFlower.EnumFlowerType.OXEYE_DAISY, BlockFlower.EnumFlowerType.ALLIUM))); }
        } }
    }

    /** A field with a ditch in the middle. */
    static void field(Frame f, Style s, Random r, int w, int d) {
        Block crop = Style.one(r, Blocks.WHEAT, Blocks.CARROTS, Blocks.POTATOES, Blocks.WHEAT);
        for (int x = 0; x < w; x++) { for (int z = 0; z < d; z++) {
            boolean rim = x == 0 || x == w - 1 || z == 0 || z == d - 1;
            int g = f.ground(x, z);
            for (int y = 0; y < Math.min(4, g); y++) { f.put(x, y, z, AIR); }
            f.put(x, -1, z, rim ? log(s.frame.log, z == 0 || z == d - 1 ? EnumFacing.Axis.X : EnumFacing.Axis.Z) : x == w / 2 ? st(Blocks.WATER) : Blocks.FARMLAND.getDefaultState().withProperty(BlockFarmland.MOISTURE, 7));
            f.footing(x, -2, z, 4, st(Blocks.DIRT));
            if (!rim && x != w / 2) { f.put(x, 0, z, crop.getDefaultState().withProperty(BlockCrops.AGE, 7)); }
        } }
        // Its scarecrow.
        f.put(w / 2, 0, 0, st(s.trim.fence)); f.put(w / 2, 1, 0, st(Blocks.HAY_BLOCK)); f.put(w / 2, 2, 0, Blocks.PUMPKIN.getDefaultState().withProperty(BlockPumpkin.FACING, N));
    }

    static void bench(Frame f, Style s) { f.put(0, 0, 0, stairs(s.trim.stairs, S, false)); f.put(1, 0, 0, stairs(s.trim.stairs, S, false)); }

    // ---- by the water; y = 0 is the cell over the water

    /** A pier of l cells out to local north, five wide, on piles. */
    static void pier(Frame f, Style s, Random r, int l, boolean head) {
        for (int i = 0; i < l; i++) { for (int x = -2; x <= 2; x++) { plank(f, s, x, -i, i % 5 == 4 && Math.abs(x) == 2); } }
        if (head) { for (int x = -6; x <= 6; x++) { for (int z = 0; z < 5; z++) { if (Math.abs(x) > 2) { plank(f, s, x, -l + 1 + z, Math.abs(x) == 6 && z % 4 == 0); } } } }
        for (int i = 4; i < l; i += 10) { post(f, s, -2, -i); post(f, s, 2, -i); }
        for (int k = 0; k < l / 5; k++) { int x = r.nextBoolean() ? -2 : 2, z = -r.nextInt(l); f.fill(x, 1, z, Style.one(r, s.trim.planks, st(Blocks.HAY_BLOCK), log(s.frame.log, EnumFacing.Axis.X), log(s.frame.log, EnumFacing.Axis.Z))); }
        if (head) { crane(f.move(-5, 1, -l + 2), s); crates(f, s, r, 4, 1, -l + 2, 6, -l + 4); }
    }
    private static void plank(Frame f, Style s, int x, int z, boolean pile) {
        f.put(x, 0, z, s.trim.planks);
        if (pile) { for (int y = -1; y > -14; y--) { net.minecraft.util.math.BlockPos q = f.p(x, y, z); IBlockState b = f.w.getBlockState(q); if (b.getMaterial().blocksMovement() && b.isFullCube()) { break; } f.put(x, y, z, s.frame.log); } }
    }
    private static void post(Frame f, Style s, int x, int z) { f.put(x, 1, z, st(s.trim.fence)); f.put(x, 2, z, st(s.trim.fence)); lantern(f, x, 3, z, s.trim); }

    /** A treadwheel crane; its arm reaches to local west. */
    static void crane(Frame f, Style s) {
        for (int y = 0; y <= 5; y++) { f.put(0, y, 0, s.frame.log); }
        for (int x = -4; x <= 2; x++) { if (x != 0) { f.put(x, 5, 0, log(s.frame.log, EnumFacing.Axis.X)); } }
        f.put(1, 4, 0, stairs(s.frame.stairs, W, true)); f.put(-1, 4, 0, stairs(s.frame.stairs, E, true));
        for (int y = 2; y <= 4; y++) { f.put(-4, y, 0, st(s.trim.fence)); }
        f.put(-4, 1, 0, st(Blocks.HAY_BLOCK));
        f.put(2, 4, 0, st(Blocks.COBBLESTONE)); f.put(2, 3, 0, st(Blocks.COBBLESTONE));
    }

    /** A rowing boat, bow to local north. */
    static void dinghy(Frame f, Style s) {
        for (int z = 0; z <= 3; z++) { f.put(0, -1, z, s.trim.planks); f.put(-1, -1, z, stairs(s.trim.stairs, E, true)); f.put(1, -1, z, stairs(s.trim.stairs, W, true)); f.put(-1, 0, z, slab(s.trim.slab, false)); f.put(1, 0, z, slab(s.trim.slab, false)); }
        f.put(0, -1, -1, stairs(s.trim.stairs, S, true)); f.put(0, 0, -1, slab(s.trim.slab, false));
        f.put(0, 0, 4, slab(s.trim.slab, false)); f.put(0, -1, 4, stairs(s.trim.stairs, N, true));
        f.put(0, 0, 2, stairs(s.trim.stairs, S, false));
    }

    /** A small trader under sail, bow to local north, 7 x 17. */
    static void cog(Frame f, Style s, Random r) {
        Style.Wood h = s.frame, t = s.trim;
        int[] half = {0, 1, 2, 2, 3, 3, 3, 3, 3, 3, 3, 3, 2, 2, 2};
        for (int i = 0; i < half.length; i++) {
            int b = half[i], z = i - 7;
            for (int x = -b; x <= b; x++) {
                boolean rim = Math.abs(x) == b;
                f.put(x, -1, z, h.planks);
                if (b > 0 && Math.abs(x) < b) { f.put(x, -2, z, h.planks); f.put(x, 0, z, t.planks); }
                if (rim) { f.put(x, 0, z, h.planks); f.put(x, 1, z, i < 2 || i > 11 ? h.planks : slab(h.slab, false)); }
            }
        }
        // Fore and stern.
        f.put(0, 1, -8, log(h.log, EnumFacing.Axis.Z)); f.put(0, 2, -9, log(h.log, EnumFacing.Axis.Z)); f.put(0, 1, -7, h.planks); f.put(0, 2, -8, slab(h.slab, false));
        for (int z = 4; z <= 7; z++) { for (int x = -2; x <= 2; x++) { f.put(x, 3, z, t.planks); if (Math.abs(x) == 2 || z == 7) { f.put(x, 1, z, h.planks); f.put(x, 2, z, (x + z & 1) == 0 && Math.abs(x) < 2 ? GLASS : h.planks); f.put(x, 4, z, st(t.fence)); } } }
        f.put(-1, 1, 4, h.planks); f.put(1, 1, 4, h.planks); f.put(-1, 2, 4, h.planks); f.put(1, 2, 4, h.planks); f.put(2, 1, 3, ladder(N)); f.put(2, 2, 3, ladder(N)); f.put(2, 3, 3, ladder(N));
        lantern(f, 0, 5, 7, t); f.put(0, 4, 7, st(t.fence));
        // Mast, yard and a sail with stripes.
        for (int y = 1; y <= 12; y++) { f.put(0, y, -1, y < 8 ? h.log : st(h.fence)); }
        for (int x = -4; x <= 4; x++) { f.put(x, 10, -2, st(h.fence)); f.put(x, 4, -2, x == 0 ? st(h.fence) : st(h.fence)); for (int y = 5; y <= 9; y++) { f.put(x, y, y == 5 || y == 9 ? -2 : -3, Style.wool(Math.abs(x) % 3 == 1 ? s.colour : EnumDyeColor.WHITE)); } }
        f.put(0, 13, -1, Style.wool(s.colour)); f.put(0, 13, 0, Style.wool(s.colour));
        crates(f, s, r, -1, 1, 1, 1, 2);
    }

    // ---- the mine of the crew

    /** Hut and shaft; the corner of the shaft is the origin. Lots: the hut, then the shaft in pieces of six, each with its steps before the next is dug. */
    static void mine(Frame f, int levels, boolean norse) {
        Style.Wood o = Style.SPRUCE;
        Style s = new Style();
        s.theme = Style.Theme.NORDIC; s.frame = Style.DARK; s.trim = o; s.base = st(Blocks.COBBLESTONE); s.wall = s.upper = o.planks; s.roof = Blocks.DARK_OAK_STAIRS; s.roofFull = Style.DARK.planks; s.roofSlab = Style.DARK.slab; s.edge = o.stairs; s.colour = EnumDyeColor.BROWN;
        if (norse) { s.norse = true; s.edge = Style.OAK.stairs; }
        Random r = new Random(f.at.toLong());
        int deep = Mine.FIRST + Mine.STEP * (levels - 1);
        int feet = f.at.getY();
        // Way round the core, one step down on every cell but the corners.
        int[][] ring = {{0, 0}, {1, 0}, {2, 0}, {3, 0}, {4, 0}, {4, 1}, {4, 2}, {4, 3}, {4, 4}, {3, 4}, {2, 4}, {1, 4}, {0, 4}, {0, 3}, {0, 2}, {0, 1}};
        EnumFacing[] up = {W, N, E, S};
        // The hut.
        f.c.lot(Slaves.t("Rudarska koča", "Miners' hut"), "hut", feet);
        int x0 = -2, x1 = 12, z0 = -2, z1 = 6, door = 9;
        Frame g = f;
        for (int x = x0; x <= x1; x++) { for (int z = z0; z <= z1; z++) {
            boolean rim = x == x0 || x == x1 || z == z0 || z == z1;
            boolean hole = z == 0 && x >= 1 && x <= 4 || x == 4 && z >= 1 && z <= 3;
            if (hole) { if (x == 1 && z == 0) { continue; } f.c.put(f.p(x, -1, z), AIR); continue; }
            g.put(x, -1, z, rim ? s.base : o.planks);
            if (rim) { g.footing(x, -2, z, 14, s.base); }
        } }
        g.put(1, -1, 0, stairs(Blocks.STONE_STAIRS, W, false));
        storey(g, s, r, x0, z0, x1, z1, 0, s.wall, door, true);
        for (int x = x0; x <= x1; x += 7) { for (int y = 0; y < 3; y++) { g.put(x, y, z0, s.frame.log); g.put(x, y, z1, s.frame.log); } }
        for (int x = x0 + 1; x < x1; x++) { g.put(x, 0, z1, s.base); if (x != door) { g.put(x, 0, z0, s.base); } }
        for (int z = z0 + 1; z < z1; z++) { g.put(x0, 0, z, s.base); g.put(x1, 0, z, s.base); }
        roof(g, s, x0, z0, x1, z1, 4, true, s.upper, true);
        if (norse) { staves(g, o, x0, z0, x1, z1); dragon(g, x0 - 2, 8, (z0 + z1) / 2, E); dragon(g, x1 + 2, 8, (z0 + z1) / 2, W); }
        g.door(door, 0, z0, o.door, N, false);
        g.put(door, 2, z0, s.frame.planks);
        for (int x = door - 1; x <= door + 1; x++) { g.put(x, 3, z0 - 1, stairs(s.edge, S, false)); }
        // Railing round the hole, and the winch over the core.
        for (int x = 1; x <= 5; x++) { g.put(x, 0, -1, st(o.fence)); }
        for (int z = 0; z <= 4; z++) { g.put(5, 0, z, st(o.fence)); }
        for (int x = 1; x <= 3; x++) { g.put(x, 0, 1, st(o.fence)); }
        for (int z = 2; z <= 4; z++) { g.put(3, 0, z, st(o.fence)); } g.put(4, 0, 4, st(o.fence));
        // Beds, chests, tools.
        for (int i = 0; i < 3; i++) { g.put(7 + i * 2, 0, z1 - 1, Slaves.chest.getDefaultState().withProperty(BlockSlaveChest.FACING, N)); }
        g.bed(11, 0, 2, S); g.bed(11, 0, 0, N);
        g.put(6, 0, -1, st(Blocks.CRAFTING_TABLE)); g.put(7, 0, -1, Blocks.FURNACE.getDefaultState().withProperty(BlockFurnace.FACING, S));
        g.fill(0, 2, 5, torch(N)); g.fill(6, 2, 5, torch(N)); g.fill(11, 2, 4, torch(W)); g.fill(1, 2, -1, torch(S)); g.fill(8, 2, -1, torch(S)); g.fill(-1, 2, 2, torch(E));
        g.fill(door - 1, 1, z0 - 1, torch(N)); g.fill(door + 1, 1, z0 - 1, torch(N));
        g.put(-1, 0, 5, s.frame.log); g.put(0, 0, 5, log(s.frame.log, EnumFacing.Axis.X)); g.put(-1, 0, 4, st(Blocks.COBBLESTONE));
        clear(g, x0 - 1, z0 - 2, x1 + 1, z1 + 1, 8);
        for (int part = 0; part * 6 < deep; part++) {
            f.c.lot(Slaves.t("Jašek", "Shaft") + " " + (part + 1), "shaft", feet - part * 6 - 6);
            int y0 = -2 - part * 6, y1 = y0 - 5;
            boolean last = (part + 1) * 6 >= deep;
            for (int y = y0; y >= y1 - (last ? 1 : 0); y--) {
                for (int x = -1; x <= 5; x++) { for (int z = -1; z <= 5; z++) {
                    if (x == -1 || x == 5 || z == -1 || z == 5) { if (y >= y1) { f.put(x, y, z, st(Blocks.COBBLESTONE)); } continue; }
                    boolean core = x > 0 && x < 4 && z > 0 && z < 4;
                    if (core) { f.put(x, y, z, (x == 1 || x == 3) && (z == 1 || z == 3) ? s.frame.log : st(Blocks.COBBLESTONE)); } else { f.put(x, y, z, AIR); }
                } }
            }
        }
        // The steps, each drawn by the lot its height belongs to.
        int depth = 0;
        for (int k = 0; depth <= deep; k++) {
            int[] c = ring[k % 16];
            int side = k % 16 / 4;
            boolean landing = k % 4 == 0;
            if (landing) {
                if (depth > 0) { own(f, -depth - 1); IBlockState b = depth == deep ? st(Blocks.COBBLESTONE) : o.planks; force(f, c[0], -depth - 1, c[1], b); torchIn(f, c, -depth + 2); }
            } else { depth++; own(f, -depth); force(f, c[0], -depth, c[1], stairs(Blocks.STONE_STAIRS, up[side], false)); }
            if (landing && depth == deep) { break; }
        }
        // Doorways of the galleries.
        for (int i = 0; i < levels; i++) {
            int d = Mine.FIRST + Mine.STEP * i;
            boolean a = d % 12 == 0;
            for (int y = 0; y < 2; y++) { own(f, -d + y); force(f, a ? -1 : 5, -d + y, a ? 0 : 4, AIR); }
        }
    }
    /** Every second plank of a wall is an upright log. */
    private static void staves(Frame f, Style.Wood o, int x0, int z0, int x1, int z1) {
        for (int x = x0; x <= x1; x++) { for (int z = z0; z <= z1; z++) {
            if (x != x0 && x != x1 && z != z0 && z != z1 || (x + z & 1) != 0) { continue; }
            for (int y = 1; y <= 2; y++) { if (f.get(x, y, z) == o.planks) { f.put(x, y, z, o.log); } }
        } }
    }
    /** A dragon's head before the end of a ridge at height y; in: towards the house. */
    private static void dragon(Frame f, int x, int y, int z, EnumFacing in) {
        int n = x + in.getFrontOffsetX();
        f.put(x, y - 1, z, stairs(Blocks.DARK_OAK_STAIRS, in, true));
        f.put(x, y, z, Style.SPRUCE.log);
        f.put(x, y + 1, z, stairs(Blocks.DARK_OAK_STAIRS, in, false));
        f.put(n, y - 1, z, Style.DARK.planks);
        f.put(n, y, z, st(Style.DARK.fence));
    }
    private static void own(Frame f, int y) { int part = Math.max(0, (-2 - y) / 6); f.c.at(part + 1); }
    private static void force(Frame f, int x, int y, int z, IBlockState s) { f.c.over(f.p(x, y, z), s.withRotation(f.r)); }
    private static void torchIn(Frame f, int[] c, int y) {
        // On the shaft's wall beside the landing, over head height.
        EnumFacing d = c[0] == 0 ? E : W;
        own(f, y);
        force(f, c[0], y, c[1], torch(d));
    }
}
