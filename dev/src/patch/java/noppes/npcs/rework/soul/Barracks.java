package noppes.npcs.rework.soul;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import noppes.npcs.CustomNpcs;
import noppes.npcs.LogWriter;
import noppes.npcs.NoppesUtilServer;
import noppes.npcs.controllers.ServerCloneController;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.slave.Foreman;
import noppes.npcs.rework.smart.Puppet;

/** Soldiers a general may call: the clones the owner of the server has made. They come in ranks, or stand guard on what the slaves have built. */
final class Barracks {
    private Barracks() { }
    static final String RAISED = Puppet.RAISED;

    static final class Kind { String name, about; int tab; NBTTagCompound nbt; boolean shoots; double might; }
    private static List<Kind> kinds;
    private static long at, stamp;

    /** Every clone that is an NPC who can fight. */
    static List<Kind> kinds(World w) {
        long now = System.currentTimeMillis(), s = 0;
        if (kinds == null) { ship(); }
        if (kinds != null && now - at < 5000) { return kinds; }
        java.io.File[] l = ServerCloneController.Instance.getDir().listFiles();
        if (l != null) { for (java.io.File f : l) { s = s * 31 + f.lastModified() + f.getPath().hashCode(); } }
        at = now;
        if (kinds != null && s == stamp) { return kinds; }
        stamp = s;
        long t0 = System.nanoTime();
        List<Kind> out = new ArrayList<Kind>();
        for (int tab = 1; tab <= 30; tab++) {
            List<String> names = ServerCloneController.Instance.getClones(tab);
            Collections.sort(names);
            for (String n : names) {
                NBTTagCompound c = ServerCloneController.Instance.getCloneData(null, n, tab);
                if (c == null || !c.getString("id").startsWith("customnpcs")) { continue; }
                try {
                    Entity e = EntityList.createEntityFromNBT(c.copy(), w);
                    if (!(e instanceof EntityNPCInterface)) { continue; }
                    EntityNPCInterface q = (EntityNPCInterface) e;
                    // Merchants, bankers and the like stay where they are.
                    if (Puppet.smart(q) || q.advanced.role != 0 && q.advanced.role != 2 && q.advanced.role != 3) { continue; }
                    Kind k = new Kind();
                    k.name = n; k.tab = tab; k.nbt = c;
                    k.shoots = q.inventory.getProjectile() != null && !noppes.npcs.NoppesUtilServer.IsItemStackNull(q.inventory.getProjectile().getMCItemStack());
                    int hit = q.stats.melee.getStrength(), shot = k.shoots ? q.stats.ranged.getStrength() : 0;
                    k.might = q.stats.getMaxHealth() * (double) Math.max(1, Math.max(hit, shot));
                    k.about = "health " + q.stats.getMaxHealth() + ", " + (k.shoots ? "shoots " + shot + ", " : "") + "strikes " + hit + (q.display.getSize() > 7 ? ", size " + q.display.getSize() : "") + (q.getName().equalsIgnoreCase(n) ? "" : ", called " + Board.clean(q.getName(), 30));
                    out.add(k);
                } catch (RuntimeException odd) { LogWriter.info("RWSOUL clone " + tab + "/" + n + " is no soldier: " + odd); }
            }
        }
        LogWriter.info("RWSOUL " + out.size() + " kinds of soldiers read in " + (System.nanoTime() - t0) / 1000000 + " ms");
        kinds = out;
        return out;
    }
    /** The men who come with the mod, each laid once among the owner's own; what he has changed or thrown away stays so. */
    private static final String[] SHIPPED = {"Crni vitez", "Crni scitonosec", "Crni helebardir", "Crni samostrelec", "Crni praporscak"};
    static final int PAGE = 13;
    private static void ship() {
        java.io.File dir = new java.io.File(ServerCloneController.Instance.getDir(), "" + PAGE), mark = new java.io.File(dir, "crna-armada.txt");
        if (mark.exists()) { return; }
        dir.mkdirs();
        try {
            for (String n : SHIPPED) {
                java.io.File f = new java.io.File(dir, n + ".json");
                if (f.exists()) { continue; }
                try (java.io.InputStream in = Barracks.class.getResourceAsStream("/assets/rwsoul/clones/" + n + ".json")) { if (in != null) { java.nio.file.Files.copy(in, f.toPath()); } }
            }
            java.nio.file.Files.write(mark.toPath(), "The Black Army was laid here once. Delete this file to have missing men laid again.\r\n".getBytes("UTF-8"));
        } catch (java.io.IOException bad) { LogWriter.error("RWSOUL clones", bad); }
    }
    static String list(World w, String part) {
        List<Kind> l = kinds(w);
        if (l.isEmpty()) { return "this world has no soldiers to call: no NPC clones are saved on the server (cloner, server side)"; }
        String p = Board.plain(part);
        StringBuilder b = new StringBuilder();
        int n = 0;
        for (Kind k : l) { if (!p.isEmpty() && !Board.plain(k.name).contains(p)) { continue; } if (n++ < 160) { b.append(k.name).append(" (group ").append(k.tab).append("): ").append(k.about).append('\n'); } }
        return n == 0 ? "no soldiers are called so; ask without a name for all" : b.append("Groups are the pages the owner keeps them on; men of one group usually belong together.").toString();
    }
    static Kind exact(World w, String n) { for (Kind k : kinds(w)) { if (k.name.equalsIgnoreCase(n)) { return k; } } return null; }
    private static Kind find(World w, String n, int group) {
        String q = Board.plain(n);
        Kind best = null;
        for (Kind k : kinds(w)) {
            if (group > 0 && k.tab != group) { continue; }
            String x = Board.plain(k.name);
            if (x.equals(q)) { return k; }
            if (x.contains(q) && (best == null || k.name.length() < best.name.length())) { best = k; }
        }
        return best;
    }

