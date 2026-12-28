package noppes.npcs.rework.soul;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

import net.minecraft.util.EnumHand;
import noppes.npcs.controllers.data.Line;
import noppes.npcs.entity.EntityNPCInterface;

/**
 * M31: characters hear each other. Whoever is called by his name by another one, or is in a talk with him, gets the words as soon as they have been spoken, and
 * answers; after a few turns the talk comes to its end. Their soldiers have voices too: the character who knows them lends them the words.
 */
final class Gossip {
    private Gossip() { }

    private static final class Pair {
        final Soul a, b;
        final int most;
        int turns;
        long last;
        Pair(Soul a, Soul b, int most) { this.a = a; this.b = b; this.most = most; }
        Soul other(Soul s) { return s == a ? b : s == b ? a : null; }
    }
    private static final class Due {
        long at; Pair pair; Soul from; String text; Runnable run;
    }
    private static final List<Pair> PAIRS = new ArrayList<Pair>();
    private static final List<Due> DUE = new ArrayList<Due>();

    static void clear() { PAIRS.clear(); DUE.clear(); }

    /** How long it takes to say this. */
    static long length(String text) { return 500 + text.length() * 62L; }

    private static Pair pair(Soul s) { for (Pair p : PAIRS) { if (p.other(s) != null) { return p; } } return null; }
    /** A player wants one of them: the talk is over. */
    static void stop(Soul s) {
        for (Iterator<Pair> i = PAIRS.iterator(); i.hasNext(); ) { Pair p = i.next(); if (p.other(s) != null) { i.remove(); for (Iterator<Due> k = DUE.iterator(); k.hasNext(); ) { if (k.next().pair == p) { k.remove(); } } } }
    }
    static boolean talks(Soul s) { return pair(s) != null; }

    /** Souls who can hear him. */
    static List<Soul> near(Soul s, double r) {
        List<Soul> l = new ArrayList<Soul>();
        EntityNPCInterface n = s.p.npc();
        for (Soul o : Souls.all()) { if (o != s && o.p.ready() && o.p.npc().isEntityAlive() && !o.p.npc().isKilled() && o.p.npc().world == n.world && o.p.npc().getDistanceSq(n) < r * r) { l.add(o); } }
        return l;
    }

    /** He has said something aloud. */
    static void said(Soul s, String text) {
        List<Soul> l = near(s, 24);
        if (l.isEmpty()) { return; }
        Soul to = null;
        Set<String> names = new HashSet<String>();
        for (Soul o : l) { names.add(Address.fold(o.p.name())); }
        // His name stands at the head of any of the sentences, or alone after a comma.
        for (Soul o : l) { for (String x : text.split("(?<=[.!?])\\s+")) { if (Address.name(x, o.p.name(), names) == Address.CALL) { to = o; } } }
        Pair p = pair(s);
        if (to == null && p != null && s.aside != null) { to = p.other(s); }
        if (to == null) { return; }
        if (p == null || p.other(s) != to) { stop(s); stop(to); PAIRS.add(p = new Pair(s, to, 4 + s.p.npc().getRNG().nextInt(3))); }
        long now = System.currentTimeMillis();
        p.last = now;
        for (Due d : DUE) { if (d.pair == p && d.from == s) { d.text += " " + text; d.at = Math.max(d.at, now) + length(text); return; } }
        if (++p.turns > p.most) { stop(s); return; }
        Due d = new Due();
        d.at = now + length(text); d.pair = p; d.from = s; d.text = text;
        DUE.add(d);
    }

    /** Later, when the words before it have been spoken. */
    static void at(long when, Runnable r) { Due d = new Due(); d.at = when; d.run = r; DUE.add(d); }

    static void tick() {
        long now = System.currentTimeMillis();
        List<Due> l = new ArrayList<Due>();
        for (Iterator<Due> i = DUE.iterator(); i.hasNext(); ) { Due d = i.next(); if (d.at <= now) { i.remove(); l.add(d); } }
        for (Due d : l) {
            if (d.run != null) { d.run.run(); continue; }
            Soul to = d.pair.other(d.from);
            if (!PAIRS.contains(d.pair) || to.p.npc().getDistanceSq(d.from.p.npc()) > 30 * 30) { stop(to); continue; }
            to.told(d.from, d.text, d.pair.turns >= d.pair.most);
            d.pair.last = now;
        }
        for (Iterator<Pair> i = PAIRS.iterator(); i.hasNext(); ) { if (now - i.next().last > 60000) { i.remove(); } }
    }

    /** One of his men says something aloud, to whom he looks. */
    static void man(final Soul s, final EntityNPCInterface n, final String text, long when) {
        at(when, new Runnable() { @Override public void run() {
            if (!n.isEntityAlive() || n.isKilled()) { return; }
            EntityNPCInterface me = s.p.npc();
            n.faceEntity(me, 60, 40);
            n.rotationYawHead = n.renderYawOffset = n.rotationYaw;
            if (n.getRNG().nextInt(3) > 0) { n.swingArm(EnumHand.MAIN_HAND); }
            noppes.npcs.LogWriter.info("RWSOUL " + s.who.id + "'s man " + n.getName() + " -> " + text);
            n.saySurrounding(new Line(text));
            s.written(Chronicle.MAN, n.getName(), "", text);
        } });
    }
}
