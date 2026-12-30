package noppes.npcs.rework.slave;

import java.util.UUID;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import noppes.npcs.CustomNpcs;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.roles.RoleInterface;

/** Role 9: a slave of a player. He builds what is previewed, digs the mine, fells trees; the {@link Crew} says who does what. */
public final class RoleSlave extends RoleInterface {
    public static final int ID = 9;

    public enum Order { AUTO, BUILD, MINE, WOOD, FOLLOW, STAY, REST, HERD, FARM }

    public UUID owner;
    public Order order = Order.AUTO;
    /** For the editor. */
    public String ownerName = "", status = "";
    /** M28: he lives as a man beside his work ({@link Life}); false = he only works. */
    public boolean human;
    NBTTagCompound lived = new NBTTagCompound();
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
        c.setBoolean("RwSlaveHuman", human);
        if (worker != null && worker.life() != null) { lived = worker.life().write(); }
        c.setTag("RwSlaveLife", lived);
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
        human = c.getBoolean("RwSlaveHuman");
        if (c.hasKey("RwSlaveLife") && worker == null) { lived = c.getCompoundTag("RwSlaveLife"); }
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
    private void quit() { if (worker != null) { if (worker.life() != null) { worker.life().quit(); lived = worker.life().write(); } worker.drop(); worker.crew.workers.remove(worker); worker = null; } }

    private static final double STIR = 0.0040001;
    /** Before the update of the NPC. Our own legs carry him, so he has no motion, and novaperf takes him for one who stands still: far from every player
        it lets him live only every fourth tick, and all he does takes four times as long. A breath of motion shows that he is at work; it is taken back before he moves. */
    public void stir() {
        if (npc.world.isRemote || !npc.rwLed || worker == null || order == Order.STAY || worker.life() != null && worker.life().asleep()) { return; }
        if (npc.motionX == 0 && npc.motionZ == 0) { npc.motionX = STIR; }
    }

    /** Every server tick, before the NPC moves. */
    public void tick() {
        if (npc.motionX == STIR) { npc.motionX = 0; }
        if (npc.world.isRemote || !npc.isEntityAlive()) { return; }
        if (owner == null) { npc.rwLed = false; return; }
        if (worker == null) {
            if (npc.ais.returnToStart || npc.stats.respawnTime != 20) { setUp(); }
            Crew c = Crews.of(owner);
            worker = new Worker(npc, c, this);
            c.join(worker);
        }
        boolean was = Slaves.tongue(worker.crew);
        try { worker.tick(); }
        catch (RuntimeException e) {
            // Whatever goes wrong with one of them must not stop the world.
            worker.drop();
            if (npc.world.getTotalWorldTime() - failedAt > 200) { failedAt = npc.world.getTotalWorldTime(); noppes.npcs.LogWriter.error("RWSLAVE " + npc.getName() + " stumbled", e); }
        } finally { Slaves.foreign = was; }
    }

    @Override public void interact(EntityPlayer p) {
        if (npc.world.isRemote || !(p instanceof EntityPlayerMP)) { return; }
        boolean was = Slaves.tongue(owner == null ? null : Crews.of(owner));
        try { talk(p); } finally { Slaves.foreign = was; }
    }
    private void talk(EntityPlayer p) {
        if (owner == null) {
            if (WhistleItem.is(p.getHeldItemMainhand())) { own(p.getUniqueID()); Crews.of(owner).name = p.getName(); if (worker != null) { worker.drop(); } npc.say(p, new noppes.npcs.controllers.data.Line(Slaves.t("Na ukaz, gospodar.", "At your orders, master."))); }
            return;
        }
        ItemStack held = p.getHeldItemMainhand();
        if (worker != null && worker.life() != null && worker.life().fed(held, p)) { if (!p.isCreative()) { held.shrink(1); } return; }
        if (p.getUniqueID().equals(owner) || p.canUseCommand(2, "slave")) { Net.open((EntityPlayerMP) p, Crews.of(owner)); }
        String s = worker == null || worker.doing.isEmpty() ? Slaves.t("Čakam na delo.", "I wait for work.") : worker.doing;
        Slaves.tell(p, npc.getName() + ": " + s);
    }

    @Override public void killed() { noppes.npcs.rework.smart.Freight.spill(npc); if (worker != null) { worker.drop(); } }
    @Override public void delete() { if (owner != null && !npc.world.isRemote) { Crews.of(owner).left(npc.getUniqueID()); } quit(); }
    @Override public boolean aiShouldExecute() { return false; }
}
