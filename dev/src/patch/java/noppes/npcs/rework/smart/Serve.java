package noppes.npcs.rework.smart;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.BlockPos;
import noppes.npcs.entity.EntityNPCInterface;

/** M27: how one with a soul spends his day between two orders: at his post, behind his lord, or on his rounds among the men at work. He turns to whoever speaks to him. */
final class Serve extends Act implements Mind.Patient {
    /** At work he may well be stuck. */
    @Override public boolean waiting() { return p.chores == null; }
    private Chores at;
    enum Way { STAY, FOLLOW, ROUNDS, GUARD, FREE }

    private final Puppet p;
    private int rest = 40;
    private BlockPos step;
    private Way was;
    private Puppet.Errand now;
    private int since, tries;
    /** After so long at a post without a word he may move about it. */
    private static final int PATIENCE = 5 * 60 * 20;
    private final Leisure leisure;

    Serve(Puppet p) { this.p = p; leisure = p.leisure; }

    @Override String text() { return now != null ? now.text : p.chores != null ? p.chores.chain() : p.way == Way.FOLLOW ? "sledim " + p.whom : p.way == Way.ROUNDS ? "nadziram delo" : p.way == Way.GUARD ? "stražim" : p.way == Way.FREE ? leisure.text() : "sem na svojem mestu"; }

    @Override R tick(Mind m) {
        age = 0;
        if (now != null && stale(now)) { now = null; m.body.halt(); }
        while (now == null && !p.errands.isEmpty() && stale(p.errands.peek())) { p.errands.poll(); }
        if (now == null && !p.errands.isEmpty() && !listening(m, 3)) { now = p.errands.poll(); since = 0; tries = 0; if (sub != null) { sub.stop(m); sub = null; } }
        if (now != null) { leisure.end(m); errand(m); return R.RUN; }
        if (listening(m, 4)) { leisure.end(m); armed(m); return R.RUN; }
        if (p.chores != null) {
            if (at != p.chores) { at = p.chores; leisure.end(m); if (sub != null) { sub.stop(m); sub = null; } }
            if (at.step(m) != R.RUN && p.chores == at) { p.chores = null; }
            return R.RUN;
        }
        at = null;
        if (was != p.way) { was = p.way; leisure.end(m); step = null; rest = 20; if (sub != null) { sub.stop(m); sub = null; } }
        if (busy(m)) { return R.RUN; }
        if (p.post == null || p.postDim != m.npc.dimension) { p.post = m.feet(); p.postDim = m.npc.dimension; }
        armed(m);
        if (p.way == Way.STAY && m.npc.world.getTotalWorldTime() - Math.max(p.since, p.attendUntil) > PATIENCE) { p.way = was = Way.FREE; p.range = 14; }
        switch (p.way) {
            case FOLLOW: return begin(new Acts.Follow(p.whom));
            case GUARD: return begin(new Acts.Guard(p.post));
            case ROUNDS: rounds(m); return R.RUN;
            case FREE: leisure.tick(m); return R.RUN;
            default: stay(m); return R.RUN;
        }
    }
    @Override void stop(Mind m) { super.stop(m); if (p.chores != null) { p.chores.stop(m); } leisure.end(m); if (now != null) { now.done.on(false); now = null; } }

    /** His weapon is in his hand as long as he needs the hand for nothing else. */
    private void armed(Mind m) { if (age % 20 == 0 || m.npc.ticksExisted % 20 == 0) { if (!p.busy && !leisure.hands() && m.npc.getHeldItemMainhand().isEmpty()) { int i = m.pack.weapon(); if (i >= 0) { m.hands.hold(m.pack.getStackInSlot(i)); } } } }

    private boolean stale(Puppet.Errand e) { return e.post != null && (p.way != Way.STAY || p.post != e.post); }

