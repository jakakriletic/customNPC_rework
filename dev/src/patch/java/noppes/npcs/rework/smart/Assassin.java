package noppes.npcs.rework.smart;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemSword;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import noppes.npcs.entity.EntityNPCInterface;

/**
 * An assassination as a team would do it: gear, a hideout, days of watching from afar, then one moment when the target is alone,
 * weak or busy, and all at once. Beaten back, they learn from it and come again.
 */
final class Assassin extends Act implements Mind.Patient {
    @Override public boolean waiting() { return sub == null && watching; }
    private boolean watching;
    enum Phase { PREPARE, WATCH, GATHER, STRIKE, REGROUP }

    private final String name;
    private final Goals.Kit kit = new Goals.Kit();
    private EntityLivingBase quarry;
    private BlockPos post;
    private int postAge, lost, fails;

    Assassin(String name) { this.name = name; }

    @Override String text() { return "atentat na " + name; }
    @Override void stop(Mind m) { super.stop(m); hide(m, false); m.fight.leave(); m.fight.committed = m.fight.quiet = false; }

    private static Phase phase(Team t) { try { return Phase.valueOf(t.notes.getString("Phase")); } catch (IllegalArgumentException first) { return Phase.PREPARE; } }

    private static void phase(Mind m, Phase p, String say) {
        Team t = m.team;
        if (phase(t) == p) { return; }
        t.notes.setString("Phase", p.name());
        t.notes.setLong("Since", m.npc.world.getTotalWorldTime());
        Teams.dirty();
        t.report(m.npc.getName(), say);
    }

    private static long since(Mind m) { return m.npc.world.getTotalWorldTime() - m.team.notes.getLong("Since"); }

    /** Low and without a name plate, or as everybody. */
    private static void hide(Mind m, boolean yes) {
        if (m.npc.isSneaking() != yes) { m.npc.setSneaking(yes); }
        int show = yes ? 1 : 0;
        if (m.npc.display.getShowName() != show) { m.npc.display.setShowName(show); m.npc.updateClient = true; }
    }

    @Override R tick(Mind m) {
        Team t = m.team;
        EntityLivingBase x = Goals.find(m, name);
        Phase p = phase(t);
        if (x != null) { quarry = x; }
        else if (quarry != null && !t.done && (quarry.getHealth() <= 0 || quarry instanceof EntityNPCInterface && ((EntityNPCInterface) quarry).isKilled())) { won(m, quarry); return R.RUN; }
        if (x != null && !x.isEntityAlive() && (p == Phase.STRIKE || p == Phase.GATHER)) { won(m, x); return R.RUN; }
        if (t.done) { hide(m, false); m.fight.committed = m.fight.quiet = false; if (busy(m)) { return R.RUN; } return begin(t.base != null && t.baseDim == m.npc.dimension && m.npc.getDistanceSqToCenter(t.base) > 200 ? new Acts.Go(t.base, 3) : new Acts.Wait(400, "opravljeno")); }
        if (m == t.leader()) { lead(m, x, p); }
        p = phase(t);
        // A new phase ends what belongs to the old one, but not in the middle of the way out of a hole.
        if (p == Phase.GATHER || p == Phase.STRIKE) { if (sub != null) { sub.stop(m); sub = null; m.body.halt(); } }
        if (busy(m)) { return R.RUN; }
        kit.result(last);
        last = R.DONE;
        watching = false;
        switch (p) {
            case PREPARE: return prepare(m, x);
            case WATCH: watching = !m.body.moving(); return watch(m, x);
            case GATHER: return gather(m, x);
            case STRIKE: return strike(m, x);
            default: return regroup(m);
        }
    }

    private void won(Mind m, EntityLivingBase x) {
        if (m.team.done) { return; }
        m.team.done = true;
        m.team.report(m.npc.getName(), x.getName() + " je mrtev. Naloga je opravljena.");
        m.talk.on("won", x.getName());
        Teams.dirty();
    }

    // ---- the head of the gang

