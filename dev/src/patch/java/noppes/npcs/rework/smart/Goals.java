package noppes.npcs.rework.smart;

import java.util.LinkedHashMap;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import noppes.npcs.entity.EntityNPCInterface;

/** The big plans, one per kind of order. Each looks at what is and picks the next step, so a death or a detour only means another step. */
final class Goals {
    private Goals() { }

    static Act of(Mind m, Task t) {
        switch (t.kind) {
            case BEAT: return new Beat();
            case KILL: return new Assassin(t.arg);
            case RAID: return m.team.general != null ? new Campaign(t) : new Raid(t);
            case SETTLE: return new Settle();
            case GATHER: return new Gather(t);
            case FOLLOW: return new Acts.Follow(t.arg.isEmpty() ? giver(m) : t.arg);
            case GUARD: { int[] p = t.place(); return new Acts.Guard(p == null ? m.feet() : Places.given(m.npc.world, p)); }
            case GO: { int[] p = t.place(); return p == null ? new Acts.Wait(200, "čakam") : new Arrive(new BlockPos(p[0], p[1] < 0 ? 64 : p[1], p[2]), p[1] < 0); }
            case FIGHT: return !m.role().soul.isEmpty() ? new Charge(t.arg) : new Duel(t.arg);
            case RECRUIT: return new Company.Gather(t.n);
            case SERVE: return !m.role().soul.isEmpty() ? new Serve(m.puppet()) : m.team.leader() != null && m.team.leader() != m ? new Acts.Guard(m.team.leader().feet()) : new Acts.Guard(m.feet());
            case STOP: return new Acts.Wait(200, "stojim");
            default: return new Free();
        }
    }

    static String giver(Mind m) {
        EntityPlayer p = m.team.giver == null ? null : m.npc.world.getMinecraftServer().getPlayerList().getPlayerByUUID(m.team.giver);
        return p == null ? "" : p.getName();
    }

    /** A player or a named NPC in his world; another dimension gives null. */
    static EntityLivingBase find(Mind m, String name) {
        for (EntityPlayer p : m.npc.world.playerEntities) { if (p.getName().equalsIgnoreCase(name)) { return p; } }
        EntityLivingBase best = null;
        double low = Double.MAX_VALUE;
        Team other = Teams.get(name);
        if (other != null && other != m.team) {
            for (Mind o : other.live) { if (o.npc.world == m.npc.world && o.npc.isEntityAlive()) { double d = o.npc.getDistanceSq(m.npc); if (d < low) { low = d; best = o.npc; } } }
            if (best != null) { return best; }
        }
        for (Entity e : m.npc.world.loadedEntityList) {
            if (e instanceof EntityNPCInterface && e != m.npc && Talk.same(e.getName(), name) && ((EntityNPCInterface) e).isEntityAlive() && !Teams.friends(m.npc, (EntityNPCInterface) e)) { double d = e.getDistanceSq(m.npc); if (d < low) { low = d; best = (EntityLivingBase) e; } }
        }
        return best;
    }

    /** No plan, no ambush: straight at him, now. A player's name, an NPC's or another team's. */
    static final class Duel extends Act {
        private final String who;
        private boolean met;
        Duel(String who) { this.who = who; }
        @Override String text() { return "spopad: " + who; }
        @Override void stop(Mind m) { super.stop(m); m.fight.leave(); m.fight.committed = false; }
        @Override R tick(Mind m) {
            EntityLivingBase e = find(m, who);
            if (e == null || !e.isEntityAlive() || e instanceof EntityPlayer && ((EntityPlayer) e).capabilities.disableDamage) {
                if (met && m == m.team.leader() && !m.team.done) { m.team.done = true; m.team.report(m.npc.getName(), who + " je premagan"); m.talk.on("won", who); }
                m.fight.committed = false;
                return R.RUN;
            }
            met = true;
            m.fight.committed = true;
            m.fight.hunt(e);
            return R.RUN;
        }
    }

