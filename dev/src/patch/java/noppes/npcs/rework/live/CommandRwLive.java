package noppes.npcs.rework.live;

import java.io.File;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.text.TextComponentString;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import noppes.npcs.CustomNpcs;
import noppes.npcs.LogWriter;
import noppes.npcs.controllers.ScriptController;

/** M49 {@code /rwlive}: orders to any NPCs of the running world and reports about them. Everything it can do is in <world>/customnpcs/live/director.js. */
public final class CommandRwLive extends CommandBase {
    private static CommandRwLive on;
    private final LiveScript script;
    private int n;

    private CommandRwLive(File dir) { script = new LiveScript(new File(dir, "director.js"), () -> ScriptController.Instance.getEngineByName("ecmascript")); }

    /** Once for every start of a server. */
    public static CommandRwLive start() {
        if (on != null) { MinecraftForge.EVENT_BUS.unregister(on); }
        on = new CommandRwLive(CustomNpcs.getWorldSaveDirectory("live"));
        MinecraftForge.EVENT_BUS.register(on);
        return on;
    }

    @Override public String getName() { return "rwlive"; }
    @Override public int getRequiredPermissionLevel() { return 2; }
    @Override public String getUsage(ICommandSender s) { return "/rwlive help"; }

    @Override public void execute(MinecraftServer server, ICommandSender s, String[] a) throws CommandException {
        for (String l : script.command(a).split("\n")) { s.sendMessage(new TextComponentString(l)); }
    }

    @SubscribeEvent public void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || ++n % 10 != 0) { return; }
        // orders that a stop of the server has interrupted go on
        if (n == 200 && !script.loaded() && new File(script.file.getParentFile(), "orders.json").exists()) { script.load(); }
        String was = script.error;
        script.tick();
        if (!script.error.isEmpty() && !script.error.equals(was)) { LogWriter.error("RWLIVE " + script.error); }
    }
}
