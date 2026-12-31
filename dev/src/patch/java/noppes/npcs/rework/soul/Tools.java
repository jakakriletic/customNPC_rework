package noppes.npcs.rework.soul;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Supplier;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.army.Army;
import noppes.npcs.rework.army.ArmyActor;
import noppes.npcs.rework.army.ArmyCommandService;
import noppes.npcs.rework.slave.Foreman;
import noppes.npcs.rework.slave.Plan;
import noppes.npcs.rework.smart.Puppet;

/** What a mind can do in the world. Every tool says in words what came of it. Server thread only. */
final class Tools {
    private final Soul s;
    private Architect architect;
    /** What was known at the last look: plans under way, armies on the march, slaves alive. */
    private final Map<Integer, Plan.State> plans = new HashMap<Integer, Plan.State>();
    private final Map<String, String> armies = new HashMap<String, String>();
    private int slaves = -1, rounds;
    private long looked, troubleSince, troubleTold, lordSeen = System.currentTimeMillis();
    private String trouble = "", task = "";
    private boolean taskDone;

    Tools(Soul s) { this.s = s; }

    static final JsonArray LIST = new JsonArray();
    private static void t(String n, String what, String... a) { LIST.add(Mcp.tool(n, what, a)); }
    static {
        t("look", "Who and what is around you: people, soldiers, slaves, beasts, buildings, and your own state.", "radius?:int:up to 96, default 40");
        t("map", "A map of the land in letters (heights, water, trees, buildings) and a list of the buildings, in world coordinates. Takes a moment.", "x:int", "z:int", "radius:int:up to 80");
        t("move", "Where you yourself go or stay; your company comes along. come = you walk to whoever speaks and stay there: this is what 'come here' and 'come to me' mean. follow = you walk behind him wherever he goes until told otherwise: ONLY when he says so in plain words (follow me, come with me), never of your own accord. guard = stand watch there without moving. free = off duty round that place: you stroll, train, see to your men, sit at the fire. rounds = walk among the building sites and watch over the slaves.", "how:come|follow|stay|goto|guard|rounds|free", "whom?:text:player to come to or to follow, default whoever speaks", "place?:text:one of the PLACES by its name, instead of x and z; the only way to a spot under a roof or a bridge", "x?:int", "z?:int");
        t("story", "The story of the realm, which all who serve your lord know. set = this topic from now on reads so (the whole topic, also what stays true of it), add = some words more, drop = no longer true. Use it at once whenever your lord tells you something about the realm, the war, people or what has happened; not for orders and small talk. Keep his facts exactly, invent nothing, write in English, short.", "do:set|add|drop", "topic:text:an old one by its name, or a new one", "text?:text");
        t("place", "The PLACES you all know by name. set = a new one, or one that has moved or serves another purpose; without x z it is where the speaker stands (\"this is our armoury\"). drop = it is no more.", "do:set|drop", "name:text", "about?:text:what it is, who is there, what for", "x?:int", "y?:int", "z?:int");
        t("remember", "Keeps a fact for good, also after this talk is long forgotten: promises, names, wishes, places.", "fact:text");
        t("forget", "Drops remembered facts that contain these words.", "words:text");
        t("remind_me", "Wakes you after some minutes with this thought, to look after something.", "minutes:int", "about:text");
        t("trust", "Only on your lord's word: this player may give you orders too, or no longer.", "player:text", "yes:bool");
        t("design", "Sends an order to your architect, who draws ANYTHING that is to be built: walls, towers, gates, churches, castles, bridges, statues, ships, whole quarters. It takes him 1 to 5 minutes; the preview appears pale in the world and you are told when it is ready. Describe in English what is wanted, how large, in which style, and everything the lord said; add what you know of the place.",
                "name:text:short name for people, in the language of your lord", "what:text:the full order", "x?:int:middle of the site, default where your lord stands", "z?:int", "radius?:int:of the land he may draw on, 16-110; for a wall round a village a good deal more than the village. Default 48", "style?:text:materials, look", "change_plan?:int:number of a plan to be changed instead of a new one", "may_remove?:bool:existing buildings may be torn down; only when the lord wants it");
        t("plans", "All plans of buildings, how far they are and what they cost.");
        t("plan", "Orders about a plan. build = slaves begin; show = the lord sees the pale preview for two minutes; move = shifts a preview; remove = takes a plan away, and what stands of it is left.", "id:int", "do:build|pause|resume|remove|show|move", "dx?:int", "dy?:int", "dz?:int", "quarter_turns?:int");
        t("town", "A whole ready-made settlement at once, laid out by itself: houses, streets, square, wall. Good for a new village, city or castle town; for one special building use design.", "wish:text:in plain words, e.g. 'medieval village with 12 houses, church, smithy and palisade'", "x:int", "z:int");
        t("slaves", "How the slaves are: who does what, chests, mine, materials in store and what is missing, trouble, sites.");
        t("recruit_slaves", "Calls slaves; new ones come walking and you lead them. Free ones near you join as well. At most 32 in all. A wall round a village wants about 12 to 16, a house 4 to 6.", "count:int:how many you want in all");
        t("assign_slaves", "Divides the slaves: so many on building, so many in the mine (stone, ore), so many felling trees; the rest see for themselves where they are needed. With names and order you send single ones.", "builders?:int", "miners?:int", "woodcutters?:int", "names?:text:names with commas", "order?:auto|build|mine|wood|follow|stay|rest");
        t("place_chests", "You walk there and set up slave chests with your own hands: the slaves' store. They need at least one near the work, two or three for a big one.", "count?:int:1-4", "x?:int:near what, default near the work", "z?:int");
        t("dig_mine", "Says where the slaves dig their mine. Without it they choose themselves.", "x:int", "z:int");
        t("scout", "Your knowledge of the wider country: the nearest woods, water, mountains, plains or villages within 600 blocks.", "for:woods|water|mountains|plains|village");
        t("fell_trees", "Sends the woodcutters to a wood at this place, up to 400 blocks from the chests; near = back to the trees around the chests.", "x?:int", "z?:int", "near?:bool");
        t("materials", "free=true: the slaves need no materials, as in creative. Only when the lord asks for it.", "free:bool");
        t("my_men", "Your own company: up to 40 soldiers who walk behind you and fight beside you. gather = you walk over to your men, wherever they stand near here, call them, and they fall in behind you (you are told when they have). call = new ones come out of nowhere. follow, hold (wait there), line_up (in ranks, facing whoever speaks to you, or front_yaw), attack = you lead them against somebody by name or against all enemies round x z, form up before them and charge; you are told how it ended. dismiss = they stay behind where they are. report = how they are.", "do:gather|call|follow|hold|line_up|attack|dismiss|report", "whom?:text:gather: only men whose name contains this, or any = whoever of your lord's soldiers stands nearest, of every kind; call: kinds and numbers as in raise_army, default your usual men; attack: name of the enemy, only if a certain one is meant", "count?:int:gather: at most so many", "x?:int", "z?:int", "front_yaw?:int:0 south 90 west 180 north 270 east");
        t("man_says", "One of your own soldiers near you says this aloud, with his own mouth: an answer to you or to your lord, a joke, a grumble, a report. You know these men, so you lend them the words: short, plain, each with a nature of his own, never as polished as you. He speaks when you have finished your sentence, and you speak on when he has finished his. Two or three such lines make a scene; more than four are too many. Also when your lord speaks to the men himself.", "text:text", "who?:text:part of his name, default the one nearest to you");
        t("ship", "Men aboard a ship and ashore again. The lord steers her himself; your men only stand on her deck at their posts and sail with her. board = they walk to her, climb over her side and take their posts, however high her deck is: never send men onto a ship with army_order or my_men, those know no ships. ashore = they climb down and gather on the beach. report = ships in sight and who is aboard. Without x z it is the ship the speaker stands on, else the nearest one that lies on the water or the ground; never an airship up in the sky, those only with their x z and when he says airship or balloon. If you are told that there are several, ask him which. You are told by an event when all are aboard or ashore.", "do:board|ashore|report", "who?:text:which men: 'company' = those who follow you; the name of an army; 'free' = your men near here who follow nobody; 'all' = all of these together. Default your company, else your free men near; ashore: default everybody aboard", "only?:text:only some of them: names of soldiers with commas as in army and look, or 'melee' or 'shooters'", "except?:text:the same words; these stay", "count?:int:at most so many", "yourself?:bool:whether you go along; default yes with your company, otherwise no", "x?:int:where the ship lies; ashore: where they shall go on land", "z?:int");
        t("army", "Your lord's armies: men, where they stand, what they do.");
        t("army_order", "Commands an army like on the map. move = march there, attack = march there and fight whoever stands in the way, hold = stop and stand, stance = engage or passive.", "army:text", "do:move|attack|hold|stance", "place?:text:one of the PLACES, instead of x and z", "x?:int", "z?:int", "stance?:engage|passive", "formation?:none|legion|ring|column", "front_yaw?:int:which way they face there, 0 south 90 west 180 north 270 east", "append?:bool:one more point after the present march");
        t("soldiers", "The kinds of soldiers you can call in this world, with their strength.", "name?:text:only those whose name contains this");
        t("raise_army", "Calls soldiers: they fall in before you, in ranks, and serve in this army of your lord, new or old. Pick men who fit together and to what the lord asked for: strikers and some archers.", "army:text:its name, letters and digits only", "soldiers:text:kinds and numbers, e.g. 'Knight 20, Archer 10'; Archer@5 means the one of group 5");
        t("garrison", "Sets guards on the towers and walls that stand there, whoever has built them: archers on the high floors behind the parapets, looking outwards.", "soldier:text:one kind, best one that shoots", "x:int:middle of the place", "z:int", "radius:int:up to 90, so that it takes in all towers", "count?:int:default one for every tower");
        t("dismiss_soldiers", "Sends soldiers you have called home for good. Only on your lord's word.", "army?:text:default all, the guards too");
        t("army_create", "Founds an army of soldiers who stand near you and are in none yet.", "name:text:letters and digits only", "soldiers_called:text:part of the names of the soldiers to take", "radius?:int:up to 64");
        t("companions", "Calls up to 10 elite fighters of your own kind into your team. Only when the lord wants it.", "count:int");
        t("team_order", "Sends you and your team on an undertaking of your own with everything it takes: 'raid <name or x y z> <men>' = raise the army, muster, march or sail, attack; 'kill <name>' = assassinate; 'fight <name>'; 'gather <item> <n>' = with your whole team (what you fetch yourself: work); 'guard x y z'; 'go x y z'; 'settle'; 'serve' = back to your lord's side. For a raid under way: 'war now', 'war retreat', 'war home', 'war ships on', 'war army <name>'.", "order:text");
        t("team", "How your team and its undertaking are doing.");
        t("my_things", "What you carry and wear, and everything you can do with it. list = see it. wield = fight with this one from now on (what 'best' = your best again). wear = put on armour, a shield, or whatever belongs on the body or in the other hand. eat, drink = also potions. use = as with a right click: on the block at x y z (plant, light, till, pour, place, open a door, pull a lever with what 'hand'), or on somebody or at him (feed, tame, throw a potion or snowball). give = you walk to him and hand it over.",
                "do:list|wield|wear|eat|drink|use|give", "what?:text:the thing, by its name", "count?:int:give: how many, default all", "who?:text:player or name of somebody near", "x?:int", "y?:int", "z?:int");
        t("work", "Your own hands: everything a player can do himself. Give the whole list of jobs at once, separated by ';'; you do them one after another and are told at the end what came of each; if one fails, the rest is left. It takes the place of what you were doing. Use it for all small and middle work you do yourself; design and slaves are for real buildings. Coordinates: from look. Every y may be written g = the first free block over the ground there, g-1 = the ground block itself, g+1 = one above g.\n"
                + "get <item> [n]: until you carry n: from the ground, trees, beasts, table, furnace, with every step before that.\n"
                + "give <item|all|food> [n] [to <name>]: walk there and hand it over; default whoever speaks to you.\n"
                + "open [x y z]: look into a chest. take <item|all|food> [n] [from x y z], put <item|all|food> [n] [into x y z]: any chest, default the nearest that suits.\n"
                + "build <block> x y z [x2 y2 z2]: fill that box with blocks (a wall, a floor, a pillar, one torch). dig x y z [x2 y2 z2]: take everything out of that box (pit, tunnel, trench, levelling, tearing down). At most 600 blocks each. For stone in plain talk use cobblestone (stone itself must be smelted).\n"
                + "field <wheat|carrot|potato|beetroot_seeds> x g z x2 g z2: till and sow; water within 4 blocks is best. harvest [radius]: reap what is ripe and sow again.\n"
                + "hunt <cow|sheep|zombie|monsters> [n]: kill beasts or monsters within 64 and pick up what they leave. use <item|hand> on <animal or person> [n]: shear, milk, feed, breed, dye, heal. use <item|hand> at x y z: like a right click on that block. pickup [radius].\n"
                + "ride [horse|boat]: mount a tame one near. dismount. sleep [x y z]: lie down in a bed. go x z. wait <seconds>.\n"
                + "Example: 'get log 8; give log 8' or 'take gold_ingot all from 4 65 3; give gold_ingot' or 'build torch 5 g 5; build torch 9 g 5'.", "jobs:text");
        t("quiet", "Say nothing this time; call it when no word is needed, and always when a <maybe> was not for you. It ends your turn: whoever wants to say anything does not call it. If the words were plainly for another character here, name him.", "why:text:to whom or about what the words were, in a few words: 'to his mother', 'to Marko', 'curses the game', 'small event'", "meant_for?:text:only another character of yours whom these words were for, e.g. Marija");
    }

