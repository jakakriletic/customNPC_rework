package noppes.npcs.rework.slave;

import java.util.List;
import java.util.Random;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import noppes.npcs.entity.EntityNPCInterface;

/**
 * M28: what makes a slave a man and not a machine. He has a character of his own, gets tired and hungry, sits down for a while, strolls to a friend and
 * talks, eats at noon, comes to the fire at dusk, sleeps in a bed of a house he has built, and runs from a monster. In between he works as the others do
 * ({@link Worker}), only slower. After the slaves of the owner's ship mod.
 */
final class Life {
    enum Does { WORKS, SITS, STROLLS, VISITS, EATS, FIRE, SLEEPS, FLEES }
    private static final int NORMAL = 0, SIT = 1, LIE = 2, BOW = 4, DANCE = 5;

    private final Worker me;
    private final EntityNPCInterface npc;
    /** 0..1, from who he is: the same after every restart. */
    final float courage, social, zeal, cheer, talks;
    final boolean woman;
    float energy = 85, food = 80, mood;
    Does does = Does.WORKS;
    private int until, nextBreak, nextWord, nextLook, eatUntil, hurry, lastTalk = -9999, lastGreet = -9999, ownerAway, lastFear = -9999, stay;
    private long ate = -1;
    private BlockPos goal, bed;
    private Life friend;
    private List<Phrases.Said> chain;
    private int line, lineAt;
    private boolean leads, called;
    private Entity looksAt;
    private int looksUntil;

    Life(Worker me) {
        this.me = me;
        npc = me.npc;
        Random r = new Random(npc.getUniqueID().getMostSignificantBits() ^ npc.getUniqueID().getLeastSignificantBits());
        courage = two(r); social = two(r); zeal = two(r); cheer = two(r); talks = two(r);
        woman = npc instanceof noppes.npcs.entity.EntityCustomNpc && ("" + ((noppes.npcs.entity.EntityCustomNpc) npc).modelData.getEntityClass()).contains("Alex");
        // Not all of them hungry in the same hour.
        food = 50 + r.nextInt(50);
        mood = usual();
        if (npc.currentAnimation == BOW) { npc.setCurrentAnimation(NORMAL); }
        nextBreak = now() + rest();
        nextWord = now() + 200 + rnd(1200);
    }
    /** Most people are middling. */
    private static float two(Random r) { return (r.nextFloat() + r.nextFloat()) / 2; }
    private float usual() { return 35 + cheer * 40; }
    private int now() { return npc.ticksExisted; }
    private int rnd(int n) { return npc.getRNG().nextInt(n); }
    private boolean chance(float p) { return npc.getRNG().nextFloat() < p; }
    /** Work until the next break: one to three minutes. */
    private int rest() { return (int) ((1300 + zeal * 1200 + rnd(700)) / Math.min(2, me.haste())); }

    void read(NBTTagCompound c) {
        if (!c.hasKey("Mood")) { return; }
        energy = c.getFloat("Energy"); food = c.getFloat("Food"); mood = c.getFloat("Mood"); ate = c.getLong("Ate");
        if (c.hasKey("Bed")) { bed = BlockPos.fromLong(c.getLong("Bed")); }
    }
    NBTTagCompound write() {
        NBTTagCompound c = new NBTTagCompound();
        c.setFloat("Energy", energy); c.setFloat("Food", food); c.setFloat("Mood", mood); c.setLong("Ate", ate);
        if (bed != null) { c.setLong("Bed", bed.toLong()); }
        return c;
    }

    // ---- how fast

    /** His hands, 1 = as a machine. */
    double pace() {
        if (hurry > now()) { return 1.25; }
        double p = 0.6 + 0.2 * zeal + 0.16 * mood / 100;
        if (energy < 30) { p *= 0.8; }
        if (food < 20) { p *= 0.85; }
        if (food < 3 && starves()) { p *= 0.6; }
        return woman ? p * 0.95 : p;
    }
    /** His legs. */
    boolean asleep() { return does == Does.SLEEPS; }
    double walk() { return does == Does.FLEES ? 1.15 : hurry > now() ? 1 : does == Does.WORKS ? 0.72 + 0.1 * zeal : does == Does.STROLLS || does == Does.VISITS ? 0.5 : 0.65; }

    // ---- the day

    private long clock() { return Math.floorMod(npc.world.getWorldTime(), 24000L); }
    private boolean days() { return npc.world.provider.isSurfaceWorld() && npc.world.getGameRules().getBoolean("doDaylightCycle"); }
    /** Everybody goes to bed and gets up at his own time. */
    private boolean night() { long t = clock(); return days() && t >= 13500 + (int) (social * 900) && t < 23300 + (int) ((1 - zeal) * 600); }
    private boolean dusk() { long t = clock(); return days() && t >= 12000 + (int) (zeal * 500) && t < 23300; }

