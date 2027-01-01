package noppes.npcs.rework.smart;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.BlockPos;
import noppes.npcs.LogWriter;
import noppes.npcs.entity.EntityNPCInterface;

/** The head of one smart NPC: senses, needs, reflexes and the act he is busy with. Server thread only. */
public final class Mind {
    static final EntityEquipmentSlot[] ARMOUR = {EntityEquipmentSlot.HEAD, EntityEquipmentSlot.CHEST, EntityEquipmentSlot.LEGS, EntityEquipmentSlot.FEET};

    public final EntityNPCInterface npc;
    private final RoleSmart role;
    public final Pack pack = new Pack();
    final Hunger hunger = new Hunger();
    final Rules rules;
    final Hands hands;
    Body body;
    final Fight fight;
    final Talk talk;
    final Company company;
    Team team;
    Act act;
    /** Blocks dug since he was made; progress for the watchdog. */
    int dug;
    /** The way he looks for new land. */
    double heading;
    /** Where he comes back to after death: his bed, so to say. */
    BlockPos home;
    int homeDim;
    /** M22.2: the camp of a war; whoever falls comes back there. */
    BlockPos tent;
    int deaths, kills;
    /** The kind of monster he is out for; where no player is near, nature has more of them for him ({@link Nature}). */
    Class<? extends EntityLivingBase> seeking;

    private final Map<Long, Long> bans = new HashMap<Long, Long>();
    private int knownOrder = -1, startIn = 20;
    private boolean wasDead;
    // The watchdog.
    private int idle, lastDug, lastPack;
    private double px, py, pz;
    private String lastText = "";
    /** Last act that failed, for the status line. */
    String trouble = "";

    /** The ship he is on, if any. */
    Deck deck;
    final Saddle saddle;
    /** M27: the strings by which a soul moves him. */
    final VikingMorale morale = new VikingMorale();
    Puppet puppet;
    Puppet puppet() { if (puppet == null) { puppet = new Puppet(this); } return puppet; }

    Mind(EntityNPCInterface npc, RoleSmart role) {
        this.npc = npc;
        this.role = role;
        rules = new Rules(this);
        hands = new Hands(this);
        fight = new Fight(this);
        talk = new Talk(this);
        company = new Company(this);
        saddle = new Saddle(this);
        heading = npc.getRNG().nextDouble() * Math.PI * 2;
        home = new BlockPos(npc);
        homeDim = npc.dimension;
    }

    RoleSmart role() { return role; }
    Persona persona() { return role.persona; }
    boolean lost() { return npc.isDead && (npc.stats.spawnCycle == 3 || !npc.isKilled()) || npc.world == null; }

    // ---- belonging

    private void join() {
        if (role.team.isEmpty()) { role.team = Teams.freeName(); }
        if (team == null || !team.name.equalsIgnoreCase(role.team)) { team = Teams.make(role.team); knownOrder = -1; }
        if (!team.live.contains(this)) {
            // The same soul in a new body (another dimension, a reloaded chunk) takes the old one's place.
            for (int i = team.live.size() - 1; i >= 0; i--) {
                EntityNPCInterface o = team.live.get(i).npc;
                if (!o.getUniqueID().equals(npc.getUniqueID())) { continue; }
                // An old copy out of a chunk that a crash left behind, while he himself lives on elsewhere.
                if (Travel.here(o) && o.totalTicksAlive > npc.totalTicksAlive) { Travel.fade(npc); return; }
                team.live.remove(i);
                if (Travel.here(o)) { Travel.fade(o); }
            }
            team.live.add(this);
        }
        team.member(npc);
    }

    void leaveTeam(String was) {
        company.dismiss();
        Team t = was.isEmpty() ? null : Teams.get(was);
        if (t != null) { t.live.remove(this); t.members.remove(npc.getUniqueID()); if (t.members.isEmpty()) { Teams.drop(t); } }
        team = null;
        newOrder();
    }

    void newOrder() { drop(); knownOrder = -1; }

    private void drop() { if (aside != null) { aside.stop(this); aside = null; } if (act != null) { act.stop(this); act = null; } if (body != null) { body.halt(); } hands.guard(false); }

    // ---- the tick