    /** Only for those who lead a village. */
    static final JsonObject VILLAGE = Mcp.tool("village", "The village you and the other leaders run: people, thralls, herds, fields, mine, stores. Day by day it runs by itself: the steward shares out the thralls; with this you see it and change it when your lord wishes, or when you judge it needful. order = one of: 'report' (everything, with numbers); 'thralls herd 3 farm 2 mine 3 wood 2 build 0' (only those named are fixed) or 'thralls auto' (the steward decides again); 'mine <x> <z>' (a new mine is dug there); 'grove <x> <z>' or 'grove near' (where trees are felled); 'herd <cow|sheep|pig|chicken|rabbit> <n>' (how many grown beasts are kept, the rest is slaughtered); 'crop <field number> <wheat|carrot|potato|beetroot>'; 'council' (all leaders meet now). The tools about slaves work on your thralls too.", "order:text");

    /** For whom may call nobody out of nowhere: the same without the tools that make men. */
    static final JsonArray LEADS = new JsonArray();
    private static final java.util.List<String> MAKES = java.util.Arrays.asList("soldiers", "raise_army", "garrison", "companions");
    static {
        for (com.google.gson.JsonElement e : LIST) {
            String n = e.getAsJsonObject().get("name").getAsString();
            if (MAKES.contains(n)) { continue; }
            LEADS.add(!n.equals("my_men") ? e : new com.google.gson.JsonParser().parse(e.toString().replace(" call = new ones come out of nowhere.", " Only men who stand in the world already; you cannot make new ones.").replace("\"gather\",\"call\",", "\"gather\",").replace(" call: kinds and numbers as in raise_army, default your usual men;", "")));
        }
    }
    /** What an officer of soldiers has no hand in. */
    private static final java.util.List<String> LABOUR = java.util.Arrays.asList("design", "plans", "plan", "town", "slaves", "recruit_slaves", "assign_slaves", "place_chests", "dig_mine", "fell_trees", "materials");
    private static final String SOLDIER = "slaves, building and labour are not your business: you command soldiers and nothing else. Say so in a sentence, in your own way";
    static JsonArray of(boolean calls, boolean labour) {
        JsonArray all = calls ? LIST : LEADS;
        if (labour) { return all; }
        JsonArray l = new JsonArray();
        for (com.google.gson.JsonElement e : all) { if (!LABOUR.contains(e.getAsJsonObject().get("name").getAsString())) { l.add(e); } }
        return l;
    }
    /** Building, digging and tilling with his own hands; everything else a man does for himself or in a fight. */
    static boolean toil(String jobs) { return java.util.regex.Pattern.compile("(?i)(?:^|;)\\s*(?:build|dig|field|harvest)\\b").matcher(jobs).find(); }
    private static final String NOBODY = "you cannot call new men out of nowhere; you lead only those who are here already (look, my_men gather, army, army_create)";

    private static final List<String> CIVIL = java.util.Arrays.asList("quiet", "look", "map", "place", "move", "remember",
            "forget", "remind_me", "slaves", "assign_slaves", "recruit_slaves", "place_chests", "scout", "work", "freight");

    static JsonArray freightTools() {
        JsonArray out = new JsonArray();
        for (com.google.gson.JsonElement e : LIST) {
            if (CIVIL.contains(e.getAsJsonObject().get("name").getAsString())) { out.add(e); }
        }
        out.add(Mcp.tool("freight", "Civilian ship and porters. report shows available workers and cargo. board takes you and existing porters aboard and remembers home. sail boards if needed and pilots to the coast at place or x z, staying aboard. fetch goes ashore if needed, visits the exact chests in order, loads real cargo (9 slots each, you yourself carry too), boards the same ship, sails HOME (override destination with place or x z), lands and delivers to your lord or a specified chest. deliver unloads retained cargo locally. ashore leaves the ship. stop cancels the route. Wait for the result event.",
                "do:report|board|sail|ashore|fetch|deliver|stop", "porters?:int:total number, default keep current crew", "names?:text:porters your lord named or pointed out, separated by commas; always give the names when you or he spoke of certain slaves",
                "together?:bool:for sail when your lord is travelling with you, wait for him aboard before sailing",
                "ship_x?:int", "ship_z?:int", "place?:text:destination harbour", "x?:int", "z?:int",
                "chests?:text:source x y z triples separated by semicolons", "item?:text:all, food or registry id",
                "count?:int:total items across all chests", "deposit?:text:destination chest x y z, default hand to owner"));
        return out;
    }

    static boolean civilian(String tool, String jobs) {
        if (!CIVIL.contains(tool)) { return false; }
        if ("work".equals(tool)) {
            for (String job : jobs.split(";")) {
                if (job.contains("\n") || job.contains("\r") || !job.trim().matches("(?i)(open|take|put|give)( +[^;]*)?")) { return false; }
            }
        }
        return true;
    }

    static BlockPos triple(String text) {
        String[] parts = text.trim().split(" +");
        if (parts.length != 3) { throw no("give x y z for each chest"); }
        try {
            int x = Integer.parseInt(parts[0]), y = Integer.parseInt(parts[1]), z = Integer.parseInt(parts[2]);
            if (Math.abs((long)x) > 29999984 || Math.abs((long)z) > 29999984 || y < 0 || y > 255) { throw no("outside world"); }
            return new BlockPos(x, y, z);
        } catch (NumberFormatException bad) { throw no("expected three whole coordinates"); }
    }

    private String freight(JsonObject a, Foreman f) {
        List<BlockPos> boxes = new ArrayList<>();
        String src = Mcp.str(a, "chests", "").trim();
        if (!src.isEmpty()) { for (String b : src.split(";")) { boxes.add(triple(b)); } }
        if (boxes.size() > 32) { throw no("at most 32 chests per crossing"); }
        BlockPos at = place(a);
        if (a.has("x") != a.has("z") || a.has("ship_x") != a.has("ship_z")) { throw no("give both x and z"); }
        if (at == null && a.has("x")) { at = triple(Mcp.num(a,"x",0) + " 64 " + Mcp.num(a,"z",0)); }
        BlockPos ship = a.has("ship_x") ? triple(Mcp.num(a,"ship_x",0) + " 64 " + Mcp.num(a,"ship_z",0)) : null;
        BlockPos drop = a.has("deposit") ? triple(Mcp.str(a,"deposit","")) : null;
        if (Mcp.num(a,"count",1) < 1) { throw no("positive item count required"); }
        try {
            return s.p.freight().order(Mcp.str(a,"do","report"), f, s.lord(), Mcp.num(a,"porters",-1), ship, at,
                    boxes, drop, Mcp.str(a,"item","all").trim().toLowerCase(Locale.ROOT), Mcp.num(a,"count",Integer.MAX_VALUE), Mcp.yes(a,"together",false), Mcp.str(a,"names",""),
                    text -> s.event(text, true));
        } catch (IllegalStateException bad) { throw no(bad.getMessage()); }
    }

    private static Mcp.Refused no(String s) { return new Mcp.Refused(s); }
    private WorldServer w() { return (WorldServer) s.p.npc().world; }
    private EntityPlayerMP speaker() { return s.speaker == null ? null : Souls.mc().getPlayerList().getPlayerByUUID(s.speaker); }
    private BlockPos me() { return new BlockPos(s.p.npc()); }

    private static final java.util.regex.Pattern NOT_ESCORT = java.util.regex.Pattern.compile("\\b(?:do not|don'?t|stop|quit|never|no more|ne|nehaj|nehi|neha)\\s+(?:\\p{L}+\\s+)?(?:follow\\w*|sledi\\p{L}*|hodi\\p{L}*\\s+za\\s+m\\p{L}+)");
    private static final java.util.regex.Pattern ESCORT = java.util.regex.Pattern.compile("\\bfollow|\\bcome (?:along|with)\\b|\\b(?:with|behind|after|beside) me\\b|\\b(?:by|at) my (?:side|back|heels?)\\b|\\bstay (?:close|near|with)\\b|\\baccompan|\\bescort|\\btag along\\b|\\blet'?s go\\b"
            + "|\\bsled|\\b(?:za|z|zraven|ob) (?:mano|menoj|meni|mene)\\b|\\bspremlja|\\bspremi me|\\bgremo\\b|\\bgreva\\b");
    /** Whether these words ask him to walk behind somebody; "come here" does not. */
    static boolean escort(String words) {
        String t = words.toLowerCase(java.util.Locale.ROOT).replace('\u2019', '\'');
        return ESCORT.matcher(NOT_ESCORT.matcher(t).replaceAll(" ")).find();
    }

    JsonArray call(String tool, JsonObject a, int power) {
        if (s.p.npc().isDead || s.p.npc().world == null) { throw no("you are not in the world just now"); }
        if (s.who.id.equals("harry") && !civilian(tool, Mcp.str(a, "jobs", ""))) { throw no("You handle cargo, never soldiers or combat."); }
        if (tool.equals("freight") && (!s.who.id.equals("harry") || power < Soul.LORD)) { throw no("Only your lord can order freight."); }
        if (!s.who.labour && (LABOUR.contains(tool) || tool.equals("work") && toil(Mcp.str(a, "jobs", "")))) { throw no(SOLDIER); }
        boolean harmless = java.util.Arrays.asList("look", "map", "scout", "plans", "slaves", "army", "soldiers", "team", "quiet", "remember", "man_says").contains(tool);
        if (power < Soul.TRUSTED && !harmless) { throw no(s.free() ? "Nobody but the jarl and the council of your village orders you to do that; this one is no friend of yours." : "This stranger may not order you to do that. Your lord or somebody he trusts must ask."); }
        String r = run(tool, a, power);
        return Mcp.text(r);
    }

