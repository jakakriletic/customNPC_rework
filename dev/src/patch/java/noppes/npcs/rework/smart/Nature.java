package noppes.npcs.rework.smart;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.entity.boss.EntityDragon;
import net.minecraft.entity.boss.dragon.phase.PhaseList;
import net.minecraft.entity.monster.EntityBlaze;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.monster.EntityPigZombie;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityMobSpawner;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BossInfoServer;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;
import net.minecraft.world.WorldEntitySpawner;
import net.minecraft.world.WorldProviderEnd;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.end.DragonFightManager;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.entity.living.LivingSpawnEvent;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * The world wakes up around players only: monsters and animals appear near them, spawners run near them, the dragon waits for them.
 * Around a smart NPC with no player near, this does the same by the game's own rules. Where a player is near, the game does it.
 */
public final class Nature {
    private static final double NEAR = 96;

    private Nature() { }
    static final Nature EARS = new Nature();

    private static final Map<Long, Integer> SPAWNERS = new HashMap<Long, Integer>();

    static void tick(MinecraftServer server) {
        int now = server.getTickCounter();
        List<Mind> minds = Teams.minds();
        if (minds.isEmpty()) { return; }
        for (Mind m : minds) {
            if (!m.npc.isEntityAlive() || !(m.npc.world instanceof WorldServer)) { continue; }
            WorldServer w = (WorldServer) m.npc.world;
            if ((now + m.npc.getEntityId()) % 20 == 0) { hate(m, w); }
            if (m.team == null || m.team.task.kind == Task.Kind.FREE) { continue; }
            if ((now + m.npc.getEntityId()) % 4 == 0 && w.getGameRules().getBoolean("doMobSpawning") && !player(w, m.npc.posX, m.npc.posY, m.npc.posZ, NEAR)) { spawn(m, w); }
            if ((now + m.npc.getEntityId()) % 20 == 0 && w.getDifficulty() != EnumDifficulty.PEACEFUL) { spawners(m, w); }
        }
        WorldServer end = net.minecraftforge.common.DimensionManager.getWorld(1);
        if (end != null && end.provider instanceof WorldProviderEnd) { end(end, minds, now); }
    }

    private static boolean player(World w, double x, double y, double z, double r) {
        for (EntityPlayer p : w.playerEntities) { if (!p.isSpectator() && p.getDistanceSq(x, y, z) < r * r) { return true; } }
        return false;
    }

    /** Monsters go for him as for a player. */
    private static void hate(Mind m, World w) {
        for (EntityLiving e : w.getEntitiesWithinAABB(EntityLiving.class, m.npc.getEntityBoundingBox().grow(20, 8, 20))) {
            if (!(e instanceof IMob) || e instanceof EntityEnderman || e instanceof EntityPigZombie || e.getAttackTarget() != null || !e.isEntityAlive()) { continue; }
            double r = m.npc.isSneaking() ? 10 : 16;
            if (e.getDistanceSq(m.npc) < r * r && e.getEntitySenses().canSee(m.npc)) { e.setAttackTarget(m.npc); }
        }
    }

