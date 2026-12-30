package noppes.npcs.rework.smart;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import noppes.npcs.CustomNpcs;
import noppes.npcs.controllers.data.Line;
import noppes.npcs.entity.EntityNPCInterface;

/** What he says and what he understands. Without Claude: short lines by character, orders by key words. With Claude: free talk. */
final class Talk {
    private final Mind m;
    private int quietUntil;

    Talk(Mind m) { this.m = m; }

    private static final Map<String, String[][]> LINES = new HashMap<String, String[][]>();
    private static void line(String k, String[] sl, String[] en) { LINES.put(k, new String[][] {sl, en}); }
    private static String[] l(String... s) { return s; }

    static {
        line("attacked", l("Hej! %s nas napada!", "Dobil boš, %s!", "Au! %s, to ti bo žal.", "%s je tu, k meni!"), l("Hey! %s attacks us!", "You'll pay for that, %s!", "%s is here, to me!"));
        line("flee", l("Preveč jih je, umik!", "Moram stran!", "Krijte me!"), l("Too many, back!", "I have to get out!", "Cover me!"));
        line("kill", l("Eden manj.", "Tako.", "%s je opravil."), l("One less.", "There.", "%s is done."));
        line("give", l("Na, %s, tebi bolj koristi.", "Drži, %s."), l("Here, %s, you need it more.", "Take it, %s."));
        line("base", l("Zdaj imamo dom.", "Ni palača, je pa nase."), l("Home at last.", "No palace, but ours."));
        line("strike", l("Zdaj! Na %s!", "Vsi naenkrat!", "Naprej!"), l("Now! At %s!", "All at once!", "Forward!"));
        line("retreat", l("Umik! Še se vidimo, %s.", "Nazaj, nazaj!"), l("Back! We'll meet again, %s."));
        line("won", l("Konec je, %s.", "Narejeno. Gremo."), l("It's over, %s.", "Done. Let's go."));
        line("recruit", l("Zdravo! Zbiramo ljudi, gremo nad %s. Si z nami?", "Bi rad kaj doživel? %s mora pasti.", "Potrebujemo močne roke proti %s."), l("Hello! We gather men against %s. Are you in?", "%s must fall. Join us?"));
        line("yes", l("Velja, grem z vami.", "Že dolgo čakam na to.", "Za %s? Takoj.", "Moj meč je vas."), l("I'm in.", "I waited for this.", "My sword is yours."));
        line("no", l("Ne, imam družino.", "To ni moja vojna.", "Pustite me pri miru."), l("No, I have a family.", "Not my war."));
        line("join", l("Hej, ti! Bi šel z mano?", "V moji četi je še prostor. Greš?", "Iščem dobre može. Si za?"), l("Hey, you! Come with me?", "There is room in my company. Are you in?"));
        line("command", l("%s je padel. Poveljstvo je moje!", "Zdaj vodim jaz. Vrsta naj drži!"), l("%s has fallen. I take command!", "I lead now. Hold the line!"));
        line("speech", l("Možje! Danes se bo pelo o nas. Držite vrsto in poslušajte rog!", "Pogledam vas in vidim vojsko, ki je ne ustavi nihče. Na pot!", "Ne tecite pred rogom, ne tecite za njim. Tecite z njim! Gremo!"), l("Men! They will sing of this day. Hold the line and listen for the horn!", "I look at you and see an army nobody can stop. March!"));
        line("plan", l("Pehota v sredino, konjenica na bok. Nihče ne gre pred znakom.", "Vsak ve, kje je njegovo mesto. Tiho na položaje."), l("Foot in the centre, horse on the wing. Nobody moves before the signal.", "You all know your places. Quietly now."));
        line("wait", l("Počakajte tu, takoj bom nazaj.", "Četa, varujte jašek.", "Vi stražite, jaz grem dol."), l("Wait here, I'll be back.", "Company, guard the shaft."));
        line("fallen", l("%s je padel!", "Ne, %s!", "%s, maščevali te bomo."), l("%s has fallen!", "No, %s!"));
        line("bring", l("Izvoli, %s.", "Tu imaš, %s, sveže iz zemlje."), l("Here you are, %s.", "Fresh from the ground, %s."));
        line("end", l("To je to. Kdor pade, pade kot junak.", "Pripravite loke. Gremo noter."), l("This is it.", "Bows ready. In we go."));
        line("dragon", l("ZMAJ JE PADEL!", "Uspelo nam je!"), l("THE DRAGON IS DOWN!", "We did it!"));
        line("hello", l("Zdravo, %s.", "Ja, %s?", "Imam delo, %s, a povej."), l("Hello, %s.", "Yes, %s?"));
        line("busy", l("Zdaj ne morem.", "Počakaj malo."), l("Not now."));
        line("order", l("Razumem.", "Velja, gremo.", "Že delam."), l("Understood.", "On it."));
        line("deny", l("Ti mi ne ukazujes.", "Kdo pa si ti?"), l("You don't give me orders.", "And who are you?"));
        line("BRAVE", l("Naj le pridejo.", "Danes je dober dan za boj."), l("Let them come.", "A good day for a fight."));
        line("CAREFUL", l("Nekaj mi ni všeč tukaj.", "Počasi in po vrsti."), l("I don't like it here.", "Step by step."));
        line("SNEAKY", l("Pssst.", "Hodi po robovih."), l("Psst.", "Keep to the edges."));
        line("GREEDY", l("Kje je zlato?", "To bo še nekaj vredno."), l("Where is the gold?", "That is worth something."));
        line("JOKER", l("Zakaj je creeper sam? Ker mu gre hitro na živce.", "Če umrem, dobi moj kramp Tine.", "Kopljem, torej sem."), l("I dig, therefore I am.", "If I die, my pickaxe goes to Tine."));
        line("STERN", l("Manj besed, več dela.", "Vrsta naj drzi."), l("Less talk, more work.", "Hold the line."));
    }

