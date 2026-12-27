package noppes.npcs.rework.slave;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import javax.annotation.Nullable;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;

/** /slave: slaves, their chests, previews and orders. For operators, the console and Claude; players have the whistle. */
public final class CommandSlave extends CommandBase {
    @Override public String getName() { return "slave"; }
    @Override public int getRequiredPermissionLevel() { return 2; }
    @Override public String getUsage(ICommandSender s) {
        return "/slave [as <player>] new <n> [x y z] | chest [n] [x y z] | whistle | town <harbour|village|fort|hamlet|words ...> [size 1-3] [seed n] [theme t] [at x z] | plans | build|pause|remove|picture <plan> | move <plan> <x> <y> <z> [turns] | order <auto|build|mine|wood|follow|stay|rest> [name] | human <on|off> [name] | mine <x> <z> | files | keep <plan> | file <name.plan|.schematic|.nbt|.json> [x y z] | free on|off | recruit | info | check <plan>";
    }
    private static void tell(ICommandSender s, String t) { s.sendMessage(new TextComponentString(t)); }

    @Override public void execute(MinecraftServer server, ICommandSender s, String[] a) throws CommandException {
        if (a.length == 0) { throw new WrongUsageException(getUsage(s)); }
        EntityPlayerMP p = s.getCommandSenderEntity() instanceof EntityPlayerMP ? (EntityPlayerMP) s.getCommandSenderEntity() : null;
        if (a[0].equals("as") && a.length > 2) { p = getPlayer(server, s, a[1]); a = Arrays.copyOfRange(a, 2, a.length); }
        Crew c = Crews.of(p == null ? Crews.NOBODY : p.getUniqueID());
        if (p != null) { c.name = p.getName(); }
        World w = p == null ? c.world() == null ? s.getEntityWorld() : c.world() : p.world;
        BlockPos here = p == null ? c.home() == null ? w.getSpawnPoint() : c.home() : p.getPosition();
        String verb = a[0].toLowerCase(Locale.ROOT);
        switch (verb) {
            case "new": {
                BlockPos at = place(s, w, a, 2, here);
                tell(s, "+" + Slaves.spawn(c, w, at, a.length > 1 ? parseInt(a[1], 1, 100) : 1));
                return;
            }
            case "chest": {
                int n = a.length > 1 ? parseInt(a[1], 1, 16) : 1;
                if (p != null && a.length < 5) { p.inventory.addItemStackToInventory(new ItemStack(Slaves.chest, n)); return; }
                BlockPos at = place(s, w, a, 2, here);
                for (int i = 0; i < n; i++) {
                    BlockPos q = at.add(i * 2, 0, 0);
                    q = new BlockPos(q.getX(), Floor.ground(w, q.getX(), q.getZ()), q.getZ());
                    w.setBlockState(q, Slaves.chest.getDefaultState());
                    ((TileSlaveChest) w.getTileEntity(q)).own(c.owner);
                }
                tell(s, n + " chests at " + at);
                return;
            }
            case "whistle": if (p != null) { p.inventory.addItemStackToInventory(new ItemStack(WhistleItem.item)); } return;
            case "town": town(s, c, w, here, a); return;
            case "plans": for (Plan q : c.plans) { tell(s, q.id + " " + q.name + " " + q.state + " " + q.doneLots() + "/" + q.lots.size() + " lots " + q.what.length + " cells bill " + Arrays.toString(q.bill()) + " at " + (q.x0 + q.x1) / 2 + " " + q.y0 + " " + (q.z0 + q.z1) / 2); } return;
            case "build": Orders.state(c, plan(c, a), Plan.State.BUILD); tell(s, Orders.hint(c, plan(c, a))); return;
            case "pause": Orders.state(c, plan(c, a), Plan.State.PAUSED); return;
            case "remove": Crews.remove(c, plan(c, a)); return;
            case "move": {
                if (a.length < 5) { throw new WrongUsageException(getUsage(s)); }
                Plan q = plan(c, a);
                q.move(parseInt(a[2]), parseInt(a[3]), parseInt(a[4]), a.length > 5 ? parseInt(a[5]) : 0);
                Terrain.settle(w, q);
                Net.changed(c);
                return;
            }
            case "picture": {
                Plan q = plan(c, a);
                File f = new File(server.getDataDirectory(), "slave-plan-" + q.id + (a.length > 2 ? "-" + a[2] : "") + ".png");
                Picture.write(w, q, a.length > 2 && a[2].equals("world"), a.length > 3 ? parseInt(a[3]) : 0, f);
                tell(s, f.getAbsolutePath());
                return;
            }
            case "order": {
                if (a.length < 2) { throw new WrongUsageException(getUsage(s)); }
                try { tell(s, "" + Orders.order(c, a.length > 2 ? a[2] : "", RoleSlave.Order.valueOf(a[1].toUpperCase(Locale.ROOT)))); } catch (IllegalArgumentException bad) { throw new WrongUsageException(getUsage(s)); }
                return;
            }
            case "mine": if (a.length < 3) { throw new WrongUsageException(getUsage(s)); } c.mine.wish = new BlockPos(parseInt(a[1]), 0, parseInt(a[2])); return;
            case "free": c.free = a.length > 1 && a[1].equals("on"); c.dirty = true; tell(s, "free " + c.free); return;
            case "human": tell(s, Orders.human(c, a.length > 2 ? a[2] : "", a.length < 2 || !a[1].equals("off")) + " human " + (a.length < 2 || !a[1].equals("off"))); return;
            case "recruit": tell(s, "+" + Orders.recruit(c, w, here)); return;
            case "info": info(s, c); return;
            case "files": tell(s, Files.dir() + " " + Files.list()); return;
            case "keep": try { tell(s, Files.keep(plan(c, a))); } catch (java.io.IOException bad) { throw new CommandException(bad.toString()); } return;
            case "file": {
                int from = a.length > 4 && a[a.length - 1].matches("-?\\d+|~.*") && a[a.length - 2].matches("-?\\d+|~.*") ? a.length - 3 : a.length;
                String name = String.join(" ", Arrays.copyOfRange(a, 1, from));
                List<String> out = new ArrayList<String>();
                try { Plan q = Files.load(w, name, place(s, w, a, from, here), out); if (q != null) { Orders.take(c, w, q); tell(s, q.id + " " + Orders.tell(q)); } } catch (java.io.IOException bad) { throw new CommandException(bad.getMessage()); }
                for (String o : out) { tell(s, o); }
                return;
            }
            case "check": check(s, w, c, plan(c, a)); return;
            default: throw new WrongUsageException(getUsage(s));
        }
    }

