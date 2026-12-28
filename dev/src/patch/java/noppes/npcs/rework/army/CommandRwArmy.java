package noppes.npcs.rework.army;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import javax.annotation.Nullable;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;
import noppes.npcs.LogWriter;
import noppes.npcs.entity.EntityNPCInterface;

/**
 * M11.1: {@code /rwarmy}, registered only with RwArmies>=1. M11.1b: open to every player, each action is checked
 * by {@link ArmyCommandService} against the sender's rights at that moment.
 *
 * <pre>
 * /rwarmy create &lt;army&gt; [&lt;online player&gt;|uuid:&lt;uuid&gt;|faction:&lt;id&gt;]   (operator; default owner: the sender)
 * /rwarmy assign &lt;army&gt; &lt;npc name|selector&gt; [range]                 (command right)
 * /rwarmy unassign &lt;npc name|selector&gt; [range]                        (command right)
 * /rwarmy list                                                        (visible armies)
 * /rwarmy info &lt;army&gt;                                                  (view right)
 * /rwarmy remove &lt;army&gt;                                                (owner or operator)
 * /rwarmy grant &lt;player&gt; view|command &lt;army|all&gt;                       (owner or operator)
 * /rwarmy revoke &lt;player&gt; view|command|all [&lt;army|all&gt;]                (owner or operator)
 * /rwarmy grants [player]
 * /rwarmy players [prefix]                                            (owner or operator)
 * /rwarmy clusters [army]                                             (view right; M11.2)
 * /rwarmy move &lt;army&gt; &lt;x&gt; &lt;y&gt; &lt;z&gt; [legion|column|ring|swarm|freeforall[:shape]] [speed] [passive|engage]
 * /rwarmy moveflag &lt;army&gt; &lt;flagX&gt; &lt;flagZ&gt; &lt;x&gt; &lt;y&gt; &lt;z&gt; [shape] [speed] [passive|engage] (M11.11d)
 * /rwarmy route &lt;army&gt; &lt;x&gt; &lt;y&gt; &lt;z&gt; &lt;yaw|auto&gt; &lt;front|0&gt; [append] [shape] [speed] [passive|engage]
 *                                                                     (facing and width at the goal, waypoints)
 * /rwarmy stance &lt;army&gt; passive|engage                            (command right; M11.4)
 * /rwarmy stop &lt;army&gt;                                                (command right)
 * /rwarmy status &lt;army&gt;                                              (view right)
 * /rwarmy class &lt;army&gt; [&lt;class&gt; [count|all] [pike item]]              (command right; M31: count takes men who are still automatic)
 * </pre>
 *
 * An NPC name selects loaded NPCs with exactly that name within the range (default 100, at most 220 blocks)
 * around the sender, as {@code /rwsquad}; an argument starting with {@code @} or a UUID is an entity selector.
 * Every reply also goes to the log with the marker RWARMY.
 */
public class CommandRwArmy extends CommandBase {
    public static final double DEFAULT_RANGE = 100;
    public static final double MAX_RANGE = 220;
    private static final List<String> SUBCOMMANDS =
            Arrays.asList("create", "assign", "unassign", "list", "info", "remove", "grant", "revoke", "grants",
                    "players", "clusters", "move", "moveflag", "route", "stop", "status", "stance", "class");

    @Override
    public String getName() {
        return "rwarmy";
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "/rwarmy create <army> [player|uuid:<uuid>|faction:<id>] | assign <army> <npc name|selector> [range]"
                + " | unassign <npc name|selector> [range] | list | info <army> | remove <army>"
                + " | grant <player> view|command <army|all> | revoke <player> view|command|all [army|all]"
                + " | grants [player] | players [prefix] | clusters [army]"
                + " | move <army> <x> <y> <z> [legion|column|ring|swarm|freeforall[:shape]] [speed] [passive|engage]"
                + " | moveflag <army> <flagX> <flagZ> <x> <y> <z> [shape] [speed] [passive|engage]"
                + " | route <army> <x> <y> <z> <yaw|auto> <front|0> [append] [shape] [speed] [passive|engage]"
                + " | stance <army> passive|engage | stop <army> | status <army>"
                + " | class <army> [auto|swordsman|shieldbearer|heavy|spearman|pikeman|archer|banner|ladder [count|all] [pike item]]";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 0;
    }

