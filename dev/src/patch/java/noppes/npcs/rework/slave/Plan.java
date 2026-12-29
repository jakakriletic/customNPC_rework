package noppes.npcs.rework.slave;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTUtil;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** A town, a street or a single hut that is not there yet: blocks at their places, in lots that are built one after another. */
public final class Plan {
    public enum State { DRAFT, BUILD, PAUSED, DONE }

    /** One building of a plan: the cells from..to. */
    public static final class Lot {
        public String name = "", kind = "";
        public int from, to;
        /** Bounds, inclusive, and the level of the feet at its door. */
        public int x0, y0, z0, x1, y1, z1, feet;
        public boolean done;
        /** Cells that were still wrong when it was closed, and whether it has had its second turn. */
        int left;
        boolean twice;
        BlockPos middle() { return new BlockPos((x0 + x1) / 2, feet, (z0 + z1) / 2); }
        boolean near(int x, int z, int r) { return x >= x0 - r && x <= x1 + r && z >= z0 - r && z <= z1 + r; }
    }

    public int id, dim, version;
    public String name = "";
    public UUID owner;
    public State state = State.DRAFT;
    /** The crew's own hut and mine: free of charge and not part of any town. */
    public boolean service;
    /** M27: drawn on this very ground, with its own floors and with room cut out on purpose. */
    public boolean drawn;
    /** What was asked for, when it is a town. */
    public NBTTagCompound wish;
    public final List<Lot> lots = new ArrayList<Lot>();
    public long[] at = new long[0];
    public short[] what = new short[0];
    public final List<IBlockState> palette = new ArrayList<IBlockState>();
    /** What a block cannot say by itself: the colour of a bed or a banner, the flower in a pot, a head. By cell. */
    final java.util.Map<Long, NBTTagCompound> extra = new java.util.HashMap<Long, NBTTagCompound>();
    public int x0, y0, z0, x1, y1, z1;
    boolean dirty = true;
    private int[] bill;

    public IBlockState state(int i) { return palette.get(what[i]); }
    public BlockPos pos(int i) { return BlockPos.fromLong(at[i]); }

    void bounds() {
        x0 = y0 = z0 = Integer.MAX_VALUE; x1 = y1 = z1 = Integer.MIN_VALUE;
        for (Lot l : lots) {
            l.x0 = l.y0 = l.z0 = Integer.MAX_VALUE; l.x1 = l.y1 = l.z1 = Integer.MIN_VALUE;
            for (int i = l.from; i < l.to; i++) {
                BlockPos p = pos(i);
                l.x0 = Math.min(l.x0, p.getX()); l.y0 = Math.min(l.y0, p.getY()); l.z0 = Math.min(l.z0, p.getZ());
                l.x1 = Math.max(l.x1, p.getX()); l.y1 = Math.max(l.y1, p.getY()); l.z1 = Math.max(l.z1, p.getZ());
            }
            x0 = Math.min(x0, l.x0); y0 = Math.min(y0, l.y0); z0 = Math.min(z0, l.z0);
            x1 = Math.max(x1, l.x1); y1 = Math.max(y1, l.y1); z1 = Math.max(z1, l.z1);
        }
    }

    boolean covers(int x, int z, int r) {
        if (x < x0 - r || x > x1 + r || z < z0 - r || z > z1 + r) { return false; }
        for (Lot l : lots) { if (l.near(x, z, r)) { return true; } }
        return false;
    }

    public int doneLots() { int n = 0; for (Lot l : lots) { if (l.done) { n++; } } return n; }

    /** Points of every kind that the lots not yet done cost in all. */
    int[] bill() {
        if (bill == null) {
            bill = new int[4];
            if (!service) { for (Lot l : lots) { if (!l.done) { for (int i = l.from; i < l.to; i++) { int[] c = Price.cost(state(i)); bill[c[0]] += c[1]; } } } }
        }
        return bill;
    }
    void recount() { bill = null; }