    private void errand(Mind m) {
        since++;
        double d = m.npc.getDistanceSqToCenter(now.at);
        if (d <= now.near * now.near) {
            m.body.halt();
            m.hands.look(now.at);
            if (now.hold != null && !now.hold.isEmpty()) { m.hands.hold(now.hold); }
            if (now.wait-- > 0) { return; }
            m.npc.swingArm(net.minecraft.util.EnumHand.MAIN_HAND);
            Puppet.Errand e = now;
            now = null;
            e.done.on(true);
            if (e.hold != null) { m.hands.hold(net.minecraft.item.ItemStack.EMPTY); }
            return;
        }
        Body.Way w = m.body.near(now.at, Math.max(1, (int) now.near - 1));
        if (w == Body.Way.FAILED && ++tries < 4 && since < 1800) { m.body.halt(); return; }
        if (w == Body.Way.FAILED || since > 2400) { Puppet.Errand e = now; now = null; e.done.on(false); }
        else if (w == Body.Way.THERE && d > now.near * now.near) { now.near += 1; }
    }

    /** Somebody talks with him: he stops, turns to him and comes closer when he stands far off. */
    private boolean listening(Mind m, double close) {
        if (p.attend == null || m.npc.world.getTotalWorldTime() > p.attendUntil) { p.attend = null; return false; }
        Entity e = p.attend;
        if (e.isDead || e.world != m.npc.world) { p.attend = null; return false; }
        double d = m.npc.getDistance(e);
        if (d > 48) { return false; }
        // At work he looks up for a moment and works on while he answers.
        if (p.chores != null && (d > 6 || m.npc.world.getTotalWorldTime() - p.attendSince > 50)) { return false; }
        // Whoever only calls something after him in passing is not chased.
        if (d > close + 2 && p.way != Way.GUARD || d > 14) { if (d < 16 && m.role().temper < 2) { m.body.easy(); } m.body.near(new BlockPos(e), (int) close - 1); }
        else { if (m.body.moving()) { m.body.halt(); } m.hands.look(e.posX, e.posY + e.getEyeHeight(), e.posZ); }
        return true;
    }

    private void glance(Mind m) {
        EntityLivingBase best = null;
        double low = 9 * 9;
        for (EntityPlayer x : m.npc.world.playerEntities) { double d = x.getDistanceSq(m.npc); if (d < low && !x.isSpectator()) { low = d; best = x; } }
        // Nobody stares at another without a break.
        if (best != null && (m.role().temper > 1 || (m.npc.ticksExisted + m.npc.getEntityId() * 31) % 260 < 90)) { m.hands.look(best.posX, best.posY + best.getEyeHeight(), best.posZ); }
        else if (m.npc.getRNG().nextInt(m.role().temper == 0 ? 160 : 70) == 0) { double a = m.npc.getRNG().nextDouble() * Math.PI * 2; lx = m.npc.posX + Math.cos(a) * 8; lz = m.npc.posZ + Math.sin(a) * 8; ly = m.npc.posY + 1 + m.npc.getRNG().nextDouble(); }
        else if (lx != 0 || lz != 0) { m.hands.look(lx, ly, lz); }
    }
    private double lx, ly, lz;

    private void stay(Mind m) {
        if (step == null && m.npc.getDistanceSqToCenter(p.post) > 7 * 7) { step = p.post; }
        if (step != null) { if (m.body.near(step, 1) != Body.Way.MOVING) { step = null; rest = (200 + m.npc.getRNG().nextInt(500)) * (m.role().temper == 0 ? 3 : 1); } return; }
        glance(m);
        if (rest-- > 0 || p.busy) { return; }
        step = Places.stand(m.npc.world, p.post.add(m.npc.getRNG().nextInt(9) - 4, 0, m.npc.getRNG().nextInt(9) - 4), 2);
        rest = 200;
    }

    /** From site to site; there he stands, looks it over and points at something. */
    private void rounds(Mind m) {
        if (step != null) {
            Body.Way w = m.body.near(step, 1);
            if (w == Body.Way.MOVING) { return; }
            step = null;
            rest = 160 + m.npc.getRNG().nextInt(260);
        }
        if (rest-- > 0) {
            BlockPos look = p.site;
            if (look != null && rest > 40) { m.hands.look(look.getX() + 0.5, m.npc.posY + 2 + (rest / 40 % 3), look.getZ() + 0.5); if (rest % 97 == 0) { m.npc.swingArm(net.minecraft.util.EnumHand.MAIN_HAND); } } else { glance(m); }
            return;
        }
        step = p.round == null ? null : p.round.get();
        rest = 100;
        if (step == null) { stay(m); }
    }
}
