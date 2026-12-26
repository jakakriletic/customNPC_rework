package noppes.npcs.rework.smart;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.math.BlockPos;
import noppes.npcs.rework.smart.WarPlan.Unit;

/** What one of the elite does in the war of his general ({@link War}); the general is one of them. */
final class Campaign extends Raid implements Mind.Patient {
    private BlockPos spot;
    private int spotAge;
    private War.Phase was;
    private boolean waiting, halted;

    Campaign(Task t) { super(t); }

    @Override public boolean waiting() { return sub == null && waiting; }
    @Override String text() { return "vojna: " + t.arg; }
    @Override void stop(Mind m) { super.stop(m); m.fight.quiet = false; m.saddle.foot = m.saddle.stay = false; m.tent = null; }

    @Override R tick(Mind m) {
        Team team = m.team;
        War w = team.war;
        if (!w.on()) { return fail("nobody leads"); }
        War.Phase p = w.phase();
        if (p != was) {
            was = p; spot = null;
            if (p != War.Phase.RECRUIT && p != War.Phase.MUSTER && sub != null) { sub.stop(m); sub = null; m.body.halt(); }
        }
        if (busy(m)) { return R.RUN; }
        kit.result(last);
        last = R.DONE;
        waiting = false;
        if (p == null || team.general() == null) { return R.RUN; }
        Unit u = w.unit(m);
        boolean field = p == War.Phase.DEPLOY || p == War.Phase.ATTACK, leads = u == Unit.GENERAL || u == Unit.GUARD;
        boolean sea = p == War.Phase.EMBARK || p == War.Phase.SAIL || p == War.Phase.LAND;
        m.saddle.foot = field && u != Unit.CAVALRY && !leads || sea;
        m.saddle.stay = p == War.Phase.MARCH || p == War.Phase.DEPLOY && !m.saddle.foot || field && leads;
        m.tent = p.ordinal() >= War.Phase.MARCH.ordinal() && p != War.Phase.LOST ? w.at("Camp") : null;
        boolean out = w.out.contains(m.npc.getUniqueID());
        m.fight.quiet = u == Unit.ASSASSIN && (p == War.Phase.DEPLOY || p == War.Phase.ATTACK && m.fight.quiet && !out);
        if (sea && (p != War.Phase.LAND || w.fleet.aboard(m.npc))) { return aboard(m, w); }
        switch (p) {
            case RECRUIT:
                if (u == Unit.GENERAL) { return hold(m, w, u); }
                return recruit(m, army(team), t.n > 0 ? t.n : 20, w.men.size());
            case MUSTER: {
                Act a = kit.basics(m);
                if (a != null && w.since() < 1500 && u != Unit.GENERAL && !m.pack.has(s -> Pack.damage(s) >= 5)) { return begin(a); }
                return hold(m, w, u);
            }
            case ATTACK: return out ? hold(m, w, u) : attack(m, w, u);
            case WON: {
                EntityLivingBase e = w.pick(m, Unit.INFANTRY);
                if (e != null && m.npc.getDistanceSq(e) < 48 * 48) { m.fight.hunt(e); }
                BlockPos g = w.at("Goal");
                if (g != null && War.flat(m.npc, g) > 24 * 24) { go(m, g, 8); return R.RUN; }
                return begin(new Acts.Guard(g == null ? m.feet() : g));
            }
            case LOST:
                // Their ships are gone: back to where they came from, whoever swims.
                if (w.at("Muster") != null && (m.npc.isInWater() || m.npc.world.getBlockState(m.feet().down()).getMaterial().isLiquid())) { go(m, w.at("Muster"), 6); return R.RUN; }
                return begin(new Acts.Wait(100, "poraženi"));
            default: return hold(m, w, u);
        }
    }

    /** To the ship, and on board he waits; a general looks where they are bound for. */
    private R aboard(Mind m, War w) {
        waiting = true;
        if (w.fleet.aboard(m.npc)) {
            if (m.body.moving()) { m.body.halt(); }
            BlockPos g = w.shoreGoal();
            if (g != null && (w.unit(m) == Unit.GENERAL || w.unit(m) == Unit.GUARD)) { m.hands.look(g.getX() + 0.5, m.npc.posY + 1, g.getZ() + 0.5); }
            return R.RUN;
        }
        BlockPos q = w.fleet.errand(m);
        if (q == null) { return R.RUN; }
        waiting = false;
        if (War.flat(m.npc, q) > 9) { go(m, q, w.fleet.fetches(m) ? 4 : 2); } else { waiting = true; m.body.halt(); }
        return R.RUN;
    }