    /** One try of the game's mob spawning around him: the same lists, light, room and rules; somewhat fewer monsters than around a player. */
    private static void spawn(Mind m, WorldServer w) {
        Random r = w.rand;
        boolean animals = r.nextInt(12) == 0;
        if (!animals && w.getDifficulty() == EnumDifficulty.PEACEFUL) { return; }
        EnumCreatureType type = animals ? EnumCreatureType.CREATURE : EnumCreatureType.MONSTER;
        double a = r.nextDouble() * Math.PI * 2, d = 24 + r.nextDouble() * 24;
        int x = (int) Math.floor(m.npc.posX + Math.cos(a) * d), z = (int) Math.floor(m.npc.posZ + Math.sin(a) * d);
        if (w.getChunkProvider().getLoadedChunk(x >> 4, z >> 4) == null) { return; }
        int top = w.getHeight(x, z), y = w.provider.isNether() || !animals && r.nextInt(3) > 0 ? (int) m.npc.posY + r.nextInt(25) - 12 : top;
        if (y < 2 || y > 250) { return; }
        BlockPos p = new BlockPos(x, y, z);
        while (p.getY() > y - 8 && w.getBlockState(p.down()).getCollisionBoundingBox(w, p.down()) == null) { p = p.down(); if (p.getY() < 2) { return; } }
        int cap = animals ? 8 : 16, near = 0;
        for (EntityLiving e : w.getEntitiesWithinAABB(EntityLiving.class, new AxisAlignedBB(p).grow(56, 40, 56))) { if (e.isCreatureType(type, false)) { near++; } }
        if (near >= cap) { return; }
        for (Mind k : Teams.minds()) { if (k.npc.world == w && k.npc.getDistanceSq(p) < 22 * 22) { return; } }
        if (player(w, p.getX(), p.getY(), p.getZ(), 24)) { return; }
        Class<? extends EntityLiving> kind = null;
        int pack = 1;
        // One who is out for pearls finds his endermen a bit sooner than chance would have it.
        if (m.seeking == EntityEnderman.class && !animals && r.nextInt(3) == 0) { kind = EntityEnderman.class; }
        else {
            Biome.SpawnListEntry e = w.getSpawnListEntryForTypeAt(type, p);
            if (e == null || !w.canCreatureTypeSpawnHere(type, e, p)) { return; }
            kind = e.entityClass;
            pack = Math.min(4, e.minGroupCount + r.nextInt(Math.max(1, 1 + e.maxGroupCount - e.minGroupCount)));
        }
        for (int i = 0; i < pack; i++) {
            BlockPos q = i == 0 ? p : p.add(r.nextInt(7) - 3, 0, r.nextInt(7) - 3);
            net.minecraft.entity.EntityLiving e;
            try { e = (EntityLiving) EntityList.newEntity(kind, w); } catch (RuntimeException broken) { return; }
            if (e == null || !WorldEntitySpawner.canCreatureTypeSpawnAtLocation(net.minecraft.entity.EntitySpawnPlacementRegistry.getPlacementForEntity(kind), w, q)) { continue; }
            e.setLocationAndAngles(q.getX() + 0.5, q.getY(), q.getZ() + 0.5, r.nextFloat() * 360, 0);
            if (!e.getCanSpawnHere() || !e.isNotColliding()) { continue; }
            if (!ForgeEventFactory.doSpecialSpawn(e, w, q.getX() + 0.5F, q.getY(), q.getZ() + 0.5F, null)) { e.onInitialSpawn(w.getDifficultyForLocation(q), null); }
            w.spawnEntity(e);
        }
    }

    /** Spawners near him, at the pace and with the limits the game gives them. */
    private static void spawners(Mind m, WorldServer w) {
        for (TileEntity t : new ArrayList<TileEntity>(w.loadedTileEntityList)) {
            if (!(t instanceof TileEntityMobSpawner) || t.getDistanceSq(m.npc.posX, m.npc.posY, m.npc.posZ) > 16 * 16) { continue; }
            BlockPos p = t.getPos();
            if (player(w, p.getX(), p.getY(), p.getZ(), 16)) { continue; }
            int now = w.getMinecraftServer().getTickCounter();
            Integer next = SPAWNERS.get(p.toLong());
            if (next == null || next - now > 1000) { SPAWNERS.put(p.toLong(), now + 40); continue; }
            if (now < next) { continue; }
            SPAWNERS.put(p.toLong(), now + 200 + w.rand.nextInt(600));
            Class<?> kind = null;
            for (int i = 0; i < 4; i++) {
                EntityLivingBase made = null;
                net.minecraft.entity.Entity e = EntityList.createEntityByIDFromName(new ResourceLocation(Beat.Blazes.id((TileEntityMobSpawner) t)), w);
                if (!(e instanceof EntityLiving)) { return; }
                kind = e.getClass();
                if (w.getEntitiesWithinAABB(e.getClass(), new AxisAlignedBB(p).grow(8)).size() >= 6) { break; }
                for (int k = 0; k < 6 && made == null; k++) {
                    e.setLocationAndAngles(p.getX() + (w.rand.nextDouble() - w.rand.nextDouble()) * 4 + 0.5, p.getY() + w.rand.nextInt(3) - 1, p.getZ() + (w.rand.nextDouble() - w.rand.nextDouble()) * 4 + 0.5, w.rand.nextFloat() * 360, 0);
                    if (((EntityLiving) e).isNotColliding() && (e instanceof EntityBlaze || ((EntityLiving) e).getCanSpawnHere())) { made = (EntityLiving) e; }
                }
                if (made == null) { continue; }
                ((EntityLiving) e).onInitialSpawn(w.getDifficultyForLocation(new BlockPos(e)), null);
                w.spawnEntity(e);
                ((EntityLiving) e).spawnExplosionParticle();
                w.playEvent(2004, p, 0);
            }
            if (kind == null) { return; }
        }
    }

