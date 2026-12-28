package noppes.npcs.rework.diag;

import java.io.File;
import java.util.Arrays;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import noppes.npcs.LogWriter;

/**
 * Ukaz {@code /rwdiag}.
 *
 * <p>Ukaz je namenoma locen od {@code /noppes}: instrumentacija ni funkcija moda, ampak
 * orodje reworka, in mora biti uporabna tudi, ce je z mod ukazi kaj narobe. Vsi odgovori
 * gredo tudi v log z markerjem {@code RWDIAG}, da jih skriptiran scenarij lahko prebere
 * iz izpisa dedicated serverja.
 */
public class CommandRwDiag extends CommandBase {
    private static final List<String> SUBCOMMANDS =
            Arrays.asList("on", "off", "status", "reset", "dump", "chunks", "nav", "vd", "track", "spawnnbt");

    private static final List<String> CHUNK_ACTIONS = Arrays.asList("on", "off", "status");

    private static final List<String> NAV_ACTIONS = Arrays.asList("status");

    @Override
    public String getName() {
        return "rwdiag";
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "/rwdiag <on|off|status|reset|dump [ime]|chunks <on [obroc] [sprostiSekund]|off|status>"
                + "|nav <x y z [ponovitev] [maxNpc] [imePredpona]|status>"
                + "|vd [razdalja]|track [bloki|0]|spawnnbt>";
    }

