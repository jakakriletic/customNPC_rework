package noppes.npcs.rework.quiet;

import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import java.util.List;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.storage.WorldSavedData;
import noppes.npcs.CustomNpcs;
import noppes.npcs.entity.EntityNPCInterface;

/**
 * M23.2: a chosen NPC (a citizen) with nobody near and no fight around lives {@link #SLOW} times slower: of so many ticks he computes
 * one, and his own clock ({@code ticksExisted}) stands still in the others, so everything he does every n ticks still comes in order.
 * Never for all: an NPC has to be chosen (NBT RwQuiet) or stand in a chosen faction and attack no other. Every reason to be awake
 * (a player in RwQuietDistance, a blow, a target, a way to walk, a fight in the neighbourhood) ends it in the same tick or, for a
 * player who comes near, within {@link #SLOW} ticks.
 */
public final class Quiet extends WorldSavedData {
    static final int SLOW = 5;
    /** A fight keeps the squares of 32 blocks around it awake for so many ticks. */
    private static final int ECHO = 200;
    private static final String KEY = "rwquiet";

    private static final Long2LongOpenHashMap fights = new Long2LongOpenHashMap();
    private static java.util.Set<Integer> factions = new java.util.HashSet<Integer>();
    static long skipped;

    /** Called by the map storage through reflection. */
    public Quiet(String name) {
        super(name);
    }

    @Override
    public void readFromNBT(NBTTagCompound nbt) {
        factions.clear();
        for (int f : nbt.getIntArray("Factions")) { factions.add(f); }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound nbt) {
        int[] all = new int[factions.size()];
        int i = 0;
        for (Integer f : factions) { all[i++] = f; }
        nbt.setIntArray("Factions", all);
        return nbt;
    }

    /** At the start of a server: its chosen factions, and nothing of the world before. */
    public static void load(MinecraftServer server) {
        fights.clear();
        factions.clear();
        skipped = 0;
        data(server);
    }

    private static Quiet data(MinecraftServer server) {
        World w = server.getWorld(0);
        Quiet q = (Quiet) w.getMapStorage().getOrLoadData(Quiet.class, KEY);
        if (q == null) { w.getMapStorage().setData(KEY, q = new Quiet(KEY)); }
        return q;
    }

    static boolean faction(MinecraftServer server, int id, boolean on) {
        Quiet q = data(server);
        boolean changed = on ? factions.add(id) : factions.remove(id);
        if (changed) { q.markDirty(); }
        return changed;
    }

    static java.util.Set<Integer> factions() { return factions; }

    /** From the start of the NPC's tick on the server: true when he sits this one out. */
    public static boolean skips(EntityNPCInterface npc) {
        if (npc.rwSkip > 0) {
            if (--npc.rwSkip >= 0 && !stirred(npc)) {
                // The world has counted this tick for him already.
                --npc.ticksExisted;
                ++skipped;
                return true;
            }
            npc.rwSkip = 0;
        }
        if ((npc.ticksExisted & 7) == 0 && (npc.getAttackTarget() != null || npc.getRevengeTarget() != null)) {
            if (fights.size() > 4096) { fights.clear(); }
            fights.put(cell(npc, 0, 0), npc.world.getTotalWorldTime());
            last = npc.getName() + " at " + (int) npc.posX + " " + (int) npc.posY + " " + (int) npc.posZ + (npc.getAttackTarget() != null ? " against " + npc.getAttackTarget().getName() : " was hit by " + npc.getRevengeTarget().getName());
        }
        if (chosen(npc) && !stirred(npc) && lazy(npc) && alone(npc)) {
            // Not all of a town in the same tick.
            npc.rwSkip = SLOW - 1 - (npc.rwCalm ? 0 : (npc.getEntityId() & 0x7FFFFFFF) % SLOW);
            npc.rwCalm = true;
        } else {
            npc.rwCalm = false;
        }
        return false;
    }

    static boolean chosen(EntityNPCInterface npc) {
        return CustomNpcs.RwQuietDistance > 0 && (npc.rwQuiet
                || !factions.isEmpty() && npc.faction != null && factions.contains(npc.faction.id) && !npc.advanced.attackOtherFactions);
    }

    /** What can come from outside between two ticks of his; cheap. */
    private static boolean stirred(EntityNPCInterface npc) {
        return npc.hurtTime > 0 || !npc.onGround || npc.getHealth() <= 0 || npc.isKilled() || npc.getAttackTarget() != null || npc.getRevengeTarget() != null
                || npc.motionX * npc.motionX + npc.motionZ * npc.motionZ > 1.0E-3 || !npc.getNavigator().noPath() || npc.isRiding() || npc.isBeingRidden()
                || npc.isBurning() || npc.isInWater() || npc.updateClient || npc.updateAI;
    }

    /** Nobody whose work or orders need every tick. */
    private static boolean lazy(EntityNPCInterface npc) {
        return npc.ticksExisted > 100 && npc.getRwArmy().isEmpty() && npc.rwFighter == null && npc.rwVassal == null && npc.rwStaffOrder == null
                && !npc.rwMarching && !npc.rwLed && npc.rwClimb == null && npc.rwSiege == null && !noppes.npcs.rework.smart.RoleSmart.on(npc) && !noppes.npcs.rework.slave.RoleSlave.on(npc)
                && !npc.isFollower() && !npc.isInteracting() && npc.advanced.scenes.scenes.isEmpty() && !npc.script.isEnabled() && npc.timers.isEmpty()
                && npc.getActivePotionEffects().isEmpty() && !npc.getLeashed();
    }

    /** No player near, whoever he is, and no fight in the squares around. */
    private static boolean alone(EntityNPCInterface npc) {
        double far = (double) CustomNpcs.RwQuietDistance * CustomNpcs.RwQuietDistance;
        List<EntityPlayer> players = npc.world.playerEntities;
        for (int i = players.size() - 1; i >= 0; --i) {
            if (players.get(i).getDistanceSq(npc) < far) { return false; }
        }
        if (!fights.isEmpty()) {
            long now = npc.world.getTotalWorldTime();
            for (int x = -1; x <= 1; ++x) {
                for (int z = -1; z <= 1; ++z) {
                    long at = cell(npc, x, z), when = fights.get(at);
                    if (when == 0 && !fights.containsKey(at)) { continue; }
                    if (now - when < ECHO && now >= when) { return false; }
                    fights.remove(at);
                }
            }
        }
        return true;
    }

    /** For the command: how many squares hear a fight now, and who was the last to report one. */
    static String fights(World w) {
        int n = 0;
        for (long when : fights.values()) { if (w.getTotalWorldTime() - when < ECHO) { ++n; } }
        return n + (n > 0 && last != null ? " (last: " + last + ")" : "");
    }

    private static String last;

    private static long cell(EntityNPCInterface npc, int dx, int dz) {
        long x = (MathHelper.floor(npc.posX) >> 5) + dx & 0xFFFFFFL, z = (MathHelper.floor(npc.posZ) >> 5) + dz & 0xFFFFFFL;
        return x << 40 | z << 16 | npc.dimension & 0xFFFFL;
    }
}
