package noppes.npcs.rework.smart;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import noppes.npcs.CustomNpcs;
import noppes.npcs.entity.EntityNPCInterface;

/** /smart: makes teams of smart NPCs, gives them tasks and shows what they are up to. Operators. */
public final class CommandSmart extends CommandBase {
    @Override public String getName() { return "smart"; }
    @Override public int getRequiredPermissionLevel() { return 2; }
    @Override public String getUsage(ICommandSender s) {
        return "/smart new <team> [count] | /smart <team> beat|kill <name>|raid <name or x y z> [men]|settle|gather <item> [n]|fight <name>|follow <player>|guard|go <x> <y> <z>|recruit <n>|free|stop | /smart <team> company <n>|follow|hold|attack <name>|dismiss | /smart <team> general [name|army <army>|now|retreat|ships on/off/auto|home|off] | /smart <team> cavalry [on|off] | /smart <team> digging on|off | /smart list | /smart info <team> | /smart make <team> (the NPC in sight) | /smart give <team> <item> [n] | /smart tp <team> | /smart say <words to the one in front of you> | /smart remove <team>";
    }

    private static void tell(ICommandSender s, String t) { s.sendMessage(new TextComponentString(t)); }

    @Override public void execute(MinecraftServer server, ICommandSender s, String[] a) throws CommandException {
        if (CustomNpcs.RwSmart < 1) { throw new CommandException("RwSmart is 0 in the config"); }
        if (a.length == 0) { throw new WrongUsageException(getUsage(s)); }
        String verb = a[0].toLowerCase(java.util.Locale.ROOT);
        Entity me = s.getCommandSenderEntity();
        if (verb.equals("list")) {
            for (Team t : Teams.all()) { tell(s, TextFormatting.GOLD + t.name + TextFormatting.GRAY + " " + t.live.size() + "/" + t.members.size() + "  " + t.task + (t.done ? " (done)" : "")); }
            tell(s, TextFormatting.DARK_GRAY + "NPC Baritone: " + (Legs.available() ? "yes" : "MISSING") + ", Claude: " + Claude.state());
            return;
        }
        if (verb.equals("new")) {
            if (a.length < 2) { throw new WrongUsageException(getUsage(s)); }
            if (!Legs.available()) { tell(s, TextFormatting.RED + "Smart NPCs need the mod NPC Baritone to walk and dig."); }
            Team t = Teams.make(a[1]);
            int n = a.length > 2 ? parseInt(a[2], 1, Teams.max()) : 1;
            World w = s.getEntityWorld();
            BlockPos c = s.getPosition();
            if (a.length > 5) { c = parseBlockPos(s, a, 3, false); w.getChunkFromBlockCoords(c); }
            if (me == null && a.length <= 5) { c = Places.surface(w, w.getSpawnPoint().getX(), w.getSpawnPoint().getZ()); }
            if (me instanceof EntityPlayer) { t.giver = me.getUniqueID(); }
            for (int i = 0; i < n; i++) {
                double k = i * 2.4, r = 2 + i * 0.35;
                net.minecraft.util.math.Vec3d deck = Ships.deck(w, new net.minecraft.util.math.Vec3d(c.getX() + 0.5 + Math.cos(k) * r, c.getY(), c.getZ() + 0.5 + Math.sin(k) * r), 4);
                if (deck != null) { Teams.spawn(w, deck.x, deck.y + 0.05, deck.z, t, null, null); continue; }
                BlockPos p = Places.stand(w, new BlockPos(c.getX() + 0.5 + Math.cos(k) * r, c.getY(), c.getZ() + 0.5 + Math.sin(k) * r), 5);
                if (p == null) { p = Places.surface(w, c.getX(), c.getZ()); }
                Teams.spawn(w, p.getX() + 0.5, p.getY(), p.getZ() + 0.5, t, null, null);
            }
            tell(s, TextFormatting.GOLD + t.name + ": +" + n + ". " + TextFormatting.GRAY + "/smart " + t.name + " beat | kill <name> | raid <name> 20 | settle | gather diamond 3");
            return;
        }
        if (a.length < 2) { throw new WrongUsageException(getUsage(s)); }
        if (verb.equals("say")) {
            if (!(me instanceof net.minecraft.entity.player.EntityPlayerMP)) { throw new CommandException("only a player can talk"); }
            Talk.heard((net.minecraft.entity.player.EntityPlayerMP) me, buildString(a, 1));
            return;
        }
        if (verb.equals("make")) {
            EntityNPCInterface npc = inSight(me);
            if (npc == null) { throw new CommandException("look at an NPC"); }
            Team t = Teams.make(a[1]);
            npc.advanced.setRole(RoleSmart.ID);
            RoleSmart r = (RoleSmart) npc.roleInterface;
            r.setUp();
            r.team = t.name;
            r.persona = Persona.values()[npc.getRNG().nextInt(Persona.values().length)];
            npc.setHealth(npc.getMaxHealth());
            npc.updateAI = npc.updateClient = true;
            if (me instanceof EntityPlayer) { t.giver = me.getUniqueID(); }
            tell(s, npc.getName() + " -> " + t.name + " (" + r.persona + ")");
            return;
        }
        boolean named = verb.equals("info") || verb.equals("give") || verb.equals("tp") || verb.equals("remove");
        Team t = Teams.get(named ? a[1] : a[0]);
        if (t == null) { throw new CommandException("no team '" + (named ? a[1] : a[0]) + "'; /smart list"); }
        if (a.length >= 2 && a[1].equalsIgnoreCase("digging")) {
            if (a.length != 3 || !a[2].matches("on|off")) { throw new WrongUsageException("/smart <team> digging on|off"); }
            for (Mind m : t.live) { m.digging(a[2].equals("on")); }
            tell(s, t.name + " digging " + a[2] + " (" + t.live.size() + ")");
            return;
        }
        if (verb.equals("info")) {
            tell(s, TextFormatting.GOLD + t.name + TextFormatting.GRAY + "  " + t.task + (t.done ? " (done)" : "") + "  facts " + t.facts.keySet() + " " + t.notes.getString("Phase") + (t.notes.hasKey("Chance") ? " chance " + (int) t.notes.getDouble("Chance") : ""));
            if (t.general != null) { tell(s, TextFormatting.AQUA + t.war.info()); }
            for (Team.Member v : t.members.values()) { tell(s, TextFormatting.YELLOW + v.name + TextFormatting.GRAY + " dim " + v.dim + " (" + (int) v.x + " " + (int) v.y + " " + (int) v.z + ") hp " + (int) v.health + "  " + v.doing); }
            for (Mind m : t.live) { tell(s, TextFormatting.DARK_GRAY + m.npc.getName() + " [" + m.persona().name().toLowerCase(java.util.Locale.ROOT) + "] food " + m.hunger.food + " armour " + m.armour() + m.morale.report(m) + " deaths " + m.deaths + " kills " + m.kills + (m.company.text().isEmpty() ? "" : " company " + m.company.text()) + (m.trouble.isEmpty() ? "" : " | " + m.trouble) + " | " + m.pack.summary() + (m.body == null ? "" : " | " + m.body.state())); }
            return;
        }
        if (verb.equals("give")) {
            if (a.length < 3) { throw new WrongUsageException(getUsage(s)); }
            net.minecraft.item.Item i = getItemByText(s, a[2]);
            int n = a.length > 3 ? parseInt(a[3], 1, 640) : 1;
            if (t.live.isEmpty()) { throw new CommandException("nobody of " + t.name + " is awake yet"); }
            for (Mind m : t.live) { for (int k = n; k > 0; k -= i.getItemStackLimit()) { m.keep(new net.minecraft.item.ItemStack(i, Math.min(k, i.getItemStackLimit()))); } m.dress(); }
            tell(s, t.name + " +" + n + " " + i.getRegistryName());
            return;
        }
        if (verb.equals("tp")) {
            Mind m = t.leader();
            if (m == null || me == null) { throw new CommandException("nobody there"); }
            if (me.dimension != m.npc.dimension) { throw new CommandException("they are in dimension " + m.npc.dimension + " at " + (int) m.npc.posX + " " + (int) m.npc.posY + " " + (int) m.npc.posZ); }
            me.setPositionAndUpdate(m.npc.posX, m.npc.posY + 1, m.npc.posZ);
            return;
        }
        if (verb.equals("remove")) {
            for (Mind m : new ArrayList<Mind>(t.live)) { m.saddle.release(); m.npc.stats.spawnCycle = 3; m.npc.setDead(); }
            Teams.drop(t);
            tell(s, t.name + " is gone");
            return;
        }
        if (a[1].equalsIgnoreCase("cavalry")) {
            if (t.live.isEmpty()) { throw new CommandException("nobody of " + t.name + " is awake yet"); }
            boolean on = a.length < 3 || !a[2].equalsIgnoreCase("off") && !a[2].equalsIgnoreCase("false");
            for (Mind m : t.live) { ((RoleSmart) m.npc.roleInterface).cavalry = on; if (!on) { m.saddle.release(); } }
            tell(s, TextFormatting.GOLD + t.name + TextFormatting.GRAY + (on ? ": everybody gets a horse of his own" : ": on foot"));
            return;
        }
        if (a[1].equalsIgnoreCase("general")) {
            if (me instanceof EntityPlayer) { t.giver = me.getUniqueID(); }
            tell(s, TextFormatting.GOLD + t.name + TextFormatting.GRAY + ": " + t.war.order(a.length > 2 ? buildString(a, 2) : ""));
            return;
        }
        if (a[1].equalsIgnoreCase("company")) {
            if (t.live.isEmpty()) { throw new CommandException("nobody of " + t.name + " is awake yet"); }
            boolean ok = a.length > 2;
            for (Mind m : t.live) { ok = ok && Talk.company(m, buildString(a, 2), me); }
            if (!ok) { throw new WrongUsageException(getUsage(s)); }
            StringBuilder b = new StringBuilder();
            for (Mind m : t.live) { b.append("  ").append(m.npc.getName()).append(": ").append(m.company.text().isEmpty() ? "0" : m.company.text()); }
            tell(s, TextFormatting.GOLD + t.name + TextFormatting.GRAY + b);
            return;
        }
        Task k = Task.parse(buildString(a, 1));
        if (k == null) { throw new WrongUsageException(getUsage(s)); }
        if (k.kind == Task.Kind.GUARD && k.arg.isEmpty() && me != null) { BlockPos p = s.getPosition(); k = new Task(k.kind, p.getX() + " " + p.getY() + " " + p.getZ(), 0); }
        if (k.kind == Task.Kind.FOLLOW && k.arg.isEmpty()) { k = new Task(k.kind, s.getName(), 0); }
        if ((k.kind == Task.Kind.KILL || k.kind == Task.Kind.RAID || k.kind == Task.Kind.GATHER || k.kind == Task.Kind.FIGHT) && k.arg.isEmpty()) { throw new WrongUsageException(getUsage(s)); }
        t.order(k, me instanceof EntityPlayer ? me.getUniqueID() : (UUID) null);
        t.started = s.getEntityWorld().getTotalWorldTime();
        Claude.council(t);
        tell(s, TextFormatting.GOLD + t.name + TextFormatting.GRAY + ": " + k);
    }