    /** One tick; true while he lives and does not work. */
    boolean tick() {
        int t = now();
        if (hurry > t && does != Does.WORKS && does != Does.FLEES) { works(); }
        if ((t + npc.getEntityId()) % 20 == 0) { second(t); }
        if (looksUntil > t && looksAt != null && looksAt.isEntityAlive()) { turn(looksAt); }
        if (bow > t) { me.held = t; me.doing = Slaves.t("se priklanja", "bows his head"); me.walker.stand(); return true; }
        if (bow != 0) { bow = 0; pose(NORMAL); }
        if (does == Does.WORKS) { return false; }
        me.held = t;
        switch (does) {
            case SITS: sits(t); break;
            case EATS: eats(t); break;
            case STROLLS: case VISITS: strolls(t); break;
            case FIRE: fire(t); break;
            case SLEEPS: sleeps(t); break;
            case FLEES: if (t > until || me.walker.near(goal, 3, false) != Walker.Go.MOVING) { works(); say("back", 0.4F); } break;
            default:
        }
        if (chain != null && leads) { talk(t); }
        else if (chain != null && (friend == null || friend.chain != chain || !friend.npc.isEntityAlive())) { hush(); } // whoever led the talk is gone
        return does != Does.WORKS;
    }

    /** On his feet on open ground, not up on a scaffold nor down the mine, and with nothing in the middle of being done. */
    private boolean may() {
        if (me.job == null || me.op != null || me.tree != null && me.busyTree() || me.task != null || me.asideNow() || npc.isInWater() || hurry > now()) { return false; }
        BlockPos c = me.walker.cell();
        return Floor.stands(npc.world, c) && Floor.kind(npc.world, c) != Floor.CLIMB && Floor.kind(npc.world, c) != Floor.WATER && !(npc.world.getBlockState(c.down()).getBlock() instanceof BlockScaffold) && (me.site == null || !me.site.wants(c));
    }
    /** He would like to stop: takes no new block, tree or stretch of rock. */
    boolean wantsOut() { return does == Does.WORKS && hurry < now() && (called || dusk() || npc.ticksExisted > nextBreak || energy < 12 || hungry(now())); }
    /** His belly calls him away from the work, if there is something in the chests for it. */
    private boolean hungry(int t) { return starves() && food < 30 && t > eatUntil + 1200 && me.crew.store.food(); }

    private void second(int t) {
        boolean works = does == Does.WORKS && me.job != null && me.job != Worker.Job.REST;
        double haste = me.haste();
        if (works) { energy -= (0.07F + 0.07F * (1 - zeal)) * haste; food -= (starves() ? 0.05F : 0.075F) * haste; }
        else if (does == Does.SLEEPS) { energy += 0.4F * haste; food -= 0.01F * haste; }
        else if (npc.currentAnimation == SIT) { energy += 1.1F * haste; }
        else { energy += 0.25F; food -= 0.02F; }
        energy = MathHelper.clamp(energy, 0, 100);
        food = MathHelper.clamp(food, 0, 100);
        mood += (usual() - mood) * 0.004F - (food < 15 ? 0.05F : 0) - (energy < 15 ? 0.03F : 0);
        mood = MathHelper.clamp(mood, 0, 100);

        EntityPlayer owner = me.crew.owner == null ? null : npc.world.getPlayerEntityByUUID(me.crew.owner);
        double away = owner == null ? 1e9 : owner.getDistance(npc);
        fear(t);
        if (does == Does.FLEES) { return; }
        watched(t);
        if (does == Does.SLEEPS) { if (chance(0.03F)) { say("sleep", 1); } return; }
        // The master is back: a look, a wave and a word.
        if (away < 8) {
            if (ownerAway > 900 && t - lastGreet > 2400) { lastGreet = t; look(owner, 60); npc.swingArm(net.minecraft.util.EnumHand.MAIN_HAND); say("greet", 0.4F + 0.6F * social); }
            ownerAway = 0;
        } else if (away > 24) { ownerAway += 20; }

        if (does == Does.WORKS && may()) {
            long day = npc.world.getWorldTime() / 24000L;
            if (days() && dusk()) { if (night() || !fireside()) { lie(); } }
            else if (food < (starves() ? 30 : 12) && t > eatUntil + 1200 || days() && clock() > 5400 + (int) (social * 900) && clock() < 9000 && ate != day && (!starves() || food < 50)) { ate = day; meal(); }
            else if (energy < 14) { sit(t, 500 + rnd(400)); say("tired", 0.8F); }
            else if (t >= nextBreak || called) { pause(t); }
        }
        if (t >= nextWord) {
            nextWord = t + (int) ((700 + rnd(2200)) * (1.5F - talks));
            if (chain == null && npc.world.isAnyPlayerWithinRangeAt(npc.posX, npc.posY, npc.posZ, 16)) { word(works); }
        }
        if (!works && t >= nextLook && looksUntil < t && chain == null) { nextLook = t + 50 + rnd(110); about(owner, away); }
    }

