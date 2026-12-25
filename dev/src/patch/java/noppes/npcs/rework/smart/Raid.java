package noppes.npcs.rework.smart;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import noppes.npcs.CustomNpcs;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.army.Army;
import noppes.npcs.rework.army.ArmyActor;
import noppes.npcs.rework.army.ArmyCommandService;

/** "Raise an army and attack": they go from NPC to NPC and win them over, gather them, march as one army and lead the assault. */
class Raid extends Act {
    final Task t;
    final Goals.Kit kit = new Goals.Kit();
    private EntityNPCInterface man;
    private int dry, marchAge;
    private BlockPos marched;

    Raid(Task t) { this.t = t; }

    @Override String text() { return "napad na " + t.arg; }
    @Override void stop(Mind m) { super.stop(m); m.fight.leave(); m.fight.committed = false; }

    /** The army of the team: the one it was given, or its own. */
    static String army(Team t) { return !t.army.isEmpty() ? t.army : "smart_" + t.name.replaceAll("[^A-Za-z0-9_]", ""); }

    @Override R tick(Mind m) {
        Team team = m.team;
        MinecraftServer s = m.npc.world.getMinecraftServer();
        String army = army(team), phase = team.notes.getString("Phase");
        boolean lead = m == team.leader();
        if (busy(m)) { return R.RUN; }
        kit.result(last);
        last = R.DONE;
        if (team.done) { return begin(new Acts.Wait(400, "opravljeno")); }
        List<EntityNPCInterface> men = men(m, army);
        if (phase.isEmpty()) {
            if (lead) { EntityLivingBase now = Goals.find(m, t.arg); if (now != null) { team.notes.setLong("Goal", new BlockPos(now).toLong()); } team.notes.setString("Phase", "RECRUIT"); team.notes.setLong("Muster", m.feet().toLong()); team.report(m.npc.getName(), "zbiramo vojsko za " + t.arg); }
            return R.RUN;
        }
        BlockPos muster = BlockPos.fromLong(team.notes.getLong("Muster"));
        int want = t.n > 0 ? t.n : 20;
        if (phase.equals("RECRUIT")) {
            if (lead && (men.size() >= want || team.notes.getInteger("Dry") >= team.live.size() * 2 && !men.isEmpty())) {
                team.notes.setString("Phase", "MUSTER");
                team.notes.setLong("Since", m.npc.world.getTotalWorldTime());
                if (CustomNpcs.RwArmies >= 1) { ArmyCommandService.submitMove(s, ArmyActor.SYSTEM, army, m.npc.dimension, muster.getX(), muster.getY(), muster.getZ(), "freeforall", 1, "engage"); }
                team.report(m.npc.getName(), "imamo jih " + men.size() + "; zberemo se in gremo");
                return R.RUN;
            }
            return recruit(m, army, want, men.size());
        }
        EntityLivingBase x = Goals.find(m, t.arg);
        int[] p = t.place();
        BlockPos goal = x != null ? new BlockPos(x) : p != null ? new BlockPos(p[0], p[1] < 0 ? Places.surface(m.npc.world, p[0], p[2]).getY() : p[1], p[2]) : team.notes.hasKey("Goal") ? BlockPos.fromLong(team.notes.getLong("Goal")) : null;
        if (x != null && lead) { team.notes.setLong("Goal", goal.toLong()); }
        if (phase.equals("MUSTER")) {
            if (lead) {
                int here = 0;
                for (EntityNPCInterface n : men) { if (n.getDistanceSqToCenter(muster) < 24 * 24) { here++; } }
                long since = m.npc.world.getTotalWorldTime() - team.notes.getLong("Since");
                if (goal != null && (here * 5 >= men.size() * 4 || since > 1800)) { team.notes.setString("Phase", "MARCH"); team.report(m.npc.getName(), "vojska " + men.size() + " mož gre nad " + t.arg); m.talk.on("strike", t.arg); }
                if (goal == null && since > 0 && since % 1200 == 0) { team.report(m.npc.getName(), "ne vem, kje je " + t.arg + "; povej mi kraj: /smart " + team.name + " raid x y z"); }
            }
            if (m.npc.getDistanceSqToCenter(muster) > 60) { m.body.near(muster, 5); return R.RUN; }
            Act a = kit.basics(m);
            return a == null ? R.RUN : begin(a);
        }
        // The march. The army has the way and the fight; the smart ones go with it and seek the target itself.
        if (goal == null) { return R.RUN; }
        if (lead && (marched == null || marched.distanceSq(goal) > 24 * 24 && marchAge > 200 || ++marchAge > 1200)) {
            marchAge = 0;
            marched = goal;
            if (CustomNpcs.RwArmies >= 1) { ArmyCommandService.Reply r = ArmyCommandService.submitMove(s, ArmyActor.SYSTEM, army, m.npc.dimension, goal.getX(), goal.getY(), goal.getZ(), "freeforall", 1, "engage"); noppes.npcs.LogWriter.info("RWSMART march of " + army + ": " + r); }
        }
        if (lead && CustomNpcs.RwArmies < 1 && m.npc.ticksExisted % 30 == 0) { drive(m, men, x, goal); }
        double d = m.npc.getDistanceSqToCenter(goal);
        int front = 0;
        for (EntityNPCInterface n : men) { if (n.getDistanceSqToCenter(goal) < 40 * 40) { front++; } }
        if (x != null && !x.isEntityAlive()) { win(m, "je mrtev", men.size()); return R.RUN; }
        if (x == null && t.place() == null && team.notes.getBoolean("Engaged")) { win(m, "je izginil", men.size()); return R.RUN; }
        if (x == null && d < 100 && front * 2 > men.size()) { boolean foe = false; for (EntityNPCInterface n : men) { foe |= n.isAttacking(); } if (!foe && ++dry > 400) { win(m, "je zavzet", men.size()); } }
        // They go in with the first ranks, not before them.
        if (d < 45 * 45 && (front * 3 >= men.size() || men.isEmpty()) && x != null) { team.notes.setBoolean("Engaged", true); m.fight.committed = true; m.fight.hunt(x); return R.RUN; }
        if (x != null && m.npc.ticksExisted % 20 == 0 && lead) { for (EntityNPCInterface n : men) { if (!n.isAttacking() && n.getDistanceSq(x) < 22 * 22) { n.setAttackTarget(x); } } }
        if (d > 32 * 32 || front * 3 >= men.size()) { BlockPos g = new BlockPos(goal.getX() & ~7, goal.getY(), goal.getZ() & ~7); m.body.column(g.getX(), g.getZ(), x == null ? 6 : 24); }
        return R.RUN;
    }