    void tick() {
        if (npc.isKilled() || npc.getHealth() <= 0) { wasDead = true; return; }
        if (wasDead) { wasDead = false; if (reborn()) { return; } }
        if (startIn > 0) { startIn--; join(); return; }
        join();
        if (npc.isDead) { return; }
        if (role.start) { begin(); }
        if (body == null) {
            if (!Legs.available()) { if (npc.ticksExisted % 1200 == 40) { talk.say("Brez moda NPC Baritone nimam nog."); trouble = "npcbaritone missing"; } return; }
            body = new Body(this);
            deck = new Deck(this);
        }
        saddle.tick();
        senses();
        if (!role.soul.isEmpty() && morale.tick(this)) { settle(); return; }
        company.tick();
        team.war.tick(this);
        // Keep the porters under orders even while the captain himself is climbing.
        if (puppet != null) { puppet.tickFreight(); }
        // Up the side of a ship he is led.
        if (npc.rwLed) { hands.guard(false); settle(); return; }
        // Whoever has a soul is fed by his lord.
        if (role.soul.isEmpty()) { hunger.tick(this); }
        else {
            puppet().tick();
            if (hunger.food < 20) { hunger.fresh(); }
            if (npc.ticksExisted % 80 == 0 && !fight.busy() && npc.getHealth() < npc.getMaxHealth()
                    && npc.world.getGameRules().getBoolean("naturalRegeneration")) { npc.heal(1); }
        }
        if (sayWhat != null && npc.ticksExisted >= sayAt) { talk.words(sayWhat); sayWhat = null; }
        if (reflex()) { if (puppet != null) { puppet.leisure.up(this); } settle(); return; }
        if ("harry".equals(role.soul) && team.ferry.approach(this)) { settle(); return; }
        if (team.ferry.sailing != null && team.ferry.sailing.in.contains(npc.getUniqueID())) {
            body.halt();
            settle();
            return;
        }
        if (team.order != knownOrder) { knownOrder = team.order; if (act != null) { act.stop(this); } act = Goals.of(this, team.task); }
        if (act == null) { act = Goals.of(this, team.task); }
        if (aside == null) { aside = company.passing(); }
        if (aside != null) {
            if (puppet != null) { puppet.leisure.up(this); }
            if (aside.step(this) != Act.R.RUN) { aside.stop(this); aside = null; }
            settle();
            return;
        }
        Act.R r;
        try { r = act.step(this); }
        catch (RuntimeException e) { LogWriter.error("RWSMART " + npc.getName() + " lost the thread of " + status(), e); r = Act.R.FAIL; act.why = String.valueOf(e); }
        if (r != Act.R.RUN) {
            if (r == Act.R.FAIL) { trouble = act.text() + ": " + act.why; }
            act.stop(this);
            act = null;
        }
        watchdog();
        settle();
    }

    /** A word with somebody on the way; then he goes on with what he did. */
    private Act aside;

    /** Nobody walks sitting: whoever sets off gets up first. */
    private void settle() { if (body == null) { return; } if (puppet != null && body.moving()) { puppet.leisure.up(this); } body.settle(); }

    /** The start button of the editor: a team, friends and the order. */
    private void begin() {
        role.start = false;
        company.want = role.company;
        Task t = Task.parse(role.goal);
        for (int i = team.live.size() + missing(); i < role.buddies + 1 && i < Teams.max(); i++) {
            double a = npc.getRNG().nextDouble() * Math.PI * 2;
            BlockPos p = Places.stand(npc.world, new BlockPos(npc.posX + Math.cos(a) * 3, npc.posY, npc.posZ + Math.sin(a) * 3), 4);
            if (p == null) { p = new BlockPos(npc); }
            net.minecraft.entity.Entity e = Teams.spawn(npc.world, p.getX() + 0.5, p.getY(), p.getZ() + 0.5, team, null, null);
            RoleSmart r = (RoleSmart) ((EntityNPCInterface) e).roleInterface;
            r.claude = role.claude;
            r.cavalry = role.cavalry;
            r.company = role.company;
            r.skill = role.skill;
        }
        if (role.general) { team.general = npc.getUniqueID(); team.army = role.army; }
        if (t != null) { team.order(t, team.giver); team.report(npc.getName(), talk.accept(t)); }
    }

    private int missing() { int n = 0; for (Team.Member v : team.members.values()) { if (!v.gone) { n++; } } return Math.max(0, n - team.live.size()); }

    /** Nothing moved, dug, picked up or changed for a minute: whatever it is, it does not work. */
    private void watchdog() {
        double d = npc.getDistanceSq(px, py, pz);
        String text = act == null ? "" : act.chain();
        if (d > 36 || dug != lastDug || pack.version != lastPack || fight.busy() || deck.waits() || !text.equals(lastText) || act != null && patient(act)) {
            idle = 0; px = npc.posX; py = npc.posY; pz = npc.posZ; lastDug = dug; lastPack = pack.version; lastText = text;
        } else if (++idle > 1200) {
            idle = 0;
            snag();
            trouble = "stuck: " + text;
            LogWriter.info("RWSMART " + npc.getName() + " stuck at " + new BlockPos(npc) + " in " + text + " " + body.state());
            drop();
            act = new Acts.Wander(12);
        }
    }