    private void lead(Mind m, EntityLivingBase x, Phase p) {
        Team t = m.team;
        if (m.npc.ticksExisted % 20 != 0) { return; }
        int ready = 0;
        for (Mind k : t.live) { if (armed(k)) { ready++; } }
        switch (p) {
            case PREPARE:
                if (ready * 4 >= t.live.size() * 3 && (Goals.Base.ready(m) || t.notes.getBoolean("NoBase"))) { phase(m, Phase.WATCH, "opremljeni smo; zdaj ga opazujemo"); }
                break;
            case WATCH:
                if (x != null && ready * 2 >= t.live.size()) {
                    double c = chance(m, x), need = need(m);
                    t.notes.setDouble("Chance", c);
                    if (c >= need) { phase(m, Phase.GATHER, "to je prilika (" + (int) c + "/" + (int) need + "): " + t.notes.getString("Why")); }
                }
                break;
            case GATHER: {
                if (x == null) { phase(m, Phase.WATCH, "izgubili smo ga"); break; }
                int near = 0;
                for (Mind k : t.live) { if (k.npc.world == x.world && k.npc.getDistanceSq(x) < 34 * 34) { near++; } }
                boolean seen = false;
                for (Mind k : t.live) { seen |= k.fight.busy() && k.fight.target() == x; }
                if (near * 4 >= t.live.size() * 3 || seen || since(m) > 900 && near >= 2) { phase(m, Phase.STRIKE, "ZDAJ"); m.talk.on("strike", name); }
                else if (since(m) > 1800) { phase(m, Phase.WATCH, "trenutek je minil"); }
                break;
            }
            case STRIKE: {
                double mine = 0;
                int up = 0;
                for (Mind k : t.live) { if (k.npc.isEntityAlive()) { up++; mine += Fight.strength(k.npc); } }
                if (x == null) { if (++lost > 15) { lost = 0; phase(m, Phase.REGROUP, "ušel nam je"); } break; }
                lost = 0;
                if (up == 0 || mine < Fight.strength(x) * 0.35) { t.notes.setInteger("Beaten", t.notes.getInteger("Beaten") + 1); phase(m, Phase.REGROUP, "premočan je, umik!"); m.talk.on("retreat", name); }
                break;
            }
            default:
                if (since(m) > 3600) { phase(m, Phase.PREPARE, "znova, pametneje"); t.notes.setLong("Since", m.npc.world.getTotalWorldTime()); }
        }
    }

    /** What the moment is worth, with the reasons. 100 is a sleeping, naked, lonely man. */
    private double chance(Mind m, EntityLivingBase x) {
        double s = 0;
        List<String> why = new ArrayList<String>();
        double hurt = 1 - x.getHealth() / x.getMaxHealth();
        s += hurt * 45;
        if (hurt > 0.4) { why.add("ranjen je"); }
        s += (20 - Math.min(20, x.getTotalArmorValue())) * 1.3;
        if (x.getTotalArmorValue() < 6) { why.add("skoraj brez oklepa"); }
        if (x.isPlayerSleeping()) { s += 40; why.add("spi"); }
        if (!(x.getHeldItemMainhand().getItem() instanceof ItemSword)) { s += 7; }
        if (!x.world.isDaytime()) { s += 8; why.add("noč je"); }
        int friends = 0, foes = 0;
        for (EntityLivingBase e : x.world.getEntitiesWithinAABB(EntityLivingBase.class, x.getEntityBoundingBox().grow(28, 12, 28))) {
            if (e == x || !e.isEntityAlive()) { continue; }
            if (e instanceof IMob) { if (((net.minecraft.entity.EntityLiving) e).getAttackTarget() == x) { foes++; } }
            else if (e instanceof EntityPlayer && !((EntityPlayer) e).isSpectator()) { friends++; }
            else if (e instanceof EntityNPCInterface && !Teams.friends(m.npc, (EntityNPCInterface) e) && !((EntityNPCInterface) e).isKilled()) { friends++; }
        }
        if (friends == 0) { s += 15; why.add("sam je"); } else { s -= Math.min(60, friends * 18); }
        if (foes > 0) { s += 8 + foes * 4; why.add("ima opravka s pošastmi"); }
        if (x.posY < 50) { s += 8; why.add("pod zemljo je"); }
        double us = 0;
        for (Mind k : m.team.live) { if (k.npc.isEntityAlive() && k.npc.world == x.world) { us += Fight.strength(k.npc); } }
        s += Math.max(-30, Math.min(25, Math.log(Math.max(0.05, us / Fight.strength(x))) / Math.log(2) * 10));
        StringBuilder b = new StringBuilder();
        for (String w : why) { b.append(b.length() == 0 ? "" : ", ").append(w); }
        m.team.notes.setString("Why", b.toString());
        return s;
    }