    private void word(boolean works) {
        if (npc.world.isRainingAt(npc.getPosition().up()) && chance(0.4F)) { say("rain", 1); }
        else if (food < 20 && chance(0.6F)) { say("hungry", 1); }
        else if (mood > 72 && chance(0.35F)) { say("happy", 1); }
        else if (mood < 32 && chance(0.45F)) { say("grumpy", 1); }
        else if (does == Does.FIRE) { say("night", 1); }
        else if (works) { say(me.job == Worker.Job.MINE ? "work_mine" : me.job == Worker.Job.WOOD ? "work_chop" : me.job == Worker.Job.HERD ? "work_herd" : me.job == Worker.Job.FARM ? "work_farm" : "work_build", 1); }
        else { say("idle", 1); }
    }

    /** Where his eyes go when his hands are free. */
    private void about(EntityPlayer owner, double away) {
        if (owner != null && away < 12 && chance(0.45F)) { look(owner, 40 + rnd(50)); return; }
        if (chance(0.6F)) {
            List<EntityLivingBase> near = npc.world.getEntitiesWithinAABB(EntityLivingBase.class, npc.getEntityBoundingBox().grow(9, 3, 9), e -> e != npc && !noppes.npcs.rework.village.Villages.blind(npc, e) && (e instanceof EntityAnimal || e instanceof EntityNPCInterface || e instanceof EntityPlayer));
            if (!near.isEmpty()) { look(near.get(rnd(near.size())), 30 + rnd(50)); return; }
        }
        npc.rotationYawHead = npc.rotationYaw + rnd(100) - 50;
        npc.rotationPitch = rnd(30) - 12;
    }
    private void look(Entity e, int ticks) { looksAt = e; looksUntil = now() + ticks; }
    private void turn(Entity e) {
        double dx = e.posX - npc.posX, dz = e.posZ - npc.posZ, dy = e.posY + e.getEyeHeight() - npc.posY - npc.getEyeHeight();
        float yaw = (float) (MathHelper.atan2(dz, dx) * 57.29577951308232) - 90, off = MathHelper.wrapDegrees(yaw - npc.rotationYawHead);
        if (does == Does.WORKS && me.walker.moving()) { return; }
        npc.rotationYawHead += MathHelper.clamp(off, -14, 14);
        if (npc.currentAnimation == NORMAL && Math.abs(MathHelper.wrapDegrees(npc.rotationYawHead - npc.rotationYaw)) > 40) { npc.rotationYaw = npc.renderYawOffset = npc.rotationYaw + MathHelper.clamp(MathHelper.wrapDegrees(yaw - npc.rotationYaw), -12, 12); }
        npc.rotationPitch = (float) -(MathHelper.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 57.29577951308232);
    }

    // ---- breaks

    private void begin(Does d, int ticks) {
        me.drop();
        me.walker.halt();
        me.show(ItemStack.EMPTY);
        does = d;
        until = now() + ticks;
        called = false;
        stay = 0;
    }
    /** Back to work, on his feet. */
    void works() {
        hush();
        pose(NORMAL);
        if (does != Does.WORKS) { nextBreak = now() + rest(); me.walker.halt(); }
        does = Does.WORKS;
        goal = null;
        me.show(ItemStack.EMPTY);
    }
    private void pose(int n) {
        if (npc.currentAnimation == n) { return; }
        npc.setCurrentAnimation(n);
        npc.updateHitbox();
    }

    private void pause(int t) {
        if (energy < 30 + 20 * (1 - zeal)) { sit(t, 240 + rnd(260)); say("tired", 0.5F); return; }
        Life f = company();
        if (f != null) {
            begin(Does.VISITS, 300 + (int) (social * 300));
            friend = f;
            goal = spot(Walker.cell(f.npc), 2);
            f.called = true;
            if (goal == null) { goal = Walker.cell(f.npc); }
            return;
        }
        if (chance(0.5F)) { sit(t, 160 + rnd(240)); return; }
        begin(Does.STROLLS, 160 + rnd(160));
        goal = spot(me.walker.cell(), 6);
        if (goal == null) { sit(t, 160 + rnd(200)); }
    }
    private void sit(int t, int ticks) { begin(Does.SITS, ticks); pose(SIT); }
    private void sits(int t) {
        me.doing = Slaves.t("počiva", "rests");
        me.walker.stand();
        if (chain != null) { return; }
        if (t > until && energy > 25 || energy > 96) { works(); say("back", 0.25F + 0.4F * talks); return; }
        if (t % 60 == 0) { chat(t); }
    }