    /** "Wallcity Knight 20, Archer@5 10": what and how many. */
    static Map<Kind, Integer> order(World w, String s) {
        Map<Kind, Integer> m = new LinkedHashMap<Kind, Integer>();
        for (String p : s.split("[,;\\n]+")) {
            p = p.trim();
            if (p.isEmpty()) { continue; }
            java.util.regex.Matcher a = java.util.regex.Pattern.compile("^(?:(\\d+)\\s*x?\\s+)?(.*?)(?:@(\\d+))?(?:\\s*[x:]?\\s*(\\d+))?$").matcher(p);
            if (!a.matches()) { throw new Mcp.Refused("write soldiers like 'Knight 20, Archer 10'"); }
            int n = a.group(4) != null ? Integer.parseInt(a.group(4)) : a.group(1) != null ? Integer.parseInt(a.group(1)) : 1;
            Kind k = find(w, a.group(2), a.group(3) == null ? 0 : Integer.parseInt(a.group(3)));
            if (k == null) { throw new Mcp.Refused("no soldiers are called '" + a.group(2) + "'; see the tool soldiers"); }
            m.put(k, Math.max(1, Math.min(500, n)) + (m.containsKey(k) ? m.get(k) : 0));
        }
        if (m.isEmpty()) { throw new Mcp.Refused("which soldiers and how many?"); }
        return m;
    }

    static List<EntityNPCInterface> raised(WorldServer w, UUID by) {
        List<EntityNPCInterface> l = new ArrayList<EntityNPCInterface>();
        for (Entity e : w.loadedEntityList) { if (e instanceof EntityNPCInterface && e.isEntityAlive() && by.toString().equals(e.getEntityData().getString(RAISED))) { l.add((EntityNPCInterface) e); } }
        return l;
    }

