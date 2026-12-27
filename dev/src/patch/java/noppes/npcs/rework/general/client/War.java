package noppes.npcs.rework.general.client;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import noppes.npcs.rework.army.ArmyFreePlan;
import noppes.npcs.rework.army.ArmyOrder;
import noppes.npcs.rework.battle.Battles;
import noppes.npcs.rework.general.Deploy;
import noppes.npcs.rework.general.Order;
import noppes.npcs.rework.general.Picture;

/** M29: what the general knows: the last picture of the server, sides, units, whom he has chosen, and what happened. Client thread only. */
final class War {
    /** Whose standard he leads; kept until the game ends. */
    private static int wished = Integer.MIN_VALUE;

    static final class Soldier { Picture.Man m; double x, y, z; long seen; boolean first = true; }
    static final class Troop {
        String name = ""; Picture.Unit u; boolean mine, foe; int number, kind, chosen, fighting, side = -1;
        final List<Soldier> men = new ArrayList<Soldier>();
        double x, y, z, health; int[] kinds = new int[Battles.KINDS];
        /** On the screen, set when it is drawn. */
        double sx = -1, sy, size;
    }
    static final class News { final String text; final int color; final long at = System.currentTimeMillis(); News(String t, int c) { text = t; color = c; } }

    Picture pic;
    long got;
    final Map<Integer, Soldier> men = new HashMap<Integer, Soldier>();
    final List<Troop> own = new ArrayList<Troop>(), foes = new ArrayList<Troop>();
    final Set<Integer> chosen = new LinkedHashSet<Integer>();
    final Map<Integer, Set<Integer>> groups = new HashMap<Integer, Set<Integer>>();
    final ArrayDeque<News> news = new ArrayDeque<News>();
    private final Map<String, int[]> before = new HashMap<String, int[]>();
    /** Whose man everybody was, and how many every unit has lost while the general looks on. */
    private final Map<Integer, String> of = new HashMap<Integer, String>();
    private final Map<String, Integer> lost = new HashMap<String, Integer>();
    private final Map<String, Long> told = new HashMap<String, Long>();
    int side = -1, soldiers, enemies;

    void say(String text, int color) { news.addLast(new News(text, color)); if (news.size() > 7) { news.removeFirst(); } }
    private void once(String key, String text, int color) { long n = System.currentTimeMillis(); Long l = told.get(key); if (l == null || n - l > 12000) { told.put(key, n); say(text, color); } }

    void take(Picture p) {
        pic = p; got = System.currentTimeMillis();
        for (Picture.Man m : p.men) { Soldier s = men.get(m.id); if (s == null) { men.put(m.id, s = new Soldier()); } s.m = m; s.seen = got; }
        for (Iterator<Soldier> i = men.values().iterator(); i.hasNext();) { if (i.next().seen != got) { i.remove(); } }
        chosen.retainAll(men.keySet());
        for (Set<Integer> g : groups.values()) { g.retainAll(men.keySet()); }
        sides(p); troops(p); happened();
    }

    /** The standard he chose, else the one whose commanded men stand nearest to him. */
    private void sides(Picture p) {
        side = -1;
        double best = Double.MAX_VALUE;
        for (Soldier s : men.values()) {
            if (s.m.unit < 0 || !p.units.get(s.m.unit).mine) { continue; }
            if (p.sides.get(s.m.side).id == wished) { side = s.m.side; return; }
            double d = Minecraft.getMinecraft().player.getDistanceSq(s.m.x, s.m.y, s.m.z);
            if (d < best) { best = d; side = s.m.side; }
        }
        if (side >= 0 && wished == Integer.MIN_VALUE) { wished = p.sides.get(side).id; }
    }
    /** The next army on this field he may lead. */
    void turnCoat() {
        if (pic == null) { return; }
        Set<Integer> can = new java.util.TreeSet<Integer>();
        for (Soldier s : men.values()) { if (s.m.unit >= 0 && pic.units.get(s.m.unit).mine) { can.add(s.m.side); } }
        if (can.size() < 2) { say("no other army here listens to you", Art.GREY); return; }
        List<Integer> l = new ArrayList<Integer>(can);
        side = l.get((l.indexOf(side) + 1) % l.size()); wished = pic.sides.get(side).id;
        chosen.clear(); before.clear(); troops(pic);
        say("you lead " + pic.sides.get(side).name, Art.GOLD);
    }
    String sideName() { return pic == null || side < 0 ? "" : pic.sides.get(side).name; }
    boolean hostile(int s) { return side >= 0 && s >= 0 && (pic.sides.get(side).foes >> s & 1) != 0; }

