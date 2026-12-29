package noppes.npcs.rework.slave;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTUtil;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Plans kept as files of the world: liked ones to build again, structures (.schematic, .nbt), and drawings in .json. */
final class Files {
    private static final int MOST = 400000;
    private Files() { }

    static File dir() { return new File(net.minecraftforge.common.DimensionManager.getCurrentSaveRootDirectory(), "customnpcs/slaves/files"); }
    static String clean(String n) { return n.replaceAll("[^\\p{L}\\p{N} _-]", "").trim(); }

    static List<String> list() {
        List<String> l = new ArrayList<String>();
        String[] f = dir().list();
        if (f != null) { java.util.Arrays.sort(f); for (String s : f) { if (s.matches(".*\\.(plan|schematic|nbt|json)") && l.size() < 200) { l.add(s); } } }
        return l;
    }

    static String keep(Plan p) throws IOException {
        String n = clean(p.name).isEmpty() ? "plan" : clean(p.name);
        dir().mkdirs();
        File f = new File(dir(), n + ".plan");
        for (int i = 2; f.exists(); i++) { f = new File(dir(), n + " " + i + ".plan"); }
        try (FileOutputStream o = new FileOutputStream(f)) { CompressedStreamTools.writeCompressed(p.write(true), o); }
        return f.getName();
    }

