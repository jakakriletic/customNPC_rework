package noppes.npcs.rework.smart;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import noppes.npcs.api.NpcAPI;
import noppes.npcs.entity.EntityNPCInterface;

/** The men of one smart NPC: he wins them over, they follow him in loose ranks, and he tells them whom to fight, where to wait and what to hold. */
public final class Company {
    public static final int MAX = 40;

    enum Order { AUTO, FOLLOW, HOLD, ATTACK, LINE }

    private static final class Man {
        String name = "";
        EntityNPCInterface npc;
        int missing;
    }

    private final Mind m;
    private final Map<UUID, Man> men = new LinkedHashMap<UUID, Man>();
    private Order order = Order.AUTO;
    /** Whom to attack, by name; what to hold. */
    private String target = "";
    private BlockPos hold;
    private float yaw;
    /** How many he wants to have around him. */
    int want;

    private double hx = 0, hz = 1, lx, lz;
    private BlockPos sky;
    private boolean waiting;
    private int dry;

    Company(Mind m) { this.m = m; }

    int size() { return men.size(); }
    boolean full() { return men.size() >= Math.min(MAX, want); }

    List<EntityNPCInterface> here() {
        List<EntityNPCInterface> l = new ArrayList<EntityNPCInterface>();
        for (Man x : men.values()) { if (x.npc != null && x.npc.isEntityAlive() && x.npc.world == m.npc.world) { l.add(x.npc); } }
        return l;
    }

    String text() { return men.isEmpty() && want == 0 ? "" : men.size() + (want > men.size() ? "/" + want : "") + (order == Order.AUTO ? waiting ? " (čakajo)" : "" : order == Order.HOLD ? " (držijo)" : order == Order.ATTACK ? " (napadajo " + target + ")" : ""); }

    // ---- who belongs to it

    boolean add(EntityNPCInterface n) {
        if ("harry".equals(m.role().soul) || men.size() >= MAX || m.team == null) { return false; }
        Man x = new Man();
        x.name = n.getName();
        x.npc = n;
        men.put(n.getUniqueID(), x);
        n.rwVassal = new Vassal(m.npc.getUniqueID(), m.team.name);
        n.rwVassal.move = n.ais.movementType; n.rwVassal.pose = n.ais.animationType;
        n.ais.movementType = 0; n.ais.animationType = 0;
        if (n.currentAnimation == 1) { n.setCurrentAnimation(0); n.updateHitbox(); }
        n.updateAI = true;
        arm(n);
        return true;
    }

    void dismiss() {
        for (Man x : men.values()) { if (x.npc != null) { Vassal.free(x.npc); } }
        men.clear();
        want = 0;
        order = Order.AUTO;
    }

    /** An empty hand gets the weapon the lord does not need. */
    private void arm(EntityNPCInterface n) {
        if (n.inventory.getRightHand() != null && !n.inventory.getRightHand().isEmpty()) { return; }
        int best = m.pack.weapon(), spare = m.pack.bestSlot(s -> Pack.damage(s) >= 4 && s != (best < 0 ? null : m.pack.getStackInSlot(best)), Pack::damage);
        if (spare < 0) { return; }
        ItemStack s = m.pack.extractItem(spare, 1, false);
        n.inventory.weapons.put(0, NpcAPI.Instance().getIItemStack(s));
        n.updateClient = true;
        m.npc.swingArm(net.minecraft.util.EnumHand.MAIN_HAND);
    }

    // ---- orders

    void order(Order o, String whom, BlockPos at) {
        order = o;
        target = whom == null ? "" : whom;
        hold = at;
        for (EntityNPCInterface n : here()) { if (n.getAttackTarget() != null && o != Order.ATTACK) { n.setAttackTarget(null); } }
    }