    private void troops(Picture p) {
        own.clear(); foes.clear(); soldiers = enemies = 0;
        Troop[] of = new Troop[p.units.size()];
        for (Soldier s : men.values()) {
            if (s.m.unit < 0) { continue; }
            Troop t = of[s.m.unit];
            if (t == null) { t = of[s.m.unit] = new Troop(); t.u = p.units.get(s.m.unit); t.name = t.u.name; }
            t.men.add(s); t.kinds[s.m.kind]++; if (s.m.fights) { t.fighting++; } t.health += s.m.health / 7.0;
        }
        // Whose a unit is: of most of its men; one stranger among them does not turn it round.
        int[][] whose = new int[of.length][p.sides.size()];
        for (Soldier s : men.values()) { if (s.m.unit >= 0) { whose[s.m.unit][s.m.side]++; } }
        for (int i = 0; i < of.length; i++) {
            if (of[i] == null) { continue; }
            int most = 0;
            for (int k = 1; k < whose[i].length; k++) { if (whose[i][k] > whose[i][most]) { most = k; } }
            of[i].side = most;
        }
        List<Soldier> loose = new ArrayList<Soldier>();
        for (Soldier s : men.values()) { if (s.m.unit < 0 && hostile(s.m.side)) { loose.add(s); } }
        for (int i = 0; i < of.length; i++) {
            Troop t = of[i];
            if (t == null) { continue; }
            for (int k = 1; k < Battles.KINDS; k++) { if (t.kinds[k] > t.kinds[t.kind]) { t.kind = k; } }
            if (hostile(t.side)) { t.foe = true; foes.add(t); enemies += t.men.size(); }
            else if (t.u.mine) { t.mine = true; own.add(t); soldiers += t.men.size(); }
        }
        // Enemies of no army stand together as they stand.
        while (!loose.isEmpty()) {
            Troop t = new Troop(); t.foe = true;
            Soldier a = loose.remove(loose.size() - 1);
            t.men.add(a); t.side = a.m.side;
            for (Iterator<Soldier> i = loose.iterator(); i.hasNext();) { Soldier s = i.next(); if (Math.hypot(s.m.x - a.m.x, s.m.z - a.m.z) < 18) { t.men.add(s); i.remove(); } }
            for (Soldier s : t.men) { t.kinds[s.m.kind]++; if (s.m.fights) { t.fighting++; } t.health += s.m.health / 7.0; }
            for (int k = 1; k < Battles.KINDS; k++) { if (t.kinds[k] > t.kinds[t.kind]) { t.kind = k; } }
            foes.add(t); enemies += t.men.size();
        }
        own.sort((a, b) -> natural(a.name, b.name));
        for (int i = 0; i < own.size(); i++) { own.get(i).number = i + 1; }
    }
    private static int natural(String a, String b) {
        String x = a.replaceAll("\\d+$", ""), y = b.replaceAll("\\d+$", "");
        if (!x.equalsIgnoreCase(y)) { return x.compareToIgnoreCase(y); }
        return a.length() != b.length() ? a.length() - b.length() : a.compareToIgnoreCase(b);
    }

    private void happened() {
        for (Map.Entry<Integer, String> x : of.entrySet()) { if (!men.containsKey(x.getKey())) { lost.merge(x.getValue(), 1, Integer::sum); } }
        Set<String> live = new HashSet<String>();
        for (Map.Entry<Integer, String> x : of.entrySet()) { if (men.containsKey(x.getKey())) { live.add(x.getValue()); } }
        of.clear();
        for (Troop t : own) { for (Soldier s : t.men) { of.put(s.m.id, t.name); } }
        Map<String, int[]> now = new HashMap<String, int[]>();
        List<String> hit = new ArrayList<String>();
        for (Troop t : own) {
            int[] b = before.get(t.name);
            int gone = lost.getOrDefault(t.name, 0);
            boolean half = b != null && b[2] == 1;
            String who = Art.roman(t.number) + " " + t.name;
            if (b != null) {
                if (b[1] == 0 && t.fighting > 0) { Long l = told.get(t.name + "f"); if (l == null || System.currentTimeMillis() - l > 20000) { hit.add(who); } told.put(t.name + "f", System.currentTimeMillis()); }
                if (b[0] == ArmyOrder.State.MOVING.ordinal() && t.u.state == ArmyOrder.State.ARRIVED.ordinal() && t.fighting == 0) { once(t.name + "a", who + " in place", Art.CREAM); }
                if (b[0] == ArmyOrder.State.MOVING.ordinal() && t.u.state == ArmyOrder.State.BLOCKED.ordinal()) { once(t.name + "b", who + " finds no way", Art.GREY); }
                if (!half && gone >= 4 && gone > t.men.size()) { half = true; say(who + " has lost half its men", Art.RED); }
            }
            now.put(t.name, new int[] {t.u.state, t.fighting, half ? 1 : 0});
        }
        if (hit.size() > 2) { say(hit.size() + " units are in the fight", Art.RED); } else { for (String who : hit) { say(who + " is in the fight", Art.RED); } }
        for (Map.Entry<String, int[]> x : before.entrySet()) { if (!now.containsKey(x.getKey()) && x.getValue()[1] > 0 && !live.contains(x.getKey())) { say(x.getKey() + " is no more", Art.RED); } }
        before.clear(); before.putAll(now);
    }

