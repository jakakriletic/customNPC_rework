package noppes.npcs.rework.battle;

import java.util.Collections;
import java.util.List;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;

/** {@code /rwbattle [status|reload]}: battles that run now; reads the moves file again. */
public final class CommandRwBattle extends CommandBase {
    @Override public String getName() { return "rwbattle"; }
    @Override public String getUsage(ICommandSender s) { return "/rwbattle [status|reload]"; }
    @Override public int getRequiredPermissionLevel() { return 2; }
    @Override public void execute(MinecraftServer server, ICommandSender s, String[] a) throws CommandException {
        if (a.length > 0 && a[0].equals("reload")) { s.sendMessage(new TextComponentString("RWBATTLE moves=" + Battles.reload())); return; }
        s.sendMessage(new TextComponentString("RWBATTLE " + Battles.status()));
    }
    @Override public List<String> getTabCompletions(MinecraftServer server, ICommandSender s, String[] a, BlockPos at) {
        return a.length == 1 ? getListOfStringsMatchingLastWord(a, "status", "reload") : Collections.<String>emptyList();
    }
}