    /** One soldier at his place; the men of one general do not fight each other. */
    static EntityNPCInterface one(WorldServer w, Kind k, double x, double y, double z, float yaw, EntityNPCInterface general, int faction) {
        NBTTagCompound c = k.nbt.copy();
        ServerCloneController.Instance.cleanTags(c);
        Entity e = NoppesUtilServer.spawnClone(c, x, y, z, w);
        if (!(e instanceof EntityNPCInterface)) { if (e != null) { e.setDead(); } return null; }
        EntityNPCInterface n = (EntityNPCInterface) e;
        if (general != null) { n.getEntityData().setString(RAISED, general.getUniqueID().toString()); }
        if (n.faction.id != faction) { n.setFaction(faction); }
        n.setPositionAndRotation(x, y, z, yaw, 0);
        n.rotationYawHead = n.renderYawOffset = yaw;
        n.ais.orientation = (int) yaw;
        n.ais.setStartPos(new BlockPos(x, y, z));
        n.updateClient = true;
        return n;
    }
    /** Their own colours when these get on with the general and his lord; else his. */
    static int faction(Kind k, World w, EntityNPCInterface general, net.minecraft.entity.player.EntityPlayer lord) {
        try {
            Entity e = EntityList.createEntityFromNBT(k.nbt.copy(), w);
            if (e instanceof EntityNPCInterface) {
                EntityNPCInterface q = (EntityNPCInterface) e;
                if (!q.faction.isAggressiveToNpc(general) && !general.faction.isAggressiveToNpc(q) && (lord == null || !q.faction.isAggressiveToPlayer(lord))) { return q.faction.id; }
            }
        } catch (RuntimeException odd) { /* his then */ }
        return general.faction.id;
    }

    /** Ranks on dry ground before the general: strikers in front, archers behind. */
    static List<EntityNPCInterface> ranks(WorldServer w, Map<Kind, Integer> order, EntityNPCInterface general, float yaw, int faction) {
        List<Kind> l = new ArrayList<Kind>();
        for (Map.Entry<Kind, Integer> e : order.entrySet()) { for (int i = 0; i < e.getValue(); i++) { l.add(e.getKey()); } }
        Collections.sort(l, new Comparator<Kind>() { @Override public int compare(Kind a, Kind b) { return a.shoots == b.shoots ? 0 : a.shoots ? 1 : -1; } });
        int wide = Math.max(5, Math.min(20, (int) Math.ceil(Math.sqrt(l.size() * 2.5))));
        double a = Math.toRadians(yaw), fx = -Math.sin(a), fz = Math.cos(a), rx = -fz, rz = fx;
        List<EntityNPCInterface> out = new ArrayList<EntityNPCInterface>();
        int at = 0, base = (int) general.posY;
        for (int row = 0; row < 60 && at < l.size(); row++) {
            for (int i = 0; i < wide && at < l.size(); i++) {
                double side = (i - (wide - 1) / 2.0) * 1.8, far = 5 + row * 1.9, x = general.posX + fx * far + rx * side, z = general.posZ + fz * far + rz * side;
                BlockPos p = Foreman.stand(w, new BlockPos(x, base, z), 1);
                if (p == null || Math.abs(p.getY() - base) > 8 + row || w.getBlockState(p).getMaterial().isLiquid()) { continue; }
                // They look at him who called them.
                EntityNPCInterface n = one(w, l.get(at), p.getX() + 0.5, p.getY(), p.getZ() + 0.5, yaw + 180, general, faction);
                at++;
                if (n != null) { out.add(n); }
            }
        }
        return out;
    }

    // ---- guards on walls and towers

    static final class Post { BlockPos at; float yaw; String where; int score; }