    /** Whether they stay where they were put instead of going with him. */
    boolean stands() { return order == Order.HOLD || order == Order.LINE; }
    void face(float yaw) { this.yaw = yaw; }
    /** Some of them raise their voices and their arms. */
    void cheer(int most) {
        List<EntityNPCInterface> l = here();
        java.util.Collections.shuffle(l, m.npc.getRNG());
        String[] w = Puppet.cries(m.role().soul);
        for (int i = 0; i < l.size() && i < most * 3; i++) { l.get(i).swingArm(net.minecraft.util.EnumHand.MAIN_HAND); if (i < most) { noppes.npcs.controllers.data.Line x = new noppes.npcs.controllers.data.Line(w[m.npc.getRNG().nextInt(w.length)]); x.hideText = true; for (EntityPlayer p : m.npc.world.playerEntities) { if (p.getDistanceSq(l.get(i)) < 32 * 32) { l.get(i).say(p, x); } } } }
    }
    String report() {
        List<EntityNPCInterface> l = here();
        Map<String, Integer> k = new java.util.TreeMap<String, Integer>();
        double hp = 0, far = 0;
        int busy = 0;
        for (EntityNPCInterface n : l) { Integer c = k.get(n.getName()); k.put(n.getName(), c == null ? 1 : c + 1); hp += n.getHealth() / Math.max(1, n.getMaxHealth()); far = Math.max(far, n.getDistance(m.npc)); if (n.getAttackTarget() != null) { busy++; } }
        return men.size() + " men " + (order == Order.HOLD ? "hold their place" : order == Order.LINE ? "stand in ranks" : order == Order.ATTACK ? "attack" : "follow you") + (l.isEmpty() ? ", none in sight" : ", " + k + ", health " + (int) (100 * hp / l.size()) + " %, the farthest " + (int) far + " blocks from you" + (busy > 0 ? ", " + busy + " are fighting" : ""));
    }

    /** One of them has got into the hole he digs or builds himself out of: he makes room, up where the others are. */
    void room() {
        for (EntityNPCInterface n : here()) {
            double dx = n.posX - m.npc.posX, dz = n.posZ - m.npc.posZ;
            if (dx * dx + dz * dz > 2.6 || Math.abs(n.posY - m.npc.posY) > 2 || n.isRiding() || m.npc.world.canSeeSky(new BlockPos(n).up()) && Places.stand(m.npc.world, new BlockPos(n.posX + Math.signum(dx) * 3, n.posY, n.posZ + Math.signum(dz) * 3), 1) != null) { continue; }
            BlockPos up = Places.surface(m.npc.world, (int) Math.floor(n.posX) + (n.getEntityId() % 2 == 0 ? 3 : -3), (int) Math.floor(n.posZ) + (n.getEntityId() % 4 < 2 ? 3 : -3));
            if (up != null && up.getY() - n.posY < 24) { n.getNavigator().clearPath(); n.setPositionAndUpdate(up.getX() + 0.5, up.getY(), up.getZ() + 0.5); n.fallDistance = 0; }
        }
    }

    // ---- every tick of the lord

    void tick() {
        if (men.isEmpty()) { return; }
        double dx = m.npc.posX - lx, dz = m.npc.posZ - lz, d = Math.sqrt(dx * dx + dz * dz);
        if (d > 1) { double k = Math.min(1, d / 4); hx += (dx / d - hx) * k; hz += (dz / d - hz) * k; lx = m.npc.posX; lz = m.npc.posZ; }
        int now = m.npc.ticksExisted + m.npc.getEntityId();
        if (now % 20 == 0) { roll(); }
        if (now % 10 == 0) { fight(); }
        if (now % 5 == 0) { posts(); }
        if (now % 200 == 0) { for (EntityNPCInterface n : here()) { if (n.getDistanceSq(m.npc) < 16) { arm(n); } } }
    }

    /** Who is still there. The fallen are free: if they come back to life, then as their own men. */
    private void roll() {
        for (Iterator<Map.Entry<UUID, Man>> i = men.entrySet().iterator(); i.hasNext(); ) {
            Map.Entry<UUID, Man> e = i.next();
            Man x = e.getValue();
            Entity f = ((WorldServer) m.npc.world).getEntityFromUuid(e.getKey());
            x.npc = f instanceof EntityNPCInterface ? (EntityNPCInterface) f : null;
            if (x.npc == null) { if (++x.missing > 300) { i.remove(); } continue; }
            x.missing = 0;
            if (x.npc.isKilled() || !x.npc.isEntityAlive()) { Vassal.free(x.npc); i.remove(); m.talk.on("fallen", x.name); continue; }
            if (x.npc.rwVassal == null || !x.npc.rwVassal.lord.equals(m.npc.getUniqueID())) { i.remove(); continue; }
            x.npc.rwVassal.heard();
        }
    }