    private BlockPos snagAt;
    private int snags;
    /** No headway again. When nothing helped in the same spot for so long, he turns up on the ground above: better than a statue in a waterfall. */
    void snag() {
        if (snagAt == null || npc.getDistanceSq(snagAt) > 14 * 14) { snagAt = new BlockPos(npc); snags = 0; }
        if (++snags < 8 || deck.aboard() || !npc.world.provider.isSurfaceWorld()) { return; }
        snags = 0;
        BlockPos p = Places.surface(npc.world, snagAt.getX() + npc.getRNG().nextInt(9) - 4, snagAt.getZ() + npc.getRNG().nextInt(9) - 4);
        if (p == null) { return; }
        LogWriter.info("RWSMART " + npc.getName() + " is lifted out of " + snagAt + " to " + p);
        npc.setPositionAndUpdate(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
        npc.fallDistance = 0;
    }

    private static boolean patient(Act a) { for (; a != null; a = a.sub) { if (a instanceof Patient && ((Patient) a).waiting()) { return true; } } return false; }
    /** Acts that wait on purpose. */
    interface Patient { default boolean waiting() { return true; } }

    private boolean slipped;

    /** The water bucket under his feet at the last moment of a long fall, as good players do; one time in eight it slips. */
    private void splash() {
        if (npc.fallDistance < 7) { slipped = npc.getRNG().nextInt(8) == 0; }
        if (slipped || wet != null) { return; }
        BlockPos p = new BlockPos(npc.posX, npc.posY, npc.posZ);
        for (int i = 0; i <= Math.min(4, 1 - npc.motionY * 1.6); i++, p = p.down()) {
            if (!npc.world.isAirBlock(p)) { return; }
            if (npc.world.getBlockState(p.down()).getMaterial().blocksMovement()) { if (hands.pour(p, Items.WATER_BUCKET)) { wet = p; } return; }
        }
    }

    private boolean gasping;
    /** He digs under water with his feet on the ground: swimming he would be five times slower. */
    boolean planted;

    /** A third of his breath is gone: to the nearest air there is a way to, whatever else he was about; through the roof if there is none. */
    private boolean breath() {
        planted = false;
        boolean under = npc.isInsideOfMaterial(net.minecraft.block.material.Material.WATER);
        if (!gasping && !(under && npc.getAir() < 200)) { return false; }
        if (!under && npc.getAir() > 200) { gasping = false; return false; }
        gasping = true;
        body.halt();
        hands.guard(false);
        BlockPos feet = new BlockPos(npc.posX, npc.posY + 0.2, npc.posZ), to = air(feet);
        if (to == null) {
            BlockPos roof = feet.up(2);
            if (hands.distance(roof) <= Hands.REACH && rules.mayBreak(roof, npc.world.getBlockState(roof))) { planted = true; hands.dig(roof); return true; }
            to = feet.up();
        }
        if (to.getY() >= feet.getY()) { npc.getJumpHelper().setJumping(); }
        npc.getMoveHelper().setMoveTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5, 1.2);
        return true;
    }

    /** First step of the shortest way through the water to a place with air at his head; null = walled in. */
    private BlockPos air(BlockPos feet) {
        java.util.Map<BlockPos, BlockPos> from = new java.util.HashMap<BlockPos, BlockPos>();
        java.util.ArrayDeque<BlockPos> open = new java.util.ArrayDeque<BlockPos>();
        open.add(feet);
        from.put(feet, feet);
        while (!open.isEmpty() && from.size() < 1500) {
            BlockPos p = open.poll();
            if (npc.world.getBlockState(p.up()).getMaterial() == net.minecraft.block.material.Material.AIR) {
                if (p.equals(feet)) { return feet.up(); }
                while (!from.get(p).equals(feet)) { p = from.get(p); }
                return p;
            }
            for (net.minecraft.util.EnumFacing f : new net.minecraft.util.EnumFacing[] {net.minecraft.util.EnumFacing.UP, net.minecraft.util.EnumFacing.NORTH, net.minecraft.util.EnumFacing.SOUTH, net.minecraft.util.EnumFacing.WEST, net.minecraft.util.EnumFacing.EAST, net.minecraft.util.EnumFacing.DOWN}) {
                BlockPos q = p.offset(f);
                if (from.containsKey(q) || npc.world.getBlockState(q).getMaterial().blocksMovement() || npc.world.getBlockState(q.up()).getMaterial().blocksMovement()) { continue; }
                from.put(q, p);
                open.add(q);
            }
        }
        return null;
    }