    /** Somebody he likes, near, who can spare a moment. */
    private Life company() {
        Life best = null;
        double low = 14 * 14;
        for (Worker o : me.crew.workers) {
            if (o == me || o.life() == null) { continue; }
            Life l = o.life();
            if (l.chain != null || l.does == Does.SLEEPS || l.does == Does.FLEES || l.does == Does.EATS || Math.abs(o.npc.posY - npc.posY) > 3 || l.does == Does.WORKS && (l.hurry > l.now() || l.now() < l.nextBreak - 500)) { continue; }
            double d = o.npc.getDistanceSq(npc) - 60 * liking(l);
            if (d < low) { low = d; best = l; }
        }
        return best != null && chance(0.3F + 0.6F * social) ? best : null;
    }
    private double liking(Life o) { return Math.floorMod(npc.getUniqueID().getLeastSignificantBits() ^ o.npc.getUniqueID().getLeastSignificantBits(), 100) / 100.0; }

    private void strolls(int t) {
        me.doing = does == Does.VISITS ? Slaves.t("klepeta", "chats") : Slaves.t("se sprehaja", "strolls");
        if (chain != null) { me.walker.halt(); me.walker.stand(); return; }
        if (t > until) { works(); return; }
        if (goal != null && me.walker.near(goal, 0.9, false) == Walker.Go.MOVING) { return; }
        me.walker.halt();
        me.walker.stand();
        if (friend != null) {
            if (friend.npc.getDistanceSq(npc) > 25) { friend = null; until = Math.min(until, t + 40); return; }
            look(friend.npc, 20);
            if (friend.does == Does.WORKS && friend.may()) { friend.begin(Does.STROLLS, 300); friend.goal = null; }
            if (friend.does != Does.WORKS) { Life f = friend; friend = null; start(f, t); }
        } else if (goal != null) { goal = null; until = Math.min(until, t + 60 + rnd(80)); }
    }

    private BlockPos spot(BlockPos c, int r) {
        for (int i = 0; i < 14; i++) {
            BlockPos p = c.add(rnd(2 * r + 1) - r, 0, rnd(2 * r + 1) - r);
            if (p.distanceSq(c) < 2 || !npc.world.isBlockLoaded(p)) { continue; }
            for (int y = 1; y >= -1; y--) { BlockPos q = p.up(y); if (Floor.stands(npc.world, q) && Floor.kind(npc.world, q) == Floor.OPEN && !(npc.world.getBlockState(q.down()).getBlock() instanceof BlockScaffold) && free(q)) { return q; } }
        }
        return null;
    }
    private boolean free(BlockPos q) { return npc.world.getEntitiesWithinAABB(EntityLivingBase.class, new AxisAlignedBB(q).shrink(0.2)).isEmpty(); }

    // ---- words

    /** A line over his head, not in the chat. */
    void say(String pool, float p) {
        if (!chance(p)) { return; }
        boolean was = Slaves.tongue(me.crew);
        String s;
        try { s = Phrases.line(book(), pool, woman, npc.getRNG()); } finally { Slaves.foreign = was; }
        if (s != null) { speak(s); }
    }
    private String book() { return me.crew.estate == null ? "" : me.crew.estate.phrases; }
    void speak(String s) {
        noppes.npcs.controllers.data.Line l = new noppes.npcs.controllers.data.Line(s);
        l.hideText = true;
        for (EntityPlayer p : npc.world.playerEntities) { if (p instanceof net.minecraft.entity.player.EntityPlayerMP && p.getDistanceSq(npc) < 20 * 20) { npc.say(p, l); } }
    }
    private void chat(int t) {
        if (chain != null || t - lastTalk < 300 || !chance(0.25F + 0.5F * social)) { return; }
        for (Worker o : me.crew.workers) {
            Life l = o == me ? null : o.life();
            if (l != null && l.chain == null && (l.does == Does.SITS || l.does == Does.FIRE && l.stay > 0 || l.does == Does.STROLLS) && l.npc.getDistanceSq(npc) < 20) { start(l, t); return; }
        }
    }
    private void start(Life o, int t) {
        if (chain != null || o.chain != null) { return; }
        chain = o.chain = Phrases.talk(book(), npc.getRNG());
        if (chain == null) { o.chain = null; return; }
        leads = true; o.leads = false;
        friend = o; o.friend = this;
        line = 0; lineAt = t + 10;
        until = Math.max(until, t + 100); o.until = Math.max(o.until, o.now() + 100);
    }
    private void talk(int t) {
        Life o = friend;
        if (o == null || o.chain != chain || !o.npc.isEntityAlive() || o.npc.getDistanceSq(npc) > 49) { hush(); return; }
        if (t < lineAt) {
            // The one who speaks uses his hands.
            Life who = line > 0 && chain.get(line - 1).who == 1 ? o : this, to = who == this ? o : this;
            who.look(to.npc, 10); to.look(who.npc, 10);
            if (line > 0 && (lineAt - t) % 17 == 0 && lineAt - t > 20 && who.chance(0.5F)) { who.npc.swingArm(net.minecraft.util.EnumHand.MAIN_HAND); }
            return;
        }
        if (line >= chain.size()) {
            mood = Math.min(100, mood + 3); o.mood = Math.min(100, o.mood + 3);
            lastTalk = t; o.lastTalk = o.now();
            hush();
            until = Math.min(until, t + 30);
            return;
        }
        Phrases.Said s = chain.get(line++);
        Life who = s.who == 1 ? o : this, to = who == this ? o : this;
        who.speak(s.say(who.woman, to.woman));
        lineAt = t + Math.max(45, Math.min(110, 30 + s.length() * 2));
        until = Math.max(until, lineAt + 20); o.until = Math.max(o.until, o.now() + lineAt - t + 20);
    }
    private void hush() {
        if (chain == null) { friend = null; return; }
        chain = null;
        if (friend != null && friend.chain != null && friend.friend == this) { friend.chain = null; friend.friend = null; }
        friend = null;
        leads = false;
    }

