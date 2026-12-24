package noppes.npcs.rework.nav;

import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.text.TextComponentString;
import noppes.npcs.LogWriter;

/**
 * Ukaz {@code /rwpath [0|1|2|reset|cas N|iskanje N]}: pokaze ali med tekom preklopi nacin
 * {@link PathFollowCache} in izpise stevce. Ne zapise v config — trajna nastavitev je
 * {@code RwPathFollowCache}. {@code /rwpath cas 1} vklopi merjenje casa in kandidatov sledenja
 * poti (M5.10), {@code tickov} v odgovoru so ticki od zadnjega {@code reset}. M5.11: odgovor ima
 * {@code poNacinu=} (ticki in merjeni stevci po nacinu od {@code reset}), da scenarij primerja
 * nacina, med katerima preklaplja v istem boju.
 *
 * <p>M5.9: {@code /rwpath iskanje 1} vklopi merjenje **iskanja poti** ({@link PathSearch}); odgovor
 * dobi {@code iskKlicev}, {@code iskNs}, {@code iskMaxNs} in razvrstitev izidov
 * ({@code iskPomnilnik} = vanilla je vrnila obstojeco pot brez iskanja, {@code iskBrezPoti},
 * {@code iskCelih}, {@code iskDelnih} z povprecno razdaljo zadnje tocke od cilja). {@code reset}
 * pobrise tudi te stevce.
 *
 * <p>Nacin se prebere ob vsakem klicu {@code isDirectPathBetweenPoints}, zato preklop velja
 * takoj. M4.10: {@code /rwpath nadaljuj 0|1} preklopi {@link PathResume} (stikalo {@code RwPathResume});
 * odgovor dobi {@code nadaljuj=} in stevce nadaljevanja. M4.17: {@code /rwpath vidno 0|1} preklopi
 * {@link FlightFollow} (stikalo {@code RwFlyLineOfSight}); odgovor dobi {@code vidno=} in stevce preverb. M4.13:
 * {@code /rwpath mehko 0|1} preklopi {@link PathFollowSoft} (stikalo {@code RwPathFollowSoft}); odgovor dobi
 * {@code mehko=} in stevce mehkega sledenja. Odgovor gre tudi v log z markerjem {@code RWPATH}, da ga prebere skripta meritve.
 */
public class CommandRwPath extends CommandBase {
    /** M5.10: tick streznika ob zadnjem {@code reset}; razlika da tickov v merilnem oknu. */
    private static int resetTick;