    /** The bar sinks while they wait; each beating raises it. */
    private double need(Mind m) {
        double patience = 0;
        for (Mind k : m.team.live) { patience += k.persona().patience; }
        patience /= Math.max(1, m.team.live.size());
        if (m.team.notes.hasKey("Patience")) { patience *= m.team.notes.getDouble("Patience"); }
        double minutes = since(m) / 1200.0;
        return Math.max(28, 78 * Math.min(1.25, 0.6 + patience * 0.4) + m.team.notes.getInteger("Beaten") * 8 - minutes * 3.5);
    }

    private static boolean armed(Mind k) { return k.npc.isEntityAlive() && k.armour() >= 11 && k.pack.weaponDamage() >= 6; }

    // ---- what each of them does

    private R prepare(Mind m, EntityLivingBase x) {
        Act a = kit.basics(m);
        if (a != null) { return begin(a); }
        if (!Goals.Base.ready(m) && !m.team.notes.getBoolean("NoBase")) {
            // Far enough from him that he does not stumble over it.
            if (x != null && m.team.base == null && m == m.team.leader() && m.npc.getDistanceSq(x) < 110 * 110) {
                double k = Math.atan2(m.npc.posZ - x.posZ, m.npc.posX - x.posX);
                if (m.npc.posY < 58) { return begin(new Acts.Surface()); }
                m.heading = k;
                return begin(new Acts.Explore("base"));
            }
            if (m.team.index(m) == 0 || m.team.base != null) { if (++fails > 12) { m.team.notes.setBoolean("NoBase", true); } return begin(new Goals.Base(true)); }
        }
        a = kit.iron(m);
        if (a == null && m.team.index(m) % 2 == 1) { a = kit.bow(m, 16); }
        if (a == null && (m.team.notes.getInteger("Beaten") > 0 || x != null && x.getTotalArmorValue() >= 16)) { a = kit.diamond(m, m.team.notes.getInteger("Beaten") > 1); }
        if (a == null) { a = kit.hook(m); }
        String focus = m.team.notes.getString("Focus");
        if (a == null && focus.equals("bow")) { a = kit.bow(m, 24); }
        if (a == null && focus.equals("diamond")) { a = kit.diamond(m, false); }
        if (a == null && m.pack.food() < 20) { a = new Acts.Food(24); }
        if (a != null) { return begin(a); }
        return begin(new Acts.Wait(200, "pripravljen"));
    }

    /** One watches; the others wait at the hideout, eat and mend their gear. */
    private R watch(Mind m, EntityLivingBase x) {
        Mind scout = scout(m.team);
        if (scout != m) {
            hide(m, false);
            Act a = kit.iron(m);
            if (a != null) { return begin(a); }
            if (m.pack.food() < 14) { return begin(new Acts.Food(20)); }
            BlockPos b = m.team.base;
            if (b != null && m.npc.getDistanceSqToCenter(b) > 14 * 14) { return begin(new Acts.Go(b, 3)); }
            return begin(new Acts.Wait(160, "čakam na znak"));
        }
        if (x == null) {
            hide(m, false);
            // Nobody there: a look around where he was last seen, or some useful work.
            if (m.team.notes.hasKey("LastSeen")) { BlockPos l = BlockPos.fromLong(m.team.notes.getLong("LastSeen")); if (m.npc.getDistanceSqToCenter(l) > 40 * 40 && m.npc.dimension == m.team.notes.getInteger("LastDim")) { return begin(new Acts.Go(l, 20)); } }
            return begin(new Acts.Wait(200, name + " ni v tem svetu"));
        }
        journal(m, x);
        double d = Math.sqrt(m.npc.getDistanceSq(x)), far = 34 + 16 * m.persona().shy;
        m.fight.quiet = d < 70;
        hide(m, d < 64);
        boolean seen = m.hands.sees(x) && looksAt(x, m.npc) && d < 60;
        if (seen && d < far * 0.7) { post = null; m.body.away(far, "shy" + m.npc.ticksExisted / 60, new BlockPos(x)); return R.RUN; }
        if (d > far * 1.6) { post = null; BlockPos p = new BlockPos(x); m.body.column(p.getX() & ~7, p.getZ() & ~7, (int) far); return R.RUN; }
        if (post == null || postAge++ > 900 || seen && postAge > 60) {
            postAge = 0;
            post = post(m, x, far);
            if (post == null) { m.hands.look(x.posX, x.posY + 1.5, x.posZ); return R.RUN; }
        }
        Body.Way w = m.body.near(post, 1);
        if (w == Body.Way.FAILED) { post = null; }
        if (w == Body.Way.THERE) { m.hands.look(x.posX, x.posY + 1.5, x.posZ); }
        return R.RUN;
    }