    private static int parseIntOr(String s, int other) {
        try { return Integer.parseInt(s); } catch (NumberFormatException e) { return other; }
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 2;
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) {
        String action = args.length == 0 ? "status" : args[0].toLowerCase(java.util.Locale.ROOT);
        if (action.equals("on")) {
            DiagEventCollector.enable();
            reply(sender, "RWDIAG vklopljen, stevci pocisceni");
            return;
        }
        if (action.equals("off")) {
            DiagEventCollector.disable();
            reply(sender, "RWDIAG izklopljen");
            return;
        }
        if (action.equals("reset")) {
            Diag.reset();
            reply(sender, "RWDIAG stevci pocisceni");
            return;
        }
        if (action.equals("searchthreads") && args.length == 3) {
            reply(sender, Viewers.threads(parseIntOr(args[1], 2), parseIntOr(args[2], 64)));
            return;
        }
        if (action.equals("viewers")) {
            reply(sender, args.length < 4 ? Viewers.status() : Viewers.set(server, parseIntOr(args[1], 0), parseIntOr(args[2], 0), parseIntOr(args[3], 0), args.length > 4 ? parseIntOr(args[4], 40) : 40));
            return;
        }
        if (action.equals("player")) {
            reply(sender, noppes.npcs.rework.smart.Tester.command(server, args));
            return;
        }
        if (action.equals("status")) {
            DiagSnapshot snapshot = Diag.snapshot();
            reply(sender, "RWDIAG stanje=" + (DiagEventCollector.isEnabled() ? "on" : "off")
                    + " ticki=" + snapshot.ticks() + " trajanje=" + snapshot.elapsedMillis() + "ms");
            return;
        }
        // M2.1d: pogoj meritve. Namenoma ni del `rwdiag on` — meritev brez prisilno
        // nalozenih chunkov je veljavna le, ce je v svetu igralec, in ta razlika mora biti
        // v scenariju vidna, ne skrita v vklopu instrumentacije.
        if (action.equals("chunks")) {
            String what = args.length > 1 ? args[1].toLowerCase(java.util.Locale.ROOT) : "status";
            if (what.equals("on")) {
                int ring = DiagChunkLoader.DEFAULT_RADIUS;
                if (args.length > 2) {
                    try {
                        ring = Integer.parseInt(args[2]);
                    } catch (NumberFormatException notANumber) {
                        reply(sender, "RWDIAG-CHUNKS-NAPAKA obroc ni stevilo: " + args[2]);
                        return;
                    }
                }
                // P1 (Q249): izbirno sproscanje chunkov brez NPC-ja po toliko sekundah.
                // Brez argumenta 0, torej pogoj vseh dosedanjih meritev (nic se ne sprosca).
                int releaseSeconds = 0;
                if (args.length > 3) {
                    try {
                        releaseSeconds = Integer.parseInt(args[3]);
                    } catch (NumberFormatException notANumber) {
                        reply(sender, "RWDIAG-CHUNKS-NAPAKA sprostitev ni stevilo: " + args[3]);
                        return;
                    }
                }
                reply(sender, DiagChunkLoader.enable(server, ring, releaseSeconds));
                return;
            }
            if (what.equals("off")) {
                DiagChunkLoader.disable();
                reply(sender, DiagChunkLoader.status());
                return;
            }
            if (what.equals("status")) {
                reply(sender, DiagChunkLoader.status());
                return;
            }
            reply(sender, "RWDIAG neznan podukaz: chunks " + what + "; " + getUsage(sender));
            return;
        }
        // M2.7: sonda kakovosti navigacije. Loceno od `on` iz istega razloga kot `chunks`:
        // pometanje je dejanje z znanim ciljem in mora biti v scenariju vidno kot svoj
        // korak, ne skrito v vklopu merjenja.
        if (action.equals("nav")) {
            if (args.length > 1 && args[1].equalsIgnoreCase("status")) {
                reply(sender, Diag.nav().markerLine());
                return;
            }
            if (args.length < 4) {
                reply(sender, "RWNAV-NAPAKA manjkajo koordinate; " + getUsage(sender));
                return;
            }
            double x;
            double y;
            double z;
            try {
                x = Double.parseDouble(args[1]);
                y = Double.parseDouble(args[2]);
                z = Double.parseDouble(args[3]);
            } catch (NumberFormatException notANumber) {
                reply(sender, "RWNAV-NAPAKA koordinata ni stevilo: " + notANumber.getMessage());
                return;
            }
            int repeats = NavSweep.DEFAULT_REPEATS;
            int maxNpcs = NavSweep.DEFAULT_MAX_NPCS;
            try {
                if (args.length > 4) {
                    repeats = Integer.parseInt(args[4]);
                }
                if (args.length > 5) {
                    maxNpcs = Integer.parseInt(args[5]);
                }
            } catch (NumberFormatException notANumber) {
                reply(sender, "RWNAV-NAPAKA ponovitev ali meja ni stevilo: " + notANumber.getMessage());
                return;
            }
            String prefix = args.length > 6 ? args[6] : "";
            reply(sender, NavSweep.sweep(server, x, y, z, repeats, maxNpcs, prefix));
            reply(sender, Diag.nav().markerLine());
            return;
        }
        // M5-V.1: orodja odlocilnega poskusa (FarProbe); brez ukaza igra ostane nespremenjena.
        if (action.equals("vd") || action.equals("track")) {
            boolean vd = action.equals("vd");
            if (args.length < 2) {
                reply(sender, vd ? FarProbe.viewStatus(server) : FarProbe.trackStatus());
                return;
            }
            int value;
            try {
                value = Integer.parseInt(args[1]);
            } catch (NumberFormatException notANumber) {
                reply(sender, "RWDIAG-" + (vd ? "VD" : "TRACK") + "-NAPAKA ni stevilo: " + args[1]);
                return;
            }
            reply(sender, vd ? FarProbe.viewDistance(server, value) : FarProbe.track(value));
            return;
        }
        if (action.equals("spawnnbt")) {
            reply(sender, FarProbe.spawnNbt(server));
            return;
        }
        if (action.equals("dump")) {
            DiagSnapshot snapshot = Diag.snapshot();
            String label = args.length > 1 ? args[1] : "dump";
            File file = DiagDump.write(snapshot, label);
            if (file == null) {
                reply(sender, "RWDIAG-NAPAKA posnetka ni bilo mogoce zapisati");
                return;
            }
            LogWriter.info(System.lineSeparator() + snapshot.toText());
            reply(sender, "RWDIAG-DUMP " + file.getPath());
            reply(sender, "RWDIAG-OK ticki=" + snapshot.ticks()
                    + " npc=" + countOf(snapshot, "npc.update"));
            return;
        }
        reply(sender, "RWDIAG neznan podukaz: " + action + "; " + getUsage(sender));
    }

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender,
            String[] args, @Nullable BlockPos targetPos) {
        if (args.length == 1) {
            return CommandBase.getListOfStringsMatchingLastWord(args, SUBCOMMANDS);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("chunks")) {
            return CommandBase.getListOfStringsMatchingLastWord(args, CHUNK_ACTIONS);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("nav")) {
            return CommandBase.getListOfStringsMatchingLastWord(args, NAV_ACTIONS);
        }
        return java.util.Collections.emptyList();
    }

    private static long countOf(DiagSnapshot snapshot, String name) {
        DiagSnapshot.Row row = snapshot.row(name);
        return row == null ? 0L : row.count;
    }

    private static void reply(ICommandSender sender, String message) {
        sender.sendMessage(new TextComponentString(message));
        LogWriter.info(message);
    }
}
