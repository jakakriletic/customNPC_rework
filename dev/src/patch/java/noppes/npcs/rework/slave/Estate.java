package noppes.npcs.rework.slave;

import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** M47: what the slaves of a village have besides mine, wood and building sites: herds in their pens, tilled fields, beds, and the ways of their people. */
final class Estate {
    static final class Pen {
        String beast = "";
        int x0, y0, z0, x1, y1, z1, keep;
        AxisAlignedBB box() { return new AxisAlignedBB(x0, y0, z0, x1 + 1, y1 + 1, z1 + 1); }
        boolean in(Entity e) { return e.posX >= x0 && e.posX < x1 + 1 && e.posZ >= z0 && e.posZ < z1 + 1 && e.posY > y0 - 1.5 && e.posY < y1 + 1; }
        BlockPos middle(World w) {
            for (int i = 0; i < 24; i++) {
                BlockPos p = new BlockPos(x0 + w.rand.nextInt(x1 - x0 + 1), y0, z0 + w.rand.nextInt(z1 - z0 + 1));
                if (Floor.stands(w, p) && Floor.kind(w, p) == Floor.OPEN) { return p; }
            }
            return new BlockPos((x0 + x1) / 2, y0, (z0 + z1) / 2);
        }
        boolean loaded(World w) { return w.isAreaLoaded(new BlockPos(x0 - 16, y0, z0 - 16), new BlockPos(x1 + 16, y0, z1 + 16)); }
        boolean kind(Entity e) { ResourceLocation k = EntityList.getKey(e); return k != null && k.toString().equals(beast); }
        /** So small that nobody goes in: with an open gate the hens would be out. */
        boolean small() { return (x1 - x0 + 1) * (z1 - z0 + 1) <= 12; }
        double away(Entity e) { double x = Math.max(0, Math.max(x0 - e.posX, e.posX - x1 - 1)), z = Math.max(0, Math.max(z0 - e.posZ, e.posZ - z1 - 1)); return Math.sqrt(x * x + z * z); }
        /** Those of its kind in it, and its strays near by. */
        List<EntityAnimal> herd(World w, boolean strays) {
            final Pen me = this;
            return w.getEntitiesWithinAABB(EntityAnimal.class, strays ? box().grow(40, 12, 40) : box(), e -> e.isEntityAlive() && me.kind(e) && (strays ? !me.in(e) && e.getEntityData().getBoolean(TAG) : me.in(e)));
        }
    }
    static final class Field {
        int x0, z0, x1, z1, y;
        String crop = "wheat";
        final List<BlockPos> water = new ArrayList<BlockPos>();
        BlockPos middle() { return new BlockPos((x0 + x1) / 2, y, (z0 + z1) / 2); }
        boolean loaded(World w) { return w.isAreaLoaded(new BlockPos(x0 - 2, y, z0 - 2), new BlockPos(x1 + 2, y, z1 + 2)); }
        boolean wet(int x, int z) { for (BlockPos p : water) { if (p.getX() == x && p.getZ() == z) { return true; } } return false; }
    }
    /** A beast that belongs to the village, so that a stray is told from a wild one. */
    static final String TAG = "RwHerd";

    final List<Pen> pens = new ArrayList<Pen>();
    final List<Field> fields = new ArrayList<Field>();
    final List<BlockPos> beds = new ArrayList<BlockPos>();
    final List<String> men = new ArrayList<String>(), women = new ArrayList<String>(), manSkins = new ArrayList<String>(), womanSkins = new ArrayList<String>();
    String title = "", phrases = "";
    boolean english;
    int[] land, wood;
    /** M50: the choices of a settlement: whether its people go hungry when the stores are empty, whether they bake and smelt themselves, and where. */
    boolean hunger, bakes, lorded;
    BlockPos hearth;
    /** M50: the one they have to fear, as long as he is near; the steward keeps it. */
    net.minecraft.entity.EntityLivingBase boss;
    /** M50: what has been finished since the last look, kind and place. */
    final java.util.ArrayDeque<Object[]> news = new java.util.ArrayDeque<Object[]>();
    int baked, smelted;
    int faction = -1;
    /** What they did since the last question, for the talk of those who lead them. */
    int born, slain, reaped, sown;

    boolean holds(BlockPos p) { return land != null && p.getX() >= land[0] && p.getZ() >= land[1] && p.getX() <= land[2] && p.getZ() <= land[3]; }

    boolean wood(int x, int z) { return wood != null && x >= wood[0] && z >= wood[1] && x <= wood[2] && z <= wood[3]; }

