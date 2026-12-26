package noppes.npcs.rework.slave;

import java.util.UUID;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import noppes.npcs.CustomNpcs;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.roles.RoleInterface;

/** Role 9: a slave of a player. He builds what is previewed, digs the mine, fells trees; the {@link Crew} says who does what. */
public final class RoleSlave extends RoleInterface {
    public static final int ID = 9;

    public enum Order { AUTO, BUILD, MINE, WOOD, FOLLOW, STAY, REST }

    public UUID owner;
    public Order order = Order.AUTO;
    /** For the editor. */
    public String ownerName = "", status = "";
    Worker worker;
    private long failedAt = -1000;

    public RoleSlave(EntityNPCInterface npc) { super(npc); }

    public static boolean on(EntityNPCInterface n) { return CustomNpcs.RwSlaves == 1 && n.advanced != null && n.advanced.role == ID && n.roleInterface instanceof RoleSlave; }

    /** Slaves let each other by, and others too while they are at work. */
    public static boolean passes(EntityNPCInterface n, Entity other) {
        if (on(n)) { return other instanceof EntityNPCInterface || ((RoleSlave) n.roleInterface).worker != null; }
        return other instanceof EntityNPCInterface && on((EntityNPCInterface) other);
    }

    @Override public NBTTagCompound writeToNBT(NBTTagCompound c) {
        if (owner != null) { c.setUniqueId("RwSlaveOwner", owner); }
        c.setString("RwSlaveOrder", order.name());
        if (c.getBoolean("RoleData")) {
            c.setString("RwSlaveOwnerName", owner == null ? "" : Crews.of(owner).name);
            c.setString("RwSlaveStatus", worker == null ? "" : worker.doing);
        }
        return c;
    }

    @Override public void readFromNBT(NBTTagCompound c) {
        // The editor sends no owner: whoever has one keeps him.
        if (c.hasUniqueId("RwSlaveOwner")) { UUID o = c.getUniqueId("RwSlaveOwner"); if (!o.equals(owner)) { quit(); owner = o; } }
        try { order = Order.valueOf(c.getString("RwSlaveOrder")); } catch (IllegalArgumentException none) { order = Order.AUTO; }
        ownerName = c.getString("RwSlaveOwnerName");
        status = c.getString("RwSlaveStatus");
    }

    void setUp() {
        npc.stats.spawnCycle = 0;
        npc.stats.respawnTime = 20;
        npc.stats.hideKilledBody = true;
        npc.ais.returnToStart = false;
        npc.ais.onAttack = 3;
        npc.ais.stopAndInteract = false;
        npc.ais.setWalkingSpeed(4);
        npc.advanced.attackOtherFactions = false;
        npc.advanced.defendFaction = false;
    }

    void own(UUID who) { if (!who.equals(owner)) { quit(); owner = who; } }
    private void quit() { if (worker != null) { worker.drop(); worker.crew.workers.remove(worker); worker = null; } }

    /** Every server tick, before the NPC moves. */
    public void tick() {
        if (npc.world.isRemote || !npc.isEntityAlive()) { return; }
        if (owner == null) { npc.rwLed = false; return; }
        if (worker == null) {
            if (npc.ais.returnToStart || npc.stats.respawnTime != 20) { setUp(); }
            Crew c = Crews.of(owner);
            worker = new Worker(npc, c, this);
            c.join(worker);
        }
        try { worker.tick(); }
        catch (RuntimeException e) {
            // Whatever goes wrong with one of them must not stop the world.
            worker.drop();
            if (npc.world.getTotalWorldTime() - failedAt > 200) { failedAt = npc.world.getTotalWorldTime(); noppes.npcs.LogWriter.error("RWSLAVE " + npc.getName() + " stumbled", e); }
        }
    }

    @Override public void interact(EntityPlayer p) {
        if (npc.world.isRemote || !(p instanceof EntityPlayerMP)) { return; }
        if (owner == null) {
            if (WhistleItem.is(p.getHeldItemMainhand())) { own(p.getUniqueID()); Crews.of(owner).name = p.getName(); npc.say(p, new noppes.npcs.controllers.data.Line(Slaves.t("Na ukaz, gospodar.", "At your orders, master."))); }
            return;
        }
        if (p.getUniqueID().equals(owner) || p.canUseCommand(2, "slave")) { Net.open((EntityPlayerMP) p, Crews.of(owner)); }
        String s = worker == null || worker.doing.isEmpty() ? Slaves.t("Čakam na delo.", "I wait for work.") : worker.doing;
        Slaves.tell(p, npc.getName() + ": " + s);
    }

    @Override public void killed() { if (worker != null) { worker.drop(); } }
    @Override public void delete() { if (owner != null && !npc.world.isRemote) { Crews.of(owner).left(npc.getUniqueID()); } quit(); }
    @Override public boolean aiShouldExecute() { return false; }
}