    static final class Arrive extends Act {
        private final BlockPos to;
        private final boolean flat;
        private boolean there, stood;
        Arrive(BlockPos to, boolean flat) { this.to = to; this.flat = flat; }
        @Override String text() { return "na poti"; }
        @Override R tick(Mind m) {
            if (busy(m)) { return R.RUN; }
            if (there) {
                if (stood) { return begin(new Acts.Wait(600, "sem na cilju")); }
                // Everybody a place of his own round it, not all of them on one block.
                stood = true;
                int i = Math.max(0, m.team.live.indexOf(m));
                double a = i * 2.4, r = 1.6 * Math.sqrt(i);
                BlockPos own = Places.stand(m.npc.world, new BlockPos(this.to.getX() + Math.cos(a) * r, flat ? m.npc.posY : Places.ground(m.npc.world, this.to).getY(), this.to.getZ() + Math.sin(a) * r), 2);
                return own == null ? R.RUN : begin(new Acts.Go(own, 0));
            }
            if (last == R.FAIL) { last = R.DONE; return begin(new Acts.Wander(20)); }
            BlockPos to = flat ? this.to : Places.ground(m.npc.world, this.to);
            if (age > 1 && m.npc.getDistanceSq(to.getX(), flat ? m.npc.posY : to.getY(), to.getZ()) < 36) { there = true; m.team.report(m.npc.getName(), "tukaj sem"); return R.RUN; }
            return begin(new Acts.Go(flat && m.npc.world.isBlockLoaded(to) ? Places.surface(m.npc.world, to.getX(), to.getZ()) : to, 3));
        }
    }

    // ------------------------------------------------------------------ gear

    /** The next missing piece of a fighter's gear, or null when he has it all. Things that failed several times are left out for a while. */
    static final class Kit {
        private final java.util.Map<String, Integer> failed = new java.util.HashMap<String, Integer>();
        private String now = "";

        void result(Act.R r) { if (r == Act.R.FAIL && !now.isEmpty()) { Integer c = failed.get(now); failed.put(now, c == null ? 1 : c + 1); } }
        private boolean open(String what, int limit) { Integer c = failed.get(what); return c == null || c < limit; }
        private Act get(String what, int n) { now = what; return new GetItem(what, n); }

        /** First tools, food, then iron. */
        Act basics(Mind m) {
            Pack p = m.pack;
            if (p.pickTier() < 0) { return get("wooden_pickaxe", 1); }
            if (p.pickTier() < 1) { return get("stone_pickaxe", 1); }
            if (p.weaponDamage() < 5 && open("stone_sword", 3)) { return get("stone_sword", 1); }
            if (p.food() < 10 && open("food", 3)) { now = "food"; return new Acts.Food(m.team.size() > 5 ? 15 : 20); }
            return null;
        }

        Act iron(Mind m) {
            Act a = basics(m);
            if (a != null) { return a; }
            Pack p = m.pack;
            if (p.pickTier() < 2 && open("iron_pickaxe", 4)) { return get("iron_pickaxe", 1); }
            if (!m.shield() && p.shieldSlot() < 0 && open("shield", 3)) { return get("shield", 1); }
            if (p.weaponDamage() < 6 && open("iron_sword", 4)) { return get("iron_sword", 1); }
            String[] names = {"iron_chestplate", "iron_leggings", "iron_helmet", "iron_boots"};
            EntityEquipmentSlot[] slots = {EntityEquipmentSlot.CHEST, EntityEquipmentSlot.LEGS, EntityEquipmentSlot.HEAD, EntityEquipmentSlot.FEET};
            int[] points = {5, 4, 2, 2};
            for (int i = 0; i < 4; i++) { m.dress(); if (!m.wears(slots[i], points[i]) && open(names[i], 4)) { return get(names[i], 1); } }
            return null;
        }

        /** Bow and arrows. */
        Act water(Mind m) {
            if (m.pack.has(s -> s.getItem() == net.minecraft.init.Items.WATER_BUCKET) || !open("water", 2)) { return null; }
            now = "water";
            return new Beat.Water();
        }

        Act bow(Mind m, int arrows) {
            if (!m.pack.has(s -> s.getItem() instanceof ItemBow)) { return open("bow", 2) ? get("bow", 1) : null; }
            if (m.pack.arrows() < arrows && open("arrow", 2)) { return get("arrow", arrows); }
            return null;
        }

        /** The rope of an assassin; without it he goes on foot. */
        Act hook(Mind m) { return noppes.npcs.rework.hook.HookItem.item == null || Swing.has(m) || !open("grappling_hook", 1) ? null : get("grappling_hook", 1); }

