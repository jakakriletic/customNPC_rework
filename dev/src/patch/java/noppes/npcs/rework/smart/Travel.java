package noppes.npcs.rework.smart;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.WorldServer;
import noppes.npcs.LogWriter;
import noppes.npcs.entity.EntityNPCInterface;

/** To another dimension with everything he has. The game's own way would kill the old body of an NPC and let him drop his things. */
public final class Travel {
    private Travel() { }

    /** Through a nether portal or into the End, as a player goes. The new body goes on; the caller's NPC is finished. */
    public static EntityNPCInterface through(EntityNPCInterface npc, int dim) {
        MinecraftServer s = npc.world.getMinecraftServer();
        WorldServer to = s.getWorld(dim), was = (WorldServer) npc.world;
        if (to == null) { return null; }
        if (dim == 1) {
            BlockPos p = to.getSpawnCoordinate();
            if (p == null) { p = new BlockPos(100, 50, 0); }
            to.getChunkProvider().provideChunk(p.getX() >> 4, p.getZ() >> 4);
            // The platform the game makes for whoever arrives.
            for (int x = -2; x <= 2; x++) { for (int z = -2; z <= 2; z++) { for (int y = -1; y < 3; y++) {
                BlockPos q = p.add(x, y - 1, z);
                if (y < 0) { to.setBlockState(q, net.minecraft.init.Blocks.OBSIDIAN.getDefaultState()); }
                else if (!to.isAirBlock(q)) { to.setBlockToAir(q); }
            } } }
            return move(npc, dim, p.down());
        }
        double f = was.provider.getMovementFactor() / to.provider.getMovementFactor();
        Entity probe = new net.minecraft.entity.item.EntityItem(to);
        probe.setLocationAndAngles(MathHelper.floor(npc.posX * f) + 0.5, MathHelper.clamp(npc.posY, 8, 240), MathHelper.floor(npc.posZ * f) + 0.5, npc.rotationYaw, 0);
        for (String[] name : new String[][] {{"lastPortalVec", "field_181017_ao"}, {"teleportDirection", "field_181018_ap"}}) {
            // The game remembers on the traveller how he stood in the gate.
            Object v = net.minecraftforge.fml.common.ObfuscationReflectionHelper.getPrivateValue(Entity.class, npc, name);
            if (v == null) { v = name[0].equals("lastPortalVec") ? new net.minecraft.util.math.Vec3d(0.5, 0.5, 0) : net.minecraft.util.EnumFacing.NORTH; }
            net.minecraftforge.fml.common.ObfuscationReflectionHelper.setPrivateValue(Entity.class, probe, v, name);
        }
        if (was.provider.getDimension() == 1) { return move(npc, dim, to.getTopSolidOrLiquidBlock(to.getSpawnPoint())); }
        to.getDefaultTeleporter().placeInPortal(probe, npc.rotationYaw);
        return move(npc, dim, new BlockPos(probe.posX, probe.posY + 0.3, probe.posZ));
    }

    /** Whether this very body stands in a loaded world. */
    static boolean here(EntityNPCInterface n) { return !n.isDead && n.world instanceof WorldServer && ((WorldServer) n.world).getEntityFromUuid(n.getUniqueID()) == n; }

    /** A body goes without a death: its soul lives on in another one. */
    static void fade(EntityNPCInterface npc) {
        npc.roleInterface = null;
        npc.stats.spawnCycle = 3;
        npc.setDead();
        npc.isDead = true;
    }

    static EntityNPCInterface move(EntityNPCInterface npc, int dim, BlockPos at) {
        MinecraftServer s = npc.world.getMinecraftServer();
        WorldServer to = s.getWorld(dim);
        if (to == null) { return null; }
        Mind m = Teams.mind(npc);
        java.util.List<EntityNPCInterface> heels = m == null ? java.util.Collections.<EntityNPCInterface>emptyList() : m.company.heels();
        if (m != null) { m.moving = true; if (m.body != null) { m.body.release(); } }
        NBTTagCompound c = new NBTTagCompound();
        npc.writeToNBT(c);
        c.setString("id", EntityList.getEntityString(npc) == null ? "customnpcs:customnpc" : String.valueOf(EntityList.getKey(npc)));
        c.setInteger("Dimension", dim);
        to.getChunkProvider().provideChunk(at.getX() >> 4, at.getZ() >> 4);
        Entity fresh = EntityList.createEntityFromNBT(c, to);
        if (!(fresh instanceof EntityNPCInterface)) { if (m != null) { m.moving = false; } LogWriter.info("RWSMART " + npc.getName() + " could not travel to " + dim); return null; }
        fresh.dimension = dim;
        fresh.setLocationAndAngles(at.getX() + 0.5, at.getY() + 0.1, at.getZ() + 0.5, npc.rotationYaw, 0);
        fresh.timeUntilPortal = 300;
        // The old body leaves without a death: no drops, no words, no respawn. Same soul, so it only is marked dead; the world's own loop takes it off its lists.
        fade(npc);
        to.spawnEntity(fresh);
        if (m != null && m.team != null) {
            m.team.live.remove(m);
            Team.Member v = m.team.members.get(fresh.getUniqueID());
            if (v != null) { v.dim = dim; v.x = fresh.posX; v.y = fresh.posY; v.z = fresh.posZ; v.gone = false; }
        }
        for (int i = 0; i < heels.size(); i++) {
            BlockPos p = Places.stand(to, at.add(i % 5 - 2, 0, i / 5 % 3 - 1), 3);
            move(heels.get(i), dim, p == null ? at : p);
        }
        LogWriter.info("RWSMART " + npc.getName() + " travelled to dimension " + dim + " at " + at);
        return (EntityNPCInterface) fresh;
    }
}
