package noppes.npcs.rework.soul;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.BlockLog;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.nbt.NBTUtil;
import net.minecraft.tileentity.TileEntityBanner;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import noppes.npcs.CustomNpcs;
import noppes.npcs.LogWriter;
import noppes.npcs.entity.EntityCustomNpc;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.slave.Crews;
import noppes.npcs.rework.slave.Foreman;
import noppes.npcs.rework.smart.Puppet;

/**
 * M30: a place to try the characters out: the camp of the Black Army with its commander, his men on the parade ground, and on demand rebels in a camp of their own
 * not far away. Everything it changes in the land is written down, and "clear" puts it back as it was.
 */
final class Stage {
    private Stage() { }

    private static final class Old { IBlockState was, now; }
    private static final Map<BlockPos, Old> CHANGED = new LinkedHashMap<BlockPos, Old>();
    private static final List<UUID> PEOPLE = new ArrayList<UUID>();
    private static BlockPos camp, foes;
    private static int dim;
    private static File read;

    // ---- its papers

    private static File file() { return new File(CustomNpcs.getWorldSaveDirectory("souls"), "stage.dat"); }
    private static void load() {
        File f = file();
        if (f.equals(read)) { return; }
        read = f;
        CHANGED.clear(); PEOPLE.clear(); camp = foes = null;
        if (!f.exists()) { return; }
        try (FileInputStream in = new FileInputStream(f)) {
            NBTTagCompound c = CompressedStreamTools.readCompressed(in);
            dim = c.getInteger("Dim");
            if (c.hasKey("Camp")) { camp = BlockPos.fromLong(c.getLong("Camp")); }
            if (c.hasKey("Foes")) { foes = BlockPos.fromLong(c.getLong("Foes")); }
            NBTTagList l = c.getTagList("Blocks", 10), p = c.getTagList("People", 8);
            for (int i = 0; i < l.tagCount(); i++) { NBTTagCompound b = l.getCompoundTagAt(i); Old o = new Old(); o.was = NBTUtil.readBlockState(b.getCompoundTag("Was")); o.now = NBTUtil.readBlockState(b.getCompoundTag("Now")); CHANGED.put(BlockPos.fromLong(b.getLong("At")), o); }
            for (int i = 0; i < p.tagCount(); i++) { PEOPLE.add(UUID.fromString(p.getStringTagAt(i))); }
        } catch (IOException | RuntimeException bad) { LogWriter.error("RWSOUL stage", bad); }
    }
    private static void save() {
        NBTTagCompound c = new NBTTagCompound();
        c.setInteger("Dim", dim);
        if (camp != null) { c.setLong("Camp", camp.toLong()); }
        if (foes != null) { c.setLong("Foes", foes.toLong()); }
        NBTTagList l = new NBTTagList(), p = new NBTTagList();
        for (Map.Entry<BlockPos, Old> e : CHANGED.entrySet()) { NBTTagCompound b = new NBTTagCompound(); b.setLong("At", e.getKey().toLong()); b.setTag("Was", NBTUtil.writeBlockState(new NBTTagCompound(), e.getValue().was)); b.setTag("Now", NBTUtil.writeBlockState(new NBTTagCompound(), e.getValue().now)); l.appendTag(b); }
        for (UUID u : PEOPLE) { p.appendTag(new NBTTagString(u.toString())); }
        c.setTag("Blocks", l); c.setTag("People", p);
        try (FileOutputStream out = new FileOutputStream(file())) { CompressedStreamTools.writeCompressed(c, out); } catch (IOException bad) { LogWriter.error("RWSOUL stage", bad); }
    }
    static void install() { Crews.fires = new Crews.Fires() { @Override public boolean burns(World w, BlockPos p) { load(); Old o = w.provider.getDimension() == dim ? CHANGED.get(p) : null; return o != null && o.now.getBlock() == w.getBlockState(p).getBlock(); } }; }
    static void stopped() { read = null; CHANGED.clear(); PEOPLE.clear(); camp = foes = null; }

    // ---- laying blocks