    // ---- food

    private ItemStack bite = ItemStack.EMPTY;
    /** He has his meal in the hand and only looks for a place to sit down with it. */
    private boolean served;
    private void meal() {
        begin(Does.EATS, 2400);
        served = false;
        goal = me.crew.store.food() ? me.crew.store.nearest(me.walker.cell()) : null;
        say("lunch", 0.7F);
    }
    private void eats(int t) {
        me.doing = Slaves.t("jé", "eats");
        if (goal != null) {
            if (!served) {
                if (t < until - 1200 && me.walker.near(goal, 2.3, false) == Walker.Go.MOVING) { return; }
                served = true;
                bite = me.walker.cell().distanceSq(goal) < 12 ? me.crew.store.bite() : ItemStack.EMPTY;
                goal = spot(goal, 4);
                until = t + 1100;
            }
            if (goal != null && t < until - 700 && me.walker.near(goal, 0.9, false) == Walker.Go.MOVING) { return; }
            goal = null;
        }
        if (me.walker.moving()) { me.walker.halt(); }
        me.walker.stand();
        // M50: nothing in the chests and nobody who pities him: back to work with an empty belly.
        if (bite.isEmpty() && starves()) { eatUntil = t; mood = Math.max(0, mood - 6); say("empty", 1); works(); return; }
        if (npc.currentAnimation != SIT) {
            pose(SIT);
            eatUntil = t + 70 + rnd(40);
            until = eatUntil + 200;
        }
        ItemStack s = bite.isEmpty() ? new ItemStack(Items.BREAD) : bite;
        if (t < eatUntil) {
            me.show(s);
            if (t % 5 == 0) {
                npc.swingArm(net.minecraft.util.EnumHand.MAIN_HAND);
                npc.world.playSound(null, npc.posX, npc.posY, npc.posZ, SoundEvents.ENTITY_GENERIC_EAT, SoundCategory.NEUTRAL, 0.4F, 0.9F + rnd(20) / 100F);
                double a = Math.toRadians(npc.rotationYawHead);
                ((WorldServer) npc.world).spawnParticle(EnumParticleTypes.ITEM_CRACK, npc.posX - Math.sin(a) * 0.35, npc.posY + 0.95, npc.posZ + Math.cos(a) * 0.35, 3, 0.05, 0.05, 0.05, 0.03, net.minecraft.item.Item.getIdFromItem(s.getItem()), s.getMetadata());
            }
            return;
        }
        // Food from the chest makes him glad; his own dry crust only keeps him going.
        if (bite.isEmpty()) { food = Math.max(food, 55); mood = Math.max(0, mood - 2); }
        else { food = 100; mood = Math.min(100, mood + 6 + ((ItemFood) bite.getItem()).getHealAmount(bite)); npc.heal(4); }
        bite = ItemStack.EMPTY;
        me.show(ItemStack.EMPTY);
        does = Does.SITS;
        until = t + 100 + rnd(160);
    }
    /** From somebody's hand: the best of gifts. */
    boolean fed(ItemStack s, EntityPlayer by) {
        if (!(s.getItem() instanceof ItemFood) || food > 97 && mood > 90) { return false; }
        food = Math.min(100, food + 12 * ((ItemFood) s.getItem()).getHealAmount(s));
        mood = Math.min(100, mood + 12);
        npc.heal(6);
        look(by, 50);
        npc.world.playSound(null, npc.posX, npc.posY, npc.posZ, SoundEvents.ENTITY_PLAYER_BURP, SoundCategory.NEUTRAL, 0.4F, 1.1F);
        ((WorldServer) npc.world).spawnParticle(EnumParticleTypes.HEART, npc.posX, npc.posY + 2, npc.posZ, 3, 0.3, 0.2, 0.3, 0);
        say("thanks", 1);
        return true;
    }