    private static final List<String> HARMLESS = Arrays.asList("minecraft:bed", "minecraft:banner", "minecraft:flower_pot", "minecraft:skull");
    /** Keeps what belongs to a cell; never the inside of a chest or anything that could run a command. */
    void extra(BlockPos p, NBTTagCompound t) {
        if (!HARMLESS.contains(t.getString("id"))) { return; }
        t = t.copy();
        t.removeTag("x"); t.removeTag("y"); t.removeTag("z");
        extra.put(p.toLong(), t);
    }
    void dress(World w, BlockPos p) {
        NBTTagCompound t = extra.get(p.toLong());
        net.minecraft.tileentity.TileEntity e = t == null ? null : w.getTileEntity(p);
        if (e == null || !e.getClass().getName().startsWith("net.minecraft.")) { return; }
        t = t.copy();
        t.setInteger("x", p.getX()); t.setInteger("y", p.getY()); t.setInteger("z", p.getZ());
        e.readFromNBT(t);
        e.markDirty();
        IBlockState s = w.getBlockState(p);
        w.notifyBlockUpdate(p, s, s, 2);
    }

    /** M46: a plan drawn on the very ground where it is to stand is set there and nowhere else, if one is near it. */
    boolean near(World w, BlockPos p) { return drawn && dim == w.provider.getDimension() && p.getX() >= x0 - 48 && p.getX() <= x1 + 48 && p.getZ() >= z0 - 48 && p.getZ() <= z1 + 48; }

    /** Elsewhere, or turned about its middle by quarters. */
    void move(int dx, int dy, int dz, int turns) {
        net.minecraft.util.Rotation r = net.minecraft.util.Rotation.values()[turns & 3];
        int cx = (x0 + x1) >> 1, cz = (z0 + z1) >> 1;
        for (int i = 0; i < at.length; i++) {
            BlockPos p = pos(i);
            BlockPos q = new BlockPos(p.getX() - cx, p.getY(), p.getZ() - cz).rotate(r);
            at[i] = new BlockPos(q.getX() + cx + dx, q.getY() + dy, q.getZ() + cz + dz).toLong();
        }
        java.util.Map<Long, NBTTagCompound> old = new java.util.HashMap<Long, NBTTagCompound>(extra);
        extra.clear();
        for (java.util.Map.Entry<Long, NBTTagCompound> e : old.entrySet()) {
            BlockPos p = BlockPos.fromLong(e.getKey()), q = new BlockPos(p.getX() - cx, p.getY(), p.getZ() - cz).rotate(r);
            extra.put(new BlockPos(q.getX() + cx + dx, q.getY() + dy, q.getZ() + cz + dz).toLong(), e.getValue());
        }
        for (Lot l : lots) { l.feet += dy; }
        if ((turns & 3) != 0) { for (int i = 0; i < palette.size(); i++) { palette.set(i, palette.get(i).withRotation(r)); } }
        bounds();
        version++;
        dirty = true;
    }

    public NBTTagCompound write(boolean cells) {
        NBTTagCompound c = new NBTTagCompound();
        c.setInteger("Id", id); c.setInteger("Dim", dim); c.setInteger("Version", version);
        c.setString("Name", name); c.setString("State", state.name()); c.setBoolean("Service", service);
        if (owner != null) { c.setUniqueId("Owner", owner); }
        c.setBoolean("Town", wish != null);
        if (drawn) { c.setBoolean("Drawn", true); }
        if (cells && wish != null) { c.setTag("Wish", wish); }
        NBTTagList ls = new NBTTagList();
        for (Lot l : lots) {
            NBTTagCompound t = new NBTTagCompound();
            t.setString("Name", l.name); t.setString("Kind", l.kind); t.setInteger("From", l.from); t.setInteger("To", l.to); t.setInteger("Feet", l.feet); t.setBoolean("Done", l.done);
            if (!cells) { t.setIntArray("Box", new int[] {l.x0, l.y0, l.z0, l.x1, l.y1, l.z1}); }
            ls.appendTag(t);
        }
        c.setTag("Lots", ls);
        if (!cells) { return c; }
        NBTTagList ps = new NBTTagList();
        for (IBlockState s : palette) { ps.appendTag(NBTUtil.writeBlockState(new NBTTagCompound(), s)); }
        c.setTag("Palette", ps);
        ByteArrayOutputStream b = new ByteArrayOutputStream(at.length * 7);
        try {
            DataOutputStream o = new DataOutputStream(b);
            c.setIntArray("Base", new int[] {x0, y0, z0});
            for (int i = 0; i < at.length; i++) { BlockPos p = pos(i); o.writeShort(p.getX() - x0); o.writeByte(p.getY() - y0); o.writeShort(p.getZ() - z0); o.writeShort(what[i]); }
        } catch (IOException never) { throw new IllegalStateException(never); }
        c.setByteArray("Cells", b.toByteArray());
        if (!extra.isEmpty()) {
            NBTTagList es = new NBTTagList();
            for (java.util.Map.Entry<Long, NBTTagCompound> e : extra.entrySet()) { BlockPos p = BlockPos.fromLong(e.getKey()); NBTTagCompound t = new NBTTagCompound(); t.setIntArray("At", new int[] {p.getX() - x0, p.getY() - y0, p.getZ() - z0}); t.setTag("Is", e.getValue()); es.appendTag(t); }
            c.setTag("Extra", es);
        }
        return c;
    }

