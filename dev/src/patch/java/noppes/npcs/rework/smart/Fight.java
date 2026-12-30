package noppes.npcs.rework.smart;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.boss.EntityDragon;
import net.minecraft.entity.monster.EntityBlaze;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.monster.EntityGhast;
import net.minecraft.entity.monster.EntityPigZombie;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.BlockPos;
import noppes.npcs.entity.EntityNPCInterface;

/** Fighting like a player: full swings, falling blows, circling, the shield up in between, the bow at range, away from creepers and out when it goes badly. */
final class Fight {
    private final Mind m;
    private final EntityNPCInterface npc;
    private EntityLivingBase target;
    /** Whom the act wants dead. */
    private EntityLivingBase prey;
    private int preyHit, side = 1, sideUntil, seenAt, jumpAt;
    private BlockPos chase;
    private boolean fleeing;
    private int fleeUntil, fleeTurn;
    private BlockPos[] from = {};
    private final Map<Integer, Integer> grudges = new HashMap<Integer, Integer>();
    private final Map<Integer, Integer> hopeless = new HashMap<Integer, Integer>();
    private List<EntityLivingBase> threats = new ArrayList<EntityLivingBase>();
    /** While he hides, he lets strangers pass and only strikes back. */
    boolean quiet;
    /** An assassin in the middle of his strike does not run at the first wound. */
    boolean committed;

    Fight(Mind m) { this.m = m; this.npc = m.npc; }

    void clear() { target = prey = null; fleeing = false; threats.clear(); grudges.clear(); npc.setAttackTarget(null); }
    boolean busy() { return target != null || fleeing; }
    boolean fleeing() { return fleeing; }
    EntityLivingBase target() { return target; }
    String text() { return (fleeing ? "beg pred " : "") + (target == null ? "" : target.getName()); }
    int threats() { return threats.size(); }

    /** Slaves, dogs and horses of his lord: he never raises his hand against them. */
    private boolean lords(EntityLivingBase e) { return e instanceof net.minecraft.entity.IEntityOwnable && m.team != null && m.team.giver != null && m.team.giver.equals(((net.minecraft.entity.IEntityOwnable) e).getOwnerId()); }

    void hitBy(EntityLivingBase e) {
        if (e instanceof EntityNPCInterface && Teams.friends(npc, (EntityNPCInterface) e)) { return; }
        if (e instanceof EntityPlayer && ((EntityPlayer) e).capabilities.disableDamage || lords(e)) { return; }
        boolean first = !grudges.containsKey(e.getEntityId());
        grudges.put(e.getEntityId(), npc.ticksExisted);
        if (first && m.team != null && (e instanceof EntityPlayer || e instanceof EntityNPCInterface)) {
            m.talk.on("attacked", e.getName());
            // Friends nearby stand up for him.
            for (Mind f : m.team.live) { if (f != m && f.npc.world == npc.world && f.npc.getDistanceSq(npc) < 32 * 32) { f.fight.grudges.put(e.getEntityId(), f.npc.ticksExisted); } }
        }
    }

    /** The act wants this one dead. Goes on until he is, or it is hopeless. */
    void hunt(EntityLivingBase e) { if (prey != e) { prey = e; preyHit = npc.ticksExisted; } }
    /** A blow that went home. */
    /** How many he has brought down himself since he woke. */
    int kills;
    void hit(EntityLivingBase t) { preyHit = blowAt = npc.ticksExisted; if (!t.isEntityAlive() || t.getHealth() <= 0) { kills++; m.talk.on("kill", t.getName()); } }
    boolean hunting(EntityLivingBase e) { return prey == e && e != null; }
    void leave() { prey = null; }
    /** Called away: whoever is not at his throat is let go. */
    void drop() { prey = null; if (target != null) { hopeless.put(target.getEntityId(), npc.ticksExisted); npc.setRevengeTarget(null); target = null; } }
    boolean hopeless(Entity e) { Integer t = hopeless.get(e.getEntityId()); return t != null && npc.ticksExisted - t < 2400; }