    private String run(String tool, JsonObject a, int power) {
        MinecraftServer mc = Souls.mc();
        Foreman f = s.foreman();
        switch (tool) {
            case "freight": return freight(a, f);
            case "quiet": return s.pass(Mcp.str(a, "meant_for", "")) ? "ok, the words were passed on; your turn is over, no text" : "ok; your turn is over, no text";
            case "village": {
                String q = Mcp.str(a, "order", "report"), r = noppes.npcs.rework.village.Villages.order(s.id, q);
                if (r == null) { throw no("you lead no village"); }
                return r;
            }
            case "look": return look(Math.max(8, Math.min(96, Mcp.num(a, "radius", 40))));
            case "map": return map(Mcp.num(a, "x", me().getX()), Mcp.num(a, "z", me().getZ()), Math.max(8, Math.min(80, Mcp.num(a, "radius", 40))));
            case "move": return move(a);
            case "work": {
                final EntityPlayerMP q = speaker() != null ? speaker() : s.lord();
                String bad = s.p.work(Mcp.str(a, "jobs", ""), q == null ? "" : q.getName(), power >= Soul.LORD, (ok, text) -> s.event((ok ? "Your work is done: " : "Your work stopped: ") + text + ".", true));
                if (bad != null) { throw no(bad); }
                s.p.go();
                return "you begin; you are told when it is done, so say nothing of the result yet";
            }
            case "remember": {
                String t = Board.clean(Mcp.str(a, "fact", ""), 400);
                if (t.isEmpty()) { throw no("what?"); }
                if (power < Soul.TRUSTED) { EntityPlayerMP q = speaker(); t = "(told by the stranger " + (q == null ? "?" : q.getName()) + ") " + t; }
                if (s.memory.size() >= 80) { throw no("your memory is full; forget something old first"); }
                s.memory.add(t); s.changed();
                return "remembered";
            }
            case "forget": {
                String t = Mcp.str(a, "words", "").toLowerCase(Locale.ROOT);
                int n = 0;
                for (int i = s.memory.size() - 1; i >= 0; i--) { if (!t.isEmpty() && s.memory.get(i).toLowerCase(Locale.ROOT).contains(t)) { s.memory.remove(i); n++; } }
                s.changed();
                return n + " facts forgotten";
            }
            case "remind_me": {
                if (s.alarms.size() >= 12) { throw no("too many reminders already"); }
                int m = Math.max(1, Math.min(1440, Mcp.num(a, "minutes", 5)));
                s.alarms.add(new long[] {System.currentTimeMillis() + m * 60000L});
                s.alarmTexts.add(Board.clean(Mcp.str(a, "about", ""), 300));
                s.changed();
                return "you will think of it in " + m + " minutes";
            }
            case "trust": {
                if (power < Soul.LORD) { throw no("only your lord decides that"); }
                String n = Mcp.str(a, "player", "");
                com.mojang.authlib.GameProfile g = mc.getPlayerProfileCache().getGameProfileForUsername(n);
                EntityPlayerMP q = mc.getPlayerList().getPlayerByUsername(n);
                UUID id = q != null ? q.getUniqueID() : g != null ? g.getId() : null;
                if (id == null) { throw no("nobody called " + n + " is known here"); }
                if (Mcp.yes(a, "yes", true)) { s.trusted.put(id, n); } else { s.trusted.remove(id); }
                s.changed();
                return Mcp.yes(a, "yes", true) ? n + " may give you orders" : n + " is a stranger to you again";
            }
            case "story": {
                if (power < Soul.LORD) { throw no("only your lord tells you how things stand in the realm; remember it for yourself if it matters"); }
                Realm r = Realm.of(s.who.realm);
                String how = Mcp.str(a, "do", "add"), t = Mcp.str(a, "topic", "");
                if (how.equals("drop")) { if (!r.drop(t)) { throw no("there is no such topic; topics: " + String.join(", ", r.story.keySet())); } return "it is no longer part of the story"; }
                String bad = r.tell(t, Mcp.str(a, "text", ""), how.equals("add"));
                if (bad != null) { throw no(bad); }
                return "all who serve your lord know it from now on";
            }
            case "place": {
                if (power < Soul.LORD) { throw no("only your lord names places"); }
                Realm r = Realm.of(s.who.realm);
                String n = Mcp.str(a, "name", "");
                if (Mcp.str(a, "do", "set").equals("drop")) { if (!r.unmark(n)) { throw no("no such place; there are: " + r.names()); } return "forgotten"; }
                EntityPlayerMP q = speaker() != null ? speaker() : s.lord();
                BlockPos o = a.has("x") && a.has("z") ? new BlockPos(Mcp.num(a, "x", 0), a.has("y") ? Mcp.num(a, "y", 64) : spot(Mcp.num(a, "x", 0), Mcp.num(a, "z", 0)).getY(), Mcp.num(a, "z", 0)) : r.place(n) != null && !Mcp.str(a, "about", "").isEmpty() ? null : q == null ? me() : new BlockPos(q);
                String bad = r.mark(n, o, Mcp.str(a, "about", ""));
                if (bad != null) { throw no(bad); }
                return "everybody knows that place now";
            }
            case "design": return design(a, f);
            case "plans": {
                StringBuilder b = new StringBuilder();
                for (Plan p : f.plans()) { b.append(f.about(p)).append('\n'); }
                if (architect != null) { b.append("The architect is drawing ").append(architect.about()).append('\n'); }
                return b.length() == 0 ? "no plans" : b.toString();
            }
            case "plan": return plan(a, f);
            case "town": {
                JsonObject o = new JsonObject();
                o.addProperty("wish", Mcp.str(a, "wish", ""));
                List<String> out = new ArrayList<String>();
                int x = Mcp.num(a, "x", me().getX()), z = Mcp.num(a, "z", me().getZ());
                if (!w().isBlockLoaded(new BlockPos(x, 64, z))) { throw no("that is too far off; go there first"); }
                Plan p = f.town(w(), new BlockPos(x, Foreman.ground(w(), x, z), z), o, out);
                show(f);
                StringBuilder b = new StringBuilder();
                for (String l : out) { b.append(net.minecraft.util.text.TextFormatting.getTextWithoutFormattingCodes(l)).append('\n'); }
                return p == null ? "that did not work: " + b : "The preview stands. " + f.about(p) + "\n" + b;
            }
            case "slaves": { String t = f.sites(); return f.people() + (t.isEmpty() ? "" : "\nSites: " + t); }
            case "recruit_slaves": {
                int n = Math.max(1, Math.min(Foreman.MOST, Mcp.num(a, "count", 8))), had = f.count();
                if (had >= n) { return "you already have " + had; }
                int free = f.take(w(), me()), more = f.call(w(), me(), n - f.count());
                slaves = f.count();
                return (free > 0 ? free + " free ones near you joined, " : "") + more + " new ones are on their way here on foot; " + f.count() + " in all" + (f.chests() == 0 && !f.free() ? ". They have no slave chest yet" : "");
            }
            case "assign_slaves": {
                String n = Mcp.str(a, "names", "");
                if (!n.isEmpty()) {
                    int k = 0;
                    for (String q : n.split("\\s*,\\s*")) { if (f.order(q.trim(), Mcp.str(a, "order", "auto")) > 0) { k++; } }
                    return k + " of them have their order";
                }
                if (a.has("order") && !a.has("builders") && !a.has("miners") && !a.has("woodcutters")) { return f.order("", Mcp.str(a, "order", "auto")) + " slaves have their order"; }
                return f.shares(Mcp.num(a, "builders", 0), Mcp.num(a, "miners", 0), Mcp.num(a, "woodcutters", 0)) + ". " + f.people();
            }
            case "place_chests": return chests(a, f);
            case "dig_mine": return f.mine(w(), Mcp.num(a, "x", me().getX()), Mcp.num(a, "z", me().getZ()));
            case "scout": return scout(Mcp.str(a, "for", "woods"));
            case "fell_trees": {
                if (f.home() == null) { throw no("place a slave chest first"); }
                if (Mcp.yes(a, "near", false) || !a.has("x") || !a.has("z")) { f.fell(w(), null); return "they fell what grows near the chests"; }
                int x = Mcp.num(a, "x", 0), z = Mcp.num(a, "z", 0);
                if (Math.abs(x - f.home().getX()) > 400 || Math.abs(z - f.home().getZ()) > 400) { throw no("that is too far for the slaves to carry logs; at most 400 blocks from the chests"); }
                f.fell(w(), new BlockPos(x, 64, z));
                return "the woodcutters go to the wood at x " + x + " z " + z + "; in a minute `slaves` tells how many trees they found there";
            }
            case "materials": {
                EntityPlayerMP q = speaker();
                boolean on = Mcp.yes(a, "free", false);
                if (on && (power < Soul.LORD || q == null || !(q.capabilities.isCreativeMode || q.canUseCommand(2, "slave")))) { throw no("only an operator can grant free materials"); }
                f.free(on);
                return on ? "the slaves need no materials now" : "the slaves have to earn every block again";
            }
            case "my_men": return men(mc, a, power);
            case "man_says": return manSays(a);
            case "ship": return ship(mc, a, power);
            case "army": return armies(mc);
            case "army_order": return armyOrder(mc, a);
            case "soldiers": return Barracks.list(w(), Mcp.str(a, "name", ""));
            case "raise_army": return raise(mc, a, power);
            case "garrison": return garrison(a, power);
            case "dismiss_soldiers": return dismiss(mc, a, power);
            case "army_create": return found(mc, a, power);
            case "companions": {
                if (!s.who.calls) { throw no(NOBODY); }
                if (power < Soul.LORD) { throw no("only your lord may call them"); }
                int n = s.p.companions(Math.max(1, Math.min(10, Mcp.num(a, "count", 1))));
                return n == 0 ? "there are as many of your kind in the world as it can bear" : n + " joined you";
            }
            case "my_things": return things(a, power);
            case "team_order": {
                String t = Board.clean(Mcp.str(a, "order", ""), 120), l = t.toLowerCase(Locale.ROOT);
                if (l.startsWith("war ")) { return s.p.war(t.substring(4)); }
                if ((l.startsWith("raid") || l.startsWith("kill") || l.startsWith("fight")) && power < Soul.LORD) { throw no("only your lord sends you to war"); }
                if (l.startsWith("raid") && s.p.army().isEmpty()) { List<Army> q = ArmyCommandService.list(mc, actor(mc)); if (q.size() == 1) { s.p.army(q.get(0).name()); } else if (q.size() > 1) { throw no("which army? first: team_order 'war army <name>'; there are " + names(q)); } }
                String bad = s.p.order(t);
                if (bad != null) { throw no(bad); }
                task = l.startsWith("fight") ? "" : s.p.task(); taskDone = false; s.p.go();
                return "you set out: " + s.p.task();
            }
            case "team": return s.p.team();
            default: throw no("no such tool");
        }
    }

    // ---- seeing