    /** Stones into the lava round him, the springs first, but not where he wants to climb out. */
    private void dam(BlockPos out) {
        BlockPos f = new BlockPos(npc), best = null;
        int low = 99;
        for (BlockPos p : BlockPos.getAllInBox(f.add(-1, -1, -1), f.add(1, 2, 1))) {
            net.minecraft.block.state.IBlockState s = npc.world.getBlockState(p);
            if (s.getMaterial() != net.minecraft.block.material.Material.LAVA || p.equals(out) || out != null && p.getX() == out.getX() && p.getZ() == out.getZ() && p.getY() > out.getY()) { continue; }
            if (npc.getEntityBoundingBox().intersects(new net.minecraft.util.math.AxisAlignedBB(p)) || !rules.mayPlace(p)) { continue; }
            int l = s.getValue(net.minecraft.block.BlockLiquid.LEVEL) + (p.getX() != f.getX() && p.getZ() != f.getZ() ? 4 : 0) + (p.getY() < f.getY() ? -2 : 0);
            if (l < low) { low = l; best = p.toImmutable(); }
        }
        if (best != null) { hands.place(best, Know::filler); }
    }

    /** Things that go before any plan. True when they took this tick. */
    private boolean reflex() {
        boolean aboard = deck.aboard();
        if (npc.isInLava()) {
            BlockPos out = Places.dry(npc.world, new BlockPos(npc), 6);
            body.halt();
            BlockPos head = new BlockPos(npc).up();
            if (npc.world.provider.getDimension() != -1 && npc.world.isAirBlock(head) && pack.has(s -> s.getItem() == Items.WATER_BUCKET) && hands.pour(head, Items.WATER_BUCKET)) { wet = head; }
            if (npc.ticksExisted % 2 == 0) { dam(out); }
            if (out != null) { npc.getMoveHelper().setMoveTo(out.getX() + 0.5, out.getY(), out.getZ() + 0.5, 1.4); }
            npc.getJumpHelper().setJumping();
            return true;
        }
        if (swing != null) { if (swing.tick()) { return true; } swing = null; nextSwing = npc.ticksExisted + 30; }
        if (!aboard && npc.fallDistance > 4 && npc.motionY < -0.55 && npc.ticksExisted % 2 == 0) { swing = Swing.fall(this); if (swing != null && swing.tick()) { return true; } }
        if (!aboard && npc.fallDistance > 5 && npc.motionY < -0.6 && npc.world.provider.getDimension() != -1) { splash(); }
        if (breath()) { return true; }
        if (!aboard && npc.isBurning() && npc.world.provider.getDimension() != -1 && pack.has(s -> s.getItem() == Items.WATER_BUCKET) && npc.world.isAirBlock(new BlockPos(npc))) {
            BlockPos here = new BlockPos(npc);
            if (hands.pour(here, Items.WATER_BUCKET)) { npc.extinguish(); wet = here; }
        }
        if (wet != null) {
            if (npc.getDistanceSqToCenter(wet) > 20 || npc.world.getBlockState(wet).getBlock() != Blocks.WATER) { wet = null; }
            else if (!npc.isBurning() && hands.scoop(wet)) { wet = null; }
        }
        if (burrow != null) { if (burrow.tick()) { return true; } burrow = null; nextBurrow = npc.ticksExisted + 300; }
        if (!aboard && !npc.isRiding() && niche()) { return true; }
        // Hardly any armour, night, and they are about: under the ground until the morning.
        if (npc.ticksExisted % 3 == 0 && (armour() < 10 || night() && waits()) && (night() || npc.getHealth() < 12) && (fight.watched() || night() && npc.world.getClosestPlayerToEntity(npc, 40) == null) && homely() && npc.world.canSeeSky(feet().up()) && burrow(night())) { return true; }
        if (npc.isInWater() && !body.moving() && !fight.busy()) { npc.getJumpHelper().setJumping(); }
        if (fight.tick()) { hunger.interrupted(this); return true; }
        if (hunger.wants(this) && !body.moving() | npc.getHealth() < 10 | hunger.food < 7) {
            if (body.moving()) { body.halt(); }
            if (hunger.eat(this)) { return true; }
        }
        return false;
    }

    private Swing swing;
    private int nextSwing, nextYank;
    /** Up the wall on his rope, if the goal is up there and he has a hook. */
    boolean hop(BlockPos goal, double least) {
        if (deck.aboard() || swing != null || npc.ticksExisted < nextSwing || !Swing.has(this)) { return swing != null; }
        nextSwing = npc.ticksExisted + 25;
        swing = Swing.to(this, goal, least);
        return swing != null;
    }
    /** There is no way on foot: down the wall he stands on, or over the one before him. */
    boolean over(BlockPos goal) {
        if (deck.aboard() || swing != null || npc.ticksExisted < nextOver || !Swing.has(this)) { return swing != null; }
        nextOver = npc.ticksExisted + 50;
        if (npc.posY - goal.getY() >= 4) { swing = Swing.down(this, goal); }
        if (swing == null) { swing = Swing.to(this, goal, npc.posY - goal.getY() >= 4 ? 5 : 0.8, true); }
        return swing != null;
    }
    private int nextOver;
    /** Pulls somebody over whom his legs do not catch. */
    boolean yank(EntityLivingBase t, double d) {
        if (swing != null || npc.ticksExisted < nextYank || npc.ticksExisted % 5 != 0) { return swing != null; }
        swing = Swing.yank(this, t, d);
        if (swing != null) { nextYank = npc.ticksExisted + 110 + npc.getRNG().nextInt(80); }
        return swing != null;
    }