    // ---- the evening and the night

    /** To the fire, when there is a place for one. */
    private boolean fireside() {
        if (npc.world.isRaining() || me.crew.camp() == null) { return false; }
        begin(Does.FIRE, 3000);
        goal = null;
        return true;
    }
    private void fire(int t) {
        BlockPos f = me.crew.camp();
        me.doing = Slaves.t("sedi ob ognju", "sits by the fire");
        if (f == null || night() || npc.world.isRaining() || !dusk()) { if (chain == null) { pose(NORMAL); if (dusk()) { lie(); } else { works(); } } return; }
        if (stay == 0) {
            if (goal == null) { goal = seat(f); if (goal == null) { goal = spot(f, 4); } if (goal == null) { lie(); return; } }
            Walker.Go g = me.reach(goal, 0.9);
            if (g == Walker.Go.MOVING) { return; }
            if (g == Walker.Go.FAILED) { lie(); return; }
            stay = t;
            npc.rotationYaw = npc.rotationYawHead = npc.renderYawOffset = (float) (MathHelper.atan2(f.getZ() + 0.5 - npc.posZ, f.getX() + 0.5 - npc.posX) * 57.29577951308232) - 90;
            pose(SIT);
            me.crew.light(npc.world);
        }
        me.walker.stand();
        int sung = me.crew.song(this);
        if (sung == 1) { music(t, f); }
        else if (sung > 1 && chain == null) {
            // Some cannot sit still when there is music.
            boolean up = cheer > 0.55F && mood > 45 && (t / 400 + npc.getEntityId()) % 3 == 0;
            pose(up ? DANCE : SIT);
            if (!up && t % 20 == 0 && chance(0.4F)) { npc.swingArm(net.minecraft.util.EnumHand.MAIN_HAND); }
        } else if (chain == null && npc.currentAnimation != SIT) { pose(SIT); }
        if (t % 20 == 0) { mood = Math.min(100, mood + 0.08F); if (t % 60 == 0 && sung == 0) { chat(t); } }
    }
    /** A place in the ring around the fire. */
    private BlockPos seat(BlockPos f) {
        int first = rnd(16);
        for (int r = 0; r < 3; r++) { for (int i = 0; i < 16; i++) {
            double a = (first + i) * Math.PI / 8, d = 2.3 + r * 1.2;
            BlockPos p = Floor.near(npc.world, new BlockPos(f.getX() + 0.5 + Math.cos(a) * d, f.getY(), f.getZ() + 0.5 + Math.sin(a) * d), 0);
            if (p == null || Math.abs(p.getY() - f.getY()) > 1 || p.distanceSq(f) < 3 || Floor.kind(npc.world, p) != Floor.OPEN) { continue; }
            boolean taken = false;
            for (Worker o : me.crew.workers) { Life l = o.life(); taken |= l != null && l != this && (l.does == Does.FIRE || l.does == Does.SLEEPS) && p.equals(l.goal); }
            if (!taken) { return p; }
        } }
        return null;
    }
    private static final int[][] SONGS = {{0, 3, 5, 7, 5, 3, 0, -1, 0, 3, 5, 10, 7, -1, 7, 5, 3, 5, 3, 0, -2, 0, -1, -1}, {12, 10, 7, -1, 7, 5, 7, -1, 5, 3, 5, 7, 3, 0, 0, -1, 3, 5, 7, 10, 12, 10, 7, -1}, {0, 0, 7, 7, 9, 9, 7, -1, 5, 5, 4, 4, 2, 2, 0, -1, 7, 5, 4, 2, 0, -1, -1, -1}};
    /** A tune on a home-made harp: a verse, a pause, another verse. */
    private void music(int t, BlockPos f) {
        me.doing = Slaves.t("igra ob ognju", "plays by the fire");
        int beat = t / 6;
        if (t % 6 != 0 || beat / 48 % 3 == 2) { return; }
        int[] s = SONGS[Math.floorMod(npc.getUniqueID().hashCode() + beat / 144, SONGS.length)];
        int n = s[beat % s.length];
        if (n == -1) { return; }
        npc.world.playSound(null, npc.posX, npc.posY + 1, npc.posZ, SoundEvents.BLOCK_NOTE_GUITAR, SoundCategory.NEUTRAL, 0.7F, (float) Math.pow(2, (n - 2) / 12.0));
        if (beat % 4 == 0) { npc.world.playSound(null, npc.posX, npc.posY + 1, npc.posZ, SoundEvents.BLOCK_NOTE_BASS, SoundCategory.NEUTRAL, 0.4F, (float) Math.pow(2, (s[0] - 5) / 12.0)); }
        npc.swingArm(net.minecraft.util.EnumHand.MAIN_HAND);
        ((WorldServer) npc.world).spawnParticle(EnumParticleTypes.NOTE, npc.posX, npc.posY + 1.7, npc.posZ, 0, (n + 12) / 24.0, 0.0, 0.0, 1.0);
    }