    private String look(int r) {
        EntityNPCInterface n = s.p.npc();
        StringBuilder b = new StringBuilder();
        b.append("You at x ").append(me().getX()).append(" y ").append(me().getY()).append(" z ").append(me().getZ()).append(": ").append(s.p.status()).append(s.p.working().isEmpty() ? "" : ", at work: " + s.p.working()).append(", health ").append(s.p.health()).append(" %").append(s.p.fights() ? ", FIGHTING" : "").append(s.p.trouble().isEmpty() ? "" : ", trouble: " + s.p.trouble()).append(". You carry: ").append(s.p.carries()).append('\n');
        TreeMap<String, int[]> groups = new TreeMap<String, int[]>();
        AxisAlignedBB q = n.getEntityBoundingBox().grow(r, 40, r);
        for (EntityLivingBase e : n.world.getEntitiesWithinAABB(EntityLivingBase.class, q)) {
            if (e == n || !e.isEntityAlive()) { continue; }
            if (e instanceof EntityPlayer) {
                if (((EntityPlayer) e).isSpectator() || noppes.npcs.rework.village.Villages.blind(n, e)) { continue; }
                b.append("Player ").append(e.getName()).append(e.getUniqueID().equals(s.p.lord()) ? " (your lord)" : e instanceof EntityPlayerMP && s.rank((EntityPlayerMP) e) == Soul.TRUSTED ? " (trusted)" : "").append(" at x ").append((int) e.posX).append(" y ").append((int) e.posY).append(" z ").append((int) e.posZ).append(", health ").append((int) e.getHealth()).append('/').append((int) e.getMaxHealth());
                if (!e.getHeldItemMainhand().isEmpty()) { b.append(", holds ").append(e.getHeldItemMainhand().getDisplayName()); }
                b.append('\n');
                continue;
            }
            String k;
            if (e instanceof EntityNPCInterface) {
                EntityNPCInterface o = (EntityNPCInterface) e;
                String army = o.getRwArmy();
                k = Puppet.smart(o) ? "Smart NPC " + o.getName() : "NPC " + o.getName() + (army == null || army.isEmpty() ? "" : " of the army " + army) + (o.getFaction() == null ? "" : " [" + o.getFaction().name + "]") + (n.getFaction() != null && o.getFaction() != null && o.getFaction().isAggressiveToNpc(n) ? " HOSTILE" : "");
            } else { k = (e instanceof net.minecraft.entity.monster.IMob ? "Monster " : "Animal ") + e.getName(); }
            int[] g = groups.get(k);
            if (g == null) { if (groups.size() > 60) { continue; } groups.put(k, g = new int[] {0, 0, 0, 0, 0, 0, 99999}); }
            g[0]++; g[1] += (int) e.posX; g[2] += (int) e.posZ;
            int d = (int) e.getDistanceSq(n);
            if (d < g[6]) { g[6] = d; g[3] = net.minecraft.util.math.MathHelper.floor(e.posX); g[4] = net.minecraft.util.math.MathHelper.floor(e.posY); g[5] = net.minecraft.util.math.MathHelper.floor(e.posZ); }
        }
        for (Map.Entry<String, int[]> e : groups.entrySet()) { int[] g = e.getValue(); b.append(e.getKey()).append(g[0] > 1 ? " x" + g[0] : "").append(" around x ").append(g[1] / g[0]).append(" z ").append(g[2] / g[0]).append(g[0] > 1 ? ", the nearest at x " + g[3] + " y " + g[4] + " z " + g[5] : "").append('\n'); }
        things(b, Math.min(r, 20));
        String sail = s.p.ships(speaker() != null ? speaker() : s.lord(), 160);
        if (!sail.isEmpty()) { b.append("Ships: ").append(sail).append('\n'); }
        sail = s.p.aboardReport();
        if (!sail.isEmpty()) { b.append("Aboard: ").append(sail).append('\n'); }
        b.append("Biome ").append(n.world.getBiome(me()).getRegistryName().getResourcePath()).append(n.world.isDaytime() ? ", day" : ", night").append(n.world.isRaining() ? ", rain" : "");
        return b.toString();
    }
    /** What stands about that one can use, as a player sees it at a glance: how many and where the nearest is. */
    private void things(StringBuilder b, int r) {
        TreeMap<String, int[]> had = new TreeMap<String, int[]>();
        BlockPos c = me();
        int boxes = 0;
        for (BlockPos p : BlockPos.getAllInBoxMutable(c.add(-r, -5, -r), c.add(r, 7, r))) {
            if (!w().isBlockLoaded(p)) { continue; }
            net.minecraft.block.state.IBlockState o = w().getBlockState(p);
            net.minecraft.block.Block k = o.getBlock();
            String t = k == net.minecraft.init.Blocks.AIR ? null : w().getTileEntity(p) instanceof net.minecraft.inventory.IInventory || k == net.minecraft.init.Blocks.CRAFTING_TABLE || k == net.minecraft.init.Blocks.ANVIL || k instanceof net.minecraft.block.BlockLever || k instanceof net.minecraft.block.BlockButton ? k.getRegistryName().getResourcePath()
                    : k instanceof net.minecraft.block.BlockBed ? o.getValue(net.minecraft.block.BlockBed.PART) == net.minecraft.block.BlockBed.EnumPartType.FOOT ? "bed" : null : k instanceof net.minecraft.block.BlockDoor ? o.getValue(net.minecraft.block.BlockDoor.HALF) == net.minecraft.block.BlockDoor.EnumDoorHalf.LOWER ? "door" : null
                    : k instanceof net.minecraft.block.BlockLog ? "tree trunk" : o.getMaterial() == net.minecraft.block.material.Material.WATER ? "water" : o.getMaterial() == net.minecraft.block.material.Material.LAVA ? "LAVA" : k instanceof net.minecraft.block.BlockCrops ? ((net.minecraft.block.BlockCrops) k).isMaxAge(o) ? "ripe " + k.getRegistryName().getResourcePath() : "young " + k.getRegistryName().getResourcePath() : null;
            if (t == null) { continue; }
            if (k instanceof net.minecraft.block.BlockChest && s.who.id.equals("harry") && boxes++ < 32) {
                b.append("Chest ").append(p.getX()).append(" ").append(p.getY()).append(" ").append(p.getZ()).append(" / ");
            }
            int d = (int) p.distanceSq(c);
            int[] g = had.get(t);
            if (g == null) { had.put(t, g = new int[] {0, 0, 0, 0, 99999}); }
            g[0]++;
            if (d < g[4]) { g[4] = d; g[1] = p.getX(); g[2] = p.getY(); g[3] = p.getZ(); }
        }
        if (!had.isEmpty()) { b.append("Within ").append(r).append(" blocks: "); }
        for (Map.Entry<String, int[]> e : had.entrySet()) { int[] g = e.getValue(); b.append(e.getKey()).append(g[0] > 1 ? " x" + g[0] + ", nearest" : "").append(" at ").append(g[1]).append(' ').append(g[2]).append(' ').append(g[3]).append("; "); }
        if (!had.isEmpty()) { b.append('\n'); }
        for (net.minecraft.entity.item.EntityItem e : w().getEntitiesWithinAABB(net.minecraft.entity.item.EntityItem.class, s.p.npc().getEntityBoundingBox().grow(12, 5, 12))) { b.append("On the ground lies ").append(e.getItem().getCount()).append("x ").append(e.getItem().getDisplayName()).append('\n'); if (b.length() > 6000) { break; } }
    }
    private String map(int x, int z, int r) {
        if (!w().isBlockLoaded(new BlockPos(x, 64, z))) { throw no("too far off to see; go there first"); }
        Land l = new Land(w(), new BlockPos(x, 64, z), r);
        long t = System.nanoTime();
        while (!l.take(w())) { if (System.nanoTime() - t > 400000000L) { throw no("too much at once; take a smaller radius"); } }
        StringBuilder b = new StringBuilder("World x = " + l.cx + " + map x, world z = " + l.cz + " + map z.\n");
        b.append(l.about()).append(l.map(-r, -r, r, r, r > 40 ? 3 : 2));
        return b.toString();
    }

    /** From the climate map: no land has to be made for it. */
    private String scout(String what) {
        BlockPos m = me();
        if (what.equals("village")) { BlockPos p = w().findNearestStructure("Village", m, false); return p == null ? "you know of no village" : "a village at x " + p.getX() + " z " + p.getZ() + ", " + far(p.getX(), p.getZ()); }
        StringBuilder b = new StringBuilder();
        java.util.List<int[]> had = new ArrayList<int[]>();
        for (int r = 0; r <= 600 && had.size() < 5; r += 24) {
            for (int i = 0, n = Math.max(1, r / 6); i < n && had.size() < 5; i++) {
                double q = i * Math.PI * 2 / n;
                int x = m.getX() + (int) (Math.cos(q) * r), z = m.getZ() + (int) (Math.sin(q) * r);
                net.minecraft.world.biome.Biome o = w().getBiomeProvider().getBiome(new BlockPos(x, 64, z), net.minecraft.init.Biomes.PLAINS);
                boolean yes = what.equals("woods") ? o.decorator.treesPerChunk >= 5 : what.equals("water") ? o.getBaseHeight() < -0.4F : what.equals("mountains") ? o.getBaseHeight() >= 0.9F : o.decorator.treesPerChunk < 2 && o.getBaseHeight() > 0 && o.getBaseHeight() < 0.3F && o.getHeightVariation() < 0.15F;
                for (int[] h : had) { yes &= Math.abs(h[0] - x) + Math.abs(h[1] - z) > 130; }
                // The middle of a patch, not its rim.
                if (yes) { int in = 0; for (int k = 0; k < 4; k++) { net.minecraft.world.biome.Biome u = w().getBiomeProvider().getBiome(new BlockPos(x + (k < 2 ? k * 40 - 20 : 0), 64, z + (k < 2 ? 0 : k * 40 - 100)), net.minecraft.init.Biomes.PLAINS); if (u == o) { in++; } } if (in < 3) { continue; } had.add(new int[] {x, z}); b.append(o.getRegistryName().getResourcePath()).append(" at x ").append(x).append(" z ").append(z).append(", ").append(far(x, z)).append('\n'); }
            }
        }
        return b.length() == 0 ? "nothing of the kind within 600 blocks" : b.toString();
    }
    private String far(int x, int z) {
        double dx = x - me().getX(), dz = z - me().getZ();
        String[] d = {"south", "south-west", "west", "north-west", "north", "north-east", "east", "south-east"};
        return (int) Math.sqrt(dx * dx + dz * dz) + " blocks to the " + d[(int) Math.round(Math.toDegrees(Math.atan2(-dx, dz)) / 45 + 8) % 8];
    }

    private net.minecraft.entity.Entity body(String n) {
        String k = Board.plain(n);
        net.minecraft.entity.Entity best = null;
        for (net.minecraft.entity.Entity e : w().getEntitiesWithinAABBExcludingEntity(s.p.npc(), s.p.npc().getEntityBoundingBox().grow(40, 20, 40))) { if (!k.isEmpty() && Board.plain(e.getName()).contains(k) && (best == null || e.getDistanceSq(s.p.npc()) < best.getDistanceSq(s.p.npc()))) { best = e; } }
        return best;
    }
    /** M35: his own things. */
    private String things(JsonObject a, int power) {
        String how = Mcp.str(a, "do", "list"), what = Mcp.str(a, "what", "").trim();
        if (how.equals("list")) { return s.p.things(); }
        boolean bare = how.equals("use") && (what.isEmpty() || what.equalsIgnoreCase("hand"));
        if (how.equals("wield") && (what.isEmpty() || what.equalsIgnoreCase("best"))) { s.p.favour(-1); return "you take your best weapon again"; }
        final int i = bare ? -1 : s.p.find(what);
        if (i < 0 && !bare) { throw no("you have no '" + what + "'; " + s.p.things()); }
        final String name = bare ? "your hand" : s.p.pack().getStackInSlot(i).getDisplayName();
        switch (how) {
            case "wield": s.p.favour(i); return "from now on you fight with " + name;
            case "wear": if (!s.p.wear(i)) { throw no(name + " is nothing one can put on"); } return "you put on " + name;
            case "eat": case "drink": if (s.p.fights()) { throw no("not in the middle of a fight; there you take healing things by yourself"); } if (!s.p.consume(i)) { throw no(name + " is nothing to eat or drink"); } return "you have " + name + " now; it takes a moment";
            case "give": {
                net.minecraft.entity.Entity to = Mcp.str(a, "who", "").isEmpty() ? speaker() != null ? speaker() : s.lord() : body(Mcp.str(a, "who", ""));
                if (to == null || to.world != w() || to.getDistance(s.p.npc()) > 48) { throw no("he is not near you"); }
                s.p.go();
                s.p.hand(i, Math.max(1, Math.min(64, Mcp.num(a, "count", 64))), to, new Puppet.Done() { @Override public void on(boolean ok) { if (!ok) { s.event("You could not hand over " + name + ".", true); } } });
                return "you go over and give " + to.getName() + " " + name;
            }
            case "use": {
                if (!Mcp.str(a, "who", "").isEmpty()) {
                    net.minecraft.entity.Entity to = body(Mcp.str(a, "who", ""));
                    if (to == null) { throw no("nobody called so is near you"); }
                    if (!s.p.use(i, to)) { throw no("nothing happens; perhaps he must be nearer, or it is not for that"); }
                    return "you use " + name + " on " + to.getName();
                }
                if (!a.has("x") || !a.has("z")) { throw no("on what? say x y z of the block, or who"); }
                int x = Mcp.num(a, "x", 0), z = Mcp.num(a, "z", 0);
                final BlockPos at = new BlockPos(x, a.has("y") ? Mcp.num(a, "y", 64) : spot(x, z).getY() - 1, z);
                if (at.distanceSq(me()) > 64 * 64 || !w().isBlockLoaded(at)) { throw no("that is too far; go there first"); }
                s.p.go();
                s.p.use(i, at, new Puppet.Done() { @Override public void on(boolean ok) { s.event(ok ? "You used " + name + " at x " + at.getX() + " y " + at.getY() + " z " + at.getZ() + "." : "Using " + name + " there did nothing, or you could not get to it.", !ok); } });
                return "you go there and use " + name + " on " + w().getBlockState(at).getBlock().getLocalizedName();
            }
            default: throw no("do what?");
        }
    }