    /** A gate somebody left open is shut again, so that the herd stays where it is. */
    void gates(World w) {
        for (Pen p : pens) {
            if (!p.loaded(w)) { continue; }
            // What slipped out beside somebody's legs is in again by itself, as long as nobody looks on.
            { for (EntityAnimal a : p.herd(w, true)) { if (p.away(a) < (p.small() ? 7 : 5) && !a.getLeashed() && w.getClosestPlayerToEntity(a, 14) == null) { BlockPos q = p.middle(w); a.setPositionAndUpdate(q.getX() + 0.5, q.getY() + 0.1, q.getZ() + 0.5); } } }
            for (int x = p.x0 - 2; x <= p.x1 + 2; x++) { for (int z = p.z0 - 2; z <= p.z1 + 2; z++) {
                if (x >= p.x0 && x <= p.x1 && z >= p.z0 && z <= p.z1) { continue; }
                BlockPos q = new BlockPos(x, p.y0, z);
                net.minecraft.block.state.IBlockState s = w.getBlockState(q);
                if (!(s.getBlock() instanceof net.minecraft.block.BlockFenceGate) || !s.getValue(net.minecraft.block.BlockFenceGate.OPEN)) { continue; }
                if (!w.getEntitiesWithinAABB(net.minecraft.entity.EntityLivingBase.class, new AxisAlignedBB(q).grow(0.9), e -> !(e instanceof EntityAnimal)).isEmpty() || !w.getEntitiesWithinAABB(EntityAnimal.class, new AxisAlignedBB(q)).isEmpty()) { continue; }
                w.setBlockState(q, s.withProperty(net.minecraft.block.BlockFenceGate.OPEN, false), 10);
                w.playEvent(null, 1014, q, 0);
            } }
        }
    }

    static Item seed(String crop) { return crop.equals("carrot") ? Items.CARROT : crop.equals("potato") ? Items.POTATO : crop.equals("beetroot") ? Items.BEETROOT_SEEDS : Items.WHEAT_SEEDS; }
    static net.minecraft.block.BlockCrops plant(String crop) { return (net.minecraft.block.BlockCrops) (crop.equals("carrot") ? Blocks.CARROTS : crop.equals("potato") ? Blocks.POTATOES : crop.equals("beetroot") ? Blocks.BEETROOTS : Blocks.WHEAT); }

    static Estate read(JsonObject o) {
        Estate e = new Estate();
        for (JsonElement x : list(o, "pens")) {
            JsonObject q = x.getAsJsonObject();
            JsonArray b = q.getAsJsonArray("box");
            Pen p = new Pen();
            p.beast = q.get("beast").getAsString(); p.keep = q.get("keep").getAsInt();
            p.x0 = b.get(0).getAsInt(); p.y0 = b.get(1).getAsInt(); p.z0 = b.get(2).getAsInt(); p.x1 = b.get(3).getAsInt(); p.y1 = b.get(4).getAsInt(); p.z1 = b.get(5).getAsInt();
            e.pens.add(p);
        }
        for (JsonElement x : list(o, "fields")) {
            JsonObject q = x.getAsJsonObject();
            JsonArray b = q.getAsJsonArray("box");
            Field f = new Field();
            f.x0 = b.get(0).getAsInt(); f.y = b.get(1).getAsInt(); f.z0 = b.get(2).getAsInt(); f.x1 = b.get(3).getAsInt(); f.z1 = b.get(4).getAsInt();
            f.crop = q.get("crop").getAsString();
            for (JsonElement w : list(q, "water")) { f.water.add(pos(w, f.y - 1)); }
            e.fields.add(f);
        }
        for (JsonElement x : list(o, "beds")) { JsonArray b = x.getAsJsonArray(); e.beds.add(new BlockPos(b.get(0).getAsInt(), b.get(1).getAsInt(), b.get(2).getAsInt())); }
        if (o.has("thralls")) {
            JsonObject t = o.getAsJsonObject("thralls");
            texts(t, "men", e.men); texts(t, "women", e.women); texts(t, "skins", e.manSkins); texts(t, "womanSkins", e.womanSkins);
            e.title = t.has("title") ? t.get("title").getAsString() : "";
            e.phrases = t.has("phrases") ? t.get("phrases").getAsString() : "";
        }
        e.hunger = o.has("hunger") && o.get("hunger").getAsBoolean();
        e.bakes = o.has("bakes") && o.get("bakes").getAsBoolean();
        e.lorded = o.has("lord") && !o.get("lord").getAsString().isEmpty();
        if (o.has("hearth")) { JsonArray b = o.getAsJsonArray("hearth"); e.hearth = new BlockPos(b.get(0).getAsInt(), b.get(1).getAsInt(), b.get(2).getAsInt()); }
        e.english = o.has("language") && o.get("language").getAsString().equals("en");
        if (o.has("wood")) { JsonArray b = o.getAsJsonArray("wood"); e.wood = new int[] {b.get(0).getAsInt(), b.get(1).getAsInt(), b.get(2).getAsInt(), b.get(3).getAsInt()}; }
        if (o.has("land")) { JsonArray b = o.getAsJsonArray("land"); e.land = new int[] {b.get(0).getAsInt(), b.get(1).getAsInt(), b.get(2).getAsInt(), b.get(3).getAsInt()}; }
        return e;
    }
    private static BlockPos pos(JsonElement w, int y) { JsonArray a = w.getAsJsonArray(); return new BlockPos(a.get(0).getAsInt(), y, a.get(1).getAsInt()); }
    private static JsonArray list(JsonObject o, String k) { return o.has(k) ? o.getAsJsonArray(k) : new JsonArray(); }
    private static void texts(JsonObject o, String k, List<String> to) { for (JsonElement e : list(o, k)) { to.add(e.getAsString()); } }
}
