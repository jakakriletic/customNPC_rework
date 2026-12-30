package noppes.npcs.rework.soul;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;
import noppes.npcs.CustomNpcs;
import noppes.npcs.LogWriter;
import noppes.npcs.rework.slave.Foreman;
import noppes.npcs.rework.slave.Plan;
import noppes.npcs.rework.smart.Puppet;

/** One mind: what he hears and what happens to him goes in, what he says and does comes out. Everything here belongs to the server thread. */
final class Soul implements Mcp.Kit, Session.Ear {
    /** How much somebody's word counts. */
    static final int STRANGER = 0, TRUSTED = 1, LORD = 2;
    private static final class Word { int power; String text, bare = ""; UUID by; boolean perhaps; UUID from; }

    final UUID id;
    final Character who;
    Puppet p;
    private Session s;
    private final ArrayDeque<Word> inbox = new ArrayDeque<Word>();
    /** The power behind what he does now. */
    volatile int power;
    /** Whoever he talks with; what he says reaches them wherever they are. */
    UUID speaker;
    /** The last words of a player that he acts on, or the sign he was given; he walks behind somebody only when these say so. */
    String asked = "";
    private String session = "";
    final List<String> memory = new ArrayList<String>();
    final Map<UUID, String> trusted = new HashMap<UUID, String>();
    final List<long[]> alarms = new ArrayList<long[]>();
    final List<String> alarmTexts = new ArrayList<String>();
    private final Tools tools = new Tools(this);
    private int seen, starting, failures;
    private long pause, lastWord = System.currentTimeMillis(), hurtAt, moodAt, urge = System.currentTimeMillis() + 180000;
    private boolean spoke, dirty, told, thinking;
    /** This turn is only about words that may have been for somebody else; he did something about them. */
    private boolean perhaps, acted, quiet;
    private EntityPlayerMP perhapsBy;
    private String perhapsText = "";
    private boolean perhapsVoice;
    final ArrayDeque<String> log = new ArrayDeque<String>();
    /** The whole talk with him, for his window. */
    final Chronicle talk;
    /** Words that may not have been for him come into it only when he takes them for his. */
    private Chronicle.Line unsure;
    /** Whether his own weapons have been looked after once. */
    private boolean kit;

    Soul(UUID id, Character who, Puppet p) { this.id = id; this.who = who; this.p = p; load(); talk = new Chronicle(new File(file().getPath().replaceAll("\\.json$", ".talk.txt"))); }

    private final ArrayDeque<Chronicle.Line> recent = new ArrayDeque<>();
    void written(byte kind, String name, String to, String text) {
        Chronicle.Line l = talk.add(kind, name, to, text);
        recent.addLast(l);
        if (recent.size() > 16) { recent.removeFirst(); }
        Window.add(this, l);
    }
    private void sure() { if (unsure != null) { Chronicle.Line l = unsure; unsure = null; written(l.kind, l.who, l.to, l.text); } }
    /** A sign from his window: done at once; he hears of it with the next thing. */
    void order(EntityPlayerMP from, int rank, String tool, JsonObject a, String label) {
        speaker = from.getUniqueID();
        asked = tool.equals("move") && Mcp.str(a, "how", "").equals("follow") ? "follow me" : "";
        written(Chronicle.SAID, from.getName(), p.name(), "\u00bb " + label);
        String r = tools.call(tool, a, rank).get(0).getAsJsonObject().get("text").getAsString();
        p.attend(from, 20);
        if (!tool.equals("my_men")) { p.go(); }
        p.npc().swingArm(net.minecraft.util.EnumHand.MAIN_HAND);
        event((from.getUniqueID().equals(p.lord()) ? "Your lord" : safe(from.getName())) + " gave you a sign with the hand and you obeyed at once (" + safe(label) + "): " + r, false, "");
    }

    // ---- his papers