    /** A corner of the camp: right and forward seen from its front, turned by quarters. */
    private static final class Spot {
        final WorldServer w; final BlockPos o; final int turn;
        Spot(WorldServer w, BlockPos o, int turn) { this.w = w; this.o = o; this.turn = turn & 3; }
        BlockPos at(int u, int y, int v) { int x = turn == 0 ? u : turn == 1 ? -v : turn == 2 ? -u : v, z = turn == 0 ? v : turn == 1 ? u : turn == 2 ? -v : -u; return o.add(x, y, z); }
        /** The way of forward. */
        EnumFacing front() { return EnumFacing.getHorizontal(turn); }
        EnumFacing dir(int u, int v) { BlockPos p = at(u, 0, v).subtract(o); return EnumFacing.getFacingFromVector(p.getX(), 0, p.getZ()); }
        void set(int u, int y, int v, IBlockState s) { put(w, at(u, y, v), s); }
        void set(int u, int y, int v, Block b) { set(u, y, v, b.getDefaultState()); }
        /** Level ground of this size, from a block below up to so high above. */
        void level(int u0, int v0, int u1, int v1, int high) {
            for (int u = u0; u <= u1; u++) { for (int v = v0; v <= v1; v++) {
                for (int y = 0; y < high; y++) { if (w.getBlockState(at(u, y, v)).getMaterial() != net.minecraft.block.material.Material.AIR) { set(u, y, v, Blocks.AIR); } }
                IBlockState top = w.getBiome(at(u, 0, v)).topBlock;
                for (int y = -1; y >= -5; y--) { BlockPos q = at(u, y, v); if (w.getBlockState(q).isFullCube()) { break; } put(w, q, y == -1 ? top : Blocks.DIRT.getDefaultState()); }
            } }
        }
    }
    private static void put(World w, BlockPos p, IBlockState s) {
        IBlockState was = w.getBlockState(p);
        if (was == s || p.getY() < 2 || p.getY() > 254 || w.getTileEntity(p) != null && !CHANGED.containsKey(p) || was.getBlockHardness(w, p) < 0) { return; }
        Old o = CHANGED.get(p);
        if (o == null) { o = new Old(); o.was = was; CHANGED.put(p.toImmutable(), o); }
        o.now = s;
        w.setBlockState(p, s, 2 | 16);
    }
    private static IBlockState wool(EnumDyeColor c) { return Blocks.WOOL.getDefaultState().withProperty(net.minecraft.block.BlockColored.COLOR, c); }
    private static IBlockState carpet(EnumDyeColor c) { return Blocks.CARPET.getDefaultState().withProperty(net.minecraft.block.BlockCarpet.COLOR, c); }