    /** Every enemy gets somebody; nobody runs after a cow or away from his lord. */
    private void fight() {
        List<EntityNPCInterface> l = here();
        if (l.isEmpty()) { return; }
        Map<EntityLivingBase, Integer> foes = new LinkedHashMap<EntityLivingBase, Integer>();
        boolean field = order == Order.ATTACK && target.isEmpty() && hold != null;
        EntityLivingBase x = order == Order.ATTACK && !field ? Goals.find(m, target) : null;
        if (field) {
            for (EntityLivingBase e : m.npc.world.getEntitiesWithinAABB(EntityLivingBase.class, new net.minecraft.util.math.AxisAlignedBB(hold).grow(Charge.FIELD, 24, Charge.FIELD))) { if (Charge.hostile(m, e)) { foes.put(e, 0); } }
            if (!foes.isEmpty()) { dry = 0; } else if (++dry > 40) { dry = 0; order = Order.AUTO; }
        }
        if (order == Order.ATTACK && !field && (x == null || !x.isEntityAlive())) { if (x != null || m.npc.ticksExisted % 400 < 10) { order = Order.AUTO; } }
        if (x != null) { foe(foes, x); }
        if (!m.fight.quiet) { foe(foes, m.fight.target()); foe(foes, m.npc.getRevengeTarget()); }
        for (EntityNPCInterface n : l) { foe(foes, n.getRevengeTarget()); if (n.getAttackTarget() != null) { foe(foes, n.getAttackTarget()); } }
        BlockPos c = waiting && hold() != null ? hold() : new BlockPos(m.npc);
        for (EntityLivingBase e : m.npc.world.getEntitiesWithinAABB(EntityLivingBase.class, new net.minecraft.util.math.AxisAlignedBB(c).grow(12, 6, 12))) {
            if (e instanceof IMob && !(e instanceof EntityNPCInterface) && !(e instanceof EntityEnderman) && !(e instanceof EntityCreeper) && !(e instanceof net.minecraft.entity.monster.EntityPigZombie)) { foe(foes, e); }
            else if (e instanceof EntityLiving && ((EntityLiving) e).getAttackTarget() == m.npc) { foe(foes, e); }
        }
        for (EntityNPCInterface n : l) {
            EntityLivingBase t = n.getAttackTarget();
            if (t == null) { continue; }
            boolean far = order != Order.ATTACK && n.getDistanceSq(waiting && hold() != null ? hold() : new BlockPos(m.npc)) > 32 * 32;
            if (far || !t.isEntityAlive() || !Vassal.mayTarget(n, t)) { n.setAttackTarget(null); continue; }
            Integer k = foes.get(t);
            if (k != null) { foes.put(t, k + 1); }
        }
        if (foes.isEmpty()) { return; }
        int share = Math.max(2, (l.size() + foes.size() - 1) / foes.size() + 1);
        for (EntityNPCInterface n : l) {
            if (n.getAttackTarget() != null && n.getAttackTarget().isEntityAlive()) { continue; }
            EntityLivingBase best = null;
            double low = field ? 60 * 60 : 28 * 28;
            for (Map.Entry<EntityLivingBase, Integer> e : foes.entrySet()) {
                double d = n.getDistanceSq(e.getKey()) * (e.getKey() == x ? 0.2 : 1);
                if (e.getValue() < share && d < low && Vassal.mayTarget(n, e.getKey())) { low = d; best = e.getKey(); }
            }
            if (best == null && x != null && n.getDistanceSq(x) < 40 * 40) { best = x; }
            if (best != null) { foes.put(best, foes.get(best) + 1); n.setAttackTarget(best); }
        }
    }

    private void foe(Map<EntityLivingBase, Integer> foes, EntityLivingBase e) {
        if (e == null || !e.isEntityAlive() || e == m.npc || e.world != m.npc.world || foes.containsKey(e)) { return; }
        if (e instanceof EntityPlayer ? ((EntityPlayer) e).capabilities.disableDamage : e instanceof EntityNPCInterface ? Teams.friends(m.npc, (EntityNPCInterface) e) || ((EntityNPCInterface) e).isKilled() : !(e instanceof IMob) && !(e instanceof EntityLiving && ((EntityLiving) e).getAttackTarget() != null)) { return; }
        foes.put(e, 0);
    }

