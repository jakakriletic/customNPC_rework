package noppes.npcs.rework.soul;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.block.state.IBlockState;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.WorldServer;
import noppes.npcs.CustomNpcs;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.slave.Foreman;
import noppes.npcs.rework.smart.Puppet;

/** /soul: brings characters into the world and looks into their heads. Operators. */
public final class CommandSoul extends CommandBase {
    @Override public String getName() { return "soul"; }
    @Override public int getRequiredPermissionLevel() { return 2; }
    @Override public String getUsage(ICommandSender s) { return "/soul list | reload | story | new <character> [x y z] | stage [soldiers] | stage foes [n] | stage clear | lord <name> <player> | say <name> <words> | memory <name> | log <name> | forget <name> | free <name>"; }
    private static void tell(ICommandSender s, String t) { s.sendMessage(new TextComponentString(t)); }

    @Override public void execute(MinecraftServer server, ICommandSender s, String[] a) throws CommandException {
        if (CustomNpcs.RwSoul < 1) { throw new CommandException("RwSoul is 0 in the config"); }
        if (a.length == 0) { throw new WrongUsageException(getUsage(s)); }
        Entity me = s.getCommandSenderEntity();
        String verb = a[0].toLowerCase(java.util.Locale.ROOT);
        WorldServer w = (WorldServer) s.getEntityWorld();
        switch (verb) {
            case "list": {
                for (Character c : Character.all()) { tell(s, TextFormatting.YELLOW + c.id + TextFormatting.GRAY + "  " + c.name + ", " + c.title); }
                for (Soul q : Souls.all()) { BlockPos p = new BlockPos(q.p.npc()); tell(s, TextFormatting.GOLD + q.p.name() + TextFormatting.GRAY + " (" + q.who.id + ") " + p.getX() + " " + p.getY() + " " + p.getZ() + ", " + q.state()); }
                tell(s, TextFormatting.DARK_GRAY + (Souls.on() ? "" : "Claude is OFF (RwSmartClaude=1 and RwSoul=1 are needed); ") + Souls.spent() + "/" + CustomNpcs.RwSoulPerHour + " thoughts this hour. Files: " + Character.dir());
                return;
            }
            case "story": { for (String x : Realm.of("story").text().split("\n")) { tell(s, TextFormatting.GRAY + x); } return; }
            case "reload": { List<String> bad = Character.load(); Realm.reload(); tell(s, Character.all().size() + " characters" + (bad.isEmpty() ? "" : TextFormatting.RED + "  " + bad)); return; }
            case "new": {
                if (a.length < 2) { throw new WrongUsageException(getUsage(s)); }
                Character c = Character.get(a[1]);
                if (c == null) { throw new CommandException("no character " + a[1] + "; /soul list"); }
                BlockPos at = a.length > 4 ? parseBlockPos(s, a, 2, false) : me != null ? s.getPosition() : w.getTopSolidOrLiquidBlock(w.getSpawnPoint());
                w.getChunkFromBlockCoords(at);
                BlockPos p = Foreman.stand(w, a.length > 4 ? at : at.add(2, 0, 2), 4);
                EntityNPCInterface n = Souls.spawn(w, p == null ? at : p, c, me instanceof EntityPlayer ? me.getUniqueID() : null);
                tell(s, TextFormatting.GOLD + n.getName() + TextFormatting.GRAY + " " + (int) n.posX + " " + (int) n.posY + " " + (int) n.posZ + (Souls.on() ? "" : " (Claude is off, only plain orders)"));
                return;
            }
            case "stage": {
                EntityPlayerMP q = me instanceof EntityPlayerMP ? (EntityPlayerMP) me : null;
                String what = a.length > 1 ? a[1].toLowerCase(java.util.Locale.ROOT) : "", say;
                try {
                    if (what.equals("foes")) { say = Stage.foes(w, a.length > 2 ? parseInt(a[2], 1, 60) : 15); }
                    else if (what.equals("clear")) { say = Stage.clear(w); }
                    else if (what.equals("info")) { say = Stage.about(); }
                    else { boolean at = a.length > 4 && what.equals("at"); BlockPos o = at ? parseBlockPos(s, a, 2, false) : s.getPosition(); say = Stage.build(w, o, me == null ? 0 : me.rotationYaw, q, "norman", at || a.length < 2 ? "" : buildString(a, 1)); }
                } catch (Mcp.Refused no) { throw new CommandException(no.getMessage()); }
                tell(s, TextFormatting.GOLD + say);
                return;
            }
            case "draw": draw(s, w, a); return;
            case "posts": { int x = parseInt(a[1]), z = parseInt(a[2]), r = parseInt(a[3]); long t0 = System.nanoTime(); List<Barracks.Post> l = Barracks.posts(w, x - r, z - r, x + r, z + r); for (Barracks.Post o : l) { tell(s, o.where + " " + o.at.getX() + " " + o.at.getY() + " " + o.at.getZ() + " score " + o.score); } tell(s, l.size() + " posts in " + (System.nanoTime() - t0) / 1000000 + " ms"); return; }
            case "voice": tell(s, Voice.state() + "  (" + Voice.dir() + ")"); return;
            case "speak": case "hear": tape(s, a); return;
        }
        if (a.length < 2) { throw new WrongUsageException(getUsage(s)); }
        Soul q = Souls.find(a[1]);
        if (q == null) { throw new CommandException("nobody with a soul is called " + a[1]); }
        switch (verb) {
            case "say":
                if (me instanceof EntityPlayerMP) { if (!Souls.heard(q.p, (EntityPlayerMP) me, buildString(a, 2), false)) { throw new CommandException(q.p.name() + " cannot think now"); } }
                else { q.console(buildString(a, 2), false); }
                return;
            case "perhaps": if (a.length < 6) { throw new WrongUsageException("/soul perhaps <name> <seconds since the last talk> <looks 0/1> <who else, - for nobody> <words>"); } q.console(buildString(a, 5), parseInt(a[2]), a[3].equals("1"), a[4].equals("-") ? "nobody" : a[4]); return;
            case "stranger": q.console(buildString(a, 2), true); return;
            case "lord": {
                if (a.length < 3) { throw new WrongUsageException(getUsage(s)); }
                UUID id;
                try { id = UUID.fromString(a[2]); } catch (IllegalArgumentException name) { com.mojang.authlib.GameProfile g = server.getPlayerProfileCache().getGameProfileForUsername(a[2]); if (g == null) { throw new CommandException("nobody called " + a[2]); } id = g.getId(); }
                q.p.lord(id);
                tell(s, q.p.name() + " serves " + a[2]);
                return;
            }
            case "memory": { for (String m : q.memory) { tell(s, TextFormatting.GRAY + "- " + m); } tell(s, q.memory.size() + " facts"); return; }
            case "log": { int n = 0; for (String m : q.log) { if (q.log.size() - n++ <= 18) { tell(s, TextFormatting.GRAY + m); } } return; }
            case "picture": { File f = new File(server.getDataDirectory(), "soul-plan-" + a[2] + (a.length > 3 ? "-world" : "") + ".png"); try { q.foreman().picture(w, parseInt(a[2]), a.length > 3, f); } catch (java.io.IOException bad) { throw new CommandException(bad.toString()); } tell(s, f.getAbsolutePath()); return; }
            case "check": q.foreman().check(s, w, parseInt(a[2])); return;
            case "slaves": tell(s, q.foreman().people() + "\n" + q.foreman().sites()); for (noppes.npcs.rework.slave.Plan z : q.foreman().plans()) { tell(s, q.foreman().about(z)); } return;
            case "forget": q.forget(); tell(s, q.p.name() + " starts anew"); return;
            case "free": q.p.soul(""); tell(s, q.p.name() + " is a plain smart NPC again"); return;
            default: throw new WrongUsageException(getUsage(s));
        }
    }

