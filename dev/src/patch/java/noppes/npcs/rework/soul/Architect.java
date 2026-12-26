package noppes.npcs.rework.soul;

import java.io.IOException;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import noppes.npcs.CustomNpcs;
import noppes.npcs.LogWriter;
import noppes.npcs.rework.slave.Foreman;
import noppes.npcs.rework.slave.Plan;

/**
 * A second, stronger mind that only draws. It gets the land as a map, writes drawing scripts, looks at pictures of the outcome and improves it; every
 * drawing at once stands pale in the world, so people see the building come into being.
 */
final class Architect implements Mcp.Kit, Session.Ear {
    interface Then { /** plan 0: nothing came of it. */ void on(int plan, String words); void step(String what); }

    private final String what, style, name;
    private final boolean mayRemove;
    private final int from;
    private final UUID owner;
    private final Then then;
    private final Land land;
    private volatile Board board;
    private volatile Session s;
    private volatile int plan, draws;
    private volatile boolean over, started;
    final long since = System.currentTimeMillis();
    private volatile String words = "";
    private volatile boolean finished;
    /** Who sees the preview without a whistle. */
    UUID viewer;

    static final int MINUTES = 15;

    Architect(WorldServer w, BlockPos at, int radius, String name, String what, String style, int from, boolean mayRemove, UUID owner, Then then) {
        land = new Land(w, at, Math.max(16, Math.min(110, radius)));
        this.name = name; this.what = what; this.style = style; this.from = from; this.mayRemove = mayRemove; this.owner = owner; this.then = then;
    }

    /** Every tick, on the server thread. False when he is done. */
    boolean tick() {
        if (over) { return false; }
        if (!land.ready) {
            WorldServer w = net.minecraftforge.common.DimensionManager.getWorld(land.dim);
            if (w == null) { end(0, "the world is gone"); return false; }
            // Four chunks a tick: a village is copied within a second and nobody feels it.
            for (int i = 0; i < 4 && !land.take(w); i++) { }
            return true;
        }
        if (!started) {
            started = true;
            Plan p = from > 0 ? Foreman.of(owner, "").plan(from) : null;
            if (p != null && p.state != Plan.State.DRAFT) { land.without(cells(p)); }
            start();
        }
        if (System.currentTimeMillis() - since > MINUTES * 60000L) { LogWriter.info("RWSOUL the architect took too long"); end(plan, plan > 0 ? "time ran out; the last drawing stands" : "it took too long"); }
        return !over;
    }

    private static List<Map.Entry<BlockPos, IBlockState>> cells(Plan p) {
        List<Map.Entry<BlockPos, IBlockState>> l = new java.util.ArrayList<Map.Entry<BlockPos, IBlockState>>();
        for (int i = 0; i < p.at.length; i++) { l.add(new java.util.AbstractMap.SimpleEntry<BlockPos, IBlockState>(p.pos(i), p.state(i))); }
        return l;
    }

    private void start() {
        board = fresh();
        final StringBuilder b = new StringBuilder();
        b.append("ORDER: ").append(what).append('\n');
        if (!style.isEmpty()) { b.append("STYLE: ").append(style).append('\n'); }
        b.append(mayRemove ? "Existing buildings MAY be torn down or changed where the order needs it.\n" : "Existing buildings must stay untouched.\n");
        b.append("\nTHE SITE\n").append(land.about());
        if (from > 0) {
            Plan p = Foreman.of(owner, "").plan(from);
            if (p != null) { board.load(p); b.append("\nThere is an EARLIER DRAWING of this (plan ").append(from).append("), already on your board. THE ORDER IS A CHANGE OF IT: change with draw and keep=true exactly what the order asks (erase or clear what has to go, then draw the new) and leave all the rest as it is. One drawing and one or two close looks are enough for a small wish; start anew with keep=false only when the order wants something entirely different.\n").append(board.report()); if (p.state == Plan.State.DRAFT) { plan = from; } }
        }
        int step = land.r > 40 ? 2 : 1;
        b.append("\nMAP\n").append(land.map(-land.r, -land.r, land.r, land.r, step));
        final Architect me = this;
        Thread t = new Thread("RwSoul architect start") {
            @Override public void run() {
                try {
                    final Session q = new Session("architect", CustomNpcs.RwSoulArchitect, "medium", Souls.text("architect.md"), "", me, me);
                    s = q;
                    if (over || !q.tell(b.toString())) { q.close(); }
                } catch (final IOException bad) { Souls.later(new Runnable() { @Override public void run() { end(0, "no architect could be reached (" + bad.getMessage() + ")"); } }); }
            }
        };
        t.setDaemon(true);
        t.start();
    }

