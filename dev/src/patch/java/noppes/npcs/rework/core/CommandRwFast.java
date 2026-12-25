package noppes.npcs.rework.core;

import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.text.TextComponentString;
import noppes.npcs.LogWriter;

/**
 * {@code /rwfast [0|1|2|table N|crowd N|blocks N|reset]} (M18): shows or switches {@link EntityTable}, {@link Crowd}
 * and {@link ChunkMap} while the server runs; a bare number switches all. The config is not written.
 */
public class CommandRwFast extends CommandBase {
    @Override
    public String getName() {
        return "rwfast";
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "/rwfast [0|1|2|table N|crowd N|blocks N|reset]";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 2;
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws WrongUsageException {
        if (args.length > 0) {
            if ("reset".equals(args[0])) {
                EntityTable.reset();
                ItemCaps.reset();
                Crowd.reset();
                ChunkMap.reset();
            } else {
                String n = args[args.length - 1];
                boolean all = args.length == 1;
                if (args.length > 2 || !n.matches("[012]") || !all && !args[0].matches("table|crowd|blocks")) {
                    throw new WrongUsageException(this.getUsage(sender));
                }
                int mode = n.charAt(0) - '0';
                if (all || args[0].equals("table")) {
                    EntityTable.setMode(mode);
                }
                if (all || args[0].equals("crowd")) {
                    Crowd.setMode(mode);
                }
                if (all || args[0].equals("blocks")) {
                    ChunkMap.setMode(mode);
                }
            }
        }
        String msg = "RWFAST table=" + EntityTable.mode() + " poseg=" + (EntityTablePatch.patched() ? 1 : 0)
                + " primerjav=" + EntityTable.compared() + " neujemanj=" + EntityTable.mismatches()
                + " items poseg=" + (ItemCapsPatch.patched() ? 1 : 0) + " primerjav=" + ItemCaps.compared() + " neujemanj=" + ItemCaps.mismatches()
                + " crowd=" + Crowd.mode() + " poseg=" + (CrowdPatch.patched() ? 1 : 0)
                + " primerjav=" + Crowd.compared() + " neujemanj=" + Crowd.mismatches()
                + " blocks=" + ChunkMap.mode() + " poseg=" + (BlockReadsPatch.patched() ? 1 : 0)
                + " primerjav=" + ChunkMap.compared() + " neujemanj=" + ChunkMap.mismatches();
        sender.sendMessage(new TextComponentString(msg));
        LogWriter.info(msg);
    }
}