    private BlockPos hold() { return (order == Order.HOLD || order == Order.LINE) && hold != null ? hold : sky; }

    /** Behind him on the road, around him when he stands; up at the shaft while he digs, and out of sight while he hides. */
    private void posts() {
        BlockPos at = new BlockPos(m.npc);
        boolean open = m.npc.world.canSeeSky(at.up()) || !m.npc.world.provider.isSurfaceWorld();
        if (open && !m.fight.quiet && !m.npc.isInWater()) { sky = at; }
        boolean was = waiting;
        waiting = order == Order.HOLD || order == Order.LINE || order == Order.AUTO && sky != null && (m.fight.quiet || !open && at.getY() < sky.getY() - 4);
        if (waiting && !was && order == Order.AUTO && !m.fight.quiet) { m.talk.on("wait", ""); }
        double h = Math.max(0.01, Math.sqrt(hx * hx + hz * hz)), ax = hx / h, az = hz / h;
        boolean moving = Math.abs(m.npc.posX - m.npc.prevPosX) + Math.abs(m.npc.posZ - m.npc.prevPosZ) > 0.06;
        List<EntityNPCInterface> l = here();
        int n = l.size(), wide = n > 12 ? 4 : n > 4 ? 3 : 2;
        boolean field = order == Order.ATTACK && target.isEmpty() && hold != null;
        EntityLivingBase prey = order == Order.ATTACK && !field ? Goals.find(m, target) : null;
        double fy = Math.toRadians(yaw), fx = -Math.sin(fy), fz = Math.cos(fy);
        int rank = Math.max(4, Math.min(12, (int) Math.ceil(Math.sqrt(n * 2.5))));
        if (order == Order.LINE) {
            // Shields before the others, those who shoot at the back, each kind together.
            l = new ArrayList<EntityNPCInterface>(l);
            java.util.Collections.sort(l, new java.util.Comparator<EntityNPCInterface>() { @Override public int compare(EntityNPCInterface a, EntityNPCInterface b) { int d = Integer.compare(depth(a), depth(b)); return d != 0 ? d : a.getName().compareTo(b.getName()); } });
        }
        for (int i = 0; i < n; i++) {
            EntityNPCInterface x = l.get(i);
            Vassal v = x.rwVassal;
            if (v == null || v.ship) { continue; }
            double jx = ((x.getEntityId() * 31 & 15) - 7.5) * 0.06, jz = ((x.getEntityId() * 17 & 15) - 7.5) * 0.06, px, pz, py;
            v.yaw = Float.NaN;
            if (prey != null) { v.post = prey.getPositionVector(); v.slack = 3; v.pace = quick(x, 1.4); continue; }
            if (field) { v.post = new Vec3d(hold); v.slack = 8; v.pace = quick(x, 1.4); continue; }
            if (order == Order.LINE && hold != null) {
                int row = i / rank;
                double side = (i % rank - (Math.min(rank, n - row * rank) - 1) / 2.0) * 1.6, back = row * 1.7;
                px = hold.getX() + 0.5 - fx * back - fz * side; pz = hold.getZ() + 0.5 - fz * back + fx * side; py = hold.getY();
                v.slack = 0.9; v.pace = quick(x, 1); v.yaw = yaw;
            } else if (waiting) {
                BlockPos c = hold();
                double a = i * 2.399, r = 2.5 + Math.sqrt(i) * 1.5;
                px = c.getX() + 0.5 + Math.cos(a) * r; pz = c.getZ() + 0.5 + Math.sin(a) * r; py = c.getY();
                v.slack = 2; v.pace = 1;
            } else if (moving) {
                int row = i / wide;
                double side = (i % wide - (Math.min(wide, n - row * wide) - 1) / 2.0) * 1.9 + jx * 2, back = 2.6 + row * 2.0 + jz * 2;
                px = m.npc.posX - ax * back - az * side; pz = m.npc.posZ - az * back + ax * side; py = m.npc.posY;
                v.slack = 1.6; v.pace = quick(x, m.npc.isSprinting() ? 1.5 : 1.15);
            } else {
                // Half a ring at his back, so that he is never walled in.
                double a = Math.atan2(-az, -ax) + (i % 7 - 3) * 0.55, r = 3 + i / 7 * 1.8;
                px = m.npc.posX + Math.cos(a) * r + jx; pz = m.npc.posZ + Math.sin(a) * r + jz; py = m.npc.posY;
                v.slack = 2.2; v.pace = 1;
            }
            BlockPos s = Places.stand(x.world, new BlockPos(px, py, pz), 3);
            v.post = s == null ? waiting ? new Vec3d(hold()).addVector(0.5, 0, 0.5) : m.npc.getPositionVector() : new Vec3d(px, s.getY(), pz);
            if (s == null) { v.slack = 4; }
        }
    }