    @Override
    public String getName() {
        return "rwpath";
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "/rwpath [0|1|2|3|reset|cas N|iskanje N|neg N|negttl T|negtol B|negdelne N|memo N|nadaljuj N|vidno N|mehko N|diagonala N]";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 2;
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args)
            throws WrongUsageException {
        if (args.length > 0) {
            if ("reset".equals(args[0])) {
                resetTick = server.getTickCounter();
                PathFollowCache.reset(resetTick);
                PathSearch.reset();
                NegativePathCache.reset();
                PathSearchMemo.reset();
                PathResume.reset();
                FlightFollow.reset();
                PathFollowSoft.reset();
                PathDiagonal.reset();
                WalkWindow.reset();
            } else if ("cas".equals(args[0])) {
                if (args.length < 2 || !("0".equals(args[1]) || "1".equals(args[1]))) {
                    throw new WrongUsageException(getUsage(sender));
                }
                PathFollowCache.setTiming("1".equals(args[1]));
            } else if ("memo".equals(args[0])) {
                if (args.length < 2) {
                    throw new WrongUsageException(getUsage(sender));
                }
                int requestedMemo;
                try {
                    requestedMemo = Integer.parseInt(args[1]);
                } catch (NumberFormatException e) {
                    throw new WrongUsageException(getUsage(sender));
                }
                if (!PathSearchMemo.isValidMode(requestedMemo)) {
                    throw new WrongUsageException(getUsage(sender));
                }
                PathSearchMemo.setMode(requestedMemo);
            } else if ("nadaljuj".equals(args[0])) {
                if (args.length < 2 || !("0".equals(args[1]) || "1".equals(args[1]))) {
                    throw new WrongUsageException(getUsage(sender));
                }
                PathResume.setMode(Integer.parseInt(args[1]));
            } else if ("diagonala".equals(args[0])) {
                if (args.length < 2 || !("0".equals(args[1]) || "1".equals(args[1]))) {
                    throw new WrongUsageException(getUsage(sender));
                }
                PathDiagonal.setMode(Integer.parseInt(args[1]));
            } else if ("mehko".equals(args[0])) {
                if (args.length < 2 || !("0".equals(args[1]) || "1".equals(args[1]))) {
                    throw new WrongUsageException(getUsage(sender));
                }
                PathFollowSoft.setMode(Integer.parseInt(args[1]));
            } else if ("vidno".equals(args[0])) {
                if (args.length < 2 || !("0".equals(args[1]) || "1".equals(args[1]))) {
                    throw new WrongUsageException(getUsage(sender));
                }
                FlightFollow.setMode(Integer.parseInt(args[1]));
            } else if ("neg".equals(args[0])) {
                if (args.length < 2) {
                    throw new WrongUsageException(getUsage(sender));
                }
                int requested;
                try {
                    requested = Integer.parseInt(args[1]);
                } catch (NumberFormatException e) {
                    throw new WrongUsageException(getUsage(sender));
                }
                if (!NegativePathCache.isValidMode(requested)) {
                    throw new WrongUsageException(getUsage(sender));
                }
                NegativePathCache.setMode(requested);
            } else if ("negttl".equals(args[0])) {
                if (args.length < 2) {
                    throw new WrongUsageException(getUsage(sender));
                }
                try {
                    NegativePathCache.setTtl(Integer.parseInt(args[1]));
                } catch (NumberFormatException e) {
                    throw new WrongUsageException(getUsage(sender));
                }
            } else if ("negdelne".equals(args[0])) {
                if (args.length < 2 || !("0".equals(args[1]) || "1".equals(args[1]))) {
                    throw new WrongUsageException(getUsage(sender));
                }
                NegativePathCache.setPartialCounts("1".equals(args[1]));
            } else if ("negtol".equals(args[0])) {
                if (args.length < 2) {
                    throw new WrongUsageException(getUsage(sender));
                }
                try {
                    NegativePathCache.setTolerance(Integer.parseInt(args[1]));
                } catch (NumberFormatException e) {
                    throw new WrongUsageException(getUsage(sender));
                }
            } else if ("iskanje".equals(args[0])) {
                if (args.length < 2 || !("0".equals(args[1]) || "1".equals(args[1]))) {
                    throw new WrongUsageException(getUsage(sender));
                }
                PathSearch.setTiming("1".equals(args[1]));
            } else {
                int requested;
                try {
                    requested = Integer.parseInt(args[0]);
                } catch (NumberFormatException e) {
                    throw new WrongUsageException(getUsage(sender));
                }
                if (!PathFollowCache.isValidMode(requested)) {
                    throw new WrongUsageException(getUsage(sender));
                }
                PathFollowCache.switchMode(requested, server.getTickCounter());
            }
        }
        int m = PathFollowCache.mode();
        String msg = "RWPATH nacin=" + m + " (" + PathFollowCache.describe(m) + ") klicev=" + PathFollowCache.calls()
                + " ocen=" + PathFollowCache.lookups() + " izracunov=" + PathFollowCache.misses()
                + " primerjav=" + PathFollowCache.compared() + " neujemanj=" + PathFollowCache.mismatches()
                + " cas=" + (PathFollowCache.timing() ? 1 : 0) + " tickov=" + (server.getTickCounter() - resetTick)
                + " sledenj=" + PathFollowCache.followCalls() + " sledenjNs=" + PathFollowCache.followNanos()
                + " kandidatov=" + PathFollowCache.directCalls() + " kandidatNs=" + PathFollowCache.directNanos()
                + " prostih=" + PathFollowCache.directTrue() + " histKand=" + PathFollowCache.candidateHistogram()
                + " poNacinu=" + PathFollowCache.perMode(server.getTickCounter())
                + " isk=" + (PathSearch.timing() ? 1 : 0) + " iskKlicev=" + PathSearch.calls()
                + " iskNs=" + PathSearch.nanos() + " iskMaxNs=" + PathSearch.maxNanos()
                + " iskPomnilnik=" + PathSearch.cached() + " iskBrezPoti=" + PathSearch.none()
                + " iskCelih=" + PathSearch.full() + " iskDelnih=" + PathSearch.partial()
                + " iskDelnaRazdalja=" + String.format(java.util.Locale.ROOT, "%.2f", PathSearch.averagePartialDistance())
                + " neg=" + NegativePathCache.mode() + " negTtl=" + NegativePathCache.ttl()
                + " negTol=" + NegativePathCache.tolerance() + " negDelne=" + (NegativePathCache.partialCounts() ? 1 : 0) + " negPreskokov=" + NegativePathCache.skipped()
                + " negZapisov=" + NegativePathCache.stored() + " negPrimerjav=" + NegativePathCache.compared()
                + " negNeujemanj=" + NegativePathCache.mismatches()
                + " memo=" + PathSearchMemo.mode() + " memoIskanj=" + PathSearchMemo.searches()
                + " memoOcen=" + PathSearchMemo.lookups() + " memoIzracunov=" + PathSearchMemo.misses()
                + " memoNeujemanj=" + PathSearchMemo.mismatches()
                + " nadaljuj=" + PathResume.mode() + " " + PathResume.counters()
                + " vidno=" + FlightFollow.mode() + " " + FlightFollow.counters() + " vidKomolcev=" + FlightFollow.elbows()
                + " mehko=" + PathFollowSoft.mode() + " " + PathFollowSoft.counters()
                + " diagonala=" + PathDiagonal.mode() + " " + PathDiagonal.counters()
                + " " + WalkWindow.counters();
        sender.sendMessage(new TextComponentString(msg));
        LogWriter.info(msg);
    }
}