    /**
     * High floors within these bounds that a guard would choose: with a parapet, open over it, and the ground far below. One for every tower, the best first; outer ones before those inside.
     * They are read from the world, so whatever a player has built himself counts too.
     */
    static List<Post> posts(World w, int x0, int z0, int x1, int z1) {
        double cx = (x0 + x1) / 2.0, cz = (z0 + z1) / 2.0;
        Map<Integer, Set<Long>> levels = new TreeMap<Integer, Set<Long>>();
        for (int x = x0; x <= x1; x++) { for (int z = z0; z <= z1; z++) {
            int top = w.getHeight(new BlockPos(x, 0, z)).getY();
            boolean free = true, free2 = true;
            for (int y = top; y > Math.max(3, top - 14); y--) {
                BlockPos q = new BlockPos(x, y, z);
                IBlockState t = w.getBlockState(q);
                boolean open = t.getCollisionBoundingBox(w, q) == null && !t.getMaterial().isLiquid();
                if (!open && free && free2 && t.isSideSolid(w, q, EnumFacing.UP)) { Set<Long> l = levels.get(y); if (l == null) { levels.put(y, l = new HashSet<Long>()); } l.add(q.toLong()); }
                free2 = free; free = open;
            }
        } }
        List<Post> all = new ArrayList<Post>();
        for (Map.Entry<Integer, Set<Long>> e : levels.entrySet()) {
            Set<Long> left = new HashSet<Long>(e.getValue());
            while (!left.isEmpty()) {
                List<BlockPos> f = new ArrayList<BlockPos>();
                ArrayDeque<BlockPos> todo = new ArrayDeque<BlockPos>();
                BlockPos first = BlockPos.fromLong(left.iterator().next());
                left.remove(first.toLong());
                todo.add(first);
                while (!todo.isEmpty()) { BlockPos q = todo.poll(); f.add(q); for (EnumFacing d : EnumFacing.HORIZONTALS) { BlockPos o = q.offset(d); if (left.remove(o.toLong())) { todo.add(o); } } }
                if (f.size() < 4 || f.size() > 400) { continue; }
                int edge = 0, wall = 0, view = 0, deep = 0, fall = 0, ax = 1 << 30, az = 1 << 30, bx = -ax, bz = -az;
                BlockPos best = null;
                double far = -1e9;
                for (BlockPos q : f) {
                    ax = Math.min(ax, q.getX()); bx = Math.max(bx, q.getX()); az = Math.min(az, q.getZ()); bz = Math.max(bz, q.getZ());
                    boolean rim = false;
                    for (EnumFacing d : EnumFacing.HORIZONTALS) {
                        BlockPos o = q.offset(d);
                        if (e.getValue().contains(o.toLong())) { continue; }
                        edge++;
                        boolean low = w.getBlockState(o.up()).getCollisionBoundingBox(w, o.up()) != null, sees = w.getBlockState(o.up(2)).getCollisionBoundingBox(w, o.up(2)) == null;
                        if (low) { wall++; }
                        if (sees) { view++; }
                        int drop = 0;
                        for (BlockPos g = q.offset(d, 3); drop < 30 && g.getY() - drop > 1 && w.getBlockState(g.down(drop)).getCollisionBoundingBox(w, g.down(drop)) == null; ) { drop++; }
                        if (drop >= 4) { deep++; fall += drop; }
                        rim |= low && sees && drop >= 4;
                    }
                    double out = Math.hypot(q.getX() + 0.5 - cx, q.getZ() + 0.5 - cz) + (rim ? 40 : 0);
                    if (out > far) { far = out; best = q; }
                }
                // A step of a roof has no parapet, a room no view, a terrace of the land no fall.
                if (wall * 2 < edge || view * 5 < edge * 2 || deep * 5 < edge * 2 || far < 40) { continue; }
                Post o = new Post();
                o.at = best.up();
                o.yaw = (float) Math.toDegrees(Math.atan2(-(best.getX() + 0.5 - cx), best.getZ() + 0.5 - cz));
                boolean tower = bx - ax < 12 && bz - az < 12 && Math.min(bx - ax, bz - az) >= 2 && deep * 2 > edge;
                o.where = tower ? "a tower" : "a wall";
                o.score = fall / Math.max(1, deep) + (tower ? 40 : 0) + (int) (24 * Math.min(1, Math.hypot(best.getX() - cx, best.getZ() - cz) / Math.max(8, (x1 - x0) / 2.0)));
                all.add(o);
            }
        }
        Collections.sort(all, new Comparator<Post>() { @Override public int compare(Post a, Post b) { return b.score - a.score; } });
        List<Post> out = new ArrayList<Post>();
        for (Post o : all) { boolean near = false; for (Post q : out) { near |= Math.hypot(q.at.getX() - o.at.getX(), q.at.getZ() - o.at.getZ()) < 7; } if (!near) { out.add(o); } }
        return out;
    }
    /** He stands there and looks out; an archer shoots from where he stands. */
    static void guard(EntityNPCInterface n, Post o) {
        n.ais.setStartPos(o.at);
        n.ais.orientation = (int) o.yaw;
        n.ais.returnToStart = true;
        n.ais.movementType = 0;
        n.ais.setTacticalType(6);
        n.updateAI = true;
    }
}