    private static Plan plan(Crew c, String[] a) throws CommandException {
        if (a.length < 2 && !c.plans.isEmpty()) { return c.plans.get(c.plans.size() - 1); }
        Plan p = a.length < 2 ? null : Orders.plan(c, parseInt(a[1]));
        if (p == null) { throw new CommandException("no such plan; /slave plans"); }
        return p;
    }
    private static BlockPos place(ICommandSender s, World w, String[] a, int i, BlockPos here) throws CommandException {
        if (a.length <= i + 2) { return here; }
        BlockPos q = parseBlockPos(s, a, i, false);
        w.getChunkFromBlockCoords(q);
        return q;
    }

    private static void town(ICommandSender s, Crew c, World w, BlockPos here, String[] a) throws CommandException {
        StringBuilder words = new StringBuilder();
        Integer size = null;
        Long seed = null;
        String theme = null;
        for (int i = 1; i < a.length; i++) {
            if (a[i].equals("size") && i + 1 < a.length) { size = parseInt(a[++i], 1, 3); }
            else if (a[i].equals("seed") && i + 1 < a.length) { seed = parseLong(a[++i]); }
            else if (a[i].equals("theme") && i + 1 < a.length) { theme = a[++i].toUpperCase(Locale.ROOT); }
            else if (a[i].equals("at") && i + 2 < a.length) { here = new BlockPos(parseInt(a[++i]), 64, parseInt(a[++i])); }
            else { words.append(a[i]).append(' '); }
        }
        Town.Wish q = Words.parse(words.toString());
        if (size != null) { q.size = size; }
        if (seed != null) { q.seed = seed; }
        if (theme != null) { try { q.theme = Style.Theme.valueOf(theme); } catch (IllegalArgumentException bad) { throw new CommandException("themes: " + Arrays.toString(Style.Theme.values())); } }
        List<String> out = new ArrayList<String>();
        Plan p = Orders.town(c, w, here, q, out);
        for (String o : out) { tell(s, o); }
        if (p != null) { tell(s, p.id + " " + Orders.tell(p)); }
    }