    private String move(JsonObject a) {
        s.p.dropWork();
        String how = Mcp.str(a, "how", "stay");
        int x = Mcp.num(a, "x", me().getX()), z = Mcp.num(a, "z", me().getZ());
        final Foreman f = s.foreman();
        final BlockPos named = place(a);
        if (named != null) { x = named.getX(); z = named.getZ(); }
        final int px = x, pz = z;
        switch (how) {
            case "come": case "follow": {
                EntityPlayerMP q = a.has("whom") ? Souls.mc().getPlayerList().getPlayerByUsername(Mcp.str(a, "whom", "")) : speaker() != null ? speaker() : s.lord();
                if (q == null) { throw no("that player is not in the world"); }
                boolean already = s.p.how().equals("follow") && s.p.serves();
                if (how.equals("come") || !already && !escort(s.asked)) {
                    if (q.world != s.p.npc().world) { throw no("he is in another world"); }
                    final BlockPos to = under(q);
                    s.p.go();
                    if (to.distanceSq(me()) < 100) { s.p.stay(to); } else { by(Realm.of(s.who.realm).way(me(), to), to, new Runnable() { @Override public void run() { s.p.stay(to); } }); }
                    return "you go to " + q.getName() + " and stay there" + (how.equals("follow") ? "; you do not follow, for nobody told you to in plain words" : "");
                }
                s.p.go();
                s.p.follow(q.getName());
                return "you follow " + q.getName() + " until you do something else";
            }
            case "rounds": rounds(f); s.p.go(); return "you walk your rounds among the sites";
            case "free": { final BlockPos to = named != null ? named : a.has("x") && a.has("z") ? spot(x, z) : me(); by(Realm.of(s.who.realm).way(me(), to), to, new Runnable() { @Override public void run() { s.p.free(to, s.who.wander); } }); } return "you are off duty round x " + x + " z " + z + " and do as you like until somebody needs you";
            case "guard": { final BlockPos to = named != null ? named : spot(x, z); s.p.go(); by(Realm.of(s.who.realm).way(me(), to), to, new Runnable() { @Override public void run() { s.p.guard(to); } }); } return "you stand guard at x " + x + " z " + z;
            case "goto": {
                final BlockPos to = named != null ? named : spot(x, z);
                s.p.go();
                if (to.distanceSq(me()) < 100) { s.p.stay(to); return "you go to x " + x + " z " + z + " and stay there"; }
                List<BlockPos> way = Realm.of(s.who.realm).way(me(), to);
                by(way, to, new Runnable() { @Override public void run() { s.p.walk(to, "grem na x " + px + " z " + pz, new Puppet.Done() { @Override public void on(boolean ok) {
                    if (ok) { s.event("You are there now, at x " + px + " z " + pz + ". If you came for a purpose, go on with it; otherwise be quiet.", true); }
                    else if (!s.p.npc().isKilled()) { s.event("You did not get to x " + px + " z " + pz + "; you are at " + me().getX() + " " + me().getZ() + ".", true); }
                } }); } });
                return "you have set off for x " + x + " z " + z + ", " + (int) Math.sqrt(to.distanceSq(me())) + " blocks" + (way.isEmpty() ? "" : " as the crow flies, by the made road") + "; you walk by yourself now and are told when you have come there" + (s.p.menStand() ? ". Your men stay where you put them; my_men follow if they are to come" : s.p.followers() > 0 ? ". Your men come with you" : "");
            }
            default: s.p.stay(me()); return "you stay here";
        }
    }
    /** Along the points of a road and then on. If the road is closed somewhere, he finds his own way from there. */
    private void by(final List<BlockPos> way, final BlockPos to, final Runnable then) {
        if (way.isEmpty()) { then.run(); return; }
        final BlockPos p = way.get(0);
        s.p.walk(p, "grem po cesti na x " + to.getX() + " z " + to.getZ(), new Puppet.Done() { @Override public void on(boolean ok) {
            if (s.p.npc().isKilled()) { return; }
            if (!ok) { noppes.npcs.LogWriter.info("RWSOUL " + s.who.id + " road closed at " + p); }
            by(ok ? way.subList(1, way.size()) : java.util.Collections.<BlockPos>emptyList(), to, then);
        } });
    }
    /** The place of the realm he was told by name; null when none was told. */
    private BlockPos place(JsonObject a) {
        String n = Mcp.str(a, "place", "").trim();
        if (n.isEmpty()) { return null; }
        Realm.Place p = Realm.of(s.who.realm).place(n);
        if (p == null) { throw no("you know no single place called " + n + "; places: " + Realm.of(s.who.realm).names()); }
        return p.at();
    }
    /** The ground right below him, also when he flies or stands under a roof. */
    private BlockPos under(EntityPlayerMP q) {
        BlockPos p = new BlockPos(q.posX, q.posY + 0.2, q.posZ);
        for (int i = 0; i < 48 && p.getY() > 1; i++, p = p.down()) { if (!w().getBlockState(p.down()).getMaterial().isReplaceable()) { return p; } }
        return spot((int) Math.floor(q.posX), (int) Math.floor(q.posZ));
    }
    private BlockPos spot(int x, int z) { return w().isBlockLoaded(new BlockPos(x, 64, z)) ? new BlockPos(x, Foreman.ground(w(), x, z), z) : new BlockPos(x, me().getY(), z); }
    private void rounds(final Foreman f) {
        s.p.rounds(new Supplier<BlockPos>() { @Override public BlockPos get() {
            BlockPos q = f.watch(w(), rounds++);
            if (q == null) { BlockPos m = f.any(rounds); q = m == null ? f.home() : m; }
            for (Plan p : f.plans()) { if (p.state == Plan.State.BUILD && q != null) { s.p.look(new BlockPos((p.x0 + p.x1) / 2, p.y1, (p.z0 + p.z1) / 2)); } }
            return q;
        } });
    }

    // ---- building

    private void show(Foreman f) { EntityPlayerMP q = speaker() != null ? speaker() : s.lord(); if (q != null && s.rank(q) >= Soul.TRUSTED) { f.show(q, 480); } }

    private String design(JsonObject a, final Foreman f) {
        if (architect != null) { throw no("the architect is still busy with " + architect.about() + ". Wait until you are told."); }
        final String name = Board.clean(Mcp.str(a, "name", "Stavba"), 40), what = Mcp.str(a, "what", "");
        if (what.trim().length() < 8) { throw no("describe what is to be built"); }
        EntityPlayerMP q = speaker() != null ? speaker() : s.lord();
        BlockPos c = q != null && q.world == s.p.npc().world ? new BlockPos(q) : me();
        int x = Mcp.num(a, "x", c.getX()), z = Mcp.num(a, "z", c.getZ()), from = Mcp.num(a, "change_plan", 0), r = Math.max(16, Math.min(110, Mcp.num(a, "radius", 48)));
        if (from > 0) {
            Plan p = f.plan(from);
            if (p == null) { throw no("there is no plan " + from); }
            x = (p.x0 + p.x1) / 2; z = (p.z0 + p.z1) / 2; r = Math.min(110, Math.max(r, Math.max(p.x1 - p.x0, p.z1 - p.z0) / 2 + 10));
        }
        if (Math.abs(x - me().getX()) > 400 || Math.abs(z - me().getZ()) > 400) { throw no("that is too far from here; go there first"); }
        final int old = from;
        // Nobody goes on with what is about to look different.
        final boolean stopped = old > 0 && f.plan(old).state == Plan.State.BUILD;
        final Plan.State was = old > 0 ? f.plan(old).state : Plan.State.DRAFT;
        if (stopped) { f.pause(f.plan(old)); plans.put(old, Plan.State.PAUSED); }
        s.p.hold(new ItemStack(Items.PAPER));
        architect = new Architect(w(), new BlockPos(x, 64, z), r, name, what.length() > 6000 ? what.substring(0, 6000) : what, Mcp.str(a, "style", ""), old, Mcp.yes(a, "may_remove", false), s.owner(), new Architect.Then() {
            @Override public void on(int plan, String words) {
                architect = null;
                s.p.hold(ItemStack.EMPTY);
                Plan p = plan == 0 ? null : f.plan(plan);
                if (p == null || p.id == old && was != Plan.State.DRAFT) {
                    if (stopped && f.plan(old) != null) { f.build(f.plan(old)); plans.put(old, Plan.State.BUILD); }
                    s.event("Your architect could not finish \"" + name + "\": " + words + (old > 0 ? " Plan " + old + " stays as it was." : ""), true);
                    return;
                }
                if (old > 0 && old != plan) { plans.remove(old); }
                show(f);
                s.event("Your architect has finished. " + f.about(p) + ". His words: " + words + " The pale preview stands in the world and your lord sees it now." + (old > 0 && was != Plan.State.DRAFT ? " It has taken the place of plan " + old + ", which is gone" + (stopped ? "; work rests until you order plan " + plan + " built" : "") + ". What already stands and fits is kept, what does not fit is taken down." : ""), true);
            }
            @Override public void step(String what) { if (what.equals("first")) { s.p.npc().swingArm(net.minecraft.util.EnumHand.MAIN_HAND); s.event("The first sketch of \"" + name + "\" already stands pale in the world; the architect improves it further.", false); } }
        });
        architect.viewer = q != null && s.rank(q) >= Soul.TRUSTED ? q.getUniqueID() : s.p.lord();
        Souls.ARCHITECTS.add(architect);
        return (stopped ? "Work on plan " + old + " rests meanwhile. " : "") + "The architect is at work on it. It takes some minutes; you are told when the drawing is ready. Meanwhile you can recruit slaves and place chests, so that everything is ready.";
    }

    private String plan(JsonObject a, Foreman f) {
        Plan p = f.plan(Mcp.num(a, "id", 0));
        if (p == null) { throw no("there is no plan with that number; see plans"); }
        switch (Mcp.str(a, "do", "show")) {
            case "build": case "resume": {
                String r = f.build(p);
                plans.put(p.id, Plan.State.BUILD);
                if (!s.p.how().equals("follow")) { rounds(f); }
                return r + ". " + f.about(p) + "\n" + f.people();
            }
            case "pause": f.pause(p); plans.put(p.id, Plan.State.PAUSED); return "work on it rests";
            case "remove": f.remove(p); plans.remove(p.id); return "the plan is gone";
            case "move": if (!f.move(w(), p, Mcp.num(a, "dx", 0), Mcp.num(a, "dy", 0), Mcp.num(a, "dz", 0), Mcp.num(a, "quarter_turns", 0))) { throw no("only a preview can be moved, not work under way"); } show(f); return "moved. " + f.about(p);
            default: show(f); return "your lord sees all previews for some minutes. " + f.about(p);
        }
    }