    List<EntityLivingBase> around() { return threats; }
    /** Whether something is after him. */
    boolean watched() { for (EntityLivingBase e : threats) { if (e instanceof IMob) { return true; } } return false; }

    private void scan() {
        List<EntityLivingBase> l = new ArrayList<EntityLivingBase>();
        for (EntityLivingBase e : npc.world.getEntitiesWithinAABB(EntityLivingBase.class, npc.getEntityBoundingBox().grow(24, 10, 24))) {
            if (e == npc || !e.isEntityAlive() || e instanceof EntityDragon || lords(e)) { continue; }
            double d = npc.getDistanceSq(e);
            boolean mine = e instanceof EntityLiving && ((EntityLiving) e).getAttackTarget() == npc;
            Integer g = grudges.get(e.getEntityId());
            boolean foe = g != null && npc.ticksExisted - g < 300;
            if (e instanceof EntityNPCInterface) { if (Teams.friends(npc, (EntityNPCInterface) e) || ((EntityNPCInterface) e).isKilled() || !mine && !foe && !m.team.war.against(m, e) && !noppes.npcs.rework.village.Villages.foe(npc, e)) { continue; } }
            else if (e instanceof EntityPlayer) { if (!foe && !m.team.war.against(m, e) && !noppes.npcs.rework.village.Villages.foe(npc, e) || ((EntityPlayer) e).capabilities.disableDamage) { continue; } }
            else if (!mine && !foe) {
                if (!(e instanceof IMob) || d > 64 || quiet) { continue; }
                if (e instanceof EntityPigZombie && !((EntityPigZombie) e).isAngry() || e instanceof EntityEnderman && !((EntityEnderman) e).isScreaming()) { continue; }
            }
            if (hopeless(e) && !(e instanceof EntityCreeper) && (d > 9 || g == null || g < hopeless.get(e.getEntityId()) || !m.hands.sees(e))) { continue; }
            if (d > 16 && !m.hands.sees(e)) { continue; }
            l.add(e);
        }
        threats = l;
    }

    /** One tick of fighting. True when it took the tick. */
    boolean tick() {
        if (npc.ticksExisted % 8 == npc.getEntityId() % 8) { scan(); }
        if (prey != null) {
            if (!prey.isEntityAlive() || prey.isDead || prey.world != npc.world) { if (!prey.isEntityAlive()) { m.kills++; } prey = null; }
            else if (npc.ticksExisted - preyHit > 500) { noppes.npcs.LogWriter.info("RWSMART " + npc.getName() + " gives up on " + prey.getName() + " at " + new BlockPos(prey) + " from " + new BlockPos(npc) + " " + m.body.state()); hopeless.put(prey.getEntityId(), npc.ticksExisted); prey = null; }
        }
        EntityLivingBase best = null;
        double low = Double.MAX_VALUE;
        for (int i = threats.size() - 1; i >= 0; i--) {
            EntityLivingBase e = threats.get(i);
            if (!e.isEntityAlive() || e.world != npc.world) { threats.remove(i); continue; }
            double d = npc.getDistanceSq(e) * (e instanceof EntityCreeper ? 0.6 : 1) * (e == target ? 0.6 : 1);
            if (d < low) { low = d; best = e; }
        }
        if (prey != null && (best == null || committed || low > 9 && npc.getDistanceSq(prey) < 400)) { best = prey; }
        if ("harry".equals(m.role().soul)) {
            prey = null;
            npc.setAttackTarget(null);
            npc.setRevengeTarget(null);
            if (best == null) {
                if (fleeing) { m.body.halt(); }
                target = null;
                fleeing = false;
                return false;
            }
            if (target != best || npc.ticksExisted % 40 == 0) { fleeTurn++; from = places(); }
            target = best;
            fleeing = true;
            if (!npc.isRiding() && !m.deck.aboard() && m.body.away(26, "escape" + fleeTurn, from) != Body.Way.MOVING) {
                back(best, true);
            }
            return true;
        }
        EntityLivingBase was = target;
        target = best;
        if (was != best) { blowAt = npc.ticksExisted; m.hands.draw = 0; chase = null; seenAt = npc.ticksExisted; if (npc.getAttackTarget() != best) { npc.setAttackTarget(best); } }
        double hp = npc.getHealth() / npc.getMaxHealth();
        if (!fleeing && target != null && target != prey | hp < 0.3 && hp < m.persona().retreat * (committed ? 0.6 : 1) && dangerous()) { fleeing = true; fleeUntil = npc.ticksExisted + 300; from = places(); fleeTurn++; m.talk.on("flee", target.getName()); }
        if (!fleeing && target != null && hp < (blazes() || npc.isBurning() ? 0.75 : m.armour() < 10 ? 0.7 : 0.5) && npc.ticksExisted > nextHut && npc.onGround && archers()) { fleeing = true; fleeUntil = npc.ticksExisted + 300; from = places(); fleeTurn++; }
        if (hut != null || fleeing && npc.onGround && !npc.isRiding() && !m.deck.aboard() && npc.ticksExisted > nextHut && archers()) { if (hut(hp)) { return true; } }
        if (fleeing) { return flee(hp); }
        if (target == null) { m.hands.guard(false); return false; }
        fight(target);
        return true;
    }