        Act diamond(Mind m, boolean armour) {
            // Nobody goes to the depth of the diamonds without water against the lava.
            if (!m.pack.has(s -> s.getItem() == net.minecraft.init.Items.WATER_BUCKET) && open("water", 2)) { now = "water"; return new Beat.Water(); }
            if (m.pack.weaponDamage() < 7 && open("diamond_sword", 2)) { return get("diamond_sword", 1); }
            if (!armour) { return null; }
            String[] names = {"diamond_chestplate", "diamond_leggings", "diamond_helmet", "diamond_boots"};
            EntityEquipmentSlot[] slots = {EntityEquipmentSlot.CHEST, EntityEquipmentSlot.LEGS, EntityEquipmentSlot.HEAD, EntityEquipmentSlot.FEET};
            int[] points = {8, 6, 3, 3};
            for (int i = 0; i < 4; i++) { m.dress(); if (!m.wears(slots[i], points[i]) && open(names[i], 1)) { return get(names[i], 1); } }
            return null;
        }

        void forgive() { failed.clear(); }
    }

    // ------------------------------------------------------------------ a base

    /** A house in the open or a hideout under the ground, with chest, table and furnace. All members build together. */
    static final class Base extends Act {
        private final boolean hidden;
        private Act.R built;
        private int fails;
        Base(boolean hidden) { this.hidden = hidden; }
        @Override String text() { return hidden ? "skrivališče" : "baza"; }

        static boolean ready(Mind m) { return m.team.notes.getBoolean("BaseDone") && m.team.base != null; }

        @Override R tick(Mind m) {
            if (busy(m)) { return R.RUN; }
            if (ready(m)) { return R.DONE; }
            if (last == R.FAIL) { last = R.DONE; if (!Acts.Build.SHORT.equals(lastWhy) && ++fails > 6) { return fail(lastWhy); } }
            World w = m.npc.world;
            if (w.provider.getDimension() != 0) { return fail("not in this world"); }
            if (m.team.base == null) {
                if (m != m.team.leader()) { return begin(new Acts.Wait(60, "čakam na bazo")); }
                if (m.npc.posY < 58) { return begin(new Acts.Surface()); }
                BlockPos p = Places.plot(w, m.feet(), 9, 24, m.npc.getRNG());
                if (p == null) { return begin(new Acts.Explore("base")); }
                m.team.base = p.add(3, hidden ? -5 : 0, 3);
                m.team.baseDim = 0;
                m.team.notes.setLong("Plot", p.toLong());
                Teams.dirty();
                m.team.report(m.npc.getName(), (hidden ? "skrivališče bo na " : "baza bo na ") + p.getX() + " " + p.getY() + " " + p.getZ());
            }
            BlockPos p = m.team.notes.hasKey("Plot") ? BlockPos.fromLong(m.team.notes.getLong("Plot")) : m.team.base.add(-3, 0, -3);
            LinkedHashMap<BlockPos, Acts.Build.Cell> plan = hidden ? hideout(p) : house(p);
            int walls = 0;
            for (java.util.Map.Entry<BlockPos, Acts.Build.Cell> e : plan.entrySet()) { if (e.getValue() == Acts.Build.WALL && !e.getValue().right.test(m.at(e.getKey()))) { walls++; } }
            int share = Math.min(48, walls / m.team.size() + 4);
            if (walls > 0 && m.pack.count(Know::filler) < Math.min(share, walls)) { return begin(new GetItem("cobblestone", m.pack.count(Item.getItemFromBlock(Blocks.COBBLESTONE)) + share)); }
            for (String extra : new String[] {"chest", "crafting_table", "furnace", hidden ? "ladder" : "wooden_door"}) {
                Part b = find(plan, extra);
                if (b == null || b.done(m) || m.pack.has(Know.thing(extra)::test) || m != m.team.leader()) { continue; }
                return begin(new GetItem(extra, extra.equals("ladder") ? 6 : 1));
            }
            Acts.Build b = new Acts.Build(hidden ? "skrivališče" : "bazo", plan) {
                @Override R tick(Mind k) {
                    R r = super.tick(k);
                    if (r == R.DONE) { built = r; }
                    return r;
                }
            };
            if (built == R.DONE) {
                m.team.notes.setBoolean("BaseDone", true);
                for (java.util.Map.Entry<BlockPos, Acts.Build.Cell> e : plan.entrySet()) { if (m.at(e.getKey()).getBlock() == Blocks.CHEST) { m.team.chests.put(e.getKey().toLong(), new java.util.HashMap<String, Integer>()); } }
                Teams.dirty();
                m.team.report(m.npc.getName(), hidden ? "skrivališče je nared" : "baza stoji");
                m.talk.on("base", "");
                return R.DONE;
            }
            return begin(b);
        }