    private void win(Mind m, String how, int left) {
        if (m.team.done) { return; }
        m.team.done = true;
        m.team.report(m.npc.getName(), t.arg + " " + how + ". Zmaga; ostalo nas je " + (left + m.team.live.size()) + ".");
        m.talk.on("won", t.arg);
        if (CustomNpcs.RwArmies >= 1) { ArmyCommandService.cancel(m.npc.world.getMinecraftServer(), ArmyActor.SYSTEM, army(m.team)); }
        Teams.dirty();
    }

    /** Whom they won over. */
    static List<EntityNPCInterface> men(Mind m, String army) {
        List<EntityNPCInterface> l = new ArrayList<EntityNPCInterface>();
        if (CustomNpcs.RwArmies >= 1) { for (EntityNPCInterface n : ArmyCommandService.members(m.npc.world.getMinecraftServer(), army)) { if (n.isEntityAlive()) { l.add(n); } } return l; }
        for (net.minecraft.entity.Entity e : m.npc.world.loadedEntityList) { if (e instanceof EntityNPCInterface && e.getTags().contains(army) && ((EntityNPCInterface) e).isEntityAlive()) { l.add((EntityNPCInterface) e); } }
        return l;
    }

    final R recruit(Mind m, String army, int want, int have) {
        if (man != null) {
            // The one he has just talked to.
            if (man.rwVassal != null && man.rwVassal.lord.equals(m.npc.getUniqueID())) { enlist(m, man, army); if ((have + 1) % 5 == 0) { m.team.report(m.npc.getName(), "že " + (have + 1) + " od " + want); } }
            man = null;
            return R.RUN;
        }
        m.company.want = Math.max(m.company.want, Math.min(Company.MAX, want / Math.max(1, m.team.live.size()) + 2));
        man = m.company.full() ? null : Company.nearest(m, 128);
        if (man != null) { m.team.notes.setInteger("Dry", 0); return begin(new Company.Persuade(man, t.arg)); }
        m.team.notes.setInteger("Dry", m.team.notes.getInteger("Dry") + 1);
        Act a = kit.basics(m);
        if (a != null && m.team.notes.getInteger("Dry") < 3) { return begin(a); }
        return begin(new Acts.Explore("ljudje"));
    }

    private static void enlist(Mind m, EntityNPCInterface n, String army) {
        MinecraftServer s = m.npc.world.getMinecraftServer();
        n.addTag(army);
        if (CustomNpcs.RwArmies < 1) { n.ais.returnToStart = false; return; }
        if (ArmyCommandService.get(s, army) == null) { UUID g = m.team.giver; ArmyCommandService.create(s, army, g == null ? "faction:" + n.faction.id : "uuid:" + g); }
        Army a = ArmyCommandService.get(s, army);
        if (a == null) { noppes.npcs.LogWriter.info("RWSMART no army " + army); return; }
        List<EntityNPCInterface> one = new ArrayList<EntityNPCInterface>();
        one.add(n);
        ArmyCommandService.assign(s, one, army);
        n.advanced.attackOtherFactions = true;
        n.advanced.defendFaction = true;
    }

    /** Without the armies of the mod: he simply leads them there. */
    private static void drive(Mind m, List<EntityNPCInterface> men, EntityLivingBase x, BlockPos goal) {
        for (EntityNPCInterface n : men) {
            if (x != null && n.getDistanceSq(x) < 24 * 24 && !(x instanceof EntityPlayer && ((EntityPlayer) x).capabilities.disableDamage)) { n.setAttackTarget(x); continue; }
            if (n.isAttacking() || n.getDistanceSq(m.npc) < 36) { continue; }
            double k = Math.min(1, 20 / Math.max(1, n.getDistance(m.npc)));
            n.getNavigator().tryMoveToXYZ(n.posX + (m.npc.posX - n.posX) * k, n.posY + (m.npc.posY - n.posY) * k, n.posZ + (m.npc.posZ - n.posZ) * k, 1.2);
        }
    }

    /** The same, to a place. */
    static void drive(List<EntityNPCInterface> men, BlockPos to) {
        for (EntityNPCInterface n : men) {
            double d = Math.sqrt(War.flat(n, to));
            if (n.isAttacking() || d < 8) { continue; }
            double k = Math.min(1, 20 / d);
            BlockPos p = Places.surface(n.world, (int) (n.posX + (to.getX() - n.posX) * k), (int) (n.posZ + (to.getZ() - n.posZ) * k));
            n.getNavigator().tryMoveToXYZ(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 1.2);
        }
    }
}