    private final java.util.Map<Integer, Integer> burning = new java.util.HashMap<Integer, Integer>();
    /** How long this one has been on fire. */
    private int hot(Entity e, boolean on) {
        if (!on) { burning.remove(e.getEntityId()); return 0; }
        Integer s = burning.get(e.getEntityId());
        if (s == null) { if (burning.size() > 30) { burning.clear(); } burning.put(e.getEntityId(), s = npc.ticksExisted); }
        return npc.ticksExisted - s;
    }

    // ---- walled in

    private List<BlockPos> hut;
    private int nextHut, hutFrom, hutFails, hutLaid;

    /** Their fire burns on under the armour: two hits are half his life. */
    private boolean blazes() { for (EntityLivingBase e : threats) { if (e instanceof EntityBlaze && npc.getDistanceSq(e) < 30 * 30) { return true; } } return false; }

    /** Running does not help against those who shoot, or fly after him. */
    private boolean archers() {
        boolean yes = false;
        for (EntityLivingBase e : threats) { double d = npc.getDistanceSq(e); if (e instanceof EntityCreeper && d < 100) { return false; } yes |= d < 40 * 40 && (e instanceof EntityBlaze || e instanceof net.minecraft.entity.monster.AbstractSkeleton || e instanceof EntityGhast); }
        return yes && m.pack.count(Know::filler) >= 10 && (m.pack.has(Know::edible) || m.hunger.food >= 18);
    }

