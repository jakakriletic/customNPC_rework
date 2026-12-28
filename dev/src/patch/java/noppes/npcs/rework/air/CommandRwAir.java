package noppes.npcs.rework.air;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.Entity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import noppes.npcs.entity.EntityNPCInterface;

/** /rwair &lt;kind&gt; [radius]: makes the nearest NPC, or all within the radius, soldiers of the air. */
public final class CommandRwAir extends CommandBase {
    @Override public String getName() { return "rwair"; }
    @Override public int getRequiredPermissionLevel() { return 2; }
    @Override public String getUsage(ICommandSender s) { return "/rwair <none|wingsuit|winged|wyvern> [radius] | info"; }
    @Override public void execute(MinecraftServer server, ICommandSender s, String[] a) throws CommandException {
        if (a.length == 0) { throw new WrongUsageException(getUsage(s)); }
        if (a[0].equals("info")) {
            int[] n = new int[8]; String one = ""; java.util.TreeMap<Integer, Integer> live = new java.util.TreeMap<Integer, Integer>();
            for (Entity e : s.getEntityWorld().loadedEntityList) { if (e instanceof EntityNPCInterface && ((EntityNPCInterface) e).isEntityAlive()) { int f = ((EntityNPCInterface) e).getFaction().id; Integer k = live.get(f); live.put(f, k == null ? 1 : k + 1); } }
            for (Entity e : s.getEntityWorld().loadedEntityList) { if (e instanceof EntityNPCInterface && ((EntityNPCInterface) e).rwAirKind > 0) { int st = ((EntityNPCInterface) e).rwAir() & 7; n[st]++; if (((EntityNPCInterface) e).rwFlyer != null && (st > 0 || one.isEmpty())) { one = ((EntityNPCInterface) e).rwFlyer.text(); } } }
            s.sendMessage(new TextComponentString("RWAIR ground/rises/glides/dives/flies/lands/aims " + Arrays.toString(n) + " jumps " + Flyer.jumps + " kicks " + Flyer.kicks + " hits " + Flyer.hits + " shots " + Flyer.arrows + " alive " + live + " | " + one)); return;
        }
        int kind = Arrays.asList(Flyer.KINDS).indexOf(a[0]);
        if (kind < 0) { throw new WrongUsageException(getUsage(s)); }
        double r = a.length > 1 ? parseDouble(a[1], 0, 512) : 0, least = 1e9;
        int n = 0; EntityNPCInterface best = null;
        for (Entity e : new java.util.ArrayList<Entity>(s.getEntityWorld().loadedEntityList)) {
            if (!(e instanceof EntityNPCInterface) || e instanceof noppes.npcs.rework.dragon.EntityIceDragon) { continue; }
            double d = Math.sqrt(e.getPositionVector().squareDistanceTo(s.getPositionVector()));
            if (r > 0) { if (d <= r) { set((EntityNPCInterface) e, kind); n++; } } else if (d < least) { least = d; best = (EntityNPCInterface) e; }
        }
        if (r <= 0 && best != null) { set(best, kind); n = 1; }
        s.sendMessage(new TextComponentString("RWAIR " + n + " " + a[0]));
    }
    static void set(EntityNPCInterface n, int kind) { n.rwAirKind(kind); }
    @Override public List<String> getTabCompletions(MinecraftServer server, ICommandSender s, String[] a, BlockPos p) { return a.length == 1 ? getListOfStringsMatchingLastWord(a, "none", "wingsuit", "winged", "wyvern", "info") : Collections.<String>emptyList(); }
}