    private static int depth(EntityNPCInterface n) { return n.inventory.getProjectile() != null ? 2 : n.getHeldItemOffhand().getItem() instanceof net.minecraft.item.ItemShield ? 0 : 1; }
    /** Heavy men with short steps hurry, or their lord would be alone. */
    private static double quick(EntityNPCInterface n, double pace) { double v = n.getEntityAttribute(net.minecraft.entity.SharedMonsterAttributes.MOVEMENT_SPEED).getBaseValue(); return v < 0.05 ? pace : pace * Math.max(1, Math.min(1.7, 0.22 / v)); }

    /** Those at his heels go with him through a portal. */
    List<EntityNPCInterface> heels() {
        List<EntityNPCInterface> l = new ArrayList<EntityNPCInterface>();
        if (order != Order.HOLD && order != Order.LINE) { for (EntityNPCInterface n : here()) { if (n.getDistanceSq(m.npc) < 24 * 24 && !n.isRiding()) { l.add(n); } } }
        return l;
    }

    // ---- recruiting

    /** Free people only: no traders, no one with work, nobody's soldiers, nobody's servants. */
    static boolean free(Mind m, EntityNPCInterface n) {
        if (n == m.npc || n.isKilled() || !n.isEntityAlive() || RoleSmart.is(n) || n.rwVassal != null || n.rwStaffOrder != null || n.hasOwner() || n.advanced.role != 0 || n.advanced.job != 0 && n.advanced.job != 3 || !n.getRwArmy().isEmpty() || n.isAttacking() || n.ais.movementType != 0) { return false; }
        if (m.team.war.on()) { for (int f : m.team.notes.getIntArray("Foes")) { if (n.faction.id == f) { return false; } } }
        return !m.team.said.contains(n.getUniqueID()) && !(m.team.task.kind == Task.Kind.KILL || m.team.task.kind == Task.Kind.RAID ? Talk.same(n.getName(), m.team.task.arg) : false);
    }

    private static BlockPos claim(Entity e) { return new BlockPos(e.getEntityId(), 2, 9); }

    static EntityNPCInterface nearest(Mind m, double r) {
        EntityNPCInterface best = null;
        double low = r * r;
        for (EntityNPCInterface n : m.npc.world.getEntitiesWithinAABB(EntityNPCInterface.class, m.npc.getEntityBoundingBox().grow(r, 40, r))) {
            double d = n.getDistanceSq(m.npc);
            if (d < low && free(m, n) && !m.banned(claim(n)) && !m.team.taken(claim(n), m)) { low = d; best = n; }
        }
        if (best != null) { m.team.claim(claim(best), m); }
        return best;
    }