    /** A wall round himself in a second or two, a meal inside, and out again when he is well. */
    private boolean hut(double hp) {
        BlockPos f = new BlockPos(npc.posX, npc.posY + 0.2, npc.posZ);
        // Pushed off the spot before the first stone stands: then here.
        if (hut != null && hutLaid == 0 && !hut.get(hut.size() - 1).equals(f.up(2)) && npc.onGround) { hut = null; }
        if (hut == null) {
            if (hutLaid != 0 || npc.ticksExisted - hutFrom > 60) { hutFrom = npc.ticksExisted; m.talk.on("flee", target == null ? "" : target.getName()); }
            hutLaid = 0;
            hut = new ArrayList<BlockPos>();
            // First the side the arrows come from.
            EntityLivingBase foe = target;
            double low = 1e9;
            for (EntityLivingBase e : threats) { double d = npc.getDistanceSq(e); if (d < low && !(e instanceof EntityCreeper)) { low = d; foe = e; } }
            final double fx = foe == null ? 0 : foe.posX - npc.posX, fz = foe == null ? 0 : foe.posZ - npc.posZ;
            List<net.minecraft.util.EnumFacing> sides = new ArrayList<net.minecraft.util.EnumFacing>(java.util.Arrays.asList(net.minecraft.util.EnumFacing.HORIZONTALS));
            sides.sort(java.util.Comparator.comparingDouble(d -> -d.getFrontOffsetX() * fx - d.getFrontOffsetZ() * fz));
            for (net.minecraft.util.EnumFacing d : sides) { hut.add(f.offset(d)); hut.add(f.offset(d).up()); }
            hut.add(f.north().up(2));
            hut.add(f.up(2));
            hutFails = 0;
        }
        int age = npc.ticksExisted - hutFrom;
        if (!hut.get(hut.size() - 1).equals(f.up(2)) && npc.onGround || hutFails > 12 || age > 900) { return leaveHut(false); }
        m.hands.guard(false);
        m.hands.draw = 0;
        if (Math.abs(npc.posX - f.getX() - 0.5) > 0.17 || Math.abs(npc.posZ - f.getZ() - 0.5) > 0.17) { m.body.toward(f.getX() + 0.5, f.getZ() + 0.5, false); if (age < 16) { return true; } }
        else if (m.body.moving()) { m.body.halt(); }
        for (int y = 0; y < 2; y++) { if (npc.world.getBlockState(f.up(y)).getBlock() == net.minecraft.init.Blocks.FIRE) { m.hands.dig(f.up(y)); return true; } }
        for (BlockPos p : hut) {
            if (!npc.world.getBlockState(p).getBlock().isReplaceable(npc.world, p) || p.getY() == f.getY() + 2 && !p.equals(f.up(2)) && !npc.world.getBlockState(f.up(2)).getBlock().isReplaceable(npc.world, f.up(2))) { continue; }
            if (npc.ticksExisted % 3 == 0 && (!m.rules.mayPlace(p) || !m.hands.place(p, Know::filler))) { hutFails++; } else if (npc.ticksExisted % 3 == 0) { hutLaid++; }
            return true;
        }
        // Closed. Nobody gets at him here.
        if (m.hunger.wants(m)) { m.hunger.eat(m); return true; }
        if (hp > 0.9 || age > 700 || m.hunger.food < 18 && !m.pack.has(Know::edible)) { return leaveHut(true); }
        return true;
    }

    private boolean leaveHut(boolean well) { hut = null; hutLaid = 1; nextHut = npc.ticksExisted + (well ? 100 : 400); if (well) { fleeing = false; } return false; }

    private boolean dangerous() {
        double sum = 0;
        for (EntityLivingBase e : threats) { sum += e instanceof EntityPlayer || e instanceof EntityNPCInterface ? 6 : e instanceof IMob ? 3 : 0.5; }
        return sum * (20 - Math.min(18, m.armour())) / 20 > npc.getHealth() * 0.25;
    }

    private BlockPos[] places() { List<BlockPos> l = new ArrayList<BlockPos>(); for (EntityLivingBase e : threats) { if (l.size() < 5) { l.add(new BlockPos(e)); } } if (l.isEmpty()) { l.add(new BlockPos(npc)); } return l.toArray(new BlockPos[0]); }

    private boolean flee(double hp) {
        // Up onto a roof, where they do not follow so soon.
        if (fleeUntil - npc.ticksExisted > 270 && target != null && npc.onGround) { double x = npc.posX - target.posX, z = npc.posZ - target.posZ, l = Math.max(0.1, Math.sqrt(x * x + z * z)); if (m.hop(new BlockPos(npc.posX + x / l * 22, npc.posY + 14, npc.posZ + z / l * 22), 10)) { return true; } }
        EntityLivingBase near = null;
        double low = Double.MAX_VALUE;
        for (EntityLivingBase e : threats) { double d = npc.getDistanceSq(e); if (d < low) { low = d; near = e; } }
        if (hp > 0.75 || npc.ticksExisted > fleeUntil || near == null && !m.pack.has(Know::edible)) { fleeing = false; m.body.halt(); return false; }
        if (npc.ticksExisted % 4 == 0 && low < 32 * 32 && m.burrow(false)) { return true; }
        if (near != null && low < 7 && !(near instanceof EntityCreeper)) { m.hands.look(near.posX, near.posY + 1, near.posZ); m.hands.strike(near); }
        if (low > 14 * 14 && m.hunger.wants(m)) { m.body.halt(); return m.hunger.eat(m); }
        if (low < 20 * 20 || near == null) {
            if (npc.ticksExisted % 60 == 0 && near != null) { from = places(); fleeTurn++; }
            if (m.body.away(26, "flee" + fleeTurn, from) != Body.Way.MOVING) { if (near == null || low > 400) { fleeing = false; return false; } from = places(); fleeTurn++; if (low < 9) { fight(near); } }
            return true;
        }
        return near != null;
    }