    private static Mind scout(Team t) {
        Mind best = null;
        double s = -1e9;
        for (Mind k : t.live) {
            if (!k.npc.isEntityAlive() || !armed(k) && t.live.size() > 1) { continue; }
            double v = k.persona().patience - k.persona().shy + (k.persona() == Persona.SNEAKY ? 2 : 0) + (k.npc.getUniqueID().toString().equals(t.notes.getString("Scout")) ? 1 : 0);
            if (v > s) { s = v; best = k; }
        }
        if (best != null) { t.notes.setString("Scout", best.npc.getUniqueID().toString()); }
        return best;
    }

    /** Does he look in this direction? */
    static boolean looksAt(EntityLivingBase x, EntityLivingBase at) {
        Vec3d v = new Vec3d(at.posX - x.posX, at.posY - x.posY, at.posZ - x.posZ).normalize();
        return x.getLookVec().dotProduct(v) > 0.55;
    }

    /** A place to watch from: some way off, he in sight, better behind him, better higher and by a tree. */
    private static BlockPos post(Mind m, EntityLivingBase x, double far) {
        World w = m.npc.world;
        BlockPos best = null;
        double top = -1e9;
        for (int i = 0; i < 24; i++) {
            double a = Math.atan2(m.npc.posZ - x.posZ, m.npc.posX - x.posX) + (m.npc.getRNG().nextDouble() - 0.5) * 2.6, r = far * (0.8 + m.npc.getRNG().nextDouble() * 0.4);
            int px = (int) Math.floor(x.posX + Math.cos(a) * r), pz = (int) Math.floor(x.posZ + Math.sin(a) * r);
            if (!w.isBlockLoaded(new BlockPos(px, 64, pz))) { continue; }
            BlockPos p = Places.surface(w, px, pz);
            if (!Places.stands(w, p)) { continue; }
            Vec3d eye = new Vec3d(px + 0.5, p.getY() + 1.6, pz + 0.5);
            boolean view = Places.clear(w, eye, new Vec3d(x.posX, x.posY + 1.6, x.posZ));
            Vec3d to = new Vec3d(px - x.posX, 0, pz - x.posZ).normalize();
            double s = (view ? 6 : 0) - x.getLookVec().dotProduct(to) * 4 + Math.min(4, (p.getY() - x.posY) * 0.3) - Math.sqrt(p.distanceSq(m.feet())) * 0.05;
            for (BlockPos q : BlockPos.getAllInBoxMutable(p.add(-2, 0, -2), p.add(2, 1, 2))) { if (w.getBlockState(q).getBlock() instanceof net.minecraft.block.BlockLog || w.getBlockState(q).getBlock() instanceof net.minecraft.block.BlockLeaves) { s += 0.6; } }
            if (s > top) { top = s; best = p; }
        }
        return best;
    }