    public static Plan read(NBTTagCompound c) {
        Plan p = new Plan();
        p.id = c.getInteger("Id"); p.dim = c.getInteger("Dim"); p.version = c.getInteger("Version");
        p.name = c.getString("Name"); p.service = c.getBoolean("Service"); p.drawn = c.getBoolean("Drawn");
        try { p.state = State.valueOf(c.getString("State")); } catch (IllegalArgumentException old) { p.state = State.DRAFT; }
        p.wish = c.hasKey("Wish", 10) ? c.getCompoundTag("Wish") : null;
        p.owner = c.hasUniqueId("Owner") ? c.getUniqueId("Owner") : null;
        for (net.minecraft.nbt.NBTBase t : c.getTagList("Palette", 10)) { p.palette.add(NBTUtil.readBlockState((NBTTagCompound) t)); }
        byte[] b = c.getByteArray("Cells");
        int n = b.length / 7;
        int[] base = c.getIntArray("Base");
        p.at = new long[n]; p.what = new short[n];
        try {
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(b));
            for (int i = 0; i < n; i++) { p.at[i] = new BlockPos(base[0] + in.readUnsignedShort(), base[1] + in.readUnsignedByte(), base[2] + in.readUnsignedShort()).toLong(); p.what[i] = in.readShort(); if (p.what[i] < 0 || p.what[i] >= p.palette.size()) { p.what[i] = 0; } }
        } catch (IOException never) { throw new IllegalStateException(never); }
        for (net.minecraft.nbt.NBTBase x : c.getTagList("Extra", 10)) { int[] q = ((NBTTagCompound) x).getIntArray("At"); if (q.length == 3 && base.length == 3) { p.extra(new BlockPos(base[0] + q[0], base[1] + q[1], base[2] + q[2]), ((NBTTagCompound) x).getCompoundTag("Is")); } }
        for (net.minecraft.nbt.NBTBase x : c.getTagList("Lots", 10)) {
            NBTTagCompound t = (NBTTagCompound) x;
            Lot l = new Lot();
            l.name = t.getString("Name"); l.kind = t.getString("Kind"); l.from = Math.max(0, t.getInteger("From")); l.to = Math.min(n == 0 ? Integer.MAX_VALUE : n, t.getInteger("To")); l.feet = t.getInteger("Feet"); l.done = t.getBoolean("Done");
            int[] box = t.getIntArray("Box");
            if (box.length == 6) { l.x0 = box[0]; l.y0 = box[1]; l.z0 = box[2]; l.x1 = box[3]; l.y1 = box[4]; l.z1 = box[5]; }
            p.lots.add(l);
        }
        if (n > 0) { p.bounds(); }
        p.dirty = false;
        return p;
    }

    static Plan of(String name, List<Lot> lots, long[] at, short[] what, List<IBlockState> palette) {
        Plan p = new Plan();
        p.name = name; p.lots.addAll(lots); p.at = Arrays.copyOf(at, at.length); p.what = what; p.palette.addAll(palette);
        p.bounds();
        return p;
    }
}