    /** Six long, five wide, the door forward. */
    private static void tent(Spot s, EnumDyeColor cloth, EnumDyeColor stripe) {
        s.level(-3, -3, 3, 4, 5);
        for (int v = -3; v <= 2; v++) {
            boolean end = v == -3 || v == 2;
            for (int k = -1; k <= 1; k += 2) { s.set(2 * k, 0, v, wool(cloth)); s.set(2 * k, 1, v, wool(v % 2 == 0 ? stripe : cloth)); s.set(k, 2, v, wool(cloth)); }
            s.set(0, 3, v, wool(stripe));
            if (v == -3) { for (int u = -1; u <= 1; u++) { s.set(u, 0, v, wool(cloth)); s.set(u, 1, v, wool(cloth)); } s.set(0, 2, v, wool(cloth)); }
            if (v == 2) { for (int k = -1; k <= 1; k += 2) { s.set(k, 0, v, Blocks.DARK_OAK_FENCE); s.set(k, 1, v, Blocks.DARK_OAK_FENCE); } }
            if (!end) { for (int u = -1; u <= 1; u++) { s.set(u, 0, v, carpet(u == 0 ? stripe : EnumDyeColor.BROWN)); } }
        }
        s.set(-1, 0, -2, Blocks.HAY_BLOCK); s.set(1, 0, -2, Blocks.HAY_BLOCK);
        s.set(0, 0, -2, Blocks.TORCH);
    }
    /** The tent of the commander: nine by nine, striped, with a roof that rises to a banner. */
    private static void pavilion(Spot s, EnumDyeColor cloth, EnumDyeColor stripe) {
        s.level(-5, -5, 5, 6, 10);
        for (int u = -4; u <= 4; u++) { for (int v = -4; v <= 4; v++) {
            int r = Math.max(Math.abs(u), Math.abs(v));
            boolean door = v == 4 && Math.abs(u) <= 1;
            if (r == 4) { for (int y = 0; y < 3; y++) { if (!door || y == 2 && u != 0) { s.set(u, y, v, Math.abs(u) == 4 && Math.abs(v) == 4 ? Blocks.LOG2.getStateFromMeta(1) : wool((u + v & 1) == 0 ? cloth : stripe)); } } }
            else { s.set(u, 0, v, carpet((u + v & 1) == 0 ? EnumDyeColor.PURPLE : EnumDyeColor.BLACK)); }
            if (r >= 1) { s.set(u, 3 + (4 - r), v, wool(r == 4 ? stripe : cloth)); }
        } }
        for (int y = 0; y < 8; y++) { s.set(0, y, 0, Blocks.DARK_OAK_FENCE); }
        s.set(0, 8, 0, wool(cloth));
        banner(s, 0, 9, 0);
        // Table with the map, chairs, the bed, chests, light.
        for (int u = -2; u <= -1; u++) { for (int v = -3; v <= -2; v++) { s.set(u, 0, v, Blocks.DARK_OAK_FENCE); s.set(u, 1, v, carpet(EnumDyeColor.WHITE)); } }
        s.set(-3, 0, -2, Blocks.DARK_OAK_STAIRS.getDefaultState().withProperty(net.minecraft.block.BlockStairs.FACING, s.dir(-1, 0)));
        s.set(3, 0, -3, Blocks.CRAFTING_TABLE); s.set(3, 0, 2, Blocks.BOOKSHELF); s.set(3, 1, 2, Blocks.TORCH);
        s.set(-3, 0, 2, Blocks.BOOKSHELF); s.set(-3, 1, 2, Blocks.TORCH); s.set(3, 1, -3, Blocks.TORCH);
        s.set(2, 0, -3, Blocks.HAY_BLOCK); s.set(1, 0, -3, Blocks.HAY_BLOCK); s.set(1, 1, -3, carpet(EnumDyeColor.PURPLE)); s.set(2, 1, -3, carpet(EnumDyeColor.PURPLE));
    }
    /** White moon on purple, black above and below: the colours of the Black Army. */
    private static NBTTagCompound colours() {
        NBTTagList l = new NBTTagList();
        String[] k = {"ts", "bs", "mc", "bo"};
        int[] c = {0, 0, 15, 0};
        for (int i = 0; i < k.length; i++) { NBTTagCompound p = new NBTTagCompound(); p.setString("Pattern", k[i]); p.setInteger("Color", c[i]); l.appendTag(p); }
        NBTTagCompound b = new NBTTagCompound();
        b.setInteger("Base", 5);
        b.setTag("Patterns", l);
        return b;
    }
    private static ItemStack flag() { ItemStack f = new ItemStack(Items.BANNER, 1, 5); NBTTagCompound t = new NBTTagCompound(); t.setTag("BlockEntityTag", colours()); f.setTagCompound(t); return f; }
    private static void banner(Spot s, int u, int y, int v) {
        BlockPos p = s.at(u, y, v);
        s.set(u, y, v, Blocks.STANDING_BANNER.getDefaultState().withProperty(net.minecraft.block.BlockStandingSign.ROTATION, s.front().getHorizontalIndex() * 4));
        net.minecraft.tileentity.TileEntity t = s.w.getTileEntity(p);
        if (t instanceof TileEntityBanner) { ((TileEntityBanner) t).setItemValues(flag(), false); t.markDirty(); IBlockState b = s.w.getBlockState(p); s.w.notifyBlockUpdate(p, b, b, 2); }
    }
    private static void pole(Spot s, int u, int v) { Spot g = ground(s, u, v); g.level(0, 0, 0, 0, 5); for (int y = 0; y < 3; y++) { g.set(0, y, 0, Blocks.LOG2.getStateFromMeta(1)); } banner(g, 0, 3, 0); }
    private static void lamp(Spot s, int u, int v) { Spot g = ground(s, u, v); g.level(0, 0, 0, 0, 3); g.set(0, 0, 0, Blocks.DARK_OAK_FENCE); g.set(0, 1, 0, Blocks.TORCH); }
    /** Something to strike at. */
    private static void dummy(Spot s, int u, int v) { Spot g = ground(s, u, v); g.level(-1, -1, 1, 1, 4); g.set(0, 0, 0, Blocks.DARK_OAK_FENCE); g.set(0, 1, 0, Blocks.HAY_BLOCK); g.set(0, 2, 0, Blocks.PUMPKIN.getDefaultState().withProperty(BlockHorizontal.FACING, s.dir(-u, -v))); }
    private static void fire(Spot s) {
        s.level(-3, -3, 3, 3, 4);
        Block b = Block.getBlockFromName("customnpcs:slave_campfire");
        if (b != null && b != Blocks.AIR) { s.set(0, 0, 0, b); }
        IBlockState along = Blocks.LOG.getDefaultState().withProperty(BlockLog.LOG_AXIS, s.dir(1, 0).getAxis() == EnumFacing.Axis.X ? BlockLog.EnumAxis.X : BlockLog.EnumAxis.Z), over = Blocks.LOG.getDefaultState().withProperty(BlockLog.LOG_AXIS, s.dir(1, 0).getAxis() == EnumFacing.Axis.X ? BlockLog.EnumAxis.Z : BlockLog.EnumAxis.X);
        for (int i = -1; i <= 1; i++) { s.set(i, 0, -3, along); s.set(-3, 0, i, over); s.set(3, 0, i, over); }
    }
    /** The same frame, with its floor on the ground of that place. */
    private static Spot ground(Spot s, int u, int v) { return ground(s, u, v, s.turn); }
    private static Spot ground(Spot s, int u, int v, int turn) { BlockPos p = s.at(u, 0, v); return new Spot(s.w, new BlockPos(p.getX(), Foreman.ground(s.w, p.getX(), p.getZ()), p.getZ()), turn); }