    static boolean sl() { return !"en".equalsIgnoreCase(CustomNpcs.RwSmartLanguage); }

    static String pick(String key, String arg, Random r) {
        String[][] all = LINES.get(key);
        if (all == null) { return ""; }
        String[] l = all[sl() ? 0 : 1];
        return l[r.nextInt(l.length)].replace("%s", arg == null ? "" : arg);
    }

    /** Whoever sneaks up on somebody keeps his mouth shut. */
    private boolean hush() { return m.fight.quiet; }

    void say(String text) {
        if (text == null || text.isEmpty()) { return; }
        m.npc.saySurrounding(new Line(text.length() > 220 ? text.substring(0, 220) : text));
        quietUntil = m.npc.ticksExisted + 80;
    }

    /** Something happened; he may say something about it. */
    void on(String what, String arg) {
        if (hush() && !what.equals("strike")) { return; }
        boolean big = what.equals("dragon") || what.equals("strike") || what.equals("won") || what.equals("recruit") || what.equals("end") || what.equals("bring");
        if (!big && (m.npc.ticksExisted < quietUntil || m.npc.getRNG().nextDouble() > 0.25 + m.persona().chatty * 0.6)) { return; }
        say(pick(what, arg, m.npc.getRNG()));
    }

    /** Once a second. */
    void idle() {
        if (!m.role().soul.isEmpty() || hush() || m.fight.busy() || m.npc.ticksExisted < quietUntil || m.npc.getRNG().nextDouble() > 0.0025 * m.persona().chatty || !audience()) { return; }
        say(pick(m.persona().name(), "", m.npc.getRNG()));
    }

    private boolean audience() { return m.npc.world.isAnyPlayerWithinRangeAt(m.npc.posX, m.npc.posY, m.npc.posZ, 16); }

    String accept(Task t) { return pick("order", "", m.npc.getRNG()) + " (" + t + ")"; }