    private Burrow burrow;
    private int nextBurrow;
    void digging(boolean allowed) {
        role.digging = allowed;
        if (!allowed) { burrow = null; hands.drop(); if (body != null) { body.halt(); } }
    }

    boolean burrow(boolean night) {
        if (!role.canDig()) { return false; }
        if (npc.isRiding() || npc.ticksExisted < nextBurrow || deck.aboard() || !Burrow.time(this, fight.around())) { return false; }
        burrow = Burrow.at(this, night);
        if (burrow != null) { body.halt(); }
        return burrow != null;
    }
    /** An errand of his own that can wait until the morning. */
    private boolean homely() { Task.Kind k = team.task.kind; return k == Task.Kind.BEAT || k == Task.Kind.GATHER || k == Task.Kind.SETTLE || k == Task.Kind.FREE || k == Task.Kind.KILL && !(act != null && patient(act)); }
    /** Work that is as good in the morning. Spiders come at night only. */
    private boolean waits() {
        if (act == null || team.task.kind == Task.Kind.KILL) { return false; }
        String c = act.chain();
        return !c.contains("string") && (c.contains("feather") || c.contains("rawmeat") || c.contains("flint") || c.contains(" log") || c.contains("leather"));
    }
    private String lastDoing = "";
    private BlockPos wet, niche;
    private int asideUntil, jam;
    private double jx, jy, jz;

    /** Two in one shaft are in each other's way and neither gets out: the later one digs himself a niche and lets the other go. */
    private boolean niche() {
        if (niche == null) {
            if (npc.ticksExisted % 10 != 0) { return false; }
            if (!crowded(0.95) || npc.getDistanceSq(jx, jy, jz) > 1.2) { jam = 0; jx = npc.posX; jy = npc.posY; jz = npc.posZ; return false; }
            if (++jam < 6) { return false; }
            jam = 0;
            BlockPos f = feet();
            for (int pass = 0; pass < 2 && niche == null; pass++) {
                for (net.minecraft.util.EnumFacing d : net.minecraft.util.EnumFacing.HORIZONTALS) {
                    BlockPos p = f.offset(d);
                    if (!at(p.down()).isOpaqueCube() || at(p).getMaterial().isLiquid() || at(p.up()).getMaterial().isLiquid()) { continue; }
                    boolean free = Places.stands(npc.world, p);
                    boolean room = !team.taken(p, this);
                    for (Mind o : team.live) { room &= o == this || o.npc.getDistanceSqToCenter(p) > 1.5; }
                    if (!room) { continue; }
                    if (pass == 0 ? free : (free || soft(p)) && (soft(p.up()) || npc.world.isAirBlock(p.up()))) { niche = p; break; }
                }
            }
            if (niche == null) { return false; }
            team.claim(niche, this);
            body.halt();
            asideUntil = npc.ticksExisted + 260;
        }
        if (npc.ticksExisted > asideUntil || npc.ticksExisted % 20 == 0 && npc.getDistanceSqToCenter(niche) < 0.6 && !crowded(2.6)) { niche = null; return false; }
        for (BlockPos p : new BlockPos[] {niche.up(), niche}) { if (at(p).getMaterial().blocksMovement()) { if (soft(p)) { hands.dig(p); } else { niche = null; } return true; } }
        npc.getMoveHelper().setMoveTo(niche.getX() + 0.5, niche.getY(), niche.getZ() + 0.5, 1);
        return true;
    }

    private boolean soft(BlockPos p) { return at(p).getMaterial().blocksMovement() && rules.mayBreak(p, at(p)); }

    /** A friend with the older right stands this close, in the same column or beside. */
    private boolean crowded(double r) {
        for (Mind f : team.live) {
            if (f == this || f.npc.world != npc.world || team.index(f) > team.index(this) || !f.npc.isEntityAlive()) { continue; }
            if (Math.abs(f.npc.posX - npc.posX) < r && Math.abs(f.npc.posZ - npc.posZ) < r && Math.abs(f.npc.posY - npc.posY) < 2.5) { return true; }
        }
        return false;
    }