    /** Every frame: where everybody is now, and the middles of the units. */
    void frame(float partial, double dt) {
        Minecraft mc = Minecraft.getMinecraft();
        double k = 1 - Math.exp(-dt * 5);
        for (Soldier s : men.values()) {
            Entity e = mc.world.getEntityByID(s.m.id);
            if (e != null && !e.isDead) {
                Entity v = e.getLowestRidingEntity();
                s.x = v.lastTickPosX + (v.posX - v.lastTickPosX) * partial; s.y = v.lastTickPosY + (v.posY - v.lastTickPosY) * partial; s.z = v.lastTickPosZ + (v.posZ - v.lastTickPosZ) * partial;
            } else if (s.first) { s.x = s.m.x; s.y = s.m.y; s.z = s.m.z; }
            else { s.x += (s.m.x - s.x) * k; s.y += (s.m.y - s.y) * k; s.z += (s.m.z - s.z) * k; }
            s.first = false;
        }
        for (List<Troop> l : java.util.Arrays.asList(own, foes)) {
            for (Troop t : l) {
                t.x = t.y = t.z = 0; t.chosen = 0;
                for (Soldier s : t.men) { t.x += s.x; t.y += s.y; t.z += s.z; if (chosen.contains(s.m.id)) { t.chosen++; } }
                int n = Math.max(1, t.men.size()); t.x /= n; t.y /= n; t.z /= n;
                // The middle of a unit in two halves is nowhere: then the man nearest to it.
                Soldier near = null; double d = 1e18;
                for (Soldier s : t.men) { double q = (s.x - t.x) * (s.x - t.x) + (s.z - t.z) * (s.z - t.z); if (q < d) { d = q; near = s; } }
                if (near != null && d > 36) { t.x = near.x; t.y = near.y; t.z = near.z; }
            }
        }
    }

    // ---- whom he has chosen

    void choose(Collection<Soldier> who, boolean more) { if (!more) { chosen.clear(); } for (Soldier s : who) { chosen.add(s.m.id); } }
    void toggle(Troop t) { if (t.chosen == t.men.size()) { for (Soldier s : t.men) { chosen.remove(s.m.id); } } else { choose(t.men, true); } }
    int[] kinds() { int[] k = new int[Battles.KINDS]; for (int id : chosen) { Soldier s = men.get(id); if (s != null) { k[s.m.kind]++; } } return k; }
    boolean free(Soldier s) { return pic != null && s.m.unit < 0 && !hostile(s.m.side); }

    /** The chosen men by units, as orders and formations need them. */
    static final class Pick { Troop t; final List<Soldier> men = new ArrayList<Soldier>(); double x, y, z; Deploy.Unit unit; }
    List<Pick> picks() {
        List<Pick> out = new ArrayList<Pick>();
        for (Troop t : own) {
            Pick p = new Pick(); p.t = t;
            int[] k = new int[Battles.KINDS];
            for (Soldier s : t.men) { if (chosen.contains(s.m.id)) { p.men.add(s); p.x += s.x; p.y += s.y; p.z += s.z; k[s.m.kind]++; } }
            int n = p.men.size();
            if (n == 0) { continue; }
            p.x /= n; p.y /= n; p.z /= n;
            int best = 0;
            for (int i = 1; i < k.length; i++) { if (k[i] > k[best]) { best = i; } }
            p.unit = new Deploy.Unit(n, best == Battles.HORSE ? ArmyFreePlan.HORSE : best == Battles.BOW ? ArmyFreePlan.BOW : best == Battles.BEAST || best == Battles.AIR ? Deploy.REAR : ArmyFreePlan.FOOT, p.x, p.z);
            out.add(p);
        }
        return out;
    }

    /** The group of an order for them: the whole unit, or these men of it. */
    static Order.Group group(Pick p) {
        Order.Group g = new Order.Group();
        g.unit = p.t.name;
        if (p.men.size() < p.t.men.size()) { g.men = new int[Math.min(2000, p.men.size())]; for (int i = 0; i < g.men.length; i++) { g.men[i] = p.men.get(i).m.id; } }
        return g;
    }

    /** His men without a unit among the chosen. */
    List<Soldier> strays() { List<Soldier> l = new ArrayList<Soldier>(); for (int id : chosen) { Soldier s = men.get(id); if (s != null && free(s)) { l.add(s); } } return l; }
    Set<Integer> copy() { return new HashSet<Integer>(chosen); }
}
