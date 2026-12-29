package noppes.npcs.rework.soul;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.Vec3d;
import noppes.npcs.rework.smart.Puppet;

/**
 * Whom somebody means. A talk begins with a name, as among people; while it lasts nobody needs the name again. What is plainly for somebody else stays here;
 * where it is not plain, the one with whom the talk goes on hears it and knows from the talk itself whether it was for him. Server thread only.
 */
final class Address {
    private Address() { }

    // ---- the words

    /** No word of him; he is spoken about; he is spoken to. */
    static final int NOT = 0, ABOUT = 1, CALL = 2;
    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{N}_]+");
    /** What people say before a name when they call somebody. */
    private static final Set<String> BEFORE = set("ej hej eh no ok okej okey dej daj ma pa ja aja aha ampak gospod gospa general stari zivjo zdravo cau pozdravljen pozdravljena poslusaj cuj glej halo o oj torej in ti dober dan jutro vecer prosim hey hi hello so well now listen and please");
    /** After a name these speak about him, before it too. */
    private static final Set<String> AFTER = set("je ni bo bi se ima nima zna hoce noce dela pravi rece misli pa_je is was has does will says"), OF = set("je ta tega temu s z k h za od o pri kot ni moj nas tvoj s_tem the to of with about for is my your");
    private static Set<String> set(String s) { return new HashSet<String>(Arrays.asList(s.split(" "))); }

    static String fold(String s) {
        StringBuilder b = new StringBuilder(s.toLowerCase(Locale.ROOT));
        for (int i = 0; i < b.length(); i++) { int k = "čćšžđ".indexOf(b.charAt(i)); if (k >= 0) { b.setCharAt(i, "ccszd".charAt(k)); } }
        return b.toString();
    }
    static List<String> words(String s) { List<String> l = new ArrayList<String>(); for (Matcher m = WORD.matcher(fold(s)); m.find(); ) { l.add(m.group()); } return l; }

    /** 2 his name as one calls it, also slightly misheard; 1 his name in another case, "Gregorju". */
    private static int hit(String w, String n) {
        if (w.equals(n)) { return 2; }
        boolean a = n.endsWith("a");
        String stem = a ? n.substring(0, n.length() - 1) : n;
        if (w.startsWith(stem) && w.length() > stem.length() && Arrays.asList(a ? new String[] {"o", "e", "i", "in", "ina"} : new String[] {"a", "u", "ja", "ju", "jem", "om", "em", "ov", "jev", "s"}).contains(w.substring(stem.length()))) { return 1; }
        return n.length() >= 6 && w.length() >= 5 && w.charAt(0) == n.charAt(0) && far(w, n) <= 1 ? 2 : 0;
    }
    private static int far(String a, String b) {
        int[] p = new int[b.length() + 1];
        for (int j = 0; j < p.length; j++) { p[j] = j; }
        for (int i = 1; i <= a.length(); i++) { int d = p[0]; p[0] = i; for (int j = 1; j <= b.length(); j++) { int t = p[j]; p[j] = Math.min(Math.min(p[j], p[j - 1]) + 1, d + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1)); d = t; } }
        return p[b.length()];
    }

    /** What the sentence has to do with somebody of this name; others are names that may stand before his ("Marija in Gregor, ..."). */
    static int name(String text, String name, Set<String> others) {
        String f = fold(text), n = fold(name).trim();
        if (n.isEmpty()) { return NOT; }
        List<String> w = new ArrayList<String>();
        List<int[]> at = new ArrayList<int[]>();
        for (Matcher m = WORD.matcher(f); m.find(); ) { w.add(m.group()); at.add(new int[] {m.start(), m.end()}); }
        int best = NOT, parts = n.split(" ").length;
        for (int i = 0; i < w.size(); i++) {
            // One name of several words, or one word the ears heard as two.
            int len = 1, k = parts == 1 ? hit(w.get(i), n) : 0;
            if (k == 0) { int q = Math.max(2, parts); if (i + q <= w.size()) { String two = String.join(parts > 1 ? " " : "", w.subList(i, i + q)); if (two.equals(n)) { k = 2; len = q; } } }
            if (k == 0) { continue; }
            best = Math.max(best, ABOUT);
            if (k == 1) { continue; }
            boolean front = true;
            for (int j = 0; j < i; j++) { if (!BEFORE.contains(w.get(j)) && !others.contains(w.get(j))) { front = false; } }
            int end = i + len;
            boolean comma = end < w.size() && f.substring(at.get(end - 1)[1], at.get(end)[0]).matches("\\s*[,!?.:;–-].*"), before = i > 0 && f.substring(at.get(i - 1)[1], at.get(i)[0]).contains(",");
            String next = end < w.size() ? w.get(end) : "", prev = i > 0 ? w.get(i - 1) : "";
            if (front) { if (comma || next.isEmpty() || !AFTER.contains(next)) { return CALL; } }
            else if (before && (comma || next.isEmpty())) { return CALL; }
            else if (next.isEmpty() && !OF.contains(prev)) { return CALL; }
        }
        return best;
    }
    /** "Enough, be quiet": then he stops at once, whatever he thinks of it. */
    static boolean stop(String text) { List<String> w = words(text); if (w.size() > 5) { return false; } for (String x : w) { if (STOP.contains(x)) { return true; } } return false; }
    private static final Set<String> STOP = set("dovolj dost tiho utihni nehaj nehi stop ustavi cakaj cak caki enough quiet wait");
    /** What remains when he is called and nothing else is said. */
    static boolean only(String text, String name) { for (String w : words(text)) { if (!BEFORE.contains(w) && hit(w, fold(name)) == 0) { return false; } } return true; }
    static String without(String text, String name) { return fold(text.trim()).startsWith(fold(name)) ? text.trim().substring(name.length()).replaceFirst("^[\\s,:!]+", "") : text; }

    /** The microphone hears the loudspeakers: his own words come back. */
    static boolean echo(String heard, String said) {
        List<String> a = words(heard), b = words(said);
        if (a.size() < 2) { return false; }
        // Two words may be anybody's; they are his when they were a whole sentence of his.
        if (a.size() == 2) { for (String s : said.split("[.!?…]+")) { if (words(s).equals(a)) { return true; } } return false; }
        // The longest run through both in the same order; ears err, so nearly the same word counts.
        int[] p = new int[b.size() + 1];
        for (String x : a) { int d = 0; for (int j = 1; j <= b.size(); j++) { int t = p[j]; String y = b.get(j - 1); boolean same = x.equals(y) || x.length() > 4 && y.length() > 4 && far(x, y) <= 1 + x.length() / 6; p[j] = same ? d + 1 : Math.max(p[j], p[j - 1]); d = t; } }
        return p[b.size()] >= Math.ceil(a.size() * 0.6);
    }

    // ---- who talks with whom

    private static final long TALK = 45000;
    private static final class Talk { UUID with; long until, last, deaf; int misses; boolean voice; }
    private static final class Line { String who, text; UUID by; long at; int dim; Vec3d pos; final Set<UUID> known = new HashSet<UUID>(); }
    private static final class Wait { Puppet q; String text; long at, since; }
    private static final Map<UUID, Talk> TALKS = new HashMap<UUID, Talk>();
    private static final ArrayDeque<Line> LINES = new ArrayDeque<Line>();
    private static final Map<UUID, Wait> WAITS = new HashMap<UUID, Wait>();
    /** What characters said aloud, with the time until which it may still sound. */
    private static final ArrayDeque<Object[]> SAID = new ArrayDeque<Object[]>();

    static void clear() { TALKS.clear(); LINES.clear(); WAITS.clear(); SAID.clear(); }
    private static Talk talk(UUID p) { Talk t = TALKS.get(p); if (t == null) { TALKS.put(p, t = new Talk()); } return t; }

    /** The answer for the one who speaks: for nobody here, for a soul (perhaps), for a smart NPC without one. */
    enum For { NOBODY, SOUL, PERHAPS, OTHER }
    /** Whom the last sentence went to. */
    static Puppet last;

    static For say(EntityPlayerMP p, String text, boolean voice, UUID held) {
        long now = System.currentTimeMillis();
        last = null;
        if (words(text).isEmpty()) { return For.NOBODY; }
        if (voice && held == null) { for (Iterator<Object[]> i = SAID.iterator(); i.hasNext(); ) { Object[] o = i.next(); if ((Long) o[1] < now) { i.remove(); } else if (echo(text, (String) o[0])) { return For.NOBODY; } } }
        List<Puppet> here = new ArrayList<Puppet>(), called = new ArrayList<Puppet>(), about = new ArrayList<Puppet>();
        Set<String> names = new HashSet<String>();
        for (Puppet q : Puppet.all()) { if (Voice.reaches(p, q) && Souls.of(q) != null && !noppes.npcs.rework.village.Villages.blind(q.npc(), p)) { here.add(q); names.add(fold(q.name())); } }
        final EntityPlayerMP me = p;
        java.util.Collections.sort(here, new java.util.Comparator<Puppet>() { @Override public int compare(Puppet a, Puppet b) { return Double.compare(off(me, a), off(me, b)); } });
        Set<String> taken = new HashSet<String>();
        for (Puppet q : here) {
            int k = name(text, q.name(), names);
            // Jarl Sigurd is Sigurd too.
            if (k < CALL && q.name().trim().indexOf(' ') > 0) { k = Math.max(k, name(text, q.name().trim().substring(q.name().trim().lastIndexOf(' ') + 1), names)); }
            if (k < CALL) { for (String t : titles(Souls.of(q).who.title)) { if (off(p, q) < 24 && name(text, t, names) == CALL) { k = CALL; } } }
            // Of two with the same name the nearer one.
            if (k > NOT && !taken.add(fold(q.name()))) { continue; }
            if (k == CALL) { called.add(q); } else if (k == ABOUT) { about.add(q); }
        }
        Wait w = WAITS.remove(p.getUniqueID());
        if (called.isEmpty() && w != null && here.contains(w.q)) { text = w.text.replaceAll("[\\s.,!?…]+$", "") + ", " + text; called.add(w.q); }
        if (called.isEmpty() && held != null) { for (Puppet q : here) { if (q.npc().getUniqueID().equals(held)) { called.add(q); } } }
        Talk t = talk(p.getUniqueID());
        if (!called.isEmpty()) {
            Line l = line(p, text, now);
            for (Puppet q : called) { l.known.add(q.npc().getUniqueID()); }
            last = called.get(0);
            t.with = last.npc().getUniqueID(); t.voice = voice; t.misses = 0; t.last = now; t.deaf = 0; t.until = now + TALK;
            // Only his name: he turns, and what comes in the next breath belongs to it.
            if (voice && held == null && called.size() == 1 && only(text, last.name())) { Voice.hush(last); w = new Wait(); w.q = last; w.text = text; w.since = now; w.at = now + 2500; WAITS.put(p.getUniqueID(), w); Souls.of(last).listen(last, p); return For.SOUL; }
            for (Puppet q : called) { give(q, p, text, voice); }
            return For.SOUL;
        }
        for (String n : Puppet.others(p)) { if (name(text, n, names) == CALL) { line(p, text, now); return For.OTHER; } }
        // By name to another person.
        for (EntityPlayerMP o : Souls.mc().getPlayerList().getPlayers()) { if (o != p && name(text, o.getName(), names) == CALL) { line(p, text, now); return For.NOBODY; } }
        Puppet look = null, partner = null;
        for (Puppet q : here) { if (look == null && looks(p, q, 9)) { look = q; } if (now < t.until && q.npc().getUniqueID().equals(t.with)) { partner = q; } }
        Puppet m = !about.isEmpty() && (partner != null || off(p, about.get(0)) < 12) ? about.contains(partner) ? partner : about.get(0) : partner != null ? look != null ? look : partner : now < t.deaf ? null : look;
        // Without Claude nobody can tell; then only a name counts.
        if (m == null) { line(p, text, now); return For.NOBODY; }
        StringBuilder also = new StringBuilder();
        for (Puppet q : here) { if (q != m && off(p, q) < 24) { also.append(also.length() == 0 ? "" : ", ").append(q.name()); } }
        for (EntityPlayerMP o : Souls.mc().getPlayerList().getPlayers()) { if (o != p && o.world == p.world && o.getDistanceSq(p) < 24 * 24) { also.append(also.length() == 0 ? "" : ", ").append(o.getName()); } }
        if (m == partner && stop(text)) { Voice.hush(m); }
        boolean with = m.npc().getUniqueID().equals(t.with) && t.last > 0;
        String how = " looks_at_you=\"" + (looks(p, m, 16) ? "yes" : "no") + "\" last_talk_with_you=\"" + (with ? (now - t.last) / 1000 + " s ago" : "not lately") + "\"" + (partner != null && partner != m ? " talked_just_now_with=\"" + partner.name() + "\"" : "") + (about.contains(m) ? " names_you=\"yes\"" : "") + " also_there=\"" + (also.length() == 0 ? "nobody" : Soul.safe(also.toString())) + "\"";
        String before = before(m, p);
        line(p, text, now).known.add(m.npc().getUniqueID());
        last = m;
        return Souls.on() && Souls.of(m).perhaps(m, p, text, voice, how, before) ? For.PERHAPS : For.NOBODY;
    }
    private static void give(Puppet q, EntityPlayerMP p, String text, boolean voice) {
        Voice.hush(q);
        if (!Souls.on() || !Souls.of(q).hear(q, p, text, voice, before(q, p))) { q.plain(p, without(text, q.name())); }
    }
    /** Written in his window: it is for him and nobody else. */
    static void written(EntityPlayerMP p, Puppet q, String text) {
        long now = System.currentTimeMillis();
        Talk t = talk(p.getUniqueID());
        t.with = q.npc().getUniqueID(); t.voice = false; t.misses = 0; t.last = now; t.deaf = 0; t.until = now + TALK;
        Voice.hush(q);
        if (Souls.on() && Souls.of(q).hear(q, p, text, false, before(q, p))) { return; }
        Soul s = Souls.of(q);
        s.written(Chronicle.SAID, p.getName(), q.name(), text);
        q.plain(p, text);
    }
    /** He was not the one who was meant, and knows who was. */
    static boolean pass(String name, EntityPlayerMP p, String text, boolean voice) {
        for (Puppet q : Puppet.all()) { if (fold(q.name()).equals(fold(name.trim())) && Voice.reaches(p, q) && Souls.of(q) != null) { Talk t = talk(p.getUniqueID()); t.with = q.npc().getUniqueID(); t.voice = voice; t.misses = 0; t.last = System.currentTimeMillis(); t.until = t.last + TALK; give(q, p, text, voice); return true; } }
        return false;
    }

    private static double off(EntityPlayerMP p, Puppet q) { return p.world == q.npc().world ? p.getDistance(q.npc()) : 100000; }
    private static boolean looks(EntityPlayerMP p, Puppet q, double most) {
        if (off(p, q) > most) { return false; }
        Vec3d v = q.npc().getPositionVector().addVector(0, q.npc().height * 0.75, 0).subtract(p.getPositionEyes(1));
        double far = v.lengthVector();
        // As wide as a man and a little more.
        return far < 1 || v.normalize().dotProduct(p.getLook(1)) > Math.cos(Math.atan2(1.3, far)) && p.canEntityBeSeen(q.npc());
    }
    private static List<String> titles(String t) { List<String> l = new ArrayList<String>(); if (t.isEmpty()) { return l; } String[] w = t.split(" "); if (w[w.length - 1].length() >= 6) { l.add(w[w.length - 1]); } return l; }

    private static Line line(EntityPlayerMP p, String text, long now) {
        Line l = new Line();
        l.who = p.getName(); l.by = p.getUniqueID(); l.text = Soul.safe(text.length() > 240 ? text.substring(0, 240) : text); l.at = now; l.dim = p.dimension; l.pos = p.getPositionVector();
        LINES.add(l);
        while (LINES.size() > 40) { LINES.poll(); }
        return l;
    }
    /** What was said round them in the last minute and he has not been told: who is called into a talk knows what it is about. */
    private static String before(Puppet q, EntityPlayerMP p) {
        long now = System.currentTimeMillis();
        ArrayDeque<String> l = new ArrayDeque<String>();
        for (Line x : LINES) {
            if (now - x.at > 75000 || x.dim != p.dimension || x.pos.distanceTo(p.getPositionVector()) > 16 || !x.known.add(q.npc().getUniqueID())) { continue; }
            l.add("<overheard by=\"" + x.who + "\" ago=\"" + (now - x.at) / 1000 + " s\">" + x.text + "</overheard>\n");
            if (l.size() > 6) { l.poll(); }
        }
        StringBuilder b = new StringBuilder();
        for (String s : l) { b.append(s); }
        return b.toString();
    }

    /** He spoke: whoever he spoke to may answer without his name. */
    static void spoke(Puppet q, UUID to, String text) {
        long now = System.currentTimeMillis(), sound = text.length() * 75L;
        SAID.add(new Object[] {text, now + sound + 9000});
        while (SAID.size() > 12) { SAID.poll(); }
        if (to == null) { return; }
        Talk t = talk(to);
        // Somebody in the middle of a talk with another one stays with him.
        if (t.with != null && !t.with.equals(q.npc().getUniqueID()) && now < t.until && now - t.last < 15000) { return; }
        t.with = q.npc().getUniqueID(); t.misses = 0; t.last = now + sound; t.until = now + sound + TALK;
    }
    /** A sentence was not for him. Twice, and the talk is over until his name is said again. */
    static void missed(UUID by) { Talk t = TALKS.get(by); if (t != null && ++t.misses >= 2) { t.until = 0; t.misses = 0; t.deaf = System.currentTimeMillis() + 60000; } }
    static void greeted(Puppet q, EntityPlayerMP p) { Talk t = talk(p.getUniqueID()); t.with = q.npc().getUniqueID(); t.misses = 0; t.deaf = 0; t.last = System.currentTimeMillis(); t.until = t.last + TALK; }

    /** Whoever speaks is answered with the voice; whoever writes can read. */
    static boolean voiced(EntityPlayerMP p) { Talk t = TALKS.get(p.getUniqueID()); return t == null || t.with == null ? Voice.open(p) : t.voice || t.last == 0 && Voice.open(p); }
    /** With whom he is in a talk just now. */
    static String partner(EntityPlayerMP p) {
        Talk t = TALKS.get(p.getUniqueID());
        if (t == null || System.currentTimeMillis() > t.until) { return ""; }
        for (Puppet q : Puppet.all()) { if (q.npc().getUniqueID().equals(t.with)) { return Voice.reaches(p, q) ? q.name() : ""; } }
        return "";
    }
    /** Twice a second. */
    static void tick() {
        long now = System.currentTimeMillis();
        for (Iterator<Map.Entry<UUID, Wait>> i = WAITS.entrySet().iterator(); i.hasNext(); ) {
            Map.Entry<UUID, Wait> e = i.next();
            Wait w = e.getValue();
            // While he goes on speaking, and until that is written down, the rest is still to come.
            if (Voice.speaking(e.getKey()) && now < w.since + 40000) { w.at = Math.max(w.at, now + 2500); continue; }
            if (now < w.at) { continue; }
            i.remove();
            EntityPlayerMP p = Souls.mc().getPlayerList().getPlayerByUUID(e.getKey());
            if (p != null) { give(w.q, p, w.text, true); }
        }
    }
}