    // ---- blow by blow

    /** What he makes of the next blow: a falling one that hurts more, or one out of the run that throws back. */
    private boolean leap;
    private int blowAt, late, letGo, guardUntil, straightAt;
    private boolean straight;

    private void fight(EntityLivingBase t) {
        double d = Math.sqrt(npc.getDistanceSq(t)), gap = m.hands.gap(t);
        boolean sees = gap < 1.2 || m.hands.sees(t);
        if (sees) { seenAt = npc.ticksExisted; }
        boolean flier = t instanceof EntityBlaze || t instanceof EntityGhast || !t.onGround && t.posY - npc.posY > 3;
        if (m.saddle.mounted() ? m.saddle.fight(t, d, gap, sees) : d > 9 && !flier && m.saddle.arm(t, d)) { return; }
        // The creeper: one blow, then out of its reach; when it hisses, run.
        if (t instanceof EntityCreeper) {
            EntityCreeper c = (EntityCreeper) t;
            // A raised shield takes the whole blast, if he faces it.
            if (c.getCreeperState() > 0 && d < 5 && m.shield()) { m.hands.look(t.posX, t.posY + 1, t.posZ); m.hands.guard(true); back(t, false); return; }
            if (c.getCreeperState() > 0 && d < 6 || d < 3.4 && npc.ticksExisted < m.hands.nextBlow - 2) { m.hands.aim(t); m.hands.guard(d < 5 && c.getCreeperState() > 0); back(t, c.getCreeperState() > 0); return; }
        }
        // A blaze on fire throws after three seconds: behind the shield by then, facing it.
        if (m.shield()) {
            EntityLivingBase hot = null;
            for (EntityLivingBase e : threats) {
                if (!(e instanceof EntityBlaze) || !e.isEntityAlive()) { continue; }
                if (!((EntityBlaze) e).isCharged()) { hot(e, false); continue; }
                if (hot(e, true) > 38 && m.hands.sees(e) && (hot == null || npc.getDistanceSq(e) < npc.getDistanceSq(hot))) { hot = e; }
            }
            if (hot != null) {
                if (m.body.moving()) { m.body.halt(); }
                m.hands.draw = 0;
                m.hands.look(hot.posX, hot.posY + 0.8, hot.posZ);
                m.hands.guard(true);
                if (hot == t && gap <= 2.9 && npc.ticksExisted >= m.hands.nextBlow) { m.hands.guard(false); m.hands.strike(t); }
                return;
            }
        }
        if (sees && gap > 4 && m.yank(t, d)) { preyHit = npc.ticksExisted; return; }
        boolean shoots = m.pack.canShoot() && sees && d < 45 && (d > (flier ? 3.5 : 9) || t instanceof EntityCreeper && d > 5);
        if (shoots) {
            if (m.body.moving()) { m.body.halt(); }
            m.hands.guard(false);
            if (m.hands.shoot(t)) { preyHit = npc.ticksExisted; }
            if (d < 14 && !flier) { back(t, false); } else { circle(t, 10); }
            return;
        }
        m.hands.draw = 0;
        boolean level = Math.abs(t.posY - npc.posY) < 1.6;
        if (npc.ticksExisted - straightAt > 4) { straightAt = npc.ticksExisted; straight = level && d < 24 && sees && straight(t); }
        if (sees && gap <= 3.0 || straight && sees && level) { duel(t, d, gap); return; }
        // While the legs work their way, digging or building, the eyes are theirs.
        if (!m.body.moving()) { m.hands.look(t.posX, t.posY + t.getEyeHeight() * 0.9, t.posZ); }
        if (t instanceof EntitySkeleton || t instanceof EntityBlaze || t instanceof EntityPlayer) { m.hands.guard(sees && d < 16 && !m.body.moving()); } else { m.hands.guard(false); }
        // Out of straight reach: run after him properly.
        BlockPos at = new BlockPos(t);
        if (chase == null || chase.distanceSq(at) > (d > 20 ? 36 : 5) ) { chase = at; }
        Body.Way w = m.body.near(chase, flier ? 3 : 1);
        if (w == Body.Way.FAILED) { noppes.npcs.LogWriter.info("RWSMART " + npc.getName() + " cannot reach " + t.getName() + " at " + new BlockPos(t) + " from " + new BlockPos(npc) + ": " + m.body.why); hopeless.put(t.getEntityId(), npc.ticksExisted); if (t == prey) { prey = null; } threats.remove(t); target = null; }
        else if (w == Body.Way.THERE) { chase = null; if (npc.ticksExisted - seenAt > 200) { hopeless.put(t.getEntityId(), npc.ticksExisted); threats.remove(t); if (t == prey) { prey = null; } } }
    }