    /** To try the voices without a microphone: /soul speak <character> <file.wav> <words>, /soul hear <file.wav>. */
    private static void tape(final ICommandSender s, final String[] a) throws CommandException {
        if (a.length < (a[0].equals("speak") ? 4 : 2)) { throw new WrongUsageException("/soul speak <character> <file.wav> <words> | /soul hear <file.wav>"); }
        final File f = new File(Voice.dir(), new File(a[a[0].equals("speak") ? 2 : 1]).getName());
        if (a[0].equals("hear")) {
            try { int[] r = {Voice.RATE}; short[] w = Voice.unwav(Files.readAllBytes(f.toPath()), r); Voice.hear(Voice.rate(w, r[0], Voice.RATE), new Voice.Then() { @Override public void on(String t, String bad) { tell(s, "HEARD: " + t + TextFormatting.RED + bad); } }); }
            catch (java.io.IOException bad) { throw new CommandException(bad.toString()); }
            return;
        }
        final Character c = Character.get(a[1]);
        if (c == null) { throw new CommandException("no character " + a[1]); }
        final String text = buildString(a, 3);
        new Thread("RwSoul tape") { @Override public void run() {
            String say;
            try { int[] r = {22050}; short[] w = Voice.speak(c, text, r); if (w == null) { say = "no Piper or no voice " + c.voice; } else { Files.write(f.toPath(), Voice.wav(w, r[0])); say = "SPOKEN " + w.length / (double) r[0] + " s -> " + f; } } catch (java.io.IOException bad) { say = "failed: " + bad; }
            final String t = say;
            Souls.later(new Runnable() { @Override public void run() { tell(s, t); } });
        } }.start();
    }