    /** A vanilla player who is not an operator fails canUseCommand at every level, so level 0 alone is not enough. */
    @Override
    public boolean checkPermission(MinecraftServer server, ICommandSender sender) {
        return true;
    }

    /** The sender's rights at this moment: a deop or a revoked grant applies to the next command. */
    static ArmyActor actor(ICommandSender sender) {
        boolean operator = sender.canUseCommand(ArmyCommandService.OPERATOR_LEVEL, ArmyCommandService.COMMAND_NAME);
        Entity e = sender.getCommandSenderEntity();
        if (e instanceof EntityPlayerMP) {
            return ArmyActor.player(e.getUniqueID(), operator);
        }
        return operator ? ArmyActor.SYSTEM : ArmyActor.NOBODY;
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        ArmyActor actor = actor(sender);
        String action = args.length == 0 ? "list" : args[0].toLowerCase(Locale.ROOT);
        if (action.equals("stance") && args.length == 3) {
            reply(sender, ArmyCommandService.engagement(server, actor, args[1], args[2]).message); return;
        }
        if (action.equals("class") && args.length >= 2 && args.length <= 5) {
            noppes.npcs.rework.battle.Duty duty = args.length == 2 ? null : noppes.npcs.rework.battle.Duty.find(args[2]);
            if (args.length > 2 && duty == null) { throw new WrongUsageException(getUsage(sender)); }
            reply(sender, ArmyCommandService.duties(server, actor, args[1], duty, args.length < 4 || args[3].equalsIgnoreCase("all") ? 0 : parseInt(args[3], 1), args.length == 5 ? args[4] : null).message);
            return;
        }
        if (action.equals("move") && args.length >= 5 && args.length <= 8) {
            BlockPos origin = sender.getPosition();
            reply(sender, ArmyCommandService.submitMove(server, actor, args[1], sender.getEntityWorld().provider.getDimension(),
                    parseCoordinate(origin.getX(), args[2], false).getResult(),
                    parseCoordinate(origin.getY(), args[3], false).getResult(),
                    parseCoordinate(origin.getZ(), args[4], false).getResult(),
                    args.length >= 6 ? args[5] : "legion", args.length >= 7 ? parseDouble(args[6], 0.5, 6) : 3,
                    args.length == 8 ? args[7] : null).message);
            return;
        }
        if (action.equals("moveflag") && args.length >= 7 && args.length <= 10) {
            // M11.11d: only the map flag (cluster) nearest flagX/flagZ moves; it is split off when it is not the whole army.
            BlockPos origin = sender.getPosition();
            reply(sender, ArmyCommandService.submitFlagMove(server, actor, args[1], sender.getEntityWorld().provider.getDimension(),
                    parseCoordinate(origin.getX(), args[2], false).getResult(),
                    parseCoordinate(origin.getZ(), args[3], false).getResult(),
                    parseCoordinate(origin.getX(), args[4], false).getResult(),
                    parseCoordinate(origin.getY(), args[5], false).getResult(),
                    parseCoordinate(origin.getZ(), args[6], false).getResult(),
                    args.length >= 8 ? args[7] : "freeforall", args.length >= 9 ? parseDouble(args[8], 0.5, 6) : 3,
                    args.length == 10 ? args[9] : null).message);
            return;
        }
        if (action.equals("route") && args.length >= 7 && args.length <= 11) {
            BlockPos origin = sender.getPosition();
            int k = args.length > 7 && args[7].equalsIgnoreCase("append") ? 8 : 7;
            reply(sender, ArmyCommandService.submitMove(server, actor, args[1], sender.getEntityWorld().provider.getDimension(),
                    parseCoordinate(origin.getX(), args[2], false).getResult(),
                    parseCoordinate(origin.getY(), args[3], false).getResult(),
                    parseCoordinate(origin.getZ(), args[4], false).getResult(),
                    args.length > k ? args[k] : "legion", args.length > k + 1 ? parseDouble(args[k + 1], 0.5, 6) : 3,
                    args.length > k + 2 ? args[k + 2] : null,
                    args[5].equalsIgnoreCase("auto") ? Double.NaN : parseDouble(args[5]), parseDouble(args[6], 0, 200), k == 8).message);
            return;
        }
        if (action.equals("stop") && args.length == 2) {
            reply(sender, ArmyCommandService.cancel(server, actor, args[1]).message); return;
        }
        if (action.equals("status") && args.length == 2) {
            reply(sender, ArmyCommandService.orderStatus(server, actor, args[1]).message); return;
        }
        if (action.equals("list")) {
            for (String line : ArmyCommandService.describe(server, actor)) {
                reply(sender, line);
            }
            return;
        }
        if (action.equals("grant") && args.length == 4) {
            reply(sender, ArmyCommandService.grant(server, actor, args[1], args[2].toLowerCase(Locale.ROOT),
                    args[3]).message);
            return;
        }
        if (action.equals("revoke") && (args.length == 3 || args.length == 4)) {
            reply(sender, ArmyCommandService.revoke(server, actor, args[1], args[2].toLowerCase(Locale.ROOT),
                    args.length == 4 ? args[3] : ArmyCommandService.ALL).message);
            return;
        }
        if (action.equals("grants") && args.length <= 2) {
            for (String line : ArmyCommandService.describeGrants(server, actor, args.length == 2 ? args[1] : null)) {
                reply(sender, line);
            }
            return;
        }
        if (action.equals("players") && args.length <= 2) {
            List<String> names = ArmyCommandService.candidates(server, actor, args.length == 2 ? args[1] : "");
            reply(sender, "RWARMY players " + String.join(" ", names));
            return;
        }
        if (action.equals("clusters") && args.length <= 2) {
            for (String line : ArmyCommandService.describeClusters(server, actor, args.length == 2 ? args[1] : null)) {
                reply(sender, line);
            }
            return;
        }
        if (action.equals("create") && (args.length == 2 || args.length == 3)) {
            String owner = args.length == 3 ? ownerSpec(server, args[2]) : senderSpec(sender);
            if (owner == null && actor.operator()) {
                reply(sender, "RWARMY create needs an owner: an online player, uuid:<uuid> or faction:<id>");
                return;
            }
            reply(sender, ArmyCommandService.create(server, actor, args[1], owner).message);
            return;
        }
        if (action.equals("assign") && (args.length == 3 || args.length == 4)) {
            double range = args.length == 4 ? parseDouble(args[3], 1, MAX_RANGE) : DEFAULT_RANGE;
            List<EntityNPCInterface> npcs = select(server, sender, args[2], range);
            if (npcs.isEmpty()) {
                reply(sender, "RWARMY no NPC matches " + args[2]);
                return;
            }
            reply(sender, ArmyCommandService.assign(server, actor, npcs, args[1]).message);
            return;
        }
        if (action.equals("unassign") && (args.length == 2 || args.length == 3)) {
            double range = args.length == 3 ? parseDouble(args[2], 1, MAX_RANGE) : DEFAULT_RANGE;
            List<EntityNPCInterface> npcs = select(server, sender, args[1], range);
            if (npcs.isEmpty()) {
                reply(sender, "RWARMY no NPC matches " + args[1]);
                return;
            }
            reply(sender, ArmyCommandService.assign(server, actor, npcs, "").message);
            return;
        }
        if (action.equals("info") && args.length == 2) {
            Army army = ArmyCommandService.get(server, actor, args[1]);
            if (army == null) {
                reply(sender, "RWARMY unknown army " + args[1]);
                return;
            }
            List<EntityNPCInterface> members = ArmyCommandService.members(server, army.name());
            reply(sender, "RWARMY info " + army + " created=" + army.created() + " loaded=" + members.size());
            for (int i = 0; i < members.size() && i < 8; i++) {
                EntityNPCInterface npc = members.get(i);
                reply(sender, String.format(Locale.ROOT, "RWARMY member %s dim=%d at %.1f %.1f %.1f", npc.getName(),
                        npc.world.provider.getDimension(), npc.posX, npc.posY, npc.posZ));
            }
            return;
        }
        if (action.equals("remove") && args.length == 2) {
            reply(sender, ArmyCommandService.remove(server, actor, args[1]).message);
            return;
        }
        throw new WrongUsageException(getUsage(sender));
    }