    /** How ill a place suits a camp: slopes, water, trees, houses. */
    private static double rough(WorldServer w, int x, int z, int r) {
        int[] h = new int[(2 * (r / 3) + 1) * (2 * (r / 3) + 1)];
        int n = 0;
        double bad = 0;
        for (int i = -(r / 3); i <= r / 3; i++) { for (int j = -(r / 3); j <= r / 3; j++) {
            int px = x + i * 3, pz = z + j * 3;
            w.getChunkFromBlockCoords(new BlockPos(px, 64, pz));
            int y = Foreman.ground(w, px, pz);
            h[n++] = y;
            if (w.getBlockState(new BlockPos(px, y, pz)).getMaterial().isLiquid() || w.getBlockState(new BlockPos(px, y - 1, pz)).getMaterial().isLiquid()) { bad += 12; }
            if (Foreman.trunk(w, px, y, pz)) { bad += 6; } else if (w.getHeight(px, pz) > y + 2) { bad += 2; }
            Block g = w.getBlockState(new BlockPos(px, y - 1, pz)).getBlock();
            // What people have laid is left alone.
            if (g instanceof net.minecraft.block.BlockPlanks || g == Blocks.COBBLESTONE || g == Blocks.STONEBRICK || g instanceof net.minecraft.block.BlockStairs || g instanceof net.minecraft.block.BlockSlab || g == Blocks.GRASS_PATH || g == Blocks.FARMLAND || g == Blocks.WOOL) { bad += 60; }
        } }
        int[] q = h.clone();
        java.util.Arrays.sort(q);
        for (int y : h) { bad += Math.min(8, Math.abs(y - q[n / 2])); }
        return bad / n;
    }
    private static BlockPos site(WorldServer w, BlockPos from, float yaw, int near, int far, int r, BlockPos away) {
        BlockPos best = null;
        double low = 1e9;
        // By the sea or among houses the good ground lies further off.
        for (int d = near; d <= far || low > 5 && d <= far + 90; d += 8) { for (int a = -180; a < 180; a += 20) {
            double q = Math.toRadians(yaw + a);
            int x = from.getX() + (int) (-Math.sin(q) * d), z = from.getZ() + (int) (Math.cos(q) * d);
            if (away != null && Math.hypot(x - away.getX(), z - away.getZ()) < 60) { continue; }
            double s = rough(w, x, z, r) + Math.abs(a) / 90.0 + (d - near) / 40.0;
            if (s < low) { low = s; best = new BlockPos(x, Foreman.ground(w, x, z), z); }
        } }
        return best;
    }