    /** For work on the drawing words: /soul draw <file.js> <x> <z> <radius> [views]; pictures come out beside the file. */
    private static void draw(ICommandSender s, final WorldServer w, String[] a) throws CommandException {
        if (a.length < 5) { throw new WrongUsageException("/soul draw <file.js> <x> <z> <radius> [plan]"); }
        final File f = new File(CustomNpcs.Dir, "drawings" + File.separator + new File(a[1]).getName());
        final Land l = new Land(w, new BlockPos(parseInt(a[2]), 64, parseInt(a[3])), parseInt(a[4], 16, 110));
        long t = System.nanoTime();
        while (!l.take(w)) { }
        final long took = (System.nanoTime() - t) / 1000000;
        final boolean plan = a.length > 5;
        final ICommandSender who = s;
        new Thread("RwSoul draw") {
            @Override public void run() {
                String say;
                try {
                    Board b = new Board(l, false);
                    b.title = "Risba";
                    b.houses = new Board.Ready() { @Override public List<Map.Entry<BlockPos, IBlockState>> get(final String k, final String th, final int x, final int y, final int z, final int turns, final int seed) { try { return Souls.sync(new java.util.concurrent.Callable<List<Map.Entry<BlockPos, IBlockState>>>() { @Override public List<Map.Entry<BlockPos, IBlockState>> call() { return Foreman.ready(w, k, th, turns, seed, 2, new BlockPos(x + l.cx, y + l.cy, z + l.cz)); } }); } catch (Exception bad) { throw new Board.Bad(bad.toString()); } } };
                    long t0 = System.nanoTime();
                    String wrong = Script.run(b, new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8), 25);
                    long t1 = System.nanoTime();
                    final List<Foreman.Part> parts = b.parts();
                    say = "land " + took + " ms, script " + (t1 - t0) / 1000000 + " ms" + (wrong == null ? "" : ", WRONG: " + wrong) + "\n" + b.report();
                    int[] q = b.box();
                    if (q != null) {
                        q = new int[] {q[0] - 6, q[1] - 6, q[2] + 6, q[3] + 6};
                        String base = f.getPath().replaceAll("\\.js$", "");
                        for (String v : new String[] {"se", "nw", "top"}) { long t2 = System.nanoTime(); Files.write(new File(base + "-" + v + ".png").toPath(), Painter.png(b, v, q, 999)); say += v + " " + (System.nanoTime() - t2) / 1000000 + " ms; "; }
                        int n = 0;
                        java.util.regex.Matcher m = java.util.regex.Pattern.compile("// view (se|sw|nw|ne|top) (-?\\d+) (-?\\d+) (-?\\d+) (-?\\d+)( -?\\d+)?").matcher(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
                        while (m.find()) { Files.write(new File(base + "-v" + ++n + ".png").toPath(), Painter.png(b, m.group(1), new int[] {Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)), Integer.parseInt(m.group(4)), Integer.parseInt(m.group(5))}, m.group(6) == null ? 999 : Integer.parseInt(m.group(6).trim()))); }
                    }
                    if (plan) { final int[] id = {0}; Souls.sync(new java.util.concurrent.Callable<Object>() { @Override public Object call() { noppes.npcs.rework.slave.Plan p = Foreman.of(new UUID(0, 0), "").plan(w, "Risba", parts, 0); id[0] = p == null ? 0 : p.id; return null; } }); say += "plan " + id[0]; }
                } catch (Exception bad) { say = "failed: " + bad; bad.printStackTrace(); }
                final String t = say;
                Souls.later(new Runnable() { @Override public void run() { for (String x : t.split("\n")) { tell(who, x); } tell(who, "DRAWN " + f.getName()); } });
            }
        }.start();
    }

    @Override public List<String> getTabCompletions(MinecraftServer server, ICommandSender s, String[] a, BlockPos p) {
        if (a.length == 1) { return getListOfStringsMatchingLastWord(a, "list", "reload", "story", "new", "stage", "lord", "say", "memory", "log", "forget", "free"); }
        List<String> l = new ArrayList<String>();
        if (a.length == 2 && a[0].equals("new")) { for (Character c : Character.all()) { l.add(c.id); } }
        else if (a.length == 2 && a[0].equals("stage")) { return getListOfStringsMatchingLastWord(a, "foes", "clear", "info"); }
        else if (a.length == 2) { for (Soul q : Souls.all()) { l.add(q.p.name()); } }
        else if (a[0].equals("lord")) { return getListOfStringsMatchingLastWord(a, server.getOnlinePlayerNames()); }
        return l.isEmpty() ? Collections.<String>emptyList() : getListOfStringsMatchingLastWord(a, l);
    }
}