    /** {@code uuid:}/{@code faction:} as given, otherwise the UUID of an online player with that name. */
    private static String ownerSpec(MinecraftServer server, String arg) {
        if (arg.indexOf(':') > 0) {
            return arg;
        }
        EntityPlayerMP player = server.getPlayerList().getPlayerByUsername(arg);
        return player == null ? null : "uuid:" + player.getUniqueID();
    }

    private static String senderSpec(ICommandSender sender) {
        Entity e = sender.getCommandSenderEntity();
        return e instanceof EntityPlayerMP ? "uuid:" + e.getUniqueID() : null;
    }

    private static List<EntityNPCInterface> select(MinecraftServer server, ICommandSender sender, String target,
            double range) throws CommandException {
        List<EntityNPCInterface> out = new ArrayList<EntityNPCInterface>();
        if (target.startsWith("@") || target.split("-").length == 5) {
            for (Entity e : getEntityList(server, sender, target)) {
                if (e instanceof EntityNPCInterface) {
                    out.add((EntityNPCInterface) e);
                }
            }
            return out;
        }
        World world = sender.getEntityWorld();
        Vec3d c = sender.getPositionVector();
        AxisAlignedBB box = new AxisAlignedBB(c.x - range, c.y - range, c.z - range, c.x + range, c.y + range,
                c.z + range);
        for (EntityNPCInterface npc : world.getEntitiesWithinAABB(EntityNPCInterface.class, box)) {
            if (target.equals(npc.getName())) {
                out.add(npc);
            }
        }
        return out;
    }

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender, String[] args,
            @Nullable BlockPos targetPos) {
        if (args.length == 1) {
            return getListOfStringsMatchingLastWord(args, SUBCOMMANDS);
        }
        String action = args[0].toLowerCase(Locale.ROOT);
        ArmyActor actor = actor(sender);
        if (args.length == 2 && (action.equals("assign") || action.equals("info") || action.equals("remove")
                || action.equals("clusters") || action.equals("move") || action.equals("route") || action.equals("stop")
                || action.equals("status") || action.equals("stance") || action.equals("class"))) {
            return getListOfStringsMatchingLastWord(args, visibleNames(server, actor));
        }
        if (args.length == 3 && action.equals("class")) {
            List<String> ids = new ArrayList<String>();
            for (noppes.npcs.rework.battle.Duty d : noppes.npcs.rework.battle.Duty.values()) { ids.add(d.id); }
            return getListOfStringsMatchingLastWord(args, ids);
        }
        if (args.length == 6 && action.equals("move")) {
            return getListOfStringsMatchingLastWord(args, "legion", "column", "ring", "swarm", "freeforall",
                    "freeforall:column", "freeforall:ring");
        }
        if ((args.length == 3 && action.equals("stance")) || (args.length == 8 && action.equals("move"))) {
            return getListOfStringsMatchingLastWord(args, "passive", "engage");
        }
        if (args.length == 3 && action.equals("create")) {
            return getListOfStringsMatchingLastWord(args, server.getOnlinePlayerNames());
        }
        if (args.length == 2 && (action.equals("grant") || action.equals("revoke") || action.equals("grants"))) {
            return getListOfStringsMatchingLastWord(args, ArmyCommandService.candidates(server, actor, args[1]));
        }
        if (args.length == 3 && action.equals("grant")) {
            return getListOfStringsMatchingLastWord(args, "view", "command");
        }
        if (args.length == 3 && action.equals("revoke")) {
            return getListOfStringsMatchingLastWord(args, "view", "command", ArmyCommandService.ALL);
        }
        if (args.length == 4 && (action.equals("grant") || action.equals("revoke"))) {
            List<String> names = visibleNames(server, actor);
            names.add(ArmyCommandService.ALL);
            return getListOfStringsMatchingLastWord(args, names);
        }
        return new ArrayList<String>();
    }

    private static List<String> visibleNames(MinecraftServer server, ArmyActor actor) {
        List<String> names = new ArrayList<String>();
        for (Army a : ArmyCommandService.list(server, actor)) {
            names.add(a.name());
        }
        return names;
    }

    private static void reply(ICommandSender sender, String message) {
        sender.sendMessage(new TextComponentString(message));
        LogWriter.info(message);
    }
}
