package noppes.npcs.rework.village;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.text.TextComponentString;

/** /rwvillage (TekTopia has a /village): how the villages do, and orders to their leaders. */
public final class CommandVillage extends CommandBase {
    @Override public String getName() { return "rwvillage"; }
    @Override public int getRequiredPermissionLevel() { return 2; }
    @Override public String getUsage(ICommandSender s) { return "/rwvillage list | load | <name> report | council | thralls <herd|farm|mine|wood|build> <n> ... | thralls auto | mine <x> <z> | grove <x> <z> | grove near | herd <beast> <n> | crop <field> <what>"; }
    @Override public void execute(MinecraftServer server, ICommandSender s, String[] a) throws CommandException {
        if (!Villages.on()) { throw new CommandException("RwVillage, RwSlaves or RwSmart is off"); }
        if (a.length == 0) { throw new WrongUsageException(getUsage(s)); }
        if (a[0].equals("list")) { for (Village v : Villages.all()) { tell(s, v.id + ": " + v.name + (v.founded() ? "" : " (being founded)")); } return; }
        if (a[0].equals("load")) { for (String t : Villages.load()) { tell(s, t); } return; }
        Village v = Villages.get(a[0]);
        int from = 1;
        if (v == null) { v = Villages.get(""); from = 0; }
        if (v == null) { throw new CommandException("no village " + a[0]); }
        for (String t : v.order(a.length > from ? buildString(a, from) : "report").split("\n")) { tell(s, t); }
    }
    private static void tell(ICommandSender s, String t) { s.sendMessage(new TextComponentString(t)); }
}