    private Board fresh() {
        Board b = new Board(land, mayRemove);
        b.title = name;
        b.houses = new Board.Ready() {
            @Override public List<Map.Entry<BlockPos, IBlockState>> get(final String kind, final String theme, final int x, final int y, final int z, final int turns, final int seed) {
                try {
                    return Souls.sync(new Callable<List<Map.Entry<BlockPos, IBlockState>>>() {
                        @Override public List<Map.Entry<BlockPos, IBlockState>> call() { return Foreman.ready(net.minecraftforge.common.DimensionManager.getWorld(land.dim), kind, theme, turns, seed, 2, new BlockPos(x + land.cx, y + land.cy, z + land.cz)); }
                    });
                } catch (Exception bad) { throw new Board.Bad("the ready building could not be drawn: " + bad.getMessage()); }
            }
        };
        return b;
    }

    // ---- his tools

    private static final JsonArray TOOLS = new JsonArray();
    static {
        TOOLS.add(Mcp.tool("survey", "The land in detail as a map of heights, water, trees and buildings.", "x0:int", "z0:int", "x1:int", "z1:int", "step?:int:blocks per sign, default 1"));
        TOOLS.add(Mcp.tool("draw", "Runs a drawing script. Without keep the board is wiped first, so send the whole drawing again; with keep=true the script adds to or changes what is there. Answers with a report and a picture. Every drawing that works is shown to the people in the world at once.", "script:text:JavaScript (ES5)", "keep?:bool"));
        TOOLS.add(Mcp.tool("view", "Another picture of the drawing in the land.", "from:se|sw|nw|ne|top:the corner one looks from, or top", "x0?:int:only this part, for a closer look", "z0?:int", "x1?:int", "z1?:int", "below?:int:hides everything above this y, to look inside"));
        TOOLS.add(Mcp.tool("finish", "The drawing is ready and good. Only after you have looked at it.", "words:text:two or three sentences about what you drew, for whoever leads the work: what stands where, gates, size"));
    }
    @Override public JsonArray tools() { return TOOLS; }

    @Override public synchronized JsonArray call(String tool, JsonObject a) throws Exception {
        if (over) { throw new Mcp.Refused("the order was withdrawn; stop"); }
        LogWriter.info("RWSOUL architect " + tool + " after " + (System.currentTimeMillis() - since) / 1000 + " s" + (tool.equals("draw") ? ", " + Mcp.str(a, "script", "").length() + " letters" : " " + Board.clean(a.toString(), 160)));
        switch (tool) {
            case "survey": {
                int x0 = Mcp.num(a, "x0", -20), z0 = Mcp.num(a, "z0", -20), x1 = Mcp.num(a, "x1", 20), z1 = Mcp.num(a, "z1", 20), step = Math.max(1, Mcp.num(a, "step", 1));
                while ((long) ((x1 - x0) / step + 1) * ((z1 - z0) / step + 1) > 16000) { step++; }
                return Mcp.text(land.map(Math.min(x0, x1), Math.min(z0, z1), Math.max(x0, x1), Math.max(z0, z1), step));
            }
            case "draw": return draw(Mcp.str(a, "script", ""), Mcp.yes(a, "keep", false));
            case "view": {
                int[] b = bounds(6);
                if (a.has("x0") && a.has("x1") && a.has("z0") && a.has("z1")) { int p = Mcp.num(a, "x0", b[0]), q = Mcp.num(a, "x1", b[2]), u = Mcp.num(a, "z0", b[1]), v = Mcp.num(a, "z1", b[3]); b = new int[] {Math.min(p, q), Math.min(u, v), Math.max(p, q), Math.max(u, v)}; }
                String f = Mcp.str(a, "from", "se");
                JsonArray r = new JsonArray();
                r.add(Mcp.picture(Painter.png(board, f, b, Mcp.num(a, "below", 999))));
                return r;
            }
            case "finish":
                if (plan == 0) { throw new Mcp.Refused("nothing is drawn yet"); }
                words = Board.clean(Mcp.str(a, "words", ""), 900);
                finished = true;
                return Mcp.text("Handed over. Stop now, no more words.");
            default: throw new Mcp.Refused("no such tool");
        }
    }