    void greet(EntityPlayer p) {
        if (noppes.npcs.rework.village.Villages.blind(m.npc, p)) { return; }
        m.hands.look(p.posX, p.posY + 1.5, p.posZ);
        if (!m.role().soul.isEmpty()) { m.puppet().attend(p, 100); if (Puppet.souls != null && p instanceof EntityPlayerMP) { Puppet.souls.greeted(m.puppet(), (EntityPlayerMP) p); } }
        say(pick("hello", p.getName(), m.npc.getRNG()) + (may(p) && m.role().soul.isEmpty() ? " [" + m.status() + "]" : ""));
    }

    static void reply(EntityNPCInterface n, boolean yes, String arg) { n.saySurrounding(new Line(pick(yes ? "yes" : "no", arg, n.getRNG()))); }

    /** Only operators and whoever gave the team its task may give orders. */
    private boolean may(EntityPlayer p) { return !noppes.npcs.rework.village.Villages.free(m.npc.getUniqueID()) && (p.canUseCommand(2, "smart") || m.team != null && p.getUniqueID().equals(m.team.giver)); }

    /** Without hooks and in small letters: many write Primoz and mean Primož. Keeps the length. */
    static String fold(String s) {
        StringBuilder b = new StringBuilder(s.toLowerCase(Locale.ROOT));
        for (int i = 0; i < b.length(); i++) { int k = "čćšžđ".indexOf(b.charAt(i)); if (k >= 0) { b.setCharAt(i, "ccszd".charAt(k)); } }
        return b.toString();
    }
    static boolean same(String a, String b) { return fold(a).equals(fold(b)); }

    /** A player said something: the one he names, or the nearest one he looks at, answers. */
    static void heard(EntityPlayerMP p, String text) { if (Puppet.souls == null || !Puppet.souls.chat(p, text)) { nearest(p, text); } }
    static void nearest(EntityPlayerMP p, String text) {
        boolean souls = Puppet.souls != null && Puppet.souls.awake();
        String low = " " + fold(text).replaceAll("[^\\p{L}\\p{N}_ ]", " ") + " ";
        Mind to = null;
        boolean named = false;
        double best = 14 * 14;
        for (Team t : Teams.all()) {
            for (Mind m : t.live) {
                if (!m.npc.isEntityAlive() || souls && !m.role().soul.isEmpty()) { continue; }
                // His own general hears a lord who calls him by name, wherever they are.
                if (!m.role().soul.isEmpty() && t.giver != null && t.giver.equals(p.getUniqueID()) && low.startsWith(" " + fold(m.npc.getName()) + " ")) { to = m; named = true; best = -1; continue; }
                if (m.npc.world != p.world || noppes.npcs.rework.village.Villages.blind(m.npc, p)) { continue; }
                double d = m.npc.getDistanceSq(p);
                boolean n = low.contains(" " + fold(m.npc.getName()) + " ") && d < 48 * 48;
                if (n && !named && best >= 0) { named = true; best = Double.MAX_VALUE; }
                if ((n || !named) && d < best && (n || Assassin.looksAt(p, m.npc))) { best = d; to = m; }
            }
        }
        // Whoever is in the middle of a talk with him need not say his name again.
        if (to == null && !souls) { for (Team t : Teams.all()) { for (Mind m : t.live) { if (m.puppet != null && m.puppet.attend == p && !m.role().soul.isEmpty() && m.npc.world == p.world && m.npc.getDistanceSq(p) < 12 * 12) { to = m; } } } }
        if (to == null || to.talk.hush()) { return; }
        String said = text;
        if (named && fold(said.trim()).startsWith(fold(to.npc.getName()))) { said = said.trim().substring(to.npc.getName().length()).replaceFirst("^[\\s,:!]+", ""); }
        to.talk.answer(p, said);
    }