    private void lie() {
        begin(Does.SLEEPS, 14000);
        lost = 0;
        bed = me.crew.bed(this, bed);
        goal = bed;
        if (goal == null) { BlockPos f = me.crew.camp(); goal = f == null ? null : seat(f); }
        if (goal == null) { BlockPos h = me.crew.home(); goal = h == null ? me.walker.cell() : spot(h, 7); }
        if (goal == null) { goal = me.walker.cell(); }
        say("night", 0.3F);
    }
    BlockPos ownBed() { return bed; }
    private void sleeps(int t) {
        me.doing = stay == 0 ? Slaves.t("gre spat", "goes to bed") : Slaves.t("spi", "sleeps");
        if (!night() && !dusk() || !days()) {
            boolean good = stay != 0 && goal != null && goal.equals(bed);
            rise();
            works();
            mood = Math.min(100, mood + (good ? 8 : 1));
            say(good ? "morning" : "stiff", 0.6F);
            return;
        }
        if (stay != 0) {
            me.walker.stand();
            if (npc.currentAnimation != LIE) { pose(LIE); }
            if (t % 80 == 0 && chance(0.35F)) { npc.world.playSound(null, npc.posX, npc.posY, npc.posZ, SoundEvents.ENTITY_PLAYER_BREATH, SoundCategory.NEUTRAL, 0.25F, 0.55F); }
            return;
        }
        // No way at the moment, from down in the mine perhaps: a moment's thought, then the fire instead of the bed.
        if (t < lost) { me.walker.stand(); return; }
        boolean mine = goal.equals(bed);
        Walker.Go g = t < until - 12600 ? me.reach(goal, mine ? 1.9 : 0.9) : Walker.Go.FAILED;
        if (g == Walker.Go.MOVING) { return; }
        if (g == Walker.Go.FAILED && t < until - 12600) {
            BlockPos f = me.crew.camp(), h = me.crew.home(), s = f != null ? seat(f) : h != null ? spot(h, 7) : null;
            if (s != null) { goal = s; }
            lost = t + 100;
            return;
        }
        stay = t;
        me.walker.halt();
        if (mine && g == Walker.Go.THERE) {
            net.minecraft.block.state.IBlockState s = npc.world.getBlockState(goal);
            if (s.getBlock() instanceof net.minecraft.block.BlockBed) {
                net.minecraft.util.EnumFacing d = s.getValue(net.minecraft.block.BlockBed.FACING);
                npc.ais.orientation = d == net.minecraft.util.EnumFacing.SOUTH ? 90 : d == net.minecraft.util.EnumFacing.WEST ? 0 : d == net.minecraft.util.EnumFacing.NORTH ? 270 : 180;
                from = me.walker.cell();
                npc.setPosition(goal.getX() + 0.5 + d.getFrontOffsetX() * 0.5, goal.getY() + 0.57, goal.getZ() + 0.5 + d.getFrontOffsetZ() * 0.5);
            } else { bed = null; }
        } else { npc.ais.orientation = rnd(4) * 90; }
        npc.updateClient = true;
        pose(LIE);
    }
    private BlockPos from;
    private int lost;
    /** Out of the bed, onto the floor beside it. */
    private void rise() {
        pose(NORMAL);
        if (from != null) { npc.setPosition(from.getX() + 0.5, Floor.stands(npc.world, from) ? Floor.height(npc.world, from) : from.getY(), from.getZ() + 0.5); from = null; }
    }

    // ---- what happens to him