    private File file() { return new File(CustomNpcs.getWorldSaveDirectory("souls"), id + ".json"); }
    private void load() {
        File f = file();
        if (!f.exists()) { return; }
        try {
            JsonObject o = new JsonParser().parse(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8)).getAsJsonObject();
            // Another character in the same body starts anew.
            if (!Mcp.str(o, "character", "").equals(who.id)) { return; }
            // Whoever learns another tongue would go on in the old one as long as he remembers the old talk.
            session = Mcp.str(o, "language", "").equals(who.language) ? Mcp.str(o, "session", "") : "";
            kit = Mcp.yes(o, "kit", false);
            known = Mcp.str(o, "story", "");
            for (JsonElement e : o.getAsJsonArray("memory")) { memory.add(e.getAsString()); }
            for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("trusted").entrySet()) { trusted.put(UUID.fromString(e.getKey()), e.getValue().getAsString()); }
            if (o.has("alarms")) { for (JsonElement e : o.getAsJsonArray("alarms")) { JsonObject a = e.getAsJsonObject(); alarms.add(new long[] {a.get("at").getAsLong()}); alarmTexts.add(a.get("text").getAsString()); } }
        } catch (IOException | RuntimeException bad) { LogWriter.error("RWSOUL memory of " + who.id, bad); }
    }
    void save() {
        talk.save();
        if (!dirty) { return; }
        dirty = false;
        JsonObject o = new JsonObject(), t = new JsonObject();
        JsonArray m = new JsonArray(), a = new JsonArray();
        o.addProperty("character", who.id);
        o.addProperty("session", session);
        o.addProperty("language", who.language);
        o.addProperty("kit", kit);
        o.addProperty("story", known);
        for (String x : memory) { m.add(x); }
        for (Map.Entry<UUID, String> e : trusted.entrySet()) { t.addProperty(e.getKey().toString(), e.getValue()); }
        for (int i = 0; i < alarms.size(); i++) { JsonObject q = new JsonObject(); q.addProperty("at", alarms.get(i)[0]); q.addProperty("text", alarmTexts.get(i)); a.add(q); }
        o.add("memory", m); o.add("trusted", t); o.add("alarms", a);
        try {
            File f = file(), n = new File(f.getPath() + ".new");
            Files.write(n.toPath(), new GsonBuilder().setPrettyPrinting().create().toJson(o).getBytes(StandardCharsets.UTF_8));
            Files.move(n.toPath(), f.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException bad) { LogWriter.error("RWSOUL memory of " + who.id, bad); }
    }
    void changed() { dirty = true; }

    // ---- who may what

    /** He leads a village that has sworn to nobody. */
    boolean free() { return noppes.npcs.rework.village.Villages.free(id); }

    int rank(EntityPlayerMP q) {
        if (free()) { return STRANGER; }
        if (q.getUniqueID().equals(p.lord()) || q.canUseCommand(2, "smart")) { return LORD; }
        return trusted.containsKey(q.getUniqueID()) ? TRUSTED : STRANGER;
    }
    EntityPlayerMP lord() { return p.lord() == null ? null : Souls.mc().getPlayerList().getPlayerByUUID(p.lord()); }
    /** The slaves he leads are those of his lord; without one he has his own. */
    Foreman foreman() {
        UUID v = noppes.npcs.rework.village.Villages.crew(id);
        if (v != null) { return Foreman.of(v, ""); }
        UUID o = p.lord() == null ? id : p.lord();
        EntityPlayerMP l = lord();
        return Foreman.of(o, l == null ? p.lord() == null ? p.name() : "" : l.getName());
    }
    UUID owner() { UUID v = noppes.npcs.rework.village.Villages.crew(id); return v != null ? v : p.lord() == null ? id : p.lord(); }

    // ---- what reaches him

    static String safe(String t) { return t.replaceAll("[\\p{Cntrl}\u00a7]", " ").replace('<', '(').replace('>', ')').trim(); }

    /** False when he cannot think: then he goes by the plain words. */
    boolean hear(Puppet p, EntityPlayerMP from, String text, boolean voice, String before) { return take(p, from, text, voice, null, before); }
    /** It may have been for him: he decides. */
    boolean perhaps(Puppet p, EntityPlayerMP from, String text, boolean voice, String how, String before) { return take(p, from, text, voice, how, before); }
    private boolean take(Puppet p, EntityPlayerMP from, String text, boolean voice, String how, String before) {
        this.p = p;
        if (System.currentTimeMillis() < pause) { return false; }
        if (how == null && p.lord() == null && !free() && from.canUseCommand(2, "smart")) { p.lord(from.getUniqueID()); }
        Word w = new Word();
        w.power = rank(from);
        w.by = from.getUniqueID();
        if (w.power == STRANGER && inbox.size() > 6) { return true; }
        text = safe(text);
        if (text.length() > 1500) { text = text.substring(0, 1500); }
        w.bare = text;
        w.perhaps = how != null;
        if (w.perhaps) { perhapsBy = from; perhapsText = text; perhapsVoice = voice; }
        Gossip.stop(this);
        String tag = w.perhaps ? "maybe" : "said";
        w.text = before + "<" + tag + " by=\"" + from.getName() + "\" rank=\"" + (free() ? "a foreigner, no friend of your village" : from.getUniqueID().equals(p.lord()) ? "your lord" : w.power == LORD ? "operator" : w.power == TRUSTED ? "trusted" : "stranger") + "\" distance=\"" + (from.world == p.npc().world ? (int) from.getDistance(p.npc()) + "" : "another world") + "\"" + (voice ? " heard=\"by voice, words may be misheard\"" : "") + (w.perhaps ? how : "") + ">" + text + "</" + tag + ">";
        inbox.add(w);
        note(from.getName() + (w.perhaps ? " (perhaps to him): " : ": ") + text);
        if (w.perhaps) { unsure = new Chronicle.Line(0, Chronicle.SAID, from.getName(), p.name(), text); } else { unsure = null; written(Chronicle.SAID, from.getName(), p.name(), text); }
        lastWord = System.currentTimeMillis();
        if (!w.perhaps && from.world == p.npc().world) { p.attend(from, 30 * 20); }
        flush();
        return true;
    }
    /** The console speaks as his lord does; for tests. */
    void console(String text, boolean stranger) {
        Word w = new Word();
        w.power = stranger ? STRANGER : LORD;
        w.bare = text;
        w.text = (stranger ? "<said by=\"Neznanec\" rank=\"stranger\" distance=\"3\">" : "<said by=\"your lord\" rank=\"your lord\" distance=\"3\">") + safe(text) + "</said>";
        inbox.add(w);
        note("console: " + text);
        flush();
    }
    /** The same for words that may be for somebody else. */
    void console(String text, int ago, boolean looks, String also) {
        Word w = new Word();
        w.power = LORD; w.perhaps = true; w.bare = text;
        w.text = "<maybe by=\"your lord\" rank=\"your lord\" distance=\"4\" heard=\"by voice, words may be misheard\" looks_at_you=\"" + (looks ? "yes" : "no") + "\" last_talk_with_you=\"" + (ago < 0 ? "not lately" : ago + " s ago") + "\" also_there=\"" + also + "\">" + safe(text) + "</maybe>";
        inbox.add(w);
        note("console (perhaps to him): " + text);
        flush();
    }
    /** Somebody starts to speak to him: he turns and opens his mind already. */
    void listen(Puppet p, EntityPlayerMP from) { this.p = p; p.attend(from, 15 * 20); if (s == null && starting == 0 && System.currentTimeMillis() > pause) { open("", 0); } }

    /** Another character speaks to him. */
    void told(Soul from, String text, boolean last) {
        if (System.currentTimeMillis() < pause) { return; }
        Word w = new Word();
        w.power = p.lord() != null && p.lord().equals(from.p.lord()) ? TRUSTED : STRANGER;
        w.from = from.id;
        w.text = "<said by=\"" + from.p.name() + "\" rank=\"" + (w.power == TRUSTED ? "serves the same lord" : "stranger") + "\" who=\"" + safe(from.who.title) + "\" distance=\"" + (int) from.p.npc().getDistance(p.npc()) + "\"" + (last ? " hint=\"your talk has gone on long enough; close it with one sentence, and do not ask anything\"" : "") + ">" + safe(text) + "</said>";
        inbox.add(w);
        note(from.p.name() + " (another one with a soul): " + text);
        written(Chronicle.SAID, from.p.name(), p.name(), text);
        p.attend(from.p.npc(), 20 * 20);
        flush();
    }
    /** The character he answers just now, not a player; null otherwise. */
    UUID aside;
    /** Until when he, or one of his men, is still speaking. */
    long speaks;

    /** Something he should know. Not urgent: it only comes along with the next thing that wakes him. */
    void event(String text, boolean wake) { event(text, wake, text); }
    /** shown: the same in short for people, in their tongue; "" = nothing. */
    void event(String text, boolean wake, String shown) {
        Word w = new Word();
        w.power = wake ? LORD : -1;
        w.text = "<event>" + text.replace("</", "< /") + "</event>";
        inbox.add(w);
        while (inbox.size() > 40) { inbox.poll(); }
        note("* " + text);
        if (!shown.isEmpty()) { written(Chronicle.EVENT, "", "", shown); }
        if (wake) { flush(); }
    }
    void hurt(Puppet p, Entity by, String how) {
        long now = System.currentTimeMillis();
        if (now - hurtAt < 90000 || by == null) { return; }
        hurtAt = now;
        event("You are being attacked by " + safe(by.getName()).replaceAll("^\\[|\\]$", "") + ". You defend yourself by yourself; your health is " + p.health() + " %.", true, sl() ? "Napadel ga je " + safe(by.getName()) + "." : safe(by.getName()) + " attacked him.");
    }
    private void note(String t) { log.add(t); while (log.size() > 60) { log.poll(); } LogWriter.info("RWSOUL " + who.id + " <- " + t); }

    /** Sends what waits, words of equal weight together. */
    private void flush() {
        if (inbox.isEmpty() || busy() || starting > 0) { return; }
        Word first = null;
        for (Word w : inbox) { if (w.power >= 0) { first = w; break; } }
        if (first == null) { return; }
        if (!Souls.spend()) { pause = System.currentTimeMillis() + 60000; tell(TextFormatting.GRAY + p.name() + (sl() ? ": preveč misli za to uro, razumem le preproste ukaze" : ": too many thoughts for this hour, plain orders only")); inbox.clear(); return; }
        int k = first.power;
        aside = null;
        boolean player = false;
        perhaps = true; acted = false; quiet = false;
        StringBuilder b = new StringBuilder(now()), said = new StringBuilder();
        for (Iterator<Word> i = inbox.iterator(); i.hasNext(); ) { Word w = i.next(); if (w.power == k || w.power < 0) { b.append('\n').append(w.text); said.append(w.bare).append(' '); if (w.power >= 0 && !w.perhaps) { perhaps = false; } if (w.by != null) { speaker = w.by; player = true; } if (w.from != null) { aside = w.from; } i.remove(); } }
        if (player) { aside = null; }
        if (said.toString().trim().length() > 0) { asked = said.toString(); }
        power = k;
        spoke = false;
        send(b.toString());
    }
    /** More from the same people while he is at it comes with the answer of the next tool. */
    String meanwhile() {
        StringBuilder b = new StringBuilder();
        for (Iterator<Word> i = inbox.iterator(); i.hasNext(); ) { Word w = i.next(); if (w.power == power || w.power < 0) { b.append('\n').append(w.text); if (!w.bare.isEmpty()) { asked += " " + w.bare; } if (w.power >= 0) { quiet = false; if (!w.perhaps) { perhaps = false; } } if (w.by != null) { speaker = w.by; } i.remove(); } }
        return b.length() == 0 ? "" : "\n\nMEANWHILE:" + b;
    }

    private String now() {
        BlockPos a = new BlockPos(p.npc());
        long t = p.npc().world.getWorldTime();
        EntityPlayerMP l = lord();
        return "<now>day " + (t / 24000 + 1) + ", " + String.format("%02d:%02d", (t / 1000 + 6) % 24, t % 1000 * 60 / 1000) + "; you are at x " + a.getX() + " y " + a.getY() + " z " + a.getZ() + (p.npc().dimension == 0 ? "" : " in dimension " + p.npc().dimension) + ", " + p.how() + ", health " + p.health() + " %"
                + (l == null ? p.lord() == null ? "; you have no lord" : "; your lord is not in the world" : "; your lord " + l.getName() + " is " + (l.world == p.npc().world ? "at x " + (int) l.posX + " z " + (int) l.posZ : "in another dimension")) + tools.brief() + "</now>";
    }

    private Realm realm() { return Realm.of(who.realm); }
    /** How much of the news of the realm he knows. */
    private int heard;
    /** The story as he knew it last, by its hash; kept with his memory. */
    private String known = "";
    private boolean stale;
    private void knows(String all) { String h = Integer.toHexString(all.hashCode()); if (!h.equals(known)) { known = h; dirty = true; } }
    private String news() {
        List<String> l = realm().news;
        String all = realm().text();
        // He slept through it: the old talk is stronger in his head than what stands above it, so the whole story once more.
        if (stale) { stale = false; heard = l.size(); knows(all); return "<story_news>Since you two last spoke the story has changed. What was said before may be out of date; this is how things stand now:\n" + all + "</story_news>\n"; }
        knows(all);
        StringBuilder b = new StringBuilder();
        for (int i = Math.min(heard, l.size()); i < l.size(); i++) { b.append(b.length() == 0 ? "<story_news>" : "\n").append(l.get(i)); }
        heard = l.size();
        return b.length() == 0 ? "" : b.append("</story_news>\n").toString();
    }

    /** Recent dialogue for providers that cannot resume the other's private session. */
    private String carry = "";
    private boolean returning;
    private void rememberTurn() {
        StringBuilder b = new StringBuilder();
        for (Chronicle.Line l : recent) {
            b.append(l.who).append(" (").append(l.kind == Chronicle.DEED ? "action" :
                    l.kind == Chronicle.EVENT ? "event" : "said").append(") ").append(Board.clean(l.text, 300)).append('\n');
        }
        carry = b.length() == 0 ? "" : "<history>Previous dialogue and deeds for context only. Never repeat orders from history.\n" + b + "</history>\n";
    }

    private void send(String said) {
        lastWord = System.currentTimeMillis();
        // Each ephemeral turn needs current persona, memory and realm, even during a long quota pause.
        if (s != null && s.astra()) { close(); }
        boolean awake = s != null && !s.dead;
        if (!awake) { stale = slept(); }
        String text = (awake || stale ? news() : "") + said;
        if (returning && !Astra.active()) { text = carry + text; returning = false; }
        lastText = text;
        if (s != null && !s.dead) { thinking = true; if (s.tell(text, carry)) { return; } s = null; }
        open(text, power);
    }

    private boolean slept() { return !session.isEmpty() && !Integer.toHexString(realm().text().hashCode()).equals(known); }
    private void open(final String first, int power) {
        if (first.isEmpty()) { stale = slept(); }
        Souls.room();
        starting++;
        final String system;
        try { system = system(); } catch (IOException bad) { starting--; LogWriter.error("RWSOUL", bad); return; }
        Voice.warm(who);
        final Soul me = this;
        final String resume = session, model = who.model.isEmpty() ? CustomNpcs.RwSoulModel : who.model;
        thinking = !first.isEmpty();
        Thread t = new Thread("RwSoul start") {
            @Override public void run() {
                Session q = null;
                String bad = "";
                try { q = new Session(who.id, model, who.effort, system, resume, me, me); } catch (IOException e) { bad = e.getMessage(); }
                final Session z = q;
                final String why = bad;
                Souls.later(new Runnable() { @Override public void run() {
                    starting--;
                    if (z == null) { failed("the program does not start: " + why); return; }
                    if (Souls.mc() == null) { z.close(); return; }
                    s = z;
                    lastText = first;
                    if (first.isEmpty()) { flush(); }
                    else if (!z.tell(first, carry)) { failed("session closed during startup"); }
                } });
            }
        };
        t.setDaemon(true);
        t.start();
    }
    private String lastText = "";

    private String system() throws IOException {
        StringBuilder m = new StringBuilder();
        for (String x : memory) { m.append("- ").append(x).append('\n'); }
        heard = realm().news.size();
        if (session.isEmpty()) { knows(realm().text()); }
        String text = which(Souls.text("soul.md"), who.calls);
        if (who.id.equals("harry")) {
            text = text.replaceAll("(?m)^(Your company:|Ships:|War:|Your things:|- Your soldiers).*", "");
        }
        // The example of a first word would be repeated in the wrong tongue.
        if (!tongue().equals("sl")) { text = text.replace("\"Razumem, takoj zberem ljudi.\"", "\"Understood, I'll round them up.\""); }
        return text.replace("{name}", p.name()).replace("{title}", who.title).replace("{persona}", who.persona).replace("{language}", tongue().equals("sl") ? "Slovenian (natural, spoken, with č š ž)" : "English, always and only English, also to those who speak Slovenian to you (you understand them perfectly, but no Slovenian word ever leaves your mouth)").replace("{feelings}", Voice.feels(who) ? FEELINGS : "").replace("{story}", realm().text()).replace("{memory}", m.length() == 0 ? "(nothing yet)" : m.toString());
    }
    /** {calls}..{/calls} is for whom may call soldiers out of nowhere, {leads}..{/leads} for whom may not. */
    static String which(String t, boolean calls) { return t.replaceAll("(?s)\\{" + (calls ? "leads" : "calls") + "\\}.*?\\{/" + (calls ? "leads" : "calls") + "\\}", "").replaceAll("\\{/?(?:calls|leads)\\}", ""); }
    private String tongue() { return who.language.isEmpty() ? sl() ? "sl" : "en" : who.language; }
    /** What his voice can do beside words. */
    private static final String FEELINGS = "\n- Your voice carries feelings: signs in square brackets are not read out but ACTED by it. Sounds, put where they happen: [laugh] [chuckle] [sigh] [groan] [gasp] [sniff] [cough] [clear throat] [shush]. Moods, put before the sentence they colour: [angry] [happy] [sarcastic] [whispering] [dramatic] [fear] [surprised] [crying]. Only these exact words. Use one in about every second answer, where a living man would really feel it, never two in a row, and never let a sign stand alone without words. Write as people talk: contractions, half sentences, a dash when you break off, an exclamation mark when you raise your voice.";
    private static final java.util.regex.Pattern SIGN = java.util.regex.Pattern.compile("\\[(?:laugh|chuckle|sigh|groan|gasp|sniff|cough|clear throat|shush|angry|happy|sarcastic|whispering|dramatic|fear|surprised|crying)\\]", java.util.regex.Pattern.CASE_INSENSITIVE);
    /** The words alone, as they are written over his head. */
    static String plain(String t) { return SIGN.matcher(t).replaceAll(" ").replaceAll("\\s+", " ").replaceAll(" ([,.!?;:])", "$1").trim(); }
    static boolean sl() { return !"en".equalsIgnoreCase(CustomNpcs.RwSmartLanguage); }

    // ---- what comes from him; these run on the thread of the session

    @Override public void said(final String text) {
        Souls.later(new Runnable() { @Override public void run() {
            // Stage directions and signs of a letter are not spoken.
            String t = text.replaceAll("\\*[^*\\n]{1,80}\\*", " ").replaceAll("[*_#`]", "").replaceAll("\\s+", " ").trim();
            if (plain(t).isEmpty() || plain(t).matches("[.… ]+|[(\\[].*[)\\]]") || t.startsWith("<")) { return; }
            // He has decided that it was not for him; what still slips out is not said.
            if (quiet) { note("(keeps to himself: " + t + ")"); return; }
            say(t);
        } });
    }
    /** Until when one of his men has the word. */
    long man;
    void say(final String acted) {
        final String t = plain(acted);
        if (t.isEmpty()) { return; }
        // One of his men has the word: he lets him finish.
        final long now = System.currentTimeMillis();
        if (man > now) { spoke = true; Gossip.at(man + 200, new Runnable() { @Override public void run() { say(acted); } }); return; }
        speaks = Math.max(speaks, now) + Gossip.length(t);
        spoke = true;
        log.add(p.name() + ": " + t);
        sure();
        EntityPlayerMP to = speaker == null || aside != null ? null : Souls.mc().getPlayerList().getPlayerByUUID(speaker);
        written(Chronicle.SELF, p.name(), to == null ? "" : to.getName(), t);
        LogWriter.info("RWSOUL " + who.id + " -> " + acted);
        // Whoever speaks with him is answered aloud and not in the chat; whoever writes reads.
        final Set<UUID> ears = new HashSet<UUID>();
        if (Voice.speaks(who)) { for (EntityPlayerMP x : Souls.mc().getPlayerList().getPlayers()) { if (Address.voiced(x)) { ears.add(x.getUniqueID()); } } }
        p.say(t, ears);
        final String words = t;
        if (Souls.mouth != null) { Souls.mouth.say(p.npc(), who, acted, new Runnable() { @Override public void run() { for (UUID u : ears) { EntityPlayerMP x = Souls.mc() == null ? null : Souls.mc().getPlayerList().getPlayerByUUID(u); if (x != null && (u.equals(speaker) || u.equals(p.lord()) || x.world == p.npc().world && x.getDistanceSq(p.npc()) < 400)) { x.sendMessage(new TextComponentString(TextFormatting.GOLD + "[" + p.name() + "] " + TextFormatting.RESET + words)); } } } }); }
        if (aside != null) { Address.spoke(p, null, t); Gossip.said(this, t); return; }
        Gossip.said(this, t);
        // Whoever he talks with hears him from afar too.
        EntityPlayerMP q = speaker == null ? lord() : Souls.mc().getPlayerList().getPlayerByUUID(speaker);
        if (q == null) { q = lord(); }
        Address.spoke(p, q == null ? null : q.getUniqueID(), t);
        if (q != null && q.world == p.npc().world && perhaps) { p.attend(q, 30 * 20); }
        if (q != null && !ears.contains(q.getUniqueID()) && (q.world != p.npc().world || q.getDistanceSq(p.npc()) > 19 * 19)) { q.sendMessage(new TextComponentString(TextFormatting.GOLD + "[" + p.name() + "] " + TextFormatting.RESET + t)); }
    }
    private void tell(String t) { EntityPlayerMP q = speaker == null ? lord() : Souls.mc().getPlayerList().getPlayerByUUID(speaker); if (q != null) { q.sendMessage(new TextComponentString(t)); } }

    @Override public void rest(final boolean bad, final String why) {
        Souls.later(new Runnable() { @Override public void run() {
            thinking = false;
            lastWord = System.currentTimeMillis();
            if (s != null && s.astra()) { returning = true; }
            if (s != null && !s.astra() && !s.id.isEmpty() && !s.id.equals(session) && !bad) { session = s.id; dirty = true; }
            if (bad) { failed(why); return; }
            if (Session.PARTIAL.equals(why)) {
                tell(TextFormatting.GRAY + p.name() + (sl() ? " je preklopil na Astro. Preveri, kaj je že opravil." : " switched to Astra. Check what was already done."));
            }
            rememberTurn();
            failures = 0;
            if (perhaps && !spoke && !acted) { if (speaker != null) { Address.missed(speaker); } note("(not for him)"); }
            else if (perhaps) { note("(it was for him)"); }
            perhaps = false;
            unsure = null;
            lastText = "";
            save();
            flush();
        } });
    }
    @Override public void gone(final String why) {
        Souls.later(new Runnable() { @Override public void run() {
            if (s != null && !s.dead) { return; }
            boolean mid = thinking;
            s = null;
            thinking = false;
            if (mid) { failed(why); }
        } });
    }
    private void failed(String why) {
        LogWriter.info("RWSOUL " + who.id + " cannot think: " + why);
        thinking = false;
        if (s != null) { s.close(); s = null; }
        // An old session that is no longer there is no reason to be silent: once more without it.
        if (!session.isEmpty() && why.toLowerCase(Locale.ROOT).contains("no conversation found")) { session = ""; dirty = true; if (!lastText.isEmpty()) { open(lastText, power); } return; }
        failures++;
        pause = System.currentTimeMillis() + (failures > 2 ? 600000 : 20000);
        inbox.clear();
        tell(TextFormatting.GRAY + p.name() + (sl() ? " se ne more zbrati (" : " cannot gather his thoughts (") + Board.clean(why.isEmpty() ? "no answer" : why, 160) + ")");
    }

    /** The words were for another one with a soul. */
    boolean pass(String name) { return perhaps && perhapsBy != null && !name.trim().isEmpty() && !name.trim().equalsIgnoreCase(p.name()) && Address.pass(name, perhapsBy, perhapsText, perhapsVoice); }

    // ---- his hands

    @Override public JsonArray tools() { if (who.id.equals("harry")) { return Tools.freightTools(); } JsonArray l = Tools.of(who.calls, who.labour); if (noppes.npcs.rework.village.Villages.crew(id) == null) { return l; } JsonArray v = new JsonArray(); v.addAll(l); v.add(Tools.VILLAGE); return v; }
    @Override public JsonArray call(final String tool, final JsonObject a) throws Exception {
        return Souls.sync(new java.util.concurrent.Callable<JsonArray>() { @Override public JsonArray call() {
            note("  " + tool + " " + Board.clean(a.toString(), 200));
            if (!tool.equals("quiet")) { sure(); if (!tool.equals("man_says")) { StringBuilder d = new StringBuilder(deed(tool)).append(':'); for (Map.Entry<String, JsonElement> e : a.entrySet()) { if (e.getValue().isJsonPrimitive()) { d.append(' ').append(e.getValue().getAsString()); } } written(Chronicle.DEED, p.name(), "", Board.clean(d.toString(), 160)); } }
            if (!tool.equals("quiet")) { acted = true; } else { quiet = true; }
            JsonArray r = tools.call(tool, a, power);
            String more = meanwhile();
            if (!more.isEmpty()) { r.add(Mcp.word(more)); }
            return r;
        } });
    }

    /** What he does, for people. */
    private static String deed(String tool) {
        if (!sl()) { return tool.replace('_', ' '); }
        String[] w = {"look", "ozre se", "map", "pogleda zemljevid", "move", "gre", "remember", "zapomni si", "forget", "pozabi", "remind_me", "misli na to", "trust", "zaupa", "design", "naroči načrt", "plans", "pregleda načrte", "plan", "načrt", "town", "naselje", "slaves", "pregleda sužnje", "recruit_slaves", "pokliče sužnje",
                "assign_slaves", "razdeli delo", "place_chests", "postavi skrinje", "dig_mine", "določi rudnik", "scout", "razišče okolico", "fell_trees", "pošlje drvarje", "materials", "material", "my_men", "njegovi možje", "ship", "ladja", "army", "pregleda vojske", "army_order", "ukaže vojski", "soldiers", "pregleda vojake", "raise_army", "zbere vojsko",
                "garrison", "postavi straže", "dismiss_soldiers", "odpusti vojake", "army_create", "ustanovi vojsko", "companions", "pokliče tovariše", "team_order", "gre na pohod", "team", "pogleda svojo četo", "my_things", "njegove stvari"};
        for (int i = 0; i < w.length; i += 2) { if (w[i].equals(tool)) { return w[i + 1]; } }
        return tool.replace('_', ' ');
    }

    // ---- time

    /** Twice a second while he is awake. */
    void tick(Puppet p) {
        this.p = p;
        seen = Souls.mc().getTickCounter();
        long now = System.currentTimeMillis();
        for (int i = alarms.size() - 1; i >= 0; i--) { if (alarms.get(i)[0] <= now) { String t = alarmTexts.remove(i); alarms.remove(i); dirty = true; event("You wanted to think of this now: " + t, true); } }
        tools.watch(now);
        if (!kit && p.npc().ticksExisted > 60) {
            kit = true; dirty = true;
            int lost = p.refit(who.things());
            if (lost > 0) { event("Your squire has brought your own gear in order: what was broken or lost of it is back with you, and it does not wear out any more. " + p.things(), false, sl() ? "Dobil je nazaj svojo opremo, ki se je zlomila ali izgubila; zdaj se ne obrabi več." : "He got his own broken or lost gear back; it does not wear out any more."); }
        }
        if (busy() && !spoke && !perhaps && speaker != null && now - moodAt > 700) {
            moodAt = now;
            EntityPlayerMP q = Souls.mc().getPlayerList().getPlayerByUUID(speaker);
            if (q != null) { q.sendStatusMessage(new TextComponentString(TextFormatting.GRAY + p.name() + (sl() ? " razmišlja" : " is thinking") + "...".substring(0, 1 + (int) (now / 700 % 3))), true); }
        }
        welcome(now);
        stir(now);
        flush();
        if (s != null && !busy() && now - lastWord > 600000 && inbox.isEmpty()) { close(); }
        if (dirty && seen % 600 < 10) { save(); }
    }
    /** When his lord was last about, and when any of them greeted somebody. */
    private long about;
    private static long greeted, stirred;
    private static final long AWAY = Long.getLong("rework.soul.away", 300) * 1000;
    /** His lord comes back after a while: he looks up and greets him; when several stand there, one speaks and the others only raise a hand. */
    private void welcome(long now) {
        EntityPlayerMP l = lord();
        if (l == null || l.world != p.npc().world || l.isSpectator()) { return; }
        double d = l.getDistanceSq(p.npc());
        if (d > 48 * 48) { return; }
        if (now - about < AWAY) { about = now; return; }
        if (d > 13 * 13 || !p.npc().canEntityBeSeen(l) || !p.idle() || p.asleep() || busy()) { return; }
        boolean first = about == 0;
        long gone = first ? 0 : (now - about) / 60000;
        about = now;
        if (s != null && now - lastWord < 60000) { return; }
        p.attend(l, 8 * 20);
        if (now - greeted < 25000) { p.npc().swingArm(net.minecraft.util.EnumHand.MAIN_HAND); return; }
        greeted = now;
        urge = Math.max(urge, now + 150000);
        Word w = new Word();
        w.power = TRUSTED;
        w.text = "<event>Your lord comes up to you" + (gone > 0 ? " after " + gone + " minutes away" : "; you have not seen him for a while") + ". Just now you: " + p.status() + ". Greet him in one short sentence, as you would: with what you were doing, what happened or what you remember of him; no question about orders.</event>";
        inbox.add(w);
        note("* his lord comes back");
    }

    /** Nobody has said anything for a while and his lord is near: he starts something himself. He has no more power then than one whom his lord trusts. */
    private void stir(long now) {
        if (who.lively == 0 || now < urge) { return; }
        EntityPlayerMP l = lord();
        if (l == null || l.world != p.npc().world || l.isSpectator() || l.getDistanceSq(p.npc()) > 40 * 40 || !p.idle() || p.asleep() || busy() || now - lastWord < 150000) { urge = now + 30000; return; }
        // One at a time; the others wait until he has had his say and perhaps an answer.
        if (now - stirred < 60000) { urge = now + 45000 + p.npc().getRNG().nextInt(90000); return; }
        stirred = now;
        // Not by the clock.
        urge = now + (long) (who.lively * (p.temper() == 0 ? 120000L : p.temper() == 1 ? 60000L : 40000L) * (0.7 + p.npc().getRNG().nextDouble() * 0.7));
        Soul mate = null;
        for (Soul o : Gossip.near(this, 16)) { if (o.tongue().equals(tongue()) && o.p.idle() && !o.p.asleep() && !o.busy() && !Gossip.talks(o) && now - o.lastWord > 60000) { mate = o; } }
        if (mate != null) { urge = now + (urge - now) / 2; if (p.npc().getRNG().nextInt(3) == 0) { mate = null; } }
        int men = p.men(14).size();
        Word w = new Word();
        w.power = TRUSTED;
        w.text = "<quiet_moment>Nobody has spoken to you for " + (now - lastWord) / 60000 + " minutes. Just now you: " + p.status() + ". Your lord is " + (int) l.getDistance(p.npc()) + " blocks away." + (p.npc().world.isRaining() ? " It rains." : "") + (mate != null ? " " + mate.p.name() + " (" + safe(mate.who.title) + "), who serves here too, is " + (int) mate.p.npc().getDistance(p.npc()) + " blocks from you and has nothing to do either: this time say something to him or her, beginning with the name; you will hear the answer." : men > 0 && p.npc().getRNG().nextInt(2) == 0 ? " " + men + " of your men stand near: this time a few words between you and one of them, with man_says." : "") + "</quiet_moment>";
        inbox.add(w);
        note("* quiet moment");
    }
    boolean gone(int tick) { return seen != 0 && tick - seen > 1200; }
    boolean busy() { return thinking || s != null && s.busy; }
    boolean open() { return s != null; }
    long lastWord() { return lastWord; }
    String state() { return (s == null ? "asleep" : busy() ? "thinking" : "awake") + (s != null && s.astra() ? " [Astra]" : "") + (s == null ? "" : ", " + s.turns + " turns, " + String.format("%.2f", s.dollars) + " $ worth") + (session.isEmpty() ? "" : ", session " + session) + (System.currentTimeMillis() < pause ? ", PAUSED" : ""); }
    void close() { if (s != null) { Session q = s; s = null; thinking = false; q.close(); } }
    void end() { close(); tools.cancel(); }
    void forget() { session = carry = ""; recent.clear(); returning = false; memory.clear(); dirty = true; close(); save(); }
}