    /** To his place in the line, and there he waits with his eyes on the general or on the enemy. */
    private R hold(Mind m, War w, Unit u) {
        if (spot == null || spotAge++ > 200) {
            spotAge = m.npc.getRNG().nextInt(40);
            java.util.List<Mind> l = w.unit(u);
            int i = Math.max(0, l.indexOf(m));
            spot = w.place(u, i, Math.max(1, l.size()));
        }
        War.Phase p = w.phase();
        double d = War.flat(m.npc, spot);
        if (p == War.Phase.MARCH) {
            // The riders scout ahead, the others walk beside the men.
            double far = w.ahead(m), most = u == Unit.CAVALRY ? 34 : 12;
            if (far > (halted ? most - 10 : most)) { if (!halted) { halted = true; m.body.halt(); } waiting = true; return R.RUN; }
            halted = false;
        }
        if (d > (m.saddle.mounted() ? 36 : 2.2 * 2.2)) {
            if (go(m, spot, m.saddle.mounted() ? 3 : 1) == Body.Way.FAILED) { spotAge = 100; BlockPos s = Places.stand(m.npc.world, m.feet().add(m.npc.getRNG().nextInt(7) - 3, 0, m.npc.getRNG().nextInt(7) - 3), 2); if (s != null) { spot = s; } }
            return R.RUN;
        }
        waiting = true;
        if (m.body.moving()) { m.body.halt(); }
        if (m.saddle.stay) { m.saddle.seat(24); }
        Mind g = m.team.general();
        BlockPos goal = w.at("Goal");
        if (p == War.Phase.DEPLOY || p == War.Phase.ATTACK || u == Unit.GENERAL && p == War.Phase.MARCH) { if (goal != null) { m.hands.look(goal.getX() + 0.5, m.npc.posY + 1.5, goal.getZ() + 0.5); } }
        else if (u == Unit.GENERAL) { BlockPos c = w.at(p == War.Phase.MUSTER || p == War.Phase.RECRUIT ? "Muster" : "Camp"); if (c != null) { m.hands.look(c.getX() + 0.5, m.npc.posY + 1.5, c.getZ() + 0.5); } }
        else if (g != null) { m.hands.look(g.npc.posX, g.npc.posY + 1.5, g.npc.posZ); }
        return R.RUN;
    }

    private R attack(Mind m, War w, Unit u) {
        if (u == Unit.GENERAL || u == Unit.GUARD) { return hold(m, w, u); }
        if (u == Unit.CAVALRY && !w.engaged()) { m.saddle.stay = true; return hold(m, w, u); }
        BlockPos goal = w.at("Goal");
        EntityLivingBase e = w.pick(m, u);
        if (e == null) { if (goal != null && War.flat(m.npc, goal) > 8 * 8) { go(m, goal, 5); } return R.RUN; }
        double d = m.npc.getDistance(e);
        if (u == Unit.ASSASSIN && m.fight.quiet) {
            // Low through the back door while all look at the front; from close by there is no hiding any more.
            if (d > 13 && w.since() < 1200) { go(m, new BlockPos(e.posX, e.posY, e.posZ), 4); return R.RUN; }
            m.fight.quiet = false;
        }
        m.fight.hunt(e);
        return R.RUN;
    }

    private BlockPos far;
    /** Far off by the column, so that the way is not looked for anew with every step of the enemy; near by to the block. */
    private Body.Way go(Mind m, BlockPos p, int r) {
        if (War.flat(m.npc, p) > 48 * 48) {
            if (far == null || far.distanceSq(p) > 100) { far = p; }
            return m.body.column(far.getX(), far.getZ(), Math.max(6, r));
        }
        far = null;
        BlockPos q = r > 2 ? new BlockPos(p.getX() & ~1, p.getY(), p.getZ() & ~1) : p;
        return m.body.near(q, r);
    }
}