        private static final class Part {
            BlockPos at; Acts.Build.Cell c;
            boolean done(Mind m) { return c.right.test(m.at(at)); }
        }

        private static Part find(LinkedHashMap<BlockPos, Acts.Build.Cell> plan, String thing) {
            for (java.util.Map.Entry<BlockPos, Acts.Build.Cell> e : plan.entrySet()) {
                if (e.getValue().item != null && e.getValue() != Acts.Build.WALL && !Know.thing(thing).sources.isEmpty() && matches(e.getValue(), thing)) { Part b = new Part(); b.at = e.getKey(); b.c = e.getValue(); return b; }
            }
            return null;
        }

        private static boolean matches(Acts.Build.Cell c, String thing) { Item i = Item.REGISTRY.getObject(new net.minecraft.util.ResourceLocation(thing)); return i != null && c.item.test(new ItemStack(i)); }

        /** 7 x 6, three high inside, a door, a roof and what a house needs. */
        static LinkedHashMap<BlockPos, Acts.Build.Cell> house(BlockPos o) {
            LinkedHashMap<BlockPos, Acts.Build.Cell> c = new LinkedHashMap<BlockPos, Acts.Build.Cell>();
            int w = 7, d = 6;
            for (int x = 0; x < w; x++) { for (int z = 0; z < d; z++) { c.put(o.add(x, -1, z), Acts.Build.WALL); } }
            for (int y = 0; y < 3; y++) {
                for (int x = 0; x < w; x++) { for (int z = 0; z < d; z++) {
                    boolean wall = x == 0 || z == 0 || x == w - 1 || z == d - 1, door = x == 3 && z == 0 && y < 2, window = y == 1 && (x == 0 || x == w - 1) && z == 2;
                    c.put(o.add(x, y, z), wall && !door && !window ? Acts.Build.WALL : Acts.Build.AIR);
                } }
            }
            for (int y = 0; y < 2; y++) { c.put(o.add(3, y, -1), Acts.Build.AIR); }
            for (int x = 0; x < w; x++) { for (int z = 0; z < d; z++) { c.put(o.add(x, 3, z), Acts.Build.WALL); } }
            c.put(o.add(1, 0, 4), Acts.Build.of(Blocks.CHEST));
            c.put(o.add(3, 0, 4), Acts.Build.of(Blocks.CRAFTING_TABLE));
            c.put(o.add(5, 0, 4), new Acts.Build.Cell(s -> s.getItem() == Item.getItemFromBlock(Blocks.FURNACE), s -> s.getBlock() == Blocks.FURNACE || s.getBlock() == Blocks.LIT_FURNACE));
            c.put(o.add(3, 0, 0), new Acts.Build.Cell(s -> s.getItem() instanceof net.minecraft.item.ItemDoor, s -> s.getBlock() instanceof net.minecraft.block.BlockDoor));
            return c;
        }

        /** A room five blocks under the grass; the stairs down end in a hole nobody notices. */
        static LinkedHashMap<BlockPos, Acts.Build.Cell> hideout(BlockPos o) {
            LinkedHashMap<BlockPos, Acts.Build.Cell> c = new LinkedHashMap<BlockPos, Acts.Build.Cell>();
            // Stairs along one side, from the top down, so everybody can get in and out.
            for (int i = 0; i < 6; i++) { for (int h = 0; h < 3; h++) { c.put(o.add(i, 2 - i - 1 + h - 1, 0), Acts.Build.AIR); } }
            for (int y = -3; y >= -5; y--) { for (int x = 1; x < 6; x++) { for (int z = 1; z < 6; z++) { c.put(o.add(x, y, z), Acts.Build.AIR); } } }
            for (int y = -4; y >= -5; y--) { c.put(o.add(5, y, 0), Acts.Build.AIR); }
            c.put(o.add(1, -5, 5), Acts.Build.of(Blocks.CHEST));
            c.put(o.add(3, -5, 5), Acts.Build.of(Blocks.CRAFTING_TABLE));
            c.put(o.add(5, -5, 5), new Acts.Build.Cell(s -> s.getItem() == Item.getItemFromBlock(Blocks.FURNACE), s -> s.getBlock() == Blocks.FURNACE || s.getBlock() == Blocks.LIT_FURNACE));
            return c;
        }
    }

