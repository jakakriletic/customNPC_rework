package noppes.npcs.rework.smart;

import java.util.UUID;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.pathfinding.Path;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import noppes.npcs.CustomNpcs;
import noppes.npcs.constants.AiMutex;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.army.ArmyMarches;
import noppes.npcs.rework.army.ArmyWaypoints;
import noppes.npcs.rework.formation.SquadManager;

/** An ordinary NPC who serves a smart one: he goes where his lord's company goes and fights beside it. Everything else about him stays as it was made. */
public final class Vassal {
    final UUID lord;
    final String team;
    /** Where his lord wants him now; null leaves him where he is. */
    Vec3d post;
    /** How far from the post is near enough, and how much of a hurry he is in. */
    double slack = 1.5, pace = 1;
    /** The way he faces at his post; NaN = as he likes. */
    float yaw = Float.NaN;
    /** Aboard a ship or on the way to her: his company goes without him. */
    boolean ship;
    /** How he moved and sat before he was called, for the day he is let go. */
    int move, pose;
    /** Ticks since his lord last spoke to him. */
    private int alone;

    Vassal(UUID lord, String team) { this.lord = lord; this.team = team; }

    public static Vassal read(NBTTagCompound c) {
        NBTTagCompound v = c.getCompoundTag("RwVassal");
        if (!v.hasUniqueId("Lord")) { return null; }
        Vassal x = new Vassal(v.getUniqueId("Lord"), v.getString("Team"));
        x.move = v.getInteger("Move"); x.pose = v.getInteger("Pose");
        return x;
    }

    public void write(NBTTagCompound c) {
        NBTTagCompound v = new NBTTagCompound();
        v.setUniqueId("Lord", lord);
        v.setString("Team", team);
        if (move != 0) { v.setInteger("Move", move); }
        if (pose != 0) { v.setInteger("Pose", pose); }
        c.setTag("RwVassal", v);
    }

    public static boolean active(EntityNPCInterface npc) {
        return npc.rwVassal != null && CustomNpcs.RwSmart >= 1 && npc.ais.movementType == 0 && !noppes.npcs.rework.commandstaff.StaffOrder.active(npc);
    }

    /** Whether he may raise his hand against this one: never against his lord, the team, their men or whoever they serve. */
    public static boolean mayTarget(EntityNPCInterface npc, EntityLivingBase e) {
        Vassal v = npc.rwVassal;
        if (v == null) { return true; }
        if (e.getUniqueID().equals(v.lord)) { return false; }
        if (e instanceof EntityNPCInterface) { return !Teams.belongs((EntityNPCInterface) e, v.team); }
        Team t = Teams.get(v.team);
        return t == null || !e.getUniqueID().equals(t.giver) || t.task.kind == Task.Kind.KILL && t.task.arg.equalsIgnoreCase(e.getName());
    }

    static void free(EntityNPCInterface npc) {
        if (npc.rwVassal == null) { return; }
        npc.ais.movementType = npc.rwVassal.move;
        npc.ais.animationType = npc.rwVassal.pose;
        npc.rwVassal = null;
        npc.getNavigator().clearPath();
        npc.updateAI = true;
    }

    void heard() { alone = 0; }

    public static void addTasks(EntityNPCInterface npc, int priority) { npc.tasks.addTask(priority, new Serve(npc)); }

    private static final class Serve extends EntityAIBase {
        private final EntityNPCInterface npc;
        private int wait, fails, steps;
        private boolean going;

        Serve(EntityNPCInterface npc) { this.npc = npc; setMutexBits(AiMutex.PASSIVE); }

        @Override public boolean shouldExecute() {
            Vassal v = npc.rwVassal;
            if (v == null || !active(npc) || npc.isInteracting() || SquadManager.contains(npc) || ArmyMarches.hasActiveOrder(npc)) { return false; }
            if (++v.alone > 1200 && v.alone % 200 == 0) {
                Entity l = ((WorldServer) npc.world).getEntityFromUuid(v.lord);
                // Nobody has asked for him in ten minutes: he is his own man again.
                if (l == null && v.alone > 12000) { free(npc); return false; }
            }
            return !v.ship && v.post != null && npc.getAttackTarget() == null;
        }

        @Override public void resetTask() { if (going) { npc.getNavigator().clearPath(); npc.setSprinting(false); } going = false; wait = 0; }

        @Override public void updateTask() {
            Vassal v = npc.rwVassal;
            double d = npc.getDistanceSq(v.post.x, v.post.y, v.post.z);
            double near = going ? v.slack * 0.6 : v.slack;
            if (d <= near * near) {
                if (going) { resetTask(); }
                // In a rank to the very spot, with small steps.
                if (!Float.isNaN(v.yaw) && d > 0.05 && Math.abs(npc.posY - v.post.y) < 0.6 && steps < 60) { steps++; npc.getMoveHelper().setMoveTo(v.post.x, v.post.y, v.post.z, 0.6); return; }
                if (d > 0.3) { steps = 0; }
                if (!Float.isNaN(v.yaw)) { npc.rotationYaw = npc.renderYawOffset = npc.rotationYawHead = v.yaw; npc.ais.orientation = Math.floorMod((int) v.yaw, 360); }
                fails = 0;
                return;
            }
            steps = 0;
            if (--wait > 0) { return; }
            wait = d > 256 ? 20 : 7 + (npc.getEntityId() & 3);
            double speed = v.pace * (d > 144 ? 1.35 : d > 25 ? 1.15 : 1);
            going = path(v.post, Math.min(2.6, speed)) || !npc.getNavigator().noPath();
            npc.setSprinting(going && speed > 1.3);
            if (going) { fails = 0; } else if (++fails > 4) { wait = 60; }
        }

        private boolean path(Vec3d to, double speed) {
            double[] next = ArmyWaypoints.next(npc.posX, npc.posY, npc.posZ, to.x, to.y, to.z, CustomNpcs.NpcNavRange, npc.getNavigator().getPathSearchRange());
            if (next == null || !npc.world.isBlockLoaded(new BlockPos(next[0], next[1], next[2]))) { return false; }
            double y = next[1];
            if (!ArmyWaypoints.finalLeg(next, to.x, to.y, to.z)) { BlockPos s = Places.stand(npc.world, new BlockPos(next[0], y, next[2]), 6); if (s != null) { y = s.getY(); } }
            Path p = npc.getNavigator().getPathToXYZ(next[0], y, next[2]);
            return p != null && npc.getNavigator().setPath(p, speed);
        }
    }
}