    /** The plan of a file with its middle at a place, fitted to the ground there. */
    static Plan load(World w, String name, BlockPos at, List<String> out) throws IOException {
        if (!list().contains(name)) { throw new IOException(Slaves.t("Ni take datoteke: ", "No such file: ") + name); }
        File f = new File(dir(), name);
        if (f.length() > 16 << 20) { throw new IOException("too large"); }
        String plain = name.substring(0, name.lastIndexOf('.'));
        if (name.endsWith(".json")) {
            JsonObject o;
            try (InputStream in = new FileInputStream(f)) { o = new JsonParser().parse(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject(); } catch (RuntimeException bad) { throw new IOException("json: " + bad.getMessage()); }
            if (o.has("parts")) { return drawing(w, plain, o, at); }
            Town.Wish q = new Town.Wish();
            Words.read(o, q);
            Plan p = Town.make(w, at, q, out);
            if (p != null) { p.wish = q.write(); }
            return p;
        }
        NBTTagCompound c;
        try (InputStream in = new FileInputStream(f)) { c = CompressedStreamTools.readCompressed(in); }
        if (name.endsWith(".plan")) {
            Plan p = Plan.read(c);
            if (p.at.length == 0) { throw new IOException("empty"); }
            p.state = Plan.State.DRAFT; p.service = false;
            for (Plan.Lot l : p.lots) { l.done = false; }
            if (p.near(w, at)) {
                out.add(Slaves.t("Načrt je narisan za ta kraj in stoji natanko tam, kjer je bil narisan.", "This plan was drawn for this place and stands exactly where it was drawn."));
                p.version++;
                p.dirty = true;
                return p;
            }
            int feet = p.lots.get(0).feet;
            p.move(at.getX() - (p.x0 + p.x1 >> 1), at.getY() - feet, at.getZ() - (p.z0 + p.z1 >> 1), 0);
            if (p.wish != null && !Terrain.fits(w, p)) {
                Town.Wish q = Town.Wish.read(p.wish);
                Plan t = Town.make(w, at, q, out);
                if (t != null) {
                    t.wish = q.write(); t.name = p.name;
                    out.add(Slaves.t("Tla so tu drugačna, zato je naselje na novo razporejeno po njih.", "The ground is different here, so the town was laid out anew to suit it."));
                    return t;
                }
            }
            Terrain.settle(w, p);
            return p;
        }
        Map<BlockPos, NBTTagCompound> extra = new java.util.HashMap<BlockPos, NBTTagCompound>();
        List<Map.Entry<BlockPos, IBlockState>> cells = name.endsWith(".nbt") ? structure(c, extra) : schematic(c, extra);
        if (cells.isEmpty()) { throw new IOException("empty"); }
        int x = 0, z = 0;
        for (Map.Entry<BlockPos, IBlockState> e : cells) { x = Math.max(x, e.getKey().getX()); z = Math.max(z, e.getKey().getZ()); }
        List<Map.Entry<BlockPos, IBlockState>> there = new ArrayList<Map.Entry<BlockPos, IBlockState>>();
        for (Map.Entry<BlockPos, IBlockState> e : cells) { there.add(new AbstractMap.SimpleEntry<BlockPos, IBlockState>(e.getKey().add(at.getX() - x / 2, at.getY(), at.getZ() - z / 2), e.getValue())); }
        Plan p = Terrain.of(w, plain, there, at.getY());
        for (Map.Entry<BlockPos, NBTTagCompound> e : extra.entrySet()) { p.extra(e.getKey().add(at.getX() - x / 2, at.getY(), at.getZ() - z / 2), e.getValue()); }
        return p;
    }

    private static void add(List<Map.Entry<BlockPos, IBlockState>> to, BlockPos p, IBlockState s) throws IOException {
        if (s.getBlock() == Blocks.AIR || s.getBlock() == Blocks.STRUCTURE_VOID || s.getBlock() == Blocks.BARRIER) { return; }
        if (to.size() >= MOST) { throw new IOException("too large"); }
        to.add(new AbstractMap.SimpleEntry<BlockPos, IBlockState>(p, s));
    }

    private static List<Map.Entry<BlockPos, IBlockState>> structure(NBTTagCompound c, Map<BlockPos, NBTTagCompound> extra) throws IOException {
        List<IBlockState> pal = new ArrayList<IBlockState>();
        NBTTagList ps = c.getTagList("palette", 10), bs = c.getTagList("blocks", 10);
        for (int i = 0; i < ps.tagCount(); i++) { pal.add(NBTUtil.readBlockState(ps.getCompoundTagAt(i))); }
        List<Map.Entry<BlockPos, IBlockState>> l = new ArrayList<Map.Entry<BlockPos, IBlockState>>();
        for (int i = 0; i < bs.tagCount(); i++) {
            NBTTagCompound b = bs.getCompoundTagAt(i);
            NBTTagList q = b.getTagList("pos", 3);
            int s = b.getInteger("state");
            if (b.hasKey("nbt", 10)) { extra.put(new BlockPos(q.getIntAt(0), q.getIntAt(1), q.getIntAt(2)), b.getCompoundTag("nbt")); }
            if (s >= 0 && s < pal.size()) { add(l, new BlockPos(q.getIntAt(0), q.getIntAt(1), q.getIntAt(2)), pal.get(s)); }
        }
        return l;
    }

    @SuppressWarnings("deprecation")
    private static List<Map.Entry<BlockPos, IBlockState>> schematic(NBTTagCompound c, Map<BlockPos, NBTTagCompound> extra) throws IOException {
        int w = c.getShort("Width") & 0xFFFF, h = c.getShort("Height") & 0xFFFF, d = c.getShort("Length") & 0xFFFF;
        byte[] b = c.getByteArray("Blocks"), m = c.getByteArray("Data"), more = c.getByteArray("AddBlocks");
        if ((long) w * h * d != b.length || m.length != b.length) { throw new IOException("schematic: " + w + "x" + h + "x" + d + " but " + b.length + " blocks"); }
        List<Map.Entry<BlockPos, IBlockState>> l = new ArrayList<Map.Entry<BlockPos, IBlockState>>();
        for (int i = 0; i < b.length; i++) {
            int id = b[i] & 255;
            if (i >> 1 < more.length) { id |= ((i & 1) == 0 ? more[i >> 1] & 15 : more[i >> 1] >> 4 & 15) << 8; }
            IBlockState s;
            try { s = Block.getBlockById(id).getStateFromMeta(m[i] & 15); } catch (RuntimeException odd) { continue; }
            add(l, new BlockPos(i % w, i / w / d, i / w % d), s);
        }
        for (net.minecraft.nbt.NBTBase t : c.getTagList("TileEntities", 10)) { NBTTagCompound e = (NBTTagCompound) t; extra.put(new BlockPos(e.getInteger("x"), e.getInteger("y"), e.getInteger("z")), e); }
        return l;
    }

    /** {"name":"..","parts":[{"name":"Pomol","boxes":[{"block":"minecraft:planks","meta":1,"from":[0,0,0],"to":[4,0,20],"hollow":false}]}]}; y 0 is the floor, x and z count from the place. */
    @SuppressWarnings("deprecation")
    private static Plan drawing(World w, String plain, JsonObject o, BlockPos at) throws IOException {
        Canvas c = new Canvas();
        int n = 0;
        try {
            for (JsonElement e : o.getAsJsonArray("parts")) {
                JsonObject part = e.getAsJsonObject();
                c.lot(part.has("name") ? part.get("name").getAsString() : plain, "structure", at.getY());
                Map<BlockPos, IBlockState> cells = new java.util.LinkedHashMap<BlockPos, IBlockState>();
                for (JsonElement x : part.getAsJsonArray("boxes")) {
                    JsonObject b = x.getAsJsonObject();
                    Block k = Block.getBlockFromName(b.get("block").getAsString());
                    if (k == null) { throw new IOException("unknown block " + b.get("block").getAsString()); }
                    IBlockState s = k.getStateFromMeta(b.has("meta") ? b.get("meta").getAsInt() & 15 : 0);
                    JsonArray f = b.getAsJsonArray("from"), t = b.has("to") ? b.getAsJsonArray("to") : f;
                    int[] lo = new int[3], hi = new int[3];
                    for (int i = 0; i < 3; i++) { int p = f.get(i).getAsInt(), q = t.get(i).getAsInt(); lo[i] = Math.max(-200, Math.min(p, q)); hi[i] = Math.min(200, Math.max(p, q)); }
                    boolean hollow = b.has("hollow") && b.get("hollow").getAsBoolean();
                    for (int y = lo[1]; y <= hi[1]; y++) { for (int z = lo[2]; z <= hi[2]; z++) { for (int q = lo[0]; q <= hi[0]; q++) {
                        if (hollow && y > lo[1] && y < hi[1] && z > lo[2] && z < hi[2] && q > lo[0] && q < hi[0]) { continue; }
                        if (++n > MOST) { throw new IOException("too large"); }
                        BlockPos p = at.add(q, y, z);
                        if (k == Blocks.AIR) { cells.remove(p); } else { cells.put(p, s); }
                    } } }
                }
                for (Map.Entry<BlockPos, IBlockState> q : cells.entrySet()) { c.put(q.getKey(), q.getValue()); }
            }
        } catch (RuntimeException bad) { throw new IOException("json: " + bad); }
        Plan p = c.plan(o.has("name") ? o.get("name").getAsString() : plain, w);
        if (p.at.length == 0) { throw new IOException("empty"); }
        Terrain.settle(w, p);
        return p;
    }
}