    /** Goes to one man and talks him into it. DONE when he is in, FAIL when he is not. */
    static final class Persuade extends Act {
        private final EntityNPCInterface man;
        private final String against;
        private int talk;
        private BlockPos goal;
        Persuade(EntityNPCInterface man, String against) { this.man = man; this.against = against; }
        @Override String text() { return "nagovarjam " + man.getName(); }
        @Override R tick(Mind m) {
            if (talk < 40 && (man.world != m.npc.world || !free(m, man))) { return fail("he is not free"); }
            if (talk == 0 && m.npc.getDistanceSq(man) > 9) {
                if (age > 1500) { return fail("he walks away"); }
                BlockPos p = new BlockPos(man);
                if (goal == null || goal.distanceSq(p) > (m.npc.getDistanceSq(man) > 400 ? 25 : 2)) { goal = p; }
                if (m.body.near(goal, 1) == Body.Way.FAILED) { m.ban(claim(man), 1200); return fail("no way to him"); }
                return R.RUN;
            }
            m.body.halt();
            m.hands.look(man.posX, man.posY + 1.5, man.posZ);
            man.getNavigator().clearPath();
            man.getLookHelper().setLookPosition(m.npc.posX, m.npc.posY + 1.5, m.npc.posZ, 30, 30);
            if (talk++ == 0) { m.talk.on(against.isEmpty() ? "join" : "recruit", against); }
            if (talk == 40) {
                m.team.said.add(man.getUniqueID());
                boolean yes = m.npc.getRNG().nextInt(100) < 88 && m.company.add(man);
                Talk.reply(man, yes, against.isEmpty() ? m.npc.getName() : against);
                if (!yes) { return fail("he said no"); }
            }
            return talk > 60 ? R.DONE : R.RUN;
        }
    }

    /** The errand "recruit n": everybody of the team fills his own company; then they live on, with their men behind them. */
    static final class Gather extends Act {
        private final int n;
        private final Goals.Kit kit = new Goals.Kit();
        private int dry;
        private boolean told;
        Gather(int n) { this.n = Math.max(1, Math.min(MAX, n == 0 ? 6 : n)); }
        @Override String text() { return "zbiram četo"; }
        @Override R tick(Mind m) {
            m.company.want = Math.max(m.company.want, n);
            if (busy(m)) { return R.RUN; }
            if (m.company.full() || dry > 12) {
                if (!told) { told = true; m.team.report(m.npc.getName(), "moja četa šteje " + m.company.size() + " mož"); }
                String g = Goals.giver(m);
                return begin(!g.isEmpty() && Goals.find(m, g) != null ? new Acts.Follow(g) : new Goals.Free());
            }
            EntityNPCInterface x = nearest(m, 96);
            if (x != null) { dry = 0; return begin(new Persuade(x, "")); }
            dry++;
            Act a = kit.basics(m);
            kit.result(last);
            return begin(a != null && dry < 3 ? a : new Acts.Explore("ljudje"));
        }
    }

    /** On the way he speaks to whoever stands near, while his company is not full. */
    Act passing() {
        if (want == 0 || full() || m.npc.ticksExisted % 60 != 0 || m.fight.busy() || m.fight.quiet || m.team.task.kind == Task.Kind.RECRUIT || m.team.task.kind == Task.Kind.RAID) { return null; }
        if (--dry > 0) { return null; }
        EntityNPCInterface x = nearest(m, 20);
        if (x == null) { return null; }
        dry = 1;
        return new Persuade(x, "");
    }

    // ---- save

    NBTTagCompound save() {
        NBTTagCompound c = new NBTTagCompound();
        c.setInteger("Want", want);
        c.setString("Order", order.name());
        c.setString("Target", target);
        c.setFloat("Yaw", yaw);
        if (hold != null) { c.setLong("Hold", hold.toLong()); }
        if (sky != null) { c.setLong("Sky", sky.toLong()); }
        NBTTagList l = new NBTTagList();
        for (Map.Entry<UUID, Man> e : men.entrySet()) { NBTTagCompound x = new NBTTagCompound(); x.setUniqueId("Id", e.getKey()); x.setString("Name", e.getValue().name); l.appendTag(x); }
        c.setTag("Men", l);
        return c;
    }

    void load(NBTTagCompound c) {
        want = Math.max(0, Math.min(MAX, c.getInteger("Want")));
        try { order = Order.valueOf(c.getString("Order")); } catch (IllegalArgumentException old) { order = Order.AUTO; }
        target = c.getString("Target");
        yaw = c.getFloat("Yaw");
        hold = c.hasKey("Hold") ? BlockPos.fromLong(c.getLong("Hold")) : null;
        sky = c.hasKey("Sky") ? BlockPos.fromLong(c.getLong("Sky")) : null;
        men.clear();
        NBTTagList l = c.getTagList("Men", 10);
        for (int i = 0; i < l.tagCount() && i < MAX; i++) { Man x = new Man(); x.name = l.getCompoundTagAt(i).getString("Name"); men.put(l.getCompoundTagAt(i).getUniqueId("Id"), x); }
    }
}