    /** Within a dash: the way a player fights with the sword. In at the right moment, a blow out of the run or out of a leap, out of reach while the arm recovers, never on a straight line. */
    private void duel(EntityLivingBase t, double d, double gap) {
        int now = npc.ticksExisted, skill = m.role().skill, rest = m.hands.nextBlow + late - now;
        // Face to face and yet no blow for so long: behind a pane, over a ledge, in a web. Let him be.
        if (now - blowAt > 160) { blowAt = now; hopeless.put(t.getEntityId(), now); threats.remove(t); if (t == prey) { prey = null; } return; }
        if (m.body.moving()) { m.body.halt(); }
        boolean on = m.hands.aim(t), falling = !npc.onGround && npc.motionY < 0 && !npc.isInWater(), wild = t instanceof EntityPlayer || t instanceof EntityNPCInterface;
        if (rest <= 0 && on && gap <= 2.95 && (npc.onGround || falling || npc.isInWater()) && !(leap && npc.onGround && now - jumpAt < 3)) {
            m.hands.guard(false);
            if (falling) { npc.setSprinting(false); }
            if (m.hands.strike(t)) { preyHit = blowAt = now; if (!t.isEntityAlive() || t.getHealth() <= 0) { kills++; m.talk.on("kill", t.getName()); } }
            late = skill == 1 ? npc.getRNG().nextInt(8) : skill == 2 ? npc.getRNG().nextInt(3) : 0;
            // Lets go of the key for a moment, so that the next run counts as a run again.
            letGo = now + 2 + npc.getRNG().nextInt(3);
            leap = npc.getRNG().nextInt(100) < (skill == 1 ? 15 : skill == 2 ? 45 : 65);
            guardUntil = m.shield() && npc.getRNG().nextInt(100) < (wild ? 45 : 25) + (npc.getHealth() < 10 ? 25 : 0) ? now + 9 : 0;
            rest = m.hands.nextBlow + late - now;
        }
        boolean shot = t instanceof EntitySkeleton && d > 4 || t.isHandActive() && t.getActiveItemStack().getItem() instanceof net.minecraft.item.ItemBow && d > 4;
        m.hands.guard(shot && d < 20 || now < guardUntil && now > letGo - 1 && gap < 5 && rest > 3);
        // Ready or nearly so: in. Otherwise just out of his reach.
        double want = rest > 5 && wild ? 3.3 : rest > 5 ? 2.6 : 1.9;
        float ahead = now < letGo ? 0 : gap > want ? 1 : gap < want - 1 ? -1 : 0, left = 0;
        if (now > sideUntil) { int r = npc.getRNG().nextInt(skill == 1 ? 6 : 9); side = r < 4 ? 1 : r < 8 ? -1 : 0; sideUntil = now + (skill == 1 ? 25 : 8) + npc.getRNG().nextInt(18); }
        if (gap < 6) { left = side; }
        boolean run = ahead > 0 && gap > 1.2 && !(leap && gap < 4);
        double yaw = Math.toRadians(npc.rotationYaw), dx = -Math.sin(yaw) * ahead + Math.cos(yaw) * left, dz = Math.cos(yaw) * ahead + Math.sin(yaw) * left;
        if (!ground(dx, dz)) {
            if (left != 0 && ground(-Math.sin(yaw) * ahead, Math.cos(yaw) * ahead)) { left = 0; side = -side; }
            else if (left != 0 && ground(-Math.sin(yaw) * ahead - Math.cos(yaw) * left, Math.cos(yaw) * ahead - Math.sin(yaw) * left)) { left = -left; side = -side; }
            else { ahead = 0; left = 0; }
        }
        if (npc.onGround && !npc.isInWater()) {
            boolean dash = run && gap > 5 && npc.isSprinting() && on, hop = leap && gap < 4 && rest <= 6 && now - jumpAt > 11, over = npc.collidedHorizontally && (ahead != 0 || left != 0);
            if ((dash || hop || over) && RoleSmart.leapless(npc, dx, dz, dash ? 4.6 : 2.4)) { m.body.keys(over ? 0 : ahead, left, false); return; }
            if (dash || hop || over) { npc.getJumpHelper().setJumping(); jumpAt = now; }
        } else if (npc.isInWater()) { npc.getJumpHelper().setJumping(); }
        m.body.keys(ahead, left, run);
    }