    private String chests(JsonObject a, final Foreman f) {
        int n = Math.max(1, Math.min(4, Mcp.num(a, "count", 1)));
        if (f.chests() >= 8) { throw no("there are " + f.chests() + " slave chests already"); }
        if (f.chests() > 0 && f.dim() != w().provider.getDimension()) { throw no("the slaves' chests stand in another dimension"); }
        BlockPos near = me();
        if (a.has("x") && a.has("z")) { near = spot(Mcp.num(a, "x", 0), Mcp.num(a, "z", 0)); }
        else if (f.home() != null) { near = f.home(); }
        else {
            // Beside the work, on the side where he stands.
            for (Plan p : f.plans()) { if (p.state != Plan.State.DONE && p.dim == w().provider.getDimension()) { int x = Math.max(p.x0, Math.min(p.x1, me().getX())), z = Math.max(p.z0, Math.min(p.z1, me().getZ())); if (Math.abs(x - me().getX()) + Math.abs(z - me().getZ()) > 30) { near = spot(x, z); } break; } }
        }
        final BlockPos p = f.chestSpot(w(), near, 14);
        if (p == null) { throw no("no dry flat spot there; name another place"); }
        next(f, p, n, near);
        return "you go and set up " + (n == 1 ? "a chest" : n + " chests") + " at x " + p.getX() + " z " + p.getZ() + "; you are told when it is done";
    }
    private void next(final Foreman f, final BlockPos p, final int left, final BlockPos near) {
        s.p.errand(p, "postavljam skrinjo", Foreman.chestItem(), new Puppet.Done() {
            @Override public void on(boolean ok) {
                EntityNPCInterface me = s.p.npc();
                boolean done = ok && f.chest(w(), p, EnumFacing.getFacingFromVector((float) (me.posX - p.getX() - 0.5), 0, (float) (me.posZ - p.getZ() - 0.5)));
                BlockPos q = left > 1 && done ? f.chestSpot(w(), p, 6) : null;
                if (q != null) { next(f, q, left - 1, near); return; }
                s.event(done ? "The slave chests stand, the first at x " + f.home().getX() + " z " + f.home().getZ() + "." : "You could not set up the chest at x " + p.getX() + " z " + p.getZ() + (ok ? ", something is in the way." : ", you could not get there."), !done);
                if (work(f) && s.p.how().equals("stay")) { rounds(f); }
            }
        });
    }
    private static boolean work(Foreman f) { for (Plan p : f.plans()) { if (p.state == Plan.State.BUILD) { return true; } } return false; }

    // ---- his own company

    private String men(final MinecraftServer mc, JsonObject a, int power) {
        String how = Mcp.str(a, "do", "report"), whom = Mcp.str(a, "whom", "").trim();
        EntityNPCInterface me = s.p.npc();
        boolean there = a.has("x") && a.has("z");
        BlockPos at = there ? spot(Mcp.num(a, "x", 0), Mcp.num(a, "z", 0)) : me();
        switch (how) {
            case "gather": {
                final List<EntityNPCInterface> l = free(mc, whom, at, power);
                if (l.isEmpty()) { if (s.p.followers() > 0) { return "nobody else is free; " + s.p.companyReport(); } throw no("no free men" + (whom.isEmpty() ? " of yours" : " called so") + " stand within 96 blocks." + (!s.who.calls ? " You cannot make new ones: look who stands here and gather them by their name or with whom any, or tell your lord that none are here" : " With my_men call new ones come" + (power < Soul.LORD ? ", on your lord's word" : ""))); }
                int room = noppes.npcs.rework.smart.Company.MAX - s.p.followers(), most = Math.min(room, Math.max(1, Mcp.num(a, "count", 40)));
                while (l.size() > most) { l.remove(l.size() - 1); }
                if (l.isEmpty()) { throw no("you have " + s.p.followers() + " men already, more cannot follow you"); }
                double low = 1e9, x = 0, z = 0;
                for (EntityNPCInterface n : l) { low = Math.min(low, n.getDistance(me)); x += n.posX; z += n.posZ; }
                final int count = l.size();
                if (low < 8) { fallIn(mc, l, power); return count + " men stand right here and fall in behind you. " + s.p.companyReport(); }
                x /= count; z /= count;
                EntityNPCInterface first = l.get(0);
                for (EntityNPCInterface n : l) { if (n.getDistanceSq(x, n.posY, z) < first.getDistanceSq(x, first.posY, z)) { first = n; } }
                s.p.go();
                final int with = power;
                s.p.errand(new BlockPos(first), "grem po četo", null, new Puppet.Done() {
                    @Override public void on(boolean ok) {
                        if (!ok) { s.event("You could not get to your men.", true); return; }
                        int k = fallIn(mc, l, with);
                        s.event(k + " men have fallen in behind you" + (k < count ? "; " + (count - k) + " did not come" : "") + ". " + s.p.companyReport() + ". Now you may do what you gathered them for.", true);
                    }
                });
                return "you walk over to them: " + count + " men, " + far((int) x, (int) z) + ". You are told when they have fallen in; then go on with what you were asked (move come = back to whoever spoke).";
            }
            case "call": {
                String want = whom.isEmpty() ? s.who.men : whom;
                if (want.isEmpty()) { throw no("which men? see the tool soldiers"); }
                Map<Barracks.Kind, Integer> o = Barracks.order(w(), want);
                int n = 0;
                for (int k : o.values()) { n += k; }
                levy(power, n);
                if (s.p.followers() + n > noppes.npcs.rework.smart.Company.MAX) { throw no("only 40 can follow you and " + s.p.followers() + " do; for more raise an army"); }
                List<EntityNPCInterface> l = Barracks.ranks(w(), o, me, open(me), Barracks.faction(o.keySet().iterator().next(), w(), me, s.lord()));
                if (l.isEmpty()) { throw no("there is no room for ranks here; go to open ground first"); }
                fallIn(mc, l, power);
                return l.size() + " men have come and fallen in. " + s.p.companyReport();
            }
            case "report": return s.p.followers() == 0 ? "nobody follows you; " + s.p.men(64).size() + " of your men stand near here on their own" : s.p.companyReport();
        }
        if (s.p.followers() == 0) { throw no("you have no company; my_men gather" + (s.who.calls ? " or call" : "")); }
        int sea = how.equals("dismiss") ? 0 : s.p.aboard(s.p.companyHere());
        if (sea > 0 && sea >= s.p.companyHere().size()) { throw no("your " + sea + " men are aboard the ship and stay at their posts there wherever she sails. If they shall do that on land, first ship ashore; you are told when they are down"); }
        switch (how) {
            case "follow": s.p.lead("follow", null, 0); return "they follow you. " + s.p.companyReport();
            case "hold": s.p.lead("hold", at, 0); return "they wait at x " + at.getX() + " z " + at.getZ() + " and defend that place; you yourself go where you like";
            case "line_up": {
                EntityPlayerMP q = speaker() != null ? speaker() : s.lord();
                BlockPos o = at;
                float yaw = me.rotationYaw;
                if (q != null && q.world == me.world && (!there || q.getDistanceSq(at) < 60 * 60)) {
                    if (!there) {
                        // Before whoever asked, on the side he looks to.
                        double r = Math.toRadians(q.rotationYaw);
                        o = spot((int) Math.floor(q.posX - Math.sin(r) * 8), (int) Math.floor(q.posZ + Math.cos(r) * 8));
                    }
                    yaw = (float) Math.toDegrees(Math.atan2(-(q.posX - o.getX() - 0.5), q.posZ - o.getZ() - 0.5));
                }
                if (a.has("front_yaw")) { yaw = Mcp.num(a, "front_yaw", 0); }
                s.p.lead("line_up", o, yaw);
                return "they fall into ranks at x " + o.getX() + " z " + o.getZ() + "; it takes some seconds. They stand so until you tell them otherwise.";
            }
            case "attack": {
                if (power < Soul.LORD) { throw no("only your lord sends you into battle"); }
                String t = whom.replaceAll("[@\\d]", "").trim();
                if (t.isEmpty()) {
                    // "Near here" often comes as the place he stands at himself; then to where they really are.
                    BlockPos o = there && s.p.enemies(at) ? at : null;
                    if (o == null) { EntityLivingBase e = noppes.npcs.rework.smart.Puppet.enemy(s.p, 110); o = e != null ? new BlockPos(e) : Stage.foes(w(), me()); if (o == null && there) { o = at; } if (o == null) { throw no("you see no enemy within 110 blocks; say where or whom"); } }
                    t = "@" + o.getX() + " " + o.getY() + " " + o.getZ();
                }
                else {
                    // One of a band: against all of them.
                    BlockPos o = s.p.enemyCalled(t);
                    if (o == null && there && !s.p.enemies(at)) { EntityLivingBase e = noppes.npcs.rework.smart.Puppet.enemy(s.p, 110); o = e == null ? null : new BlockPos(e); }
                    if (o != null) { t = "@" + o.getX() + " " + o.getY() + " " + o.getZ(); }
                }
                String bad = s.p.order("fight " + t);
                if (bad != null) { throw no(bad); }
                task = ""; s.p.go();
                return "you lead " + s.p.followers() + " men there" + (t.startsWith("@") ? " (" + far(Integer.parseInt(t.substring(1).split(" ")[0]), Integer.parseInt(t.split(" ")[2])) + ")" : "") + ", form up before the enemy and charge. You are told how it ended. Your battle cry comes by itself, do not shout it now.";
            }
            case "dismiss": return s.p.dismissCompany() + " men stay here on their own";
            default: throw no("do what?");
        }
    }
    /** Soldiers near who may come along: those he has called; else those of the names he is used to; by name also others his lord may command. */
    private List<EntityNPCInterface> free(MinecraftServer mc, String whom, BlockPos c, int power) {
        List<EntityNPCInterface> own = new ArrayList<EntityNPCInterface>(), like = new ArrayList<EntityNPCInterface>();
        String q = Board.plain(whom).equals("any") ? "" : Board.plain(whom), id = s.p.npc().getUniqueID().toString();
        List<String> usual = new ArrayList<String>();
        for (String k : s.who.men.split(",")) { String t = Board.plain(k.replaceAll("[\\d@]", "")); if (!t.isEmpty()) { usual.add(t); } }
        java.util.Set<String> armies = new HashSet<String>();
        if (s.p.lord() != null && ArmyCommandService.enabled()) { for (Army x : ArmyCommandService.list(mc, actor(mc))) { armies.add(x.name().toLowerCase(Locale.ROOT)); } }
        for (EntityNPCInterface n : w().getEntitiesWithinAABB(EntityNPCInterface.class, new AxisAlignedBB(c).grow(96, 40, 96))) {
            if (!Puppet.soldier(n) || n.getFaction() != null && n.getFaction().isAggressiveToNpc(s.p.npc())) { continue; }
            boolean mine = id.equals(n.getEntityData().getString(Barracks.RAISED)), army = n.getRwArmy() != null && !n.getRwArmy().isEmpty();
            String t = Board.plain(n.getName());
            if (!q.isEmpty() && !t.contains(q) && !(army && Board.plain(n.getRwArmy()).contains(q))) { continue; }
            if (army && !armies.contains(n.getRwArmy().toLowerCase(Locale.ROOT))) { continue; }
            if (mine && (!army || !q.isEmpty())) { own.add(n); }
            else if (power >= Soul.LORD && (!q.isEmpty() || (Board.plain(whom).equals("any") ? n.faction.id == s.p.npc().faction.id && n.inventory.getRightHand() != null : !army && usual.contains(t)))) { like.add(n); }
        }
        if (own.isEmpty() || !q.isEmpty() || Board.plain(whom).equals("any")) { own.addAll(like); }
        final BlockPos o = me();
        java.util.Collections.sort(own, new java.util.Comparator<EntityNPCInterface>() { @Override public int compare(EntityNPCInterface x, EntityNPCInterface y) { return Double.compare(x.getDistanceSq(o), y.getDistanceSq(o)); } });
        return own;
    }
    private int fallIn(MinecraftServer mc, List<EntityNPCInterface> l, int power) {
        List<EntityNPCInterface> out = new ArrayList<EntityNPCInterface>();
        for (EntityNPCInterface n : l) { if (n.isEntityAlive() && n.getRwArmy() != null && !n.getRwArmy().isEmpty()) { out.add(n); } }
        if (!out.isEmpty()) { ArmyCommandService.assign(mc, actor(mc), out, ""); }
        Souls.cry(s.p, "muster");
        for (EntityNPCInterface n : l) { n.getEntityData().setString(Barracks.RAISED, s.p.npc().getUniqueID().toString()); }
        int k = s.p.company(l);
        s.p.lead("follow", null, 0);
        return k;
    }