    // ---- the camp

    private static EntityNPCInterface man(WorldServer w, Barracks.Kind k, BlockPos at, float yaw, EntityNPCInterface lord, int faction) {
        BlockPos p = Foreman.stand(w, at, 2);
        // Water or a wall there: somewhere in the camp then.
        for (int i = 0; p == null && camp != null && i < 40; i++) { double a = i * 2.399963, r = 5 + i * 0.25; int x = (int) Math.floor(camp.getX() + Math.cos(a) * r), z = (int) Math.floor(camp.getZ() + Math.sin(a) * r); p = Foreman.stand(w, new BlockPos(x, Foreman.ground(w, x, z), z), 1); }
        EntityNPCInterface n = p == null ? null : Barracks.one(w, k, p.getX() + 0.5, p.getY(), p.getZ() + 0.5, yaw, lord, faction);
        if (n != null) { PEOPLE.add(n.getUniqueID()); } else { LogWriter.info("RWSOUL stage: no " + k.name + " at " + at + ": " + (p == null ? "nowhere to stand" : "not made")); }
        return n;
    }
    private static float yaw(BlockPos from, BlockPos to) { return (float) Math.toDegrees(Math.atan2(-(to.getX() - from.getX()), to.getZ() - from.getZ())); }

    static String build(WorldServer w, BlockPos from, float yaw, EntityPlayerMP lord, String id, String men) {
        load();
        if (camp != null) { throw new Mcp.Refused("a camp stands already at " + camp.getX() + " " + camp.getY() + " " + camp.getZ() + "; /soul stage clear first"); }
        Character c = Character.get(id);
        if (c == null) { throw new Mcp.Refused("no character " + id); }
        long t0 = System.nanoTime();
        dim = w.provider.getDimension();
        BlockPos o = site(w, from, yaw, 26, 42, 18, null);
        if (o == null) { throw new Mcp.Refused("no room here"); }
        // Its front to him who comes.
        double best = -2;
        int turn = 0;
        for (int i = 0; i < 4; i++) { EnumFacing f = EnumFacing.getHorizontal(i); double x = from.getX() - o.getX(), z = from.getZ() - o.getZ(), v = (f.getFrontOffsetX() * x + f.getFrontOffsetZ() * z) / Math.max(1, Math.hypot(x, z)); if (v > best) { best = v; turn = i; } }
        Spot s = new Spot(w, o, turn);
        fire(s);
        pavilion(ground(s, 0, -12), EnumDyeColor.BLACK, EnumDyeColor.PURPLE);
        for (int k = -1; k <= 1; k += 2) { tent(ground(s, 12 * k, -6, s.turn + (k < 0 ? 3 : 1)), EnumDyeColor.BLACK, EnumDyeColor.PURPLE); tent(ground(s, 12 * k, 3, s.turn + (k < 0 ? 3 : 1)), EnumDyeColor.BLACK, EnumDyeColor.GRAY); }
        pole(s, -4, 13); pole(s, 4, 13);
        for (int[] q : new int[][] {{-6, -5}, {6, -5}, {-6, 7}, {6, 7}, {-2, 13}, {2, 13}}) { lamp(s, q[0], q[1]); }
        dummy(s, -9, 11); dummy(s, -12, 13); dummy(s, -7, 14);
        for (int k = -1; k <= 1; k += 2) {
            Spot g = ground(s, 5 * k, -8);
            EntityArmorStand a = new EntityArmorStand(w, g.o.getX() + 0.5, g.o.getY(), g.o.getZ() + 0.5);
            a.rotationYaw = s.front().getHorizontalAngle();
            a.setItemStackToSlot(EntityEquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET)); a.setItemStackToSlot(EntityEquipmentSlot.CHEST, new ItemStack(Items.CHAINMAIL_CHESTPLATE)); a.setItemStackToSlot(EntityEquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
            w.spawnEntity(a);
            PEOPLE.add(a.getUniqueID());
        }
        camp = o;

        // Its people.
        Soul had = Souls.find(c.name);
        EntityNPCInterface n;
        BlockPos home = Foreman.stand(w, ground(s, 0, 5).o, 3);
        if (home == null) { home = s.at(0, 1, 4); }
        if (had != null && had.p.npc().world == w && had.p.npc().isEntityAlive()) { n = had.p.npc(); n.setPositionAndUpdate(home.getX() + 0.5, home.getY(), home.getZ() + 0.5); if (lord != null) { had.p.lord(lord.getUniqueID()); } }
        else { n = Souls.spawn(w, home, c, lord == null ? null : lord.getUniqueID()); }
        PEOPLE.add(n.getUniqueID());
        Puppet p = Puppet.of(n);
        if (p != null) { p.free(home, c.wander); }
        String want = men == null || men.isEmpty() ? c.men : men;
        int k = 0;
        if (!want.isEmpty()) {
            Map<Barracks.Kind, Integer> l = Barracks.order(w, want);
            int faction = Barracks.faction(l.keySet().iterator().next(), w, n, lord);
            List<Barracks.Kind> all = new ArrayList<Barracks.Kind>();
            for (Map.Entry<Barracks.Kind, Integer> e : l.entrySet()) { for (int i = 0; i < e.getValue() && all.size() < noppes.npcs.rework.smart.Company.MAX; i++) { all.add(e.getKey()); } }
            // Two at the gate, some at the fire, the rest in ranks on the parade ground beside the camp.
            java.util.Collections.sort(all, new java.util.Comparator<Barracks.Kind>() { @Override public int compare(Barracks.Kind a, Barracks.Kind b) { return a.shoots == b.shoots ? 0 : a.shoots ? 1 : -1; } });
            int rest = all.size() > 8 ? 3 : 0;
            for (int i = 0; i < rest; i++) {
                EntityNPCInterface e = man(w, all.remove(all.size() - 1), s.at(i == 0 ? -2 : i == 1 ? 2 : 1, 0, i == 2 ? -2 : 1), 0, n, faction);
                if (e != null) { float y = yaw(new BlockPos(e), o); e.rotationYaw = e.rotationYawHead = e.renderYawOffset = y; e.ais.orientation = Math.floorMod((int) y, 360); e.ais.animationType = 1; e.setCurrentAnimation(1); e.updateHitbox(); k++; }
            }
            for (int i = -1; i <= 1 && all.size() > 6; i += 2) { if (man(w, all.remove(0), ground(s, i * 3, 15).o, s.front().getHorizontalAngle(), n, faction) != null) { k++; } }
            BlockPos yard = null;
            double low = 1e9;
            for (int[] q : new int[][] {{30, 0}, {-30, 0}, {30, 8}, {-30, 8}, {30, -8}, {-30, -8}, {0, -34}}) { BlockPos z = s.at(q[0], 0, q[1]); double r = rough(w, z.getX(), z.getZ(), 9); if (r < low) { low = r; yard = z; } }
            int wide = Math.max(4, (int) Math.ceil(Math.sqrt(all.size() * 2)));
            float y = yaw(yard, o);
            double a = Math.toRadians(y), fx = -Math.sin(a), fz = Math.cos(a);
            for (int i = 0; i < all.size(); i++) {
                int row = i / wide;
                double side = (i % wide - (Math.min(wide, all.size() - row * wide) - 1) / 2.0) * 1.8, back = row * 1.9;
                double x = yard.getX() - fx * back - fz * side, z = yard.getZ() - fz * back + fx * side;
                if (man(w, all.get(i), new BlockPos(x, Foreman.ground(w, (int) Math.floor(x), (int) Math.floor(z)), z), y, n, faction) != null) { k++; }
            }
        }
        save();
        LogWriter.info("RWSOUL stage: camp at " + o + ", " + CHANGED.size() + " blocks, " + k + " men in " + (System.nanoTime() - t0) / 1000000 + " ms");
        if (lord != null) { ItemStack b = Guide.book(); if (!lord.inventory.addItemStackToInventory(b)) { lord.dropItem(b, false); } }
        return c.name + " stands in his camp at " + o.getX() + " " + o.getY() + " " + o.getZ() + ", " + k + " men with him";
    }

