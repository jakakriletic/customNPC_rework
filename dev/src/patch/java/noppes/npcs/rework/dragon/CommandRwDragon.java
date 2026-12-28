package noppes.npcs.rework.dragon;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.WorldServer;

/** /rwdragon: brings the dragon, tells him what to do, looks into his head. Operators. */
public final class CommandRwDragon extends CommandBase {
    private static final String[] WORDS = {"new", "info", "guard", "follow", "attack", "land", "sleep", "breathe", "away", "free", "lead", "say", "gone", "act", "clone", "hp", "army", "faction"};
    @Override public String getName() { return "rwdragon"; }
    @Override public List<String> getAliases() { return Collections.singletonList("zmaj"); }
    @Override public int getRequiredPermissionLevel() { return 2; }
    @Override public String getUsage(ICommandSender s) { return "/zmaj <new [x y z] | info | guard|attack|land|breathe [x y z] | follow | sleep | away | free | gone | lead on|off | say <text> | act <1-7> | clone <tab> <name> | hp <n> | army <name> | faction <id>>"; }

    private static void tell(ICommandSender s, String t) { s.sendMessage(new TextComponentString(t)); }
    /** The nearest one; the wyverns of riders only when there is no Mrazgaur. */
    private static EntityIceDragon near(ICommandSender s) throws CommandException {
        EntityIceDragon best = null; double least = 1e18;
        for (Entity e : s.getEntityWorld().loadedEntityList) { if (e instanceof EntityIceDragon && !e.isDead) { double d = e.getPositionVector().squareDistanceTo(s.getPositionVector()) + (((EntityIceDragon) e).lesser() ? 1e12 : 0); if (d < least) { least = d; best = (EntityIceDragon) e; } } }
        if (best == null) { throw new CommandException("There is no dragon near."); }
        return best;
    }

    @Override public void execute(MinecraftServer server, ICommandSender s, String[] a) throws CommandException {
        if (a.length == 0) { throw new WrongUsageException(getUsage(s)); }
        Vec3d at = a.length >= 4 && !a[0].equals("say") && !a[0].equals("clone") ? new Vec3d(parseDouble(s.getPosition().getX(), a[1], true), parseDouble(s.getPosition().getY(), a[2], false), parseDouble(s.getPosition().getZ(), a[3], true)) : null;
        EntityPlayer p = s instanceof EntityPlayer ? (EntityPlayer) s : null;
        if (a[0].equals("new")) {
            WorldServer w = (WorldServer) s.getEntityWorld();
            Vec3d q = at != null ? at : s.getPositionVector().add(new Vec3d(s.getCommandSenderEntity() == null ? 0 : s.getCommandSenderEntity().getLookVec().x * 14, 0, s.getCommandSenderEntity() == null ? 0 : s.getCommandSenderEntity().getLookVec().z * 14));
            for (int i = -5; i <= 5; i++) { for (int j = -5; j <= 5; j++) { w.getChunkFromChunkCoords(((int) q.x >> 4) + i, ((int) q.z >> 4) + j); } }
            double g = Wings.ground(w, q.x, q.z);
            EntityIceDragon d = new EntityIceDragon(w);
            d.setLocationAndAngles(q.x, Double.isNaN(g) ? q.y : g, q.z, p == null ? 0 : p.rotationYaw + 180, 0);
            d.ais.setStartPos(new BlockPos(d));
            tell(s, (w.spawnEntity(d) ? "Mrazgaur at " : "no room for Mrazgaur at ") + (int) d.posX + " " + (int) d.posY + " " + (int) d.posZ);
            return;
        }
        if (a[0].equals("gone")) { int n = 0; for (Entity e : new ArrayList<Entity>(s.getEntityWorld().loadedEntityList)) { if (e instanceof EntityIceDragon) { e.setDead(); n++; } } tell(s, n + " gone"); return; }
        EntityIceDragon d = near(s);
        DragonMind m = d.mind;
        switch (a[0]) {
            case "info": tell(s, d.getName() + " " + (int) d.posX + " " + (int) d.posY + " " + (int) d.posZ + " " + m.text()); return;
            case "lead": m.leads = a.length < 2 || !a[1].equals("off"); tell(s, "leads: " + m.leads); return;
            case "say": if (p instanceof EntityPlayerMP) { DragonTalk.answer(d, (EntityPlayerMP) p, buildString(a, 1)); } else { DragonTalk.say(d, buildString(a, 1)); } return;
            case "act": d.act = 0; d.act(parseInt(a[1], 1, 7)); return;
            case "clone": { // as he is now, whole and free, for the clone menu
                net.minecraft.nbt.NBTTagCompound c = new net.minecraft.nbt.NBTTagCompound();
                if (d.lesser() || !d.writeToNBTAtomically(c)) { tell(s, "no"); return; }
                c.removeTag("RwDragon"); c.removeTag("RwArmy"); c.setFloat("Health", d.getMaxHealth());
                tell(s, "clone " + noppes.npcs.controllers.ServerCloneController.Instance.addClone(c, buildString(a, 2), parseInt(a[1], 1, 99))); return;
            }
            case "hp": d.setHealth((float) parseDouble(a[1], 1, d.getMaxHealth())); return;
            case "army": tell(s, noppes.npcs.rework.army.ArmyCommandService.assign(server, new ArrayList<noppes.npcs.entity.EntityNPCInterface>(Collections.singletonList(d)), a[1]).getMessage()); return;
            case "faction": d.setFaction(parseInt(a[1])); tell(s, "faction " + d.getFaction().name); return;
            case "free": tell(s, m.order(DragonMind.Order.NONE, null, p, "")); return;
            default:
                for (DragonMind.Order o : DragonMind.Order.values()) { if (o.name().equalsIgnoreCase(a[0])) { tell(s, m.order(o, at, p, "")); return; } }
                throw new WrongUsageException(getUsage(s));
        }
    }
    @Override public List<String> getTabCompletions(MinecraftServer server, ICommandSender s, String[] a, BlockPos p) { return a.length == 1 ? getListOfStringsMatchingLastWord(a, Arrays.asList(WORDS)) : Collections.<String>emptyList(); }
}