    private final java.util.ArrayDeque<Integer> spoken = new java.util.ArrayDeque<Integer>();
    private String manSays(JsonObject a) {
        String text = Board.clean(Soul.plain(Mcp.str(a, "text", "")), 180), who = Board.plain(Mcp.str(a, "who", ""));
        if (text.isEmpty()) { throw no("what does he say?"); }
        List<EntityNPCInterface> l = s.p.men(18);
        l.removeIf(n -> n.getAttackTarget() != null || !who.isEmpty() && !Board.plain(n.getName()).contains(who));
        if (l.isEmpty()) { throw no("no man of yours" + (who.isEmpty() ? "" : " called so") + " is near enough to speak"); }
        final EntityNPCInterface me = s.p.npc();
        // Not always the same one, but he who has the word in a talk keeps it when he is asked for by name.
        java.util.Collections.sort(l, java.util.Comparator.comparingDouble(n -> n.getDistanceSq(me) + (who.isEmpty() && spoken.contains(n.getEntityId()) ? 400 : 0)));
        EntityNPCInterface n = l.get(0);
        spoken.add(n.getEntityId());
        while (spoken.size() > 4) { spoken.poll(); }
        long from = Math.max(System.currentTimeMillis(), Math.max(s.speaks, s.man));
        s.man = from + Gossip.length(text);
        Gossip.man(s, n, text, from);
        return n.getName() + " says it";
    }

    // ---- ships

    private String ship(final MinecraftServer mc, JsonObject a, int power) {
        final String how = Mcp.str(a, "do", "board"), who = Mcp.str(a, "who", "").trim(), w = Board.plain(who);
        final EntityPlayerMP q = speaker() != null ? speaker() : s.lord();
        if (how.equals("report")) { String b = s.p.aboardReport(), l = s.p.ships(q, 200); return (l.isEmpty() ? "no ship in sight" : "in sight: " + l) + "\n" + (b.isEmpty() ? "none of your men are aboard" : b); }
        BlockPos at = a.has("x") && a.has("z") ? spot(Mcp.num(a, "x", 0), Mcp.num(a, "z", 0)) : null;
        java.util.Set<EntityNPCInterface> l = new java.util.LinkedHashSet<EntityNPCInterface>();
        boolean board = !how.equals("ashore"), all = w.equals("all") || w.equals("everybody"), company = all || w.equals("company") || w.isEmpty() && s.p.followers() > 0;
        List<String> halt = new ArrayList<String>();
        if (!board && w.isEmpty()) { l.addAll(s.p.aboardMen()); company = false; }
        if (company) { l.addAll(s.p.companyHere()); }
        if (all || w.equals("free") || w.isEmpty() && l.isEmpty()) { for (EntityNPCInterface n : free(mc, "", me(), power)) { if (n.getRwArmy() == null || n.getRwArmy().isEmpty()) { l.add(n); } } }
        int far = 0;
        if (all || !w.isEmpty() && !w.equals("company") && !w.equals("free")) {
            boolean known = false;
            for (Army x : ArmyCommandService.enabled() ? ArmyCommandService.list(mc, actor(mc)) : new ArrayList<Army>()) {
                if (!all && !Board.plain(x.name()).equals(w)) { continue; }
                known = true;
                BlockPos c = q != null && q.world == w() ? new BlockPos(q) : me();
                int k = 0;
                for (EntityNPCInterface n : ArmyCommandService.members(mc, x.name())) { if (n.world != w() || board && n.getDistanceSq(at != null ? at : c) > 200 * 200) { far++; continue; } l.add(n); k++; }
                if (k > 0) { halt.add(x.name()); }
            }
            if (!known && !all) {
                List<EntityNPCInterface> named = free(mc, who, me(), power);
                if (named.isEmpty()) { throw no("there is no army and there are no men near called " + who + "; see the tool army"); }
                l.addAll(named);
            }
        }
        String only = Mcp.str(a, "only", ""), except = Mcp.str(a, "except", "");
        List<EntityNPCInterface> men = new ArrayList<EntityNPCInterface>();
        Map<String, Integer> kinds = new TreeMap<String, Integer>(), stay = new TreeMap<String, Integer>();
        int most = Math.max(1, Mcp.num(a, "count", 400));
        for (EntityNPCInterface n : l) {
            // Of so many of them those are taken who are not on a ship already.
            boolean goes = men.size() < most && (!board || !a.has("count") || s.p.aboard(java.util.Collections.singletonList(n)) == 0) && (only.isEmpty() || sort(n, only)) && (except.isEmpty() || !sort(n, except));
            if (!board && s.p.aboard(java.util.Collections.singletonList(n)) == 0) { continue; }
            Map<String, Integer> k = goes ? kinds : stay;
            Integer c = k.get(n.getName());
            k.put(n.getName(), c == null ? 1 : c + 1);
            if (goes) { men.add(n); }
        }
        java.util.function.Consumer<String> done = new java.util.function.Consumer<String>() { @Override public void accept(String t) { s.event(t, true); } };
        try {
            if (!board) { boolean every = w.isEmpty() && only.isEmpty() && except.isEmpty() && !a.has("count"); if (a.has("yourself") && a.get("yourself").getAsBoolean()) { men.add(s.p.npc()); } return s.p.ashore(q, every ? null : men, at, done) + ". They are: " + kinds + (stay.isEmpty() ? "" : "; aboard stay: " + stay) + ". You are told when all are down."; }
            if (men.isEmpty()) { throw no((l.isEmpty() ? "no such men are near" : "none of them fit; there are " + stay) + (far > 0 ? "; " + far + " are more than 200 blocks away, bring them nearer first with army_order" : "")); }
            for (String x : halt) { ArmyCommandService.Reply r = ArmyCommandService.cancel(mc, actor(mc), x); if (!r.ok) { throw no(r.message.replace("RWARMY ", "")); } }
            boolean self = a.has("yourself") ? a.get("yourself").getAsBoolean() : company;
            if (self) { men.add(s.p.npc()); task = ""; s.p.go(); }
            final boolean with = self;
            String r = s.p.board(q, at, men, new java.util.function.Consumer<String>() { @Override public void accept(String t) {
                // Aboard he keeps to his lord, if the lord is there too.
                if (with && q != null && q.isEntityAlive() && q.world == s.p.npc().world && q.getDistanceSq(s.p.npc()) < 40 * 40) { s.p.follow(q.getName()); }
                s.event(t, true);
            } });
            return r + ". They are: " + kinds + (stay.isEmpty() ? "" : "; these stay: " + stay) + (far > 0 ? "; " + far + " more are over 200 blocks away and not called" : "") + ". You are told when they are aboard.";
        } catch (IllegalStateException not) { throw no(not.getMessage()); }
    }
    /** Whether he is one of those meant: by a part of his name, or by how he fights. */
    private static boolean sort(EntityNPCInterface n, String words) {
        String name = Board.plain(n.getName());
        boolean shoots = n.inventory.getProjectile() != null;
        for (String k : words.split("[,;]| and ")) {
            String t = Board.plain(k).trim();
            if (t.isEmpty()) { continue; }
            if (t.equals("shooters") || t.equals("archers") || t.equals("ranged")) { if (shoots) { return true; } continue; }
            if (t.equals("melee") || t.equals("infantry")) { if (!shoots) { return true; } continue; }
            if (name.contains(t) || t.length() > 4 && t.endsWith("s") && name.contains(t.substring(0, t.length() - 1))) { return true; }
        }
        return false;
    }

    // ---- war

    /** He can do with an army what his lord can. */
    private ArmyActor actor(MinecraftServer mc) { return s.p.lord() == null ? ArmyActor.NOBODY : ArmyCommandService.actorFor(mc, s.p.lord()); }
    private static String names(List<Army> l) { StringBuilder b = new StringBuilder(); for (Army a : l) { if (b.length() > 0) { b.append(", "); } b.append(a.name()); } return b.toString(); }