    private void senses() {
        if (npc.ticksExisted % 4 == 0) { pickUp(); }
        if (npc.ticksExisted % 20 == npc.getEntityId() % 20) { dress(); talk.idle(); }
        if (npc.isInWater() && npc.getAir() < 60 && !fight.busy()) { npc.getJumpHelper().setJumping(); }
        if (npc.ticksExisted % 100 == 0) {
            // What one with a soul was given he does not throw away.
            for (ItemStack s : role.soul.isEmpty() ? pack.tidy() : pack.tidy(1, false)) { throwAway(s); }
            if (npc.ticksExisted % 2400 == 0) { long now = npc.world.getTotalWorldTime(); for (java.util.Iterator<Long> i = bans.values().iterator(); i.hasNext(); ) { if (i.next() < now) { i.remove(); } } }
        }
        if (npc.ticksExisted % 30 == 0 && !fight.busy() && npc.onGround && npc.posY < 56 && deck != null && !deck.aboard() && npc.world.getLightFromNeighbors(new BlockPos(npc)) < 4) {
            BlockPos at = new BlockPos(npc);
            if (pack.has(s -> s.getItem() == Item.getItemFromBlock(Blocks.TORCH)) && npc.world.isAirBlock(at) && npc.world.getBlockState(at.down()).isOpaqueCube()) { hands.place(at, s -> s.getItem() == Item.getItemFromBlock(Blocks.TORCH)); }
        }
    }

    private void pickUp() {
        for (EntityItem e : npc.world.getEntitiesWithinAABB(EntityItem.class, npc.getEntityBoundingBox().grow(1.3, 0.7, 1.3))) {
            if (e.isDead || e.cannotPickup() || thrown.containsKey(e.getEntityId())) { continue; }
            ItemStack rest = pack.add(e.getItem().copy());
            int got = e.getItem().getCount() - rest.getCount();
            if (got <= 0) { continue; }
            npc.world.playSound(null, npc.posX, npc.posY, npc.posZ, SoundEvents.ENTITY_ITEM_PICKUP, net.minecraft.util.SoundCategory.PLAYERS, 0.2F, 1.6F);
            npc.onItemPickup(e, got);
            if (rest.isEmpty()) { e.setDead(); } else { e.setItem(rest); }
        }
    }

    /** Things he threw away himself. */
    private final Map<Integer, Boolean> thrown = new java.util.LinkedHashMap<Integer, Boolean>() {
        @Override protected boolean removeEldestEntry(Map.Entry<Integer, Boolean> e) { return size() > 100; }
    };

    /** Given away: he does not pick it up again. */
    void gave(EntityItem e) { thrown.put(e.getEntityId(), true); }
    void throwAway(ItemStack s) {
        EntityItem e = new EntityItem(npc.world, npc.posX, npc.posY + 1.2, npc.posZ, s);
        float a = npc.rotationYawHead * 0.017453292F;
        e.motionX = -Math.sin(a) * 0.3; e.motionZ = Math.cos(a) * 0.3; e.motionY = 0.1;
        e.setPickupDelay(40);
        e.lifespan = 1200;
        npc.world.spawnEntity(e);
        thrown.put(e.getEntityId(), true);
    }

    /** Puts a stack into the pack; what does not fit falls at his feet. */
    void keep(ItemStack s) { ItemStack rest = pack.add(s); if (!rest.isEmpty()) { throwAway(rest); } }

    /** The best armour he has, a shield in the other hand. */
    void dress() {
        // Some wear their armour in their looks; a helmet found by the way would hide it.
        if (!role.bare) for (EntityEquipmentSlot slot : ARMOUR) {
            ItemStack worn = npc.getItemStackFromSlot(slot);
            int best = pack.bestSlot(s -> s.getItem() instanceof ItemArmor && ((ItemArmor) s.getItem()).armorType == slot, Pack::armour);
            if (best < 0 || Pack.armour(pack.getStackInSlot(best)) <= Pack.armour(worn)) { continue; }
            ItemStack on = pack.extractItem(best, 1, false);
            npc.setItemStackToSlot(slot, on);
            npc.world.playSound(null, npc.posX, npc.posY, npc.posZ, ((ItemArmor) on.getItem()).getArmorMaterial().getSoundEvent(), net.minecraft.util.SoundCategory.PLAYERS, 1, 1);
            if (!worn.isEmpty() && Pack.armour(worn) >= 2) { keep(worn.copy()); }
        }
        if ((role.soul.isEmpty() ? !shield() : npc.getHeldItemOffhand().isEmpty()) && pack.shieldSlot() >= 0) { npc.setItemStackToSlot(EntityEquipmentSlot.OFFHAND, pack.extractItem(pack.shieldSlot(), 1, false)); }
    }

    /** A weapon went to pieces in his hand; one with a soul says so to his lord. */
    void broke(String what) {
        if (role.soul.isEmpty() || Puppet.souls == null) { return; }
        int i = pack.slot(s -> Pack.damage(s) > 1.5);
        Puppet.souls.broke(puppet(), what, i >= 0 ? pack.getStackInSlot(pack.weapon()).getDisplayName() : "");
    }