    private void answer(EntityPlayerMP p, String text) {
        m.hands.look(p.posX, p.posY + 1.5, p.posZ);
        if (!m.role().soul.isEmpty() && Puppet.souls != null && Puppet.souls.heard(m.puppet(), p, text)) { return; }
        plainly(p, text);
    }
    /** The words every smart NPC knows. */
    void plainly(EntityPlayerMP p, String text) {
        if ("harry".equals(m.role().soul)) { return; }
        String c = company(text);
        if (c != null) { if (!may(p)) { say(pick("deny", "", m.npc.getRNG())); return; } if (company(m, c, p)) { say(pick("order", "", m.npc.getRNG())); return; } }
        String g = War.words(text);
        if (g != null && (m.team.general != null || g.equals("me"))) { if (!may(p)) { say(pick("deny", "", m.npc.getRNG())); return; } m.team.giver = p.getUniqueID(); say(m.team.war.order(g.equals("me") ? m.npc.getName() : g)); return; }
        Task t = plain(p, text);
        if (t != null) { take(p, t, null); return; }
        if (m.role().claude || CustomNpcs.RwSmartClaude >= 2) { if (Claude.talk(m, p, text, may(p))) { return; } }
        if (m.npc.ticksExisted > quietUntil - 60) { say(pick("hello", p.getName(), m.npc.getRNG())); }
    }

    /** "Četa, napadi Zombie": what comes after the word for his men, or null. */
    private static String company(String text) {
        java.util.regex.Matcher x = java.util.regex.Pattern.compile("(?iu)^\\s*(?:četa|ceta|vojaki|company|men)[\\s,:!]+(.+)$").matcher(text.trim());
        return x.matches() ? x.group(1).replaceAll("[.!?]+$", "").trim() : null;
    }

    /** One order for his own men. False when it means nothing. */
    static boolean company(Mind m, String text, net.minecraft.entity.Entity from) {
        String[] w = text.trim().replaceFirst("(?i)^(recruit|naberi|rekrutiraj)\\s+(?=\\d)", "").split("\\s+", 2);
        String arg = w.length > 1 ? w[1].trim() : "";
        switch (w[0].toLowerCase(Locale.ROOT)) {
            case "follow": case "sledi": case "sledite": case "za": case "auto": m.company.order(Company.Order.AUTO, "", null); return true;
            case "hold": case "guard": case "drži": case "držite": case "drzi": case "drzite": case "čakaj": case "čakajte": case "varuj": case "varujte": case "stoj": case "stojte":
                m.company.order(Company.Order.HOLD, "", from != null && arg.matches("(?i)here|tu|tukaj|me") ? new net.minecraft.util.math.BlockPos(from) : m.feet()); return true;
            case "attack": case "napad": case "napadi": case "napadite": case "ubijte":
                if (arg.isEmpty()) { return false; }
                m.company.order(Company.Order.ATTACK, arg, null); return true;
            case "dismiss": case "razpusti": case "razid": case "domov": m.company.dismiss(); return true;
            default: if (!w[0].matches("\\d{1,2}")) { return false; } m.company.want = Math.min(Company.MAX, Integer.parseInt(w[0])); return true;
        }
    }

    /** Orders in plain words: "ubij Jaka", "sledi mi", "naberi diamond 5". */
    private static Task plain(EntityPlayer p, String text) {
        String s = text.trim().replaceAll("[.!?]+$", "").replaceAll("(?i)\\b(prosim|please|mi|me)\\b", " ").trim();
        Task t = Task.parse(s);
        if (t == null) { return null; }
        if (t.kind == Task.Kind.FOLLOW) { return new Task(t.kind, t.arg.isEmpty() ? p.getName() : t.arg, 0); }
        if ((t.kind == Task.Kind.KILL || t.kind == Task.Kind.RAID || t.kind == Task.Kind.GATHER) && t.arg.isEmpty()) { return null; }
        if ((t.kind == Task.Kind.GO) && t.place() == null) { return null; }
        // "Konec je" is talk, not an order.
        if ((t.kind == Task.Kind.BEAT || t.kind == Task.Kind.SETTLE || t.kind == Task.Kind.FREE || t.kind == Task.Kind.STOP) && s.split("\\s+").length > 3) { return null; }
        return t;
    }

    /** An order from a player: taken from those who may give one. */
    void take(EntityPlayerMP p, Task t, String words) {
        if (!may(p)) { say(pick("deny", "", m.npc.getRNG())); return; }
        m.team.order(t, p.getUniqueID());
        say(words == null || words.isEmpty() ? accept(t) : words);
    }

    void words(String s) { say(s); }
}