    // ------------------------------------------------------------------ everyday life

    /** No order: he lives. Tools, a little food, some wood, a look around; at night at home. */
    static final class Free extends Act {
        private final Kit kit = new Kit();
        @Override String text() { return "živim"; }
        @Override R tick(Mind m) {
            if (busy(m)) { return R.RUN; }
            kit.result(last);
            last = R.DONE;
            if (m.npc.getRNG().nextInt(3) == 0) { return begin(new Acts.Wait(100 + m.npc.getRNG().nextInt(300), "razmisljam")); }
            Act a = m.npc.getRNG().nextBoolean() ? kit.basics(m) : null;
            if (a != null) { return begin(a); }
            if (m.npc.getDistanceSqToCenter(m.home) > 60 * 60) { return begin(new Acts.Go(m.home, 4)); }
            return begin(new Acts.Wander(8 + m.npc.getRNG().nextInt(16)));
        }
    }

    /** A home, then stocks for it, then guard. */
    static final class Settle extends Act {
        private final Kit kit = new Kit();
        private int turn;
        @Override String text() { return "naselbina"; }
        @Override R tick(Mind m) {
            if (busy(m)) { return R.RUN; }
            kit.result(last);
            last = R.DONE;
            Act a = kit.basics(m);
            if (a != null) { return begin(a); }
            if (!Base.ready(m)) { return begin(new Base(false)); }
            m.home = m.team.base;
            BlockPos chest = m.team.chests.isEmpty() ? null : BlockPos.fromLong(m.team.chests.keySet().iterator().next());
            if (chest != null && m.pack.free() < 14) { return begin(new Acts.Store(chest, s -> !s.getItem().isDamageable() && !Know.edible(s) && !Know.thing("log").test(s) && s.getItem() != Items.STICK)); }
            a = kit.iron(m);
            if (a != null) { return begin(a); }
            switch (turn++ % 4) {
                case 0: return begin(new GetItem("log", m.pack.count(Know.thing("log")::test) + 16));
                case 1: return begin(new GetItem("coal", m.pack.count(Know.thing("coal")::test) + 16));
                case 2: return begin(new GetItem("iron_ore", m.pack.count(Item.getItemFromBlock(Blocks.IRON_ORE)) + 8));
                default: return begin(new Acts.Go(m.team.base, 3));
            }
        }
    }

    /** Brings a thing to whoever asked. */
    static final class Gather extends Act {
        private final Task t;
        private final Kit kit = new Kit();
        private int fails;
        private boolean told;
        Gather(Task t) { this.t = t; }
        @Override String text() { return "nabiram " + t.arg; }
        @Override R tick(Mind m) {
            if (busy(m)) { return R.RUN; }
            Know.Thing want = Know.thing(t.arg.replace(' ', '_'));
            if (want == null || want.sources.isEmpty()) { if (!told) { told = true; m.team.report(m.npc.getName(), "ne vem, kako se dobi '" + t.arg + "'"); } return begin(new Acts.Wait(1200, "ne vem")); }
            if (last == R.FAIL && ++fails > 6) { fails = 0; m.team.report(m.npc.getName(), "ne gre: " + lastWhy); }
            last = R.DONE;
            int all = Math.max(1, t.n), mine = (all + m.team.size() - 1) / m.team.size();
            EntityPlayer p = m.team.giver == null ? null : m.npc.world.getPlayerEntityByUUID(m.team.giver);
            if (m.team.notes.getBoolean("Given" + m.npc.getUniqueID())) { if (p != null && m.npc.getDistanceSq(p) > 100) { return begin(new Acts.Go(new BlockPos(p), 5)); } return begin(new Acts.Wait(400, "narejeno")); }
            if (m.pack.count(want::test) < mine) { Act a = mine > 4 || want.sources.get(0).tier > 1 ? kit.basics(m) : null; return begin(a != null ? a : new GetItem(want, mine)); }
            if (p == null) { return begin(new Acts.Wait(200, "imam, čakam te")); }
            if (m.npc.getDistanceSq(p) > 12) { return begin(new Acts.Go(new BlockPos(p), 2)); }
            for (ItemStack s : m.pack.take(want::test, mine)) { m.hands.toss(s, p); }
            m.team.notes.setBoolean("Given" + m.npc.getUniqueID(), true);
            Teams.dirty();
            m.talk.on("bring", p.getName());
            return R.RUN;
        }
    }

}