    private static void info(ICommandSender s, Crew c) {
        int[] st = c.store.stock(), m = c.missing();
        tell(s, "crew " + c.name + " workers " + c.workers.size() + "/" + c.members.size() + " chests " + c.chests.size() + " free slots " + c.store.freeSlots() + (c.free ? " FREE" : "") + " placed " + c.placed + " logs " + c.logs + " rescued " + c.rescued + " forbidden " + c.forbidden + " " + c.trouble);
        tell(s, "stock wood " + st[0] / 8 + " stone " + st[1] / 4 + " ore " + st[2] / 4 + " earth " + st[3] / 4 + "; missing " + m[0] / 8 + " " + m[1] / 4 + " " + m[2] / 4 + " " + m[3] / 4 + "; trees " + c.woods.count() + (c.woods.none ? " none" : ""));
        tell(s, "mine " + c.mine.text());
        for (Site x : c.sites) { tell(s, "site " + x.text()); }
        for (Worker x : c.workers) { tell(s, x.text()); }
    }

    /** Compares the world with a plan, cell by cell. */
    static void check(ICommandSender s, World w, Crew c, Plan p) {
        int bad = 0, all = 0, poles = 0, ways = 0;
        for (int i = 0; i < p.what.length; i++) {
            BlockPos q = p.pos(i);
            w.getChunkFromBlockCoords(q);
            all++;
            boolean rock = false;
            for (Plan.Lot l : p.lots) { rock |= i >= l.from && i < l.to && l.kind.equals("shaft"); }
            if (!Site.same(w.getBlockState(q), p.state(i)) && !(rock && w.getBlockState(q).isFullCube() && p.state(i).getBlock() == net.minecraft.init.Blocks.COBBLESTONE)) { if (bad++ < 25) { tell(s, "  " + q.getX() + " " + q.getY() + " " + q.getZ() + " wants " + p.state(i) + " has " + w.getBlockState(q) + (p.state(i).getBlock() instanceof net.minecraft.block.BlockTorch ? " on " + w.getBlockState(q.offset(p.state(i).getValue(net.minecraft.block.BlockTorch.FACING).getOpposite())) : "")); } }
        }
        for (int x = p.x0 - 3; x <= p.x1 + 3; x++) { for (int z = p.z0 - 3; z <= p.z1 + 3; z++) { for (int y = Math.max(1, p.y0 - 3); y <= Math.min(255, p.y1 + 6); y++) { if (w.getBlockState(new BlockPos(x, y, z)).getBlock() instanceof BlockScaffold) { if (c.trails.containsKey(new BlockPos(x, y, z).toLong())) { ways++; } else { poles++; } } } } }
        tell(s, "check " + p.id + " " + p.name + ": " + bad + " of " + all + " cells wrong, " + poles + " scaffolds left" + (ways > 0 ? " (and " + ways + " in use, gone in 20 s)" : "") + ", " + p.doneLots() + "/" + p.lots.size() + " lots");
    }

    @Override public List<String> getTabCompletions(MinecraftServer server, ICommandSender s, String[] a, @Nullable BlockPos at) {
        if (a.length == 1) { return getListOfStringsMatchingLastWord(a, "new", "chest", "whistle", "town", "plans", "build", "pause", "remove", "move", "picture", "order", "human", "mine", "free", "recruit", "info", "check", "as"); }
        if (a[0].equals("town")) { return getListOfStringsMatchingLastWord(a, "harbour", "village", "fort", "hamlet", "size", "seed", "theme", "at"); }
        if (a[0].equals("order")) { return getListOfStringsMatchingLastWord(a, "auto", "build", "mine", "wood", "follow", "stay", "rest"); }
        return Collections.emptyList();
    }
}