    private String armies(MinecraftServer mc) {
        if (!ArmyCommandService.enabled()) { return "there are no armies in this world"; }
        List<Army> l = ArmyCommandService.list(mc, actor(mc));
        if (l.isEmpty()) { return "your lord has no army yet"; }
        StringBuilder b = new StringBuilder();
        for (Army a : l) {
            List<EntityNPCInterface> m = ArmyCommandService.members(mc, a.name());
            b.append(a.name()).append(": ").append(m.size()).append(" men awake");
            if (!m.isEmpty()) {
                double x = 0, z = 0, hp = 0;
                int fight = 0;
                Map<String, Integer> k = new TreeMap<String, Integer>();
                for (EntityNPCInterface n : m) { x += n.posX; z += n.posZ; hp += n.getHealth() / Math.max(1, n.getMaxHealth()); if (n.getAttackTarget() != null) { fight++; } Integer c = k.get(n.getName()); k.put(n.getName(), c == null ? 1 : c + 1); }
                b.append(" around x ").append((int) (x / m.size())).append(" z ").append((int) (z / m.size())).append(m.get(0).dimension == 0 ? "" : " in dimension " + m.get(0).dimension).append(", health ").append((int) (100 * hp / m.size())).append(" %").append(fight > 0 ? ", " + fight + " are fighting" : "").append(", ").append(k);
            } else if (a.lastSeen() > 0) { b.append(", last seen at x ").append(a.lastX()).append(" z ").append(a.lastZ()); }
            b.append(". ").append(ArmyCommandService.orderStatus(mc, actor(mc), a.name()).message.replace("RWARMY ", "")).append('\n');
        }
        return b.toString();
    }
    private String armyOrder(MinecraftServer mc, JsonObject a) {
        String n = Mcp.str(a, "army", ""), what = Mcp.str(a, "do", "move");
        ArmyActor who = actor(mc);
        ArmyCommandService.Reply r;
        switch (what) {
            case "hold": r = ArmyCommandService.cancel(mc, who, n); break;
            case "stance": r = ArmyCommandService.engagement(mc, who, n, Mcp.str(a, "stance", "engage")); break;
            default: {
                BlockPos named = place(a);
                if (named == null && (!a.has("x") || !a.has("z"))) { throw no("where to? give a place, or x and z"); }
                List<EntityNPCInterface> m = ArmyCommandService.members(mc, n);
                WorldServer q = m.isEmpty() ? w() : (WorldServer) m.get(0).world;
                int x = named != null ? named.getX() : Mcp.num(a, "x", 0), z = named != null ? named.getZ() : Mcp.num(a, "z", 0);
                q.getChunkFromBlockCoords(new BlockPos(x, 64, z));
                String form = Mcp.str(a, "formation", "none"), shape = form.equals("none") ? "freeforall" : "freeforall:" + form;
                r = ArmyCommandService.submitMove(mc, who, n, q.provider.getDimension(), x + 0.5, named != null ? named.getY() : Foreman.ground(q, x, z), z + 0.5, shape, 1, what.equals("attack") ? "engage" : Mcp.str(a, "stance", "engage"), a.has("front_yaw") ? Mcp.num(a, "front_yaw", 0) : Double.NaN, 0, Mcp.yes(a, "append", false));
                int sea = s.p.aboard(m);
                if (!r.ok && sea > 0) { throw no(sea + " of them are aboard a ship: ship ashore first"); }
                if (r.ok) { armies.put(n.toLowerCase(Locale.ROOT), "MOVING"); }
                if (r.ok && what.equals("attack")) { return r.message.replace("RWARMY ", "") + ". " + foes(q, x, z, m.isEmpty() ? s.p.npc() : m.get(0)); }
                if (r.ok && sea > 0) { return r.message.replace("RWARMY ", "") + "; but " + sea + " of them are aboard a ship and stay there until ship ashore"; }
            }
        }
        if (!r.ok) { throw no(r.message.replace("RWARMY ", "")); }
        return r.message.replace("RWARMY ", "");
    }
    /** Whom his men will find there, and whether they take him for an enemy. */
    private static String foes(WorldServer q, int x, int z, EntityNPCInterface man) {
        Map<String, Integer> foe = new TreeMap<String, Integer>(), other = new TreeMap<String, Integer>();
        for (EntityNPCInterface e : q.getEntitiesWithinAABB(EntityNPCInterface.class, new AxisAlignedBB(x - 40, 0, z - 40, x + 40, 256, z + 40))) {
            if (!e.isEntityAlive() || e.getRwArmy() != null && e.getRwArmy().equalsIgnoreCase(man.getRwArmy())) { continue; }
            Map<String, Integer> k = man.faction.isAggressiveToNpc(e) || e.faction.isAggressiveToNpc(man) ? foe : other;
            k.put(e.getName(), k.containsKey(e.getName()) ? k.get(e.getName()) + 1 : 1);
        }
        return (foe.isEmpty() ? "No enemy is seen there now" : "Enemies there now: " + foe) + (other.isEmpty() ? "" : "; your men have no quarrel (by faction) with " + other + " and will not strike them");
    }
    private void levy(int power, int more) {
        if (!s.who.calls) { throw no(NOBODY); }
        if (power < Soul.LORD) { throw no("only your lord calls soldiers to arms"); }
        int have = Barracks.raised(w(), s.p.npc().getUniqueID()).size(), most = noppes.npcs.CustomNpcs.RwSoulSoldiers;
        if (have + more > most) { throw no("you may have " + most + " called soldiers at once and have " + have + " now"); }
    }
    private String raise(MinecraftServer mc, JsonObject a, int power) {
        Map<Barracks.Kind, Integer> o = Barracks.order(w(), Mcp.str(a, "soldiers", ""));
        int n = 0;
        for (int k : o.values()) { n += k; }
        levy(power, n);
        if (s.p.lord() == null) { throw no("you have no lord"); }
        String name = Mcp.str(a, "army", "").replaceAll("[^A-Za-z0-9_-]", "");
        if (name.isEmpty()) { throw no("the army needs a name of letters and digits"); }
        ArmyActor who = actor(mc);
        // Whoever was given a general may have him call men, but only into an army of his own.
        boolean mine = false, there = ArmyCommandService.get(mc, name) != null;
        for (Army x : ArmyCommandService.list(mc, who)) { mine |= x.name().equalsIgnoreCase(name); }
        if (there && !mine) { throw no("an army called " + name + " serves somebody else; take another name"); }
        EntityNPCInterface me = s.p.npc();
        EntityPlayer lord = mc.getPlayerList().getPlayerByUUID(s.p.lord());
        List<EntityNPCInterface> l = Barracks.ranks(w(), o, me, open(me), Barracks.faction(o.keySet().iterator().next(), w(), me, lord));
        if (l.isEmpty()) { throw no("there is no room for ranks here; go to open ground first"); }
        ArmyCommandService.Reply q = there ? null : ArmyCommandService.create(mc, name, "uuid:" + s.p.lord());
        if (q == null || q.ok) { q = ArmyCommandService.assign(mc, l, name); }
        if (!q.ok) { for (EntityNPCInterface e : l) { e.setDead(); } throw no(q.message); }
        return l.size() + " men have fallen in before you and serve in " + name + (l.size() < n ? "; for the others there was no room" : "") + ". Lead them with army_order.";
    }
    /** Where he can see the farthest over even ground. */
    private float open(EntityNPCInterface me) {
        float best = me.rotationYaw;
        double top = -1e9;
        for (int d = 0; d < 360; d += 30) {
            double x = -Math.sin(Math.toRadians(d)), z = Math.cos(Math.toRadians(d)), v = 0;
            for (int i = 4; i <= 28; i += 3) { for (int j = -8; j <= 8; j += 4) {
                int bx = (int) Math.floor(me.posX + x * i - z * j), bz = (int) Math.floor(me.posZ + z * i + x * j), y = Foreman.ground(w(), bx, bz);
                v -= Math.min(6, Math.abs(y - me.posY)) + (w().getBlockState(new BlockPos(bx, y, bz)).getMaterial().isLiquid() || w().getBlockState(new BlockPos(bx, y - 1, bz)).getMaterial().isLiquid() ? 8 : 0) + (w().canSeeSky(new BlockPos(bx, y + 1, bz)) ? 0 : 5);
            } }
            if (v > top) { top = v; best = d; }
        }
        return best;
    }
    private String garrison(JsonObject a, int power) {
        int x = Mcp.num(a, "x", 0), z = Mcp.num(a, "z", 0), r = Math.max(4, Math.min(90, Mcp.num(a, "radius", 50)));
        List<Barracks.Post> l = Barracks.posts(w(), x - r, z - r, x + r, z + r);
        if (l.isEmpty()) { throw no("nothing within " + r + " blocks of there has a high open floor with a parapet"); }
        int n = Mcp.num(a, "count", 0), done = 0;
        if (n < 1) { for (Barracks.Post o : l) { if (o.score >= 40) { n++; } } if (n == 0) { n = Math.min(4, l.size()); } }
        n = Math.min(n, l.size());
        levy(power, n);
        Map<Barracks.Kind, Integer> k = Barracks.order(w(), Mcp.str(a, "soldier", ""));
        Barracks.Kind kind = k.keySet().iterator().next();
        EntityNPCInterface me = s.p.npc();
        int f = Barracks.faction(kind, w(), me, w().getMinecraftServer().getPlayerList().getPlayerByUUID(s.p.lord()));
        StringBuilder b = new StringBuilder();
        for (Barracks.Post o : l) {
            if (done >= n) { break; }
            if (!w().getEntitiesWithinAABB(EntityNPCInterface.class, new AxisAlignedBB(o.at).grow(3)).isEmpty()) { continue; }
            EntityNPCInterface e = Barracks.one(w(), kind, o.at.getX() + 0.5, o.at.getY(), o.at.getZ() + 0.5, o.yaw, me, f);
            if (e == null) { continue; }
            Barracks.guard(e, o);
            done++;
            b.append(done == 1 ? "" : ", ").append(o.where).append(" (x ").append(o.at.getX()).append(" y ").append(o.at.getY()).append(" z ").append(o.at.getZ()).append(")");
        }
        return done == 0 ? "guards stand there already" : done + " guards stand on: " + b;
    }
    private String dismiss(MinecraftServer mc, JsonObject a, int power) {
        if (power < Soul.LORD) { throw no("only your lord sends them home"); }
        String n = Mcp.str(a, "army", "").trim();
        int k = 0;
        for (EntityNPCInterface e : Barracks.raised(w(), s.p.npc().getUniqueID())) {
            if (!n.isEmpty() && !n.equalsIgnoreCase(e.getRwArmy())) { continue; }
            if (e.getRidingEntity() != null) { e.getRidingEntity().setDead(); }
            e.setDead();
            k++;
        }
        if (!n.isEmpty() && k > 0 && ArmyCommandService.members(mc, n).isEmpty()) { ArmyCommandService.remove(mc, actor(mc), n); }
        return k == 0 ? "no called soldiers are near" : k + " soldiers went home";
    }
    private String found(MinecraftServer mc, JsonObject a, int power) {
        if (power < Soul.LORD) { throw no("only your lord founds armies"); }
        if (s.p.lord() == null) { throw no("you have no lord"); }
        String n = Mcp.str(a, "name", "").replaceAll("[^A-Za-z0-9_-]", ""), called = Mcp.str(a, "soldiers_called", "").trim().toLowerCase(Locale.ROOT);
        if (n.isEmpty() || called.length() < 2) { throw no("it needs a name and what the soldiers are called"); }
        int r = Math.max(8, Math.min(64, Mcp.num(a, "radius", 40)));
        List<EntityNPCInterface> l = new ArrayList<EntityNPCInterface>();
        for (EntityNPCInterface e : w().getEntitiesWithinAABB(EntityNPCInterface.class, s.p.npc().getEntityBoundingBox().grow(r, 24, r))) {
            if (e.isEntityAlive() && !Puppet.smart(e) && (e.getRwArmy() == null || e.getRwArmy().isEmpty()) && e.getName().toLowerCase(Locale.ROOT).contains(called)) { l.add(e); }
        }
        if (l.isEmpty()) { throw no("nobody called so stands here without an army"); }
        if (ArmyCommandService.get(mc, n) == null) { ArmyCommandService.Reply q = ArmyCommandService.create(mc, actor(mc), n, "uuid:" + s.p.lord()); if (!q.ok) { throw no(q.message); } }
        ArmyCommandService.Reply q = ArmyCommandService.assign(mc, actor(mc), l, n);
        if (!q.ok) { throw no(q.message); }
        return l.size() + " men serve in " + n + " now";
    }

    // ---- what goes on without him

    /** One line for every message he gets, so he need not ask for the simplest things. */
    String brief() {
        Foreman f = s.foreman();
        StringBuilder b = new StringBuilder(s.p.morale());
        if (s.who.labour && f.count() > 0) { b.append("; ").append(f.count()).append(" slaves, ").append(f.chests()).append(" slave chests"); }
        if (s.who.labour) for (Plan p : f.plans()) { if (p.state == Plan.State.BUILD) { b.append("; building \"").append(p.name).append("\" (plan ").append(p.id).append(") ").append((int) (100 * f.part(p))).append(" %"); } else if (p.state == Plan.State.DRAFT) { b.append("; preview \"").append(p.name).append("\" (plan ").append(p.id).append(") not ordered"); } }
        if (architect != null) { b.append("; the architect draws ").append(architect.about()); }
        if (s.p.followers() > 0) { b.append("; your company: ").append(s.p.companyReport()); }
        else { int k = s.p.men(64).size(); if (k > 0) { b.append("; ").append(k).append(" of your men stand near here on their own"); } }
        if (!s.p.serves()) { b.append("; your undertaking: ").append(s.p.task()); }
        return b.toString();
    }

    void watch(long now) {
        if (now - looked < 2000) { return; }
        boolean first = looked == 0;
        looked = now;
        Foreman f = s.foreman();
        Set<Integer> there = new HashSet<Integer>();
        for (Plan p : f.plans()) {
            there.add(p.id);
            Plan.State was = plans.put(p.id, p.state);
            if (first || was == null || was == p.state) { continue; }
            if (s.who.labour && p.state == Plan.State.DONE) { s.event("The slaves have finished \"" + p.name + "\" (plan " + p.id + "). It stands complete.", true); }
        }
        plans.keySet().retainAll(there);
        int n = f.count();
        if (s.who.labour && slaves >= 0 && n < slaves) { s.event((slaves - n) + " of your slaves " + (slaves - n == 1 ? "is" : "are") + " gone, dead or sent away; " + n + " are left.", work(f)); }
        slaves = n;
        // Trouble that lasts, once; it often passes while they fell the next tree.
        String t = !s.who.labour || !work(f) ? "" : !f.trouble().isEmpty() ? f.trouble() : !f.free() && f.woodless() ? "the work needs much wood, but no trees grow within " + Foreman.WOODS + " blocks of where the woodcutters look; scout for woods and use fell_trees" : "";
        if (!t.equals(trouble)) { trouble = t; troubleSince = now; }
        if (!t.isEmpty() && now - troubleSince > 45000 && now - troubleTold > 600000) { troubleTold = now; s.event("Trouble at work that does not pass: " + t + ".", true); }
        MinecraftServer mc = Souls.mc();
        if (s.p.lord() != null && ArmyCommandService.enabled()) {
            for (Map.Entry<String, String> e : armies.entrySet()) {
                if (!e.getValue().equals("MOVING")) { continue; }
                String m = ArmyCommandService.orderStatus(mc, actor(mc), e.getKey()).message;
                String st = m.contains("state=ARRIVED") ? "has arrived" : m.contains("state=BLOCKED") ? "cannot get any further" : "";
                if (!st.isEmpty()) { e.setValue(st); s.event("The army " + e.getKey() + " " + st + ".", true); }
            }
        }
        if (!s.p.serves() && !task.isEmpty() && s.p.done() && !taskDone) { taskDone = true; s.event("Your undertaking '" + task + "' is done.", true); }
        EntityPlayerMP l = s.lord();
        if (l != null) {
            boolean near = l.world == s.p.npc().world && l.getDistanceSq(s.p.npc()) < 14 * 14;
            if (near) { if (now - lordSeen > 1200000 && work(f)) { s.event("Your lord is back with you after " + (now - lordSeen) / 60000 + " minutes. A short report would be fitting.", true); } lordSeen = now; }
        }
    }
    void cancel() { if (architect != null) { architect.cancel(); architect = null; } }
}