    boolean shield() { ItemStack s = npc.getHeldItemOffhand(); return !s.isEmpty() && s.getItem().isShield(s, npc); }

    /** Pieces of armour he wears, or carries, that are at least this strong in sum: a full iron suit is 15. */
    int armour() { int n = 0; for (EntityEquipmentSlot s : ARMOUR) { ItemStack a = npc.getItemStackFromSlot(s); if (a.getItem() instanceof ItemArmor) { n += ((ItemArmor) a.getItem()).damageReduceAmount; } } return n; }
    boolean wears(EntityEquipmentSlot s, int points) { ItemStack a = npc.getItemStackFromSlot(s); return a.getItem() instanceof ItemArmor && ((ItemArmor) a.getItem()).damageReduceAmount >= points; }

    // ---- memory

    void ban(BlockPos p) { ban(p, 6000); }
    void ban(BlockPos p, int ticks) { if (p != null) { bans.put(p.toLong(), npc.world.getTotalWorldTime() + ticks); } }
    boolean banned(BlockPos p) { Long t = bans.get(p.toLong()); return t != null && t > npc.world.getTotalWorldTime(); }

    private volatile java.util.Set<Long> ownHere;
    private int ownDim = Integer.MIN_VALUE;
    private java.util.Set<Long> ownSet() { if (ownHere == null || ownDim != npc.dimension) { Team t = team; if (t == null) { return java.util.Collections.<Long>emptySet(); } ownDim = npc.dimension; ownHere = t.own(ownDim); } return ownHere; }
    boolean own(long p) { return ownSet().contains(p); }
    void own(long p, boolean yes) { if (team == null) { return; } if (yes) { ownSet().add(p); } else { ownSet().remove(p); } }

    IBlockState at(BlockPos p) { return npc.world.getBlockState(p); }
    BlockPos feet() { return new BlockPos(npc.posX, npc.posY + 0.2, npc.posZ); }
    boolean night() { return npc.world.provider.isSurfaceWorld() && !npc.world.isDaytime(); }

    // ---- life and death

    void hurt(DamageSource source) {
        Entity e = source.getTrueSource();
        lastBlow = source.damageType + (e == null ? "" : " " + e.getName());
        lastDoing = status() + " " + (body == null ? "" : body.state());
        if (e instanceof EntityLivingBase && e != npc) { fight.hitBy((EntityLivingBase) e); }
        if (puppet != null && Puppet.souls != null && !role.soul.isEmpty()) { Puppet.souls.hurt(puppet, e, lastBlow); }
    }

    /** Falls where he falls: what he carried lies there, unless the world keeps inventories. */
    void died() {
        if (team != null && team.ferry.sailing != null && team.ferry.sailing.in.contains(npc.getUniqueID())) {
            team.ferry.relinquish(team.ferry.sailing);
        }
        Freight.spill(npc);
        saddle.died();
        deaths++;
        if (puppet != null && Puppet.souls != null && !role.soul.isEmpty()) { Puppet.souls.died(puppet, lastBlow); }
        if (team != null) { team.war.fell(this); }
        LogWriter.info("RWSMART " + npc.getName() + " fell by " + lastBlow + " while " + lastDoing);
        if (team != null) { team.report(npc.getName(), "umrl sem (" + lastBlow + " at " + new BlockPos(npc) + ")"); }
        // One with a soul is his lord's man: what he was given stays his.
        if (role.soul.isEmpty() && !npc.world.getGameRules().getBoolean("keepInventory")) {
            List<ItemStack> all = new ArrayList<ItemStack>(pack.all());
            for (EntityEquipmentSlot s : EntityEquipmentSlot.values()) { if (s != EntityEquipmentSlot.MAINHAND) { ItemStack a = npc.getItemStackFromSlot(s); if (!a.isEmpty()) { all.add(a.copy()); } npc.setItemStackToSlot(s, ItemStack.EMPTY); } }
            for (ItemStack s : all) { EntityItem e = new EntityItem(npc.world, npc.posX, npc.posY + 0.5, npc.posZ, s.copy()); e.setDefaultPickupDelay(); npc.world.spawnEntity(e); }
            pack.load(new NBTTagCompound());
            // Not for stones, not out of lava, and not once more when the way back has killed him.
            grave = null;
            boolean worth = false;
            for (ItemStack s : all) { worth |= Pack.tier(s) >= 2 || s.getItem() instanceof net.minecraft.item.ItemArmor || s.getItem() == net.minecraft.init.Items.DIAMOND || s.getItem() == net.minecraft.init.Items.BLAZE_ROD || s.getItem() == net.minecraft.init.Items.ENDER_PEARL; }
            if (team != null && !lastBlow.startsWith("lava") && all.stream().anyMatch(Beat.TREASURE)) { team.fact("loss" + npc.dimension, new BlockPos(npc)); }
            if (worth && !lastBlow.startsWith("lava")) { grave = new BlockPos(npc); graveDim = npc.dimension; graveTime = npc.world.getTotalWorldTime(); }
        }
        hands.hold(ItemStack.EMPTY);
        drop();
        fight.clear();
    }

