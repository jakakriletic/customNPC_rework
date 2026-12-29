package noppes.npcs.rework.slave;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import noppes.npcs.CustomNpcs;
import noppes.npcs.entity.EntityNPCInterface;

/** What a master can ask for, from the whistle's menu or by command. */
final class Orders {
    private Orders() { }

    static Plan plan(Crew c, int id) { for (Plan p : c.plans) { if (p.id == id) { return p; } } return null; }

    static int order(Crew c, String who, RoleSlave.Order o) {
        int n = 0;
        for (Worker m : new ArrayList<Worker>(c.workers)) { if (who.isEmpty() || who.equals(m.npc.getUniqueID().toString()) || who.equalsIgnoreCase(m.npc.getName())) { m.role.order = o; if (m.life() != null) { m.life().heard(m.npc.world.getPlayerEntityByUUID(c.owner)); } n++; } }
        Net.changed(c);
        return n;
    }

    /** M28: as people or as machines; for all of them it also holds for the new ones. */
    static int human(Crew c, String who, boolean on) {
        int n = 0;
        if (who.isEmpty()) { c.human = on; c.dirty = true; }
        for (Worker m : new ArrayList<Worker>(c.workers)) { if (who.isEmpty() || who.equals(m.npc.getUniqueID().toString()) || who.equalsIgnoreCase(m.npc.getName())) { m.role.human = on; n++; } }
        // Those who have only just come and have not yet begun.
        World w = c.world();
        if (w != null) { for (net.minecraft.entity.Entity e : w.loadedEntityList) { if (!(e instanceof EntityNPCInterface) || !RoleSlave.on((EntityNPCInterface) e)) { continue; } RoleSlave r = (RoleSlave) ((EntityNPCInterface) e).roleInterface; if (r.worker == null && c.owner.equals(r.owner) && (who.isEmpty() || who.equals(e.getUniqueID().toString()) || who.equalsIgnoreCase(e.getName()))) { r.human = on; n++; } } }
        Net.changed(c);
        return n;
    }

    /** Slaves nobody owns, near a place, become his. */
    static int recruit(Crew c, World w, BlockPos p) {
        int n = 0;
        for (EntityNPCInterface e : w.getEntitiesWithinAABB(EntityNPCInterface.class, new net.minecraft.util.math.AxisAlignedBB(p).grow(64))) { if (RoleSlave.on(e) && ((RoleSlave) e.roleInterface).owner == null) { ((RoleSlave) e.roleInterface).own(c.owner); n++; } }
        return n;
    }

    /** Gives a plan to the slaves, or takes it back. */
    static void state(Crew c, Plan p, Plan.State s) {
        if (s == Plan.State.BUILD && p.state != Plan.State.BUILD) { for (Plan.Lot l : p.lots) { if (p.state == Plan.State.DONE) { l.done = false; } } }
        if (s == Plan.State.BUILD && p.state != Plan.State.BUILD && !p.service) { Net.hide(c.owner); }
        p.state = s;
        p.recount();
        p.dirty = c.dirty = true;
        Net.changed(c);
    }

    static Plan town(Crew c, World w, BlockPos at, Town.Wish q, List<String> out) {
        long t = System.nanoTime();
        net.minecraft.nbt.NBTTagCompound asked = q.write();
        Plan p = Town.make(w, at, q, out);
        if (p == null) { return null; }
        p.wish = asked;
        if (c.chests.isEmpty() && c.workers.isEmpty()) { c.dim = w.provider.getDimension(); }
        take(c, w, p);
        noppes.npcs.LogWriter.info("RWSLAVE plan " + p.id + " " + p.name + " " + q.kind + " " + q.theme + " size " + q.size + " seed " + q.seed + ": " + p.lots.size() + " lots, " + p.what.length + " cells, " + (System.nanoTime() - t) / 1000000 + " ms");
        return p;
    }

    static void take(Crew c, World w, Plan p) {
        if (c.chests.isEmpty() && c.workers.isEmpty()) { c.dim = w.provider.getDimension(); }
        Crews.add(c, p);
        p.dim = w.provider.getDimension();
    }

    /** The same wish laid out anew, or elsewhere; a single building just moves. */
    static Plan again(Crew c, World w, Plan old, BlockPos at, boolean other, List<String> out) {
        if (old.wish == null) {
            old.move(at.getX() - (old.x0 + old.x1 >> 1), at.getY() - old.lots.get(0).feet, at.getZ() - (old.z0 + old.z1 >> 1), 0);
            Terrain.settle(w, old);
            Net.changed(c);
            return old;
        }
        Town.Wish q = Town.Wish.read(old.wish);
        if (other) { q.seed = System.nanoTime() & 0xFFFFFF; }
        Plan p = town(c, w, at, q, out);
        if (p != null) { Crews.remove(c, old); }
        return p;
    }

    static Town.Wish wish(NBTTagCompound c) {
        Town.Wish q = Words.parse(c.getString("Text"));
        if (c.hasKey("Kind")) { try { q.kind = Town.Kind.valueOf(c.getString("Kind")); } catch (IllegalArgumentException bad) { /* the usual one */ } }
        if (c.hasKey("Theme")) { try { q.theme = Style.Theme.valueOf(c.getString("Theme")); } catch (IllegalArgumentException bad) { q.theme = null; } }
        if (c.hasKey("Size")) { q.size = Math.max(1, Math.min(3, c.getInteger("Size"))); }
        if (c.hasKey("Seed")) { q.seed = c.getLong("Seed"); }
        return q;
    }