    private void fear(int t) {
        if (does == Does.FLEES || t - lastFear < 200) { return; }
        EntityLivingBase bad = null;
        for (EntityLivingBase e : npc.world.getEntitiesWithinAABB(EntityLivingBase.class, npc.getEntityBoundingBox().grow(does == Does.SLEEPS ? 4 : 7, 3, does == Does.SLEEPS ? 4 : 7), e -> e instanceof IMob && e.isEntityAlive())) { if (npc.canEntityBeSeen(e) && (bad == null || e.getDistanceSq(npc) < bad.getDistanceSq(npc))) { bad = e; } }
        if (bad != null) { run(t, bad); }
    }
    private void run(int t, Entity from) {
        if (does == Does.WORKS && !Floor.stands(npc.world, me.walker.cell())) { return; }
        lastFear = t;
        if (does == Does.SLEEPS) { rise(); }
        hush();
        pose(NORMAL);
        begin(Does.FLEES, 120 + (int) (80 * (1 - courage)));
        BlockPos h = me.crew.home();
        double dx = npc.posX - from.posX, dz = npc.posZ - from.posZ, d = Math.max(0.1, Math.sqrt(dx * dx + dz * dz));
        BlockPos p = new BlockPos(npc.posX + dx / d * 14, npc.posY, npc.posZ + dz / d * 14);
        goal = npc.world.isBlockLoaded(p) ? new BlockPos(p.getX(), Floor.ground(npc.world, p.getX(), p.getZ()), p.getZ()) : h;
        if (goal == null || h != null && h.distanceSq(npc.posX, npc.posY, npc.posZ) > 100 && h.distanceSq(from.posX, from.posY, from.posZ) > h.distanceSq(npc.posX, npc.posY, npc.posZ)) { goal = h == null ? me.walker.cell() : h; }
        me.doing = Slaves.t("beži!", "runs away!");
        say("danger", 0.7F);
    }
    /** Struck: by his master he hurries for a while and likes him less, from others he runs. */
    void struck(Entity by) {
        int t = now();
        mood = Math.max(0, mood - 9);
        if (does == Does.SLEEPS) { rise(); }
        if (by instanceof EntityPlayer && (me.crew.estate == null || me.crew.estate.lorded)) { hurry(200); look(by, 25); say("whipped", 0.8F); }
        else if (by != null) { run(t, by); }
    }
    // ---- M50: under somebody's eye

    private int bow, minded;
    private boolean starves() { return me.crew.estate != null && me.crew.estate.hunger; }
    /** He has sat down, strolls or talks while others work. */
    boolean slacks() { return bow <= now() && clock() < 11800 && (does == Does.SITS && energy > 25 || does == Does.STROLLS || does == Does.VISITS); }
    /** The one they fear comes by: whoever idles is on his feet at once, the others bend lower over their work. */
    private void watched(int t) {
        EntityLivingBase b = me.crew.estate == null ? null : me.crew.estate.boss;
        if (b == null || does == Does.SLEEPS || does == Does.EATS || !b.isEntityAlive() || b.world != npc.world || b.getDistanceSq(npc) > 64 || t < minded) { return; }
        if (slacks()) { if (npc.canEntityBeSeen(b)) { minded = t + 300; works(); look(b, 40); hurry(300); say("feared", 0.8F); } return; }
        if (does != Does.WORKS || !chance(0.12F)) { return; }
        minded = t + 500;
        look(b, 25);
        say("near", 0.5F);
    }
    /** Called to order, or praised, by the one who stands over them. */
    void told(Entity by, String pool, boolean hard) {
        int t = now();
        if (does == Does.SLEEPS) { return; }
        if (does != Does.WORKS) { works(); }
        look(by, 45);
        minded = t + 400;
        if (hard) { mood = Math.max(0, mood - 4); if (me.op == null && Floor.stands(npc.world, me.walker.cell())) { me.walker.halt(); pose(BOW); bow = t + 34; } hurry(900); nextBreak = Math.max(nextBreak, t + 900); }
        else { mood = Math.min(100, mood + 5); }
        say(pool, 1);
    }
    /** Bread out of the hand of the one who leads them. */
    void given(ItemStack s, Entity by) {
        food = Math.min(100, food + 14 * ((ItemFood) s.getItem()).getHealAmount(s));
        mood = Math.min(100, mood + 10);
        look(by, 50);
        npc.world.playSound(null, npc.posX, npc.posY, npc.posZ, SoundEvents.ENTITY_GENERIC_EAT, SoundCategory.NEUTRAL, 0.6F, 1);
        say("thanks", 1);
    }
    void hurry(int ticks) { hurry = Math.max(hurry, now() + ticks); if (does == Does.SLEEPS) { rise(); } if (does != Does.WORKS) { works(); } }
    /** An order: up, a look, and an answer in the mood he is in. */
    void heard(EntityPlayer by) {
        if (does == Does.SLEEPS) { rise(); }
        if (does != Does.WORKS) { works(); }
        nextBreak = now() + rest();
        if (by != null && by.getDistanceSq(npc) < 400) { look(by, 30); say(mood > 62 ? "ack_good" : mood < 35 || energy < 25 ? "ack_bad" : "ack_ok", 0.35F + 0.5F * talks); }
    }
    void quit() { hush(); if (does == Does.SLEEPS) { rise(); } pose(NORMAL); does = Does.WORKS; }
    boolean sleeps() { return does == Does.SLEEPS; }
    boolean byFire() { return does == Does.FIRE && stay != 0; }

    String text() { return does + (chain == null ? "" : " talks") + " energy " + (int) energy + " food " + (int) food + " mood " + (int) mood + String.format(java.util.Locale.ROOT, " pace %.2f", pace()); }
}