    /** Whether there is something to stand on in this direction. */
    private boolean ground(double dx, double dz) {
        double l = Math.sqrt(dx * dx + dz * dz);
        if (l < 0.01 || !npc.onGround) { return true; }
        BlockPos p = new BlockPos(npc.posX + dx / l * 1.3, npc.posY + 0.1, npc.posZ + dz / l * 1.3);
        if (RoleSmart.leapless(npc, dx, dz, 1.3)) { return false; }
        return safe(p) || safe(p.up()) || safe(p.down()) || safe(p.down(2));
    }

    /** Around the target at this distance, now left, now right. */
    private void circle(EntityLivingBase t, double r) {
        if (npc.ticksExisted > sideUntil) { side = npc.getRNG().nextBoolean() ? 1 : -1; sideUntil = npc.ticksExisted + 15 + npc.getRNG().nextInt(30); }
        double yaw = Math.toRadians(npc.rotationYaw), dx = Math.cos(yaw) * side, dz = Math.sin(yaw) * side;
        if (!ground(dx, dz)) { side = -side; sideUntil = npc.ticksExisted + 20; m.body.keys(0, 0, false); return; }
        m.body.keys(0, side, false);
    }

    /** Away from him: backwards with the eyes on him, or turned round and running. */
    private void back(EntityLivingBase t, boolean run) {
        double dx = npc.posX - t.posX, dz = npc.posZ - t.posZ, d = Math.max(0.1, Math.sqrt(dx * dx + dz * dz)), a = Math.atan2(dz, dx) + side * 0.25;
        dx = Math.cos(a); dz = Math.sin(a);
        if (!ground(dx, dz)) { side = side == 0 ? 1 : -side; m.body.keys(0, 0, false); return; }
        if (run) { npc.rotationYaw = npc.rotationYawHead = (float) Math.toDegrees(a) - 90; m.body.keys(1, 0, true); if (npc.collidedHorizontally && npc.onGround) { npc.getJumpHelper().setJumping(); } return; }
        m.body.toward(npc.posX + dx, npc.posZ + dz, false);
    }

    private boolean safe(BlockPos p) { return m.deck.aboard() || Places.stands(npc.world, p) || npc.isInWater(); }

    private boolean straight(EntityLivingBase t) {
        double dx = t.posX - npc.posX, dz = t.posZ - npc.posZ, d = Math.sqrt(dx * dx + dz * dz);
        for (double s = 1; s < d; s += 1) {
            BlockPos p = new BlockPos(npc.posX + dx / d * s, npc.posY + 0.1, npc.posZ + dz / d * s);
            if (!safe(p) && !safe(p.up()) && !safe(p.down())) { return false; }
        }
        return true;
    }

    /** How much a fighter is worth: health and armour against the blow of his weapon. */
    static double strength(EntityLivingBase e) {
        double dmg = Math.max(2, Pack.damage(e.getHeldItemMainhand()));
        return (e.getHealth() + e.getAbsorptionAmount()) / Math.max(0.2, 1 - e.getTotalArmorValue() * 0.04) * dmg;
    }

}