    /** An order of the menu. */
    static void from(EntityPlayerMP p, NBTTagCompound n) {
        if (CustomNpcs.RwSlaves != 1) { return; }
        Crew c = Crews.of(p.getUniqueID());
        c.name = p.getName();
        World w = p.world;
        Plan q = plan(c, n.getInteger("Plan"));
        boolean may = Net.may(p);
        switch (n.getString("Do")) {
            case "order":
                try { order(c, n.getString("Who"), RoleSlave.Order.valueOf(n.getString("Order"))); } catch (IllegalArgumentException bad) { return; }
                break;
            case "human": human(c, n.getString("Who"), n.getBoolean("On")); break;
            case "spawn": if (may) { Slaves.spawn(c, w, p.getPosition(), Math.max(1, Math.min(20, n.getInteger("N")))); } break;
            case "dismiss":
                if (may) { for (Worker m : new ArrayList<Worker>(c.workers)) { if (n.getString("Who").equals(m.npc.getUniqueID().toString())) { m.npc.delete(); } } }
                break;
            case "recruit": Slaves.tell(p, "+" + recruit(c, w, p.getPosition())); break;
            case "chests": if (may) { p.inventory.addItemStackToInventory(new ItemStack(Slaves.chest, 4)); } break;
            case "free": if (may) { c.free = n.getBoolean("On"); c.dirty = true; } break;
            case "town": {
                if (!may && c.workers.isEmpty()) { return; }
                List<String> out = new ArrayList<String>();
                Town.Wish k = wish(n);
                Plan old = n.getInteger("Instead") > 0 ? plan(c, n.getInteger("Instead")) : null;
                BlockPos at = p.getPosition();
                if (old != null && old.state == Plan.State.DRAFT) { if (n.hasKey("At")) { at = BlockPos.fromLong(n.getLong("At")); } Crews.remove(c, old); }
                if (!n.getString("Text").isEmpty() && Words.dream(c, p, n.getString("Text"), at, k)) { Slaves.tell(p, Slaves.t("Claude razmišlja o tvojem mestu ...", "Claude is thinking about your town ...")); break; }
                Plan made = town(c, w, at, k, out);
                for (String s : out) { Slaves.tell(p, s); }
                if (made != null) { Slaves.tell(p, tell(made)); }
                break;
            }
            case "build": if (q != null) { state(c, q, Plan.State.BUILD); Slaves.tell(p, hint(c, q)); } break;
            case "pause": if (q != null) { state(c, q, q.state == Plan.State.PAUSED ? Plan.State.BUILD : Plan.State.PAUSED); } break;
            case "remove": if (q != null && !q.service) { Crews.remove(c, q); } break;
            case "move": if (q != null && q.state == Plan.State.DRAFT) { q.move(clamp(n.getInteger("X")), clamp(n.getInteger("Y")), clamp(n.getInteger("Z")), n.getInteger("Turn")); Terrain.settle(w, q); c.dirty = true; } break;
            case "again": case "here": if (q != null && q.state == Plan.State.DRAFT) {
                List<String> out = new ArrayList<String>();
                boolean other = n.getString("Do").equals("again");
                again(c, w, q, other ? new BlockPos((q.x0 + q.x1) / 2, p.getPosition().getY(), (q.z0 + q.z1) / 2) : p.getPosition(), other, out);
                for (String s : out) { Slaves.tell(p, s); }
            } break;
            case "keep": if (q != null) { try { Slaves.tell(p, Slaves.t("Shranjeno: ", "Kept: ") + Files.keep(q)); } catch (java.io.IOException bad) { Slaves.tell(p, bad.getMessage()); } } break;
            case "load": if (may || !c.workers.isEmpty()) {
                List<String> out = new ArrayList<String>();
                try { Plan k = Files.load(w, n.getString("File"), p.getPosition(), out); if (k != null) { take(c, w, k); Slaves.tell(p, tell(k)); } } catch (java.io.IOException bad) { Slaves.tell(p, bad.getMessage()); }
                for (String s : out) { Slaves.tell(p, s); }
            } break;
            case "menu": break;
            default: return;
        }
        Net.changed(c);
        Net.send(p, Net.state(c, p, n.getString("Do").equals("keep")));
    }
    private static int clamp(int i) { return Math.max(-64, Math.min(64, i)); }

    static String tell(Plan p) { return p.name + ": " + p.lots.size() + Slaves.t(" delov, ", " parts, ") + p.what.length + Slaves.t(" kock. Predogled vidiš s piščalko v roki.", " blocks. The whistle in your hand shows the preview."); }
    static String hint(Crew c, Plan p) {
        if (c.members.isEmpty()) { return Slaves.t("Nimaš še sužnjev.", "You have no slaves yet."); }
        if (c.chests.isEmpty() && !c.free) { return Slaves.t("Postavi še skrinjo za sužnje.", "Now put down a slave chest."); }
        return Slaves.t("Sužnji gradijo: ", "The slaves build: ") + p.name;
    }

    static String low(String s) { return s.toLowerCase(Locale.ROOT); }
    static UUID id(String s) { try { return UUID.fromString(s); } catch (IllegalArgumentException no) { return null; } }
}