    // ---- the enemy

    static String foes(WorldServer w, int many) {
        load();
        if (camp == null || dim != w.provider.getDimension()) { throw new Mcp.Refused("first the camp: /soul stage"); }
        many = Math.max(1, Math.min(60, many));
        if (foes == null) {
            BlockPos o = site(w, camp, w.rand.nextInt(360), 78, 94, 12, camp);
            if (o == null) { throw new Mcp.Refused("no room for them"); }
            foes = o;
            Spot s = new Spot(w, o, EnumFacing.getFacingFromVector(camp.getX() - o.getX(), 0, camp.getZ() - o.getZ()).getHorizontalIndex());
            fire(s);
            tent(ground(s, -9, -3, s.turn + 3), EnumDyeColor.RED, EnumDyeColor.BROWN); tent(ground(s, 9, -3, s.turn + 1), EnumDyeColor.RED, EnumDyeColor.BROWN); tent(ground(s, 0, -11), EnumDyeColor.BROWN, EnumDyeColor.RED);
            // A few stakes against riders, to where the camp lies.
            for (int u = -10; u <= 10; u++) { if (Math.abs(u) > 2 && (u & 1) == 0) { Spot g = ground(s, u, 9); g.level(0, 0, 0, 0, 3); g.set(0, 0, 0, Blocks.LOG.getStateFromMeta(1)); g.set(0, 1, 0, Blocks.SPRUCE_FENCE); } }
        }
        List<Barracks.Kind> l = new ArrayList<Barracks.Kind>();
        for (String k : new String[] {"uporniki", "uporniki", "uporniki", "upornikiarc"}) { Barracks.Kind q = Barracks.exact(w, k); if (q != null) { l.add(q); } }
        Barracks.Kind head = Barracks.exact(w, "upornikipovelnik");
        int k = 0;
        for (int i = 0; i < many; i++) {
            double a = i * 2.399963, r = 4.2 + Math.sqrt(i) * 1.7;
            int x = (int) Math.floor(foes.getX() + Math.cos(a) * r), z = (int) Math.floor(foes.getZ() + Math.sin(a) * r);
            BlockPos at = Foreman.stand(w, new BlockPos(x, Foreman.ground(w, x, z), z), 2);
            if (at == null) { continue; }
            Barracks.Kind kind = i == 0 && head != null && many > 4 ? head : l.isEmpty() ? null : l.get(i % l.size());
            EntityNPCInterface n = kind == null ? rebel(w, at, i == 0) : Barracks.one(w, kind, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, w.rand.nextFloat() * 360, null, 2);
            if (n == null) { continue; }
            n.ais.returnToStart = false;
            // Whoever falls here stays down, or the battle would never end.
            n.stats.spawnCycle = 3;
            PEOPLE.add(n.getUniqueID());
            k++;
        }
        save();
        return k + " rebels camp at " + foes.getX() + " " + foes.getY() + " " + foes.getZ() + ", " + (int) Math.sqrt(foes.distanceSq(camp)) + " blocks from the camp";
    }
    /** The camp of the rebels, when it is near enough to know of it and somebody may still be in it. */
    static BlockPos foes(World w, BlockPos from) { load(); return foes != null && dim == w.provider.getDimension() && foes.distanceSq(from) < 160 * 160 ? foes : null; }