    private String lastBlow = "";
    /** Where his things lie. */
    BlockPos grave;
    int graveDim;
    long graveTime;

    /** Back to life at home. True when he had to change the world and this body is finished. */
    private boolean reborn() {
        hunger.fresh();
        BlockPos to = team != null && team.base != null ? team.base : home;
        int dim = team != null && team.base != null ? team.baseDim : homeDim;
        BlockPos s = null;
        if (tent != null) { to = tent; dim = npc.dimension; }
        if (dim == npc.dimension) { s = Places.stand(npc.world, to, 6); }
        net.minecraft.util.math.Vec3d d = (team == null || team.base == null) && tent == null && deck != null ? deck.berth() : null;
        LogWriter.info("RWSMART " + npc.getName() + " is back at " + (d == null ? to : "his ship " + d) + " in " + dim);
        if (d != null) { npc.setPositionAndUpdate(d.x, d.y + 0.05, d.z); return false; }
        if (dim != npc.dimension) { Travel.move(npc, dim, to); return true; }
        if (s == null) { s = npc.world.getTopSolidOrLiquidBlock(to); }
        npc.setPositionAndUpdate(s.getX() + 0.5, s.getY(), s.getZ() + 0.5);
        return false;
    }

    void removed() {
        if (moving) { return; }
        if (body != null) { body.release(); }
        if (team != null) { team.live.remove(this); Team.Member v = team.members.get(npc.getUniqueID()); if (v != null) { v.gone = true; if (npc.getHealth() <= 0) { team.members.remove(npc.getUniqueID()); Teams.dirty(); } } }
    }

    /** Something to say in a while. */
    void later(int ticks, String text) { sayAt = npc.ticksExisted + ticks; sayWhat = text; }
    private int sayAt;
    private String sayWhat;

    /** On his way to another dimension: the old body goes, he does not. */
    boolean moving;

    void greet(EntityPlayer p) { talk.greet(p); }

    public String status() { String s = saddle.text(); return (s.isEmpty() ? "" : s + ", ") + doing(); }
    private String doing() { return swing != null ? swing.text() : burrow != null ? burrow.text() : (fight.busy() ? "boj: " + fight.text() + " | " : "") + (act == null ? "-" : act.chain()); }

    /** For the editor: a few lines about him and the team. */
    List<String> report() {
        List<String> l = new ArrayList<String>();
        if (team == null) { return l; }
        l.add(team.name + ": " + team.task + (team.done ? " (opravljeno)" : "") + team.war.line() + (trouble.isEmpty() ? "" : "  ! " + trouble));
        for (Mind m : team.live) { l.add((m == this ? "> " : "") + m.npc.getName() + "  " + (int) m.npc.getHealth() + "/20  " + (m.company.text().isEmpty() ? "" : "četa " + m.company.text() + "  ") + m.status()); }
        return l;
    }

    // ---- save

    NBTTagCompound save() {
        NBTTagCompound c = new NBTTagCompound();
        c.setString("Soul", npc.getUniqueID().toString());
        c.setTag("Pack", pack.save());
        hunger.save(c);
        c.setLong("Home", home.toLong());
        c.setInteger("HomeDim", homeDim);
        c.setDouble("Heading", heading);
        c.setInteger("Deaths", deaths);
        c.setInteger("Kills", kills);
        c.setTag("Company", company.save());
        if (puppet != null && !role.soul.isEmpty()) { c.setTag("Puppet", puppet.save()); }
        saddle.save(c);
        if (grave != null) { c.setLong("Grave", grave.toLong()); c.setInteger("GraveDim", graveDim); c.setLong("GraveTime", graveTime); }
        return c;
    }

    void load(NBTTagCompound c) {
        pack.load(c.getCompoundTag("Pack"));
        hunger.load(c);
        if (c.hasKey("Home")) { home = BlockPos.fromLong(c.getLong("Home")); homeDim = c.getInteger("HomeDim"); heading = c.getDouble("Heading"); }
        deaths = c.getInteger("Deaths");
        kills = c.getInteger("Kills");
        saddle.load(c);
        if (c.hasKey("Puppet")) { puppet().load(c.getCompoundTag("Puppet")); npc.ais.animationType = 0; }
        if (c.hasKey("Company")) { company.load(c.getCompoundTag("Company")); }
        if (c.hasKey("Grave")) { grave = BlockPos.fromLong(c.getLong("Grave")); graveDim = c.getInteger("GraveDim"); graveTime = c.getLong("GraveTime"); }
    }
}