    private static EntityNPCInterface inSight(Entity me) {
        if (me == null) { return null; }
        Vec3d eye = me.getPositionEyes(1), look = me.getLookVec();
        EntityNPCInterface best = null;
        double top = 0.95;
        for (EntityNPCInterface n : me.world.getEntitiesWithinAABB(EntityNPCInterface.class, me.getEntityBoundingBox().grow(12))) {
            double d = new Vec3d(n.posX, n.posY + n.height * 0.6, n.posZ).subtract(eye).normalize().dotProduct(look);
            if (d > top) { top = d; best = n; }
        }
        return best;
    }

    @Override public List<String> getTabCompletions(MinecraftServer server, ICommandSender s, String[] a, BlockPos p) {
        List<String> teams = new ArrayList<String>();
        for (Team t : Teams.all()) { teams.add(t.name); }
        if (a.length == 1) { teams.addAll(Arrays.asList("new", "list", "info", "make", "give", "tp", "remove")); return getListOfStringsMatchingLastWord(a, teams); }
        if (a.length == 2 && Arrays.asList("new", "info", "make", "give", "tp", "remove").contains(a[0])) { return getListOfStringsMatchingLastWord(a, teams); }
        if (a.length == 2) { return getListOfStringsMatchingLastWord(a, "beat", "kill", "raid", "settle", "gather", "fight", "follow", "guard", "go", "recruit", "company", "cavalry", "digging", "general", "free", "stop"); }
        if (a[1].equals("general") && Teams.get(a[0]) != null) {
            List<String> l = new ArrayList<String>();
            if (a.length == 3) { l.addAll(Arrays.asList("army", "now", "retreat", "ships", "home", "off")); for (Mind m : Teams.get(a[0]).live) { l.add(m.npc.getName()); } }
            if (a.length == 4 && a[2].equals("ships")) { return getListOfStringsMatchingLastWord(a, "on", "off", "auto"); }
            if (a.length == 4 && a[2].equals("army")) { l.add("off"); for (noppes.npcs.rework.army.Army x : noppes.npcs.rework.army.ArmyCommandService.list(server)) { l.add(x.name()); } }
            return getListOfStringsMatchingLastWord(a, l);
        }
        if (a.length == 3 && a[1].matches("cavalry|digging")) { return getListOfStringsMatchingLastWord(a, "on", "off"); }
        if (a.length == 3 && a[1].equals("company")) { return getListOfStringsMatchingLastWord(a, "4", "8", "12", "follow", "hold", "attack", "dismiss"); }
        if (a.length == 3 && (a[1].equals("kill") || a[1].equals("raid") || a[1].equals("fight") || a[1].equals("follow"))) { return getListOfStringsMatchingLastWord(a, server.getOnlinePlayerNames()); }
        return Collections.emptyList();
    }
}
