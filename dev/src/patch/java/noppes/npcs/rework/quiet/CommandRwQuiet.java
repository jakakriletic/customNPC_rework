package noppes.npcs.rework.quiet;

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
import net.minecraft.world.WorldServer;
import noppes.npcs.CustomNpcs;
import noppes.npcs.LogWriter;
import noppes.npcs.controllers.FactionController;
import noppes.npcs.controllers.data.Faction;
import noppes.npcs.entity.EntityNPCInterface;

/** {@code /rwquiet [npc <selector> on|off | faction <id> on|off]} (M23.2): who may live slower far from everybody ({@link Quiet}); alone it tells who does. */
public class CommandRwQuiet extends CommandBase {
    @Override
    public String getName() { return "rwquiet"; }

    @Override
    public String getUsage(ICommandSender sender) { return "/rwquiet [npc <selector> on|off | faction <id> on|off]"; }

    @Override
    public int getRequiredPermissionLevel() { return 2; }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] a) throws CommandException {
        String msg;
        if (a.length == 0) {
            int chosen = 0, calm = 0;
            for (WorldServer w : server.worlds) {
                for (Entity e : w.loadedEntityList) {
                    if (e instanceof EntityNPCInterface) {
                        if (!Quiet.chosen((EntityNPCInterface) e)) { continue; }
                        ++chosen;
                        if (((EntityNPCInterface) e).rwCalm) { ++calm; }
                    }
                }
            }
            msg = "RWQUIET chosen=" + chosen + " slowNow=" + calm + " skippedTicks=" + Quiet.skipped + " fights=" + Quiet.fights(server.getWorld(0)) + " factions=" + Quiet.factions() + " distance=" + CustomNpcs.RwQuietDistance;
        } else if (a.length == 3 && a[2].matches("on|off") && a[0].equals("faction")) {
            Faction f = FactionController.instance.getFaction(parseInt(a[1]));
            if (f == null) { throw new CommandException("RWQUIET no faction " + a[1]); }
            Quiet.faction(server, f.id, a[2].equals("on"));
            msg = "RWQUIET faction " + f.id + " (" + f.name + ") " + a[2] + "; those who attack other factions stay as they are";
        } else if (a.length == 3 && a[2].matches("on|off") && a[0].equals("npc")) {
            int n = 0;
            for (Entity e : getEntityList(server, sender, a[1])) {
                if (e instanceof EntityNPCInterface) { ((EntityNPCInterface) e).rwQuiet = a[2].equals("on"); ++n; }
            }
            msg = "RWQUIET " + n + " NPC " + a[2];
        } else {
            throw new WrongUsageException(this.getUsage(sender));
        }
        sender.sendMessage(new TextComponentString(msg));
        LogWriter.info(msg);
    }

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender, String[] a, BlockPos pos) {
        return a.length == 1 ? getListOfStringsMatchingLastWord(a, "npc", "faction") : a.length == 3 ? getListOfStringsMatchingLastWord(a, "on", "off") : Collections.<String>emptyList();
    }
}