    /** What they learn of his habits: where he is, how he is armed, when he sleeps. */
    private void journal(Mind m, EntityLivingBase x) {
        if (m.npc.ticksExisted % 100 != 0) { return; }
        NBTTagCompound n = m.team.notes;
        n.setLong("LastSeen", new BlockPos(x).toLong());
        n.setInteger("LastDim", x.dimension);
        if (m.npc.getDistanceSq(x) > 80 * 80) { return; }
        int looks = n.getInteger("Looks") + 1;
        n.setInteger("Looks", looks);
        NBTTagCompound map = n.getCompoundTag("Map");
        String cell = (((int) Math.floor(x.posX)) >> 4) + "," + (((int) Math.floor(x.posZ)) >> 4);
        map.setInteger(cell, map.getInteger(cell) + 1);
        n.setTag("Map", map);
        if (x.isPlayerSleeping()) { n.setInteger("Slept", n.getInteger("Slept") + 1); }
        if (x.posY < 50) { n.setInteger("Below", n.getInteger("Below") + 1); }
        if (looks == 6 || looks % 60 == 0) {
            String home = "";
            int most = 0;
            for (String k : map.getKeySet()) { if (map.getInteger(k) > most) { most = map.getInteger(k); home = k; } }
            String[] c = home.split(",");
            m.team.report(m.npc.getName(), "opazujem " + name + ": največ je okoli " + (Integer.parseInt(c[0]) * 16 + 8) + " " + (Integer.parseInt(c[1]) * 16 + 8) + ", oklep " + x.getTotalArmorValue() + "/20, zdravje " + (int) x.getHealth()
                    + (n.getInteger("Below") * 2 > looks ? ", veliko koplje" : "") + (n.getInteger("Slept") > 0 ? ", spi v postelji" : "") + "; prilika " + (int) n.getDouble("Chance") + "/" + (int) need(m));
        }
        Teams.dirty();
    }

    /** Each to his own side, about thirty blocks off, out of his eyes. */
    private R gather(Mind m, EntityLivingBase x) {
        if (x == null) { return R.RUN; }
        double d = Math.sqrt(m.npc.getDistanceSq(x));
        m.fight.quiet = true;
        hide(m, d < 60);
        if (d > 90 || m.npc.world != x.world) { BlockPos p = new BlockPos(x); m.body.column(p.getX() & ~7, p.getZ() & ~7, 40); return R.RUN; }
        int i = m.team.index(m), n = Math.max(1, m.team.live.size());
        double back = Math.atan2(-x.getLookVec().z, -x.getLookVec().x), a = back + (n == 1 ? 0 : (i / (double) (n - 1) - 0.5) * Math.PI * 1.1), r = 20;
        if (post == null || postAge++ > 160) { postAge = 0; int px = (int) Math.floor(x.posX + Math.cos(a) * r), pz = (int) Math.floor(x.posZ + Math.sin(a) * r); post = x.posY < 50 ? new BlockPos(px, x.posY, pz) : Places.surface(m.npc.world, px, pz); }
        Body.Way w = d < 14 ? Body.Way.THERE : m.body.near(post, 4);
        if (w == Body.Way.FAILED) { post = null; m.body.near(new BlockPos(x), 18); }
        if (w == Body.Way.THERE) { m.hands.look(x.posX, x.posY + 1.5, x.posZ); }
        return R.RUN;
    }

    private R strike(Mind m, EntityLivingBase x) {
        if (x == null) { return R.RUN; }
        hide(m, false);
        m.fight.quiet = false;
        m.fight.committed = true;
        if (x instanceof EntityPlayerMP && ((EntityPlayerMP) x).capabilities.disableDamage) { return R.RUN; }
        double d = m.npc.getDistanceSq(x);
        if (d > 60 * 60) { BlockPos p = new BlockPos(x); m.body.near(new BlockPos(p.getX() & ~3, p.getY(), p.getZ() & ~3), 6); return R.RUN; }
        m.fight.hunt(x);
        return R.RUN;
    }

    private R regroup(Mind m) {
        hide(m, false);
        m.fight.committed = false;
        m.fight.leave();
        post = null;
        kit.forgive();
        BlockPos b = m.team.base;
        if (b != null && b.distanceSq(m.feet()) > 100 && m.team.baseDim == m.npc.dimension) { return begin(new Acts.Go(b, 3)); }
        return begin(new Acts.Wait(200, "zbiramo se"));
    }
}