    /** Where this server has no rebels of its own. */
    private static EntityNPCInterface rebel(WorldServer w, BlockPos at, boolean head) {
        EntityCustomNpc n = new EntityCustomNpc(w);
        n.display.setName(head ? "Vodja upornikov" : "Upornik");
        n.display.setSkinTexture("customnpcs:textures/entity/humanmale/" + (head ? "knightsteve" : "steve") + ".png");
        n.stats.setMaxHealth(head ? 90 : 35);
        n.stats.melee.setStrength(head ? 9 : 6);
        n.stats.spawnCycle = 3;
        n.stats.aggroRange = 24;
        n.ais.onAttack = 0;
        n.ais.setWalkingSpeed(4);
        n.advanced.attackOtherFactions = true;
        n.setFaction(2);
        n.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, new ItemStack(head ? Items.DIAMOND_SWORD : Items.IRON_SWORD));
        n.setItemStackToSlot(EntityEquipmentSlot.CHEST, new ItemStack(head ? Items.IRON_CHESTPLATE : Items.LEATHER_CHESTPLATE));
        n.setPositionAndRotation(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, w.rand.nextFloat() * 360, 0);
        n.ais.setStartPos(at);
        n.setHealth(n.getMaxHealth());
        w.spawnEntity(n);
        n.updateClient = true;
        return n;
    }

    // ---- away with it

    static String clear(WorldServer w) {
        load();
        if (camp == null && CHANGED.isEmpty() && PEOPLE.isEmpty()) { throw new Mcp.Refused("no camp stands"); }
        WorldServer q = Souls.mc().getWorld(dim);
        int n = 0, b = 0, kept = 0;
        for (BlockPos p : new BlockPos[] {camp, foes}) { if (p != null) { for (int x = -4; x <= 4; x++) { for (int z = -4; z <= 4; z++) { q.getChunkFromChunkCoords((p.getX() >> 4) + x, (p.getZ() >> 4) + z); } } } }
        for (UUID u : new ArrayList<UUID>(PEOPLE)) {
            Entity e = q.getEntityFromUuid(u);
            if (e == null) { continue; }
            if (e instanceof EntityNPCInterface) {
                for (EntityNPCInterface m : Barracks.raised(q, u)) { m.setDead(); }
                Puppet p = Puppet.smart((EntityNPCInterface) e) ? Puppet.of((EntityNPCInterface) e) : null;
                if (p != null) { p.leaveWorld(); n++; continue; }
            }
            e.setDead();
            n++;
        }
        List<BlockPos> l = new ArrayList<BlockPos>(CHANGED.keySet());
        java.util.Collections.reverse(l);
        for (BlockPos p : l) {
            Old o = CHANGED.get(p);
            // Whatever somebody has built there since stays.
            Block now = q.getBlockState(p).getBlock();
            if (now != o.now.getBlock() && now != Blocks.AIR && !(now == Blocks.DIRT || now == Blocks.GRASS)) { kept++; continue; }
            q.setBlockState(p, o.was, 2 | 16);
            b++;
        }
        CHANGED.clear(); PEOPLE.clear(); camp = foes = null;
        save();
        return n + " people gone, " + b + " blocks put back" + (kept > 0 ? ", " + kept + " left because somebody has built there" : "");
    }
    static String about() { load(); return camp == null ? "no camp stands" : "camp " + camp.getX() + " " + camp.getY() + " " + camp.getZ() + (foes == null ? "" : ", rebels " + foes.getX() + " " + foes.getY() + " " + foes.getZ()); }
}