    private int[] bounds(int more) {
        int[] b = board.box();
        return b == null ? new int[] {-24, -24, 24, 24} : new int[] {b[0] - more, b[1] - more, b[2] + more, b[3] + more};
    }

    private JsonArray draw(String script, boolean keep) throws Exception {
        if (script.length() > 200000) { throw new Mcp.Refused("the script is too long"); }
        Board old = board, b = keep ? board.copy() : fresh();
        b.said.setLength(0);
        String wrong = Script.run(b, script, 25);
        if (wrong != null) { LogWriter.info("RWSOUL architect script failed: " + wrong); throw new Mcp.Refused("The script failed, nothing was changed: " + wrong + (b.said.length() > 0 ? "\nPrinted before: " + b.said : "")); }
        if (b.size() == 0) { return Mcp.text("Nothing was drawn." + (b.said.length() > 0 ? "\nPrinted:\n" + b.said : "")); }
        board = b;
        final List<Foreman.Part> parts = b.parts();
        String report = b.report();
        if (parts.isEmpty()) { board = old; throw new Mcp.Refused("Everything of it stands there already or is in the way of what people built.\n" + report); }
        plan = Souls.sync(new Callable<Integer>() { @Override public Integer call() { return put(parts); } });
        draws++;
        JsonArray r = Mcp.text(report);
        byte[] png = Painter.png(b, "se", bounds(5), 999);
        r.add(Mcp.picture(png));
        keep(script, png);
        return r;
    }
    /** The last drawings lie in customnpcs/drawings, for whoever wants to look at them or go on by hand. */
    private void keep(String script, byte[] png) {
        try {
            java.io.File d = new java.io.File(CustomNpcs.Dir, "drawings");
            d.mkdirs();
            java.nio.file.Files.write(new java.io.File(d, "plan-" + plan + "-" + draws + ".js").toPath(), script.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            java.nio.file.Files.write(new java.io.File(d, "plan-" + plan + ".png").toPath(), png);
        } catch (IOException full) { LogWriter.info("RWSOUL drawing not kept: " + full); }
    }
    private int put(List<Foreman.Part> parts) {
        WorldServer w = net.minecraftforge.common.DimensionManager.getWorld(land.dim);
        Foreman f = Foreman.of(owner, "");
        Plan p = f.plan(w, name, parts, plan);
        if (p == null) { return plan; }
        // The new version takes the place of the one that was being built or stood already.
        Plan old = from > 0 && from != p.id ? f.plan(from) : null;
        if (old != null) { f.remove(old); }
        EntityPlayerMP v = viewer == null ? null : w.getMinecraftServer().getPlayerList().getPlayerByUUID(viewer);
        if (v != null) { f.show(v, 300); }
        then.step(plan == 0 ? "first" : "again");
        return p.id;
    }

    // ---- his session

    @Override public void said(String text) { LogWriter.info("RWSOUL architect: " + Board.clean(text, 300)); }
    @Override public void rest(final boolean failed, final String why) {
        Souls.later(new Runnable() { @Override public void run() { end(plan, finished ? words : failed ? "the architect was cut off: " + Board.clean(why, 200) : plan > 0 ? "the drawing is there" : "he drew nothing"); } });
    }
    @Override public void gone(final String why) { Souls.later(new Runnable() { @Override public void run() { end(plan, plan > 0 ? "the drawing is there, though the architect left early" : "the architect left: " + Board.clean(why, 200)); } }); }

    private void end(int id, String w) {
        if (over) { return; }
        over = true;
        if (s != null) { LogWriter.info("RWSOUL architect done: plan " + id + ", " + draws + " drawings, " + (System.currentTimeMillis() - since) / 1000 + " s, " + String.format("%.2f", s.dollars) + " $ worth"); s.close(); }
        then.on(id, w);
    }
    void cancel() { if (!over) { over = true; if (s != null) { s.close(); } } }
    int plan() { return plan; }
    String about() { return "\"" + name + "\" for " + (System.currentTimeMillis() - since) / 1000 + " s, " + (draws == 0 ? "nothing to see yet" : draws + " drawings so far, preview is plan " + plan); }
}