    // ---- the dragon

    private static Ghost guest;
    private static int bite;

    /** The dragon's fight goes on only while a player is in the End: one who is not there stands in for the smart NPCs. */
    private static void end(WorldServer w, List<Mind> minds, int now) {
        Mind some = null;
        int n = 0;
        for (Mind m : minds) { if (m.npc.world == w && m.npc.isEntityAlive()) { n++; if (some == null || w.rand.nextInt(n) == 0) { some = m; } } }
        DragonFightManager f = ((WorldProviderEnd) w.provider).getDragonFightManager();
        if (f == null) { return; }
        BossInfoServer bar = ObfuscationReflectionHelper.getPrivateValue(DragonFightManager.class, f, "field_186109_c");
        // The game writes the fight down with the overworld only; the End may be unloaded before that and the dead dragon would be back.
        if (some == null) { if (guest != null) { bar.removePlayer(guest); guest = null; w.provider.onWorldSave(); } return; }
        if (now % 100 == 0) { w.provider.onWorldSave(); }
        if (guest == null || guest.world != w) { guest = new Ghost(w, "smart_end"); }
        bar.addPlayer(guest);
        if (now % 20 != 0 || player(w, 0, 64, 0, 192)) { return; }
        for (EntityDragon d : w.getEntities(EntityDragon.class, x -> x.getHealth() > 0)) {
            // What the game does with players in sight: fireballs from the circle, breath when it sits.
            if (d.getPhaseManager().getCurrentPhase().getType() == PhaseList.HOLDING_PATTERN && now > bite && w.rand.nextInt(14) == 0) {
                bite = now + 600;
                d.getPhaseManager().setPhase(PhaseList.STRAFE_PLAYER);
                d.getPhaseManager().getPhase(PhaseList.STRAFE_PLAYER).setTarget(some.npc);
            } else if (d.getPhaseManager().getCurrentPhase().getType() == PhaseList.SITTING_SCANNING && w.rand.nextInt(3) == 0) {
                for (Mind m : minds) { if (m.npc.world == w && m.npc.getDistanceSq(d) < 400) { d.getPhaseManager().setPhase(PhaseList.SITTING_ATTACKING); break; } }
            }
        }
    }

    // ---- events

    /** Monsters around a smart NPC stay although no player is near. */
    @SubscribeEvent
    public void despawn(LivingSpawnEvent.AllowDespawn e) {
        if (e.getWorld().isRemote) { return; }
        for (Team t : Teams.all()) { for (Mind m : t.live) { if (m.npc.world == e.getWorld() && m.npc.getDistanceSq(e.getEntity()) < 64 * 64) { e.setResult(Event.Result.DENY); return; } } }
        // Those they left behind go, as they would behind a player.
        if (e.getWorld().playerEntities.isEmpty() && !Teams.minds().isEmpty() && e.getEntityLiving() instanceof IMob && e.getEntity().ticksExisted > 1200 && !((EntityLiving) e.getEntityLiving()).isNoDespawnRequired() && !(e.getEntityLiving() instanceof noppes.npcs.entity.EntityNPCInterface)) { e.setResult(Event.Result.ALLOW); }
    }
}
