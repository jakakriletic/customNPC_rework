package noppes.npcs.rework.village;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.WorldServer;
import noppes.npcs.CustomNpcs;
import noppes.npcs.LogWriter;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.army.ArmyWaypoints;
import noppes.npcs.rework.slave.Foreman;
import noppes.npcs.rework.slave.RoleSlave;
import noppes.npcs.rework.smart.RoleSmart;
import noppes.npcs.rework.smart.VikingMorale;

/** One garrison per town. An absent guard is still counted unless his death was witnessed. */
final class Refuge {
    static final String GUEST="RwNorseGuest";
    static final int PEACE = 3600;
    private static final int RAID = 6000;
    private final Village v;
    private final JsonObject muster, losses, travellers;
    private final Set<String> residents = new HashSet<>();
    private final Set<String> soldiers = new HashSet<>();
    private long next, nextSurvey;
    private VillageFabric fabric;

    Refuge(Village village) {
        v=village;
        muster=book("garrison"); losses=book("fallen"); travellers=book("refugees");
        for (JsonElement e : v.list("people")) {
            String clone=e.getAsJsonArray().get(0).getAsString();
            String name=e.getAsJsonArray().get(4).getAsString();
            if (clone.equals("Viking Man") || clone.equals("Viking Woman")) { residents.add(name); }
            else { soldiers.add(name); }
        }
    }

    private JsonObject book(String key) {
        if (!v.state.has(key)) { v.state.add(key,new JsonObject()); }
        return v.state.getAsJsonObject(key);
    }
    private long time(String key) { return v.state.has(key) ? v.state.get(key).getAsLong() : -1000000; }
    private void mark(String key,long t) { v.state.addProperty(key,t); v.dirty=true; }
    boolean unsafe(long now) { return now-time("lastRaid")<PEACE; }
    void harm(long now) { mark("lastRaid",now); }
    void pillage(long now) { harm(now); mark("plunder",now); }
    static boolean rout(int dead,int total,long sincePillage,long sinceDeath) {
        return total>0 && dead*2>total && sincePillage<RAID && sinceDeath<RAID;
    }
    private boolean soldier(EntityNPCInterface n) {
        return soldiers.contains(n.display.getName()) || VikingMorale.soldier(n.display.getTitle());
    }
    private boolean citizen(EntityNPCInterface n) {
        return !RoleSmart.is(n) && !(n.roleInterface instanceof RoleSlave) && !v.leads(n.getUniqueID())
            && n.rwVassal==null && n.rwCorpseLook==null && !soldier(n)
            && (residents.contains(n.display.getName()) || !n.advanced.attackOtherFactions
                && !"Pack donkey".equalsIgnoreCase(n.display.getTitle()) && n.getRwArmy().isEmpty());
    }

    void fallen(EntityNPCInterface n,long now) {
        String key=n.getUniqueID().toString();
        if (travellers.remove(key)!=null) { v.dirty=true; }
        if (n.roleInterface instanceof RoleSlave || RoleSmart.is(n) || !soldier(n)) { return; }
        if (now-time("battleDeath")>=RAID && losses.size()>0) { reset(); }
        muster.addProperty(key,true);
        losses.addProperty(key,true);
        mark("battleDeath",now);
        harm(now);
    }

    private void reset() {
        for (Map.Entry<String,JsonElement> e : losses.entrySet()) { muster.remove(e.getKey()); }
        losses.entrySet().clear();
        v.dirty=true;
    }

    private BlockPos centre() { return v.officer("larder").at; }
    private boolean accepts(Village other,long t) {
        return other!=null && other!=v && other.dim==v.dim && other.north!=null && other.founded()
            && !other.off() && !other.refuge.unsafe(t) && other.refuge.travellers.size()==0
            && other.faction()==v.faction() && other.world()!=null && other.world().isBlockLoaded(other.refuge.centre());
    }
    private Village shelter(long now) {
        Village best=null;
        double distance=Double.MAX_VALUE;
        for (Village other : Villages.all()) {
            if (!accepts(other,now)) { continue; }
            double d=other.refuge.centre().distanceSq(centre());
            if (d<distance) { best=other; distance=d; }
        }
        return best;
    }

    private void survey(WorldServer w,long t) {
        int faction=v.faction();
        if (faction<0) { return; }
        int[] a=v.land;
        ArrayList<EntityNPCInterface> civilians=new ArrayList<>();
        for (EntityNPCInterface n : w.getEntitiesWithinAABB(EntityNPCInterface.class,
                new AxisAlignedBB(a[0],0,a[1],a[2]+1,256,a[3]+1))) {
            if (!n.isEntityAlive() || n.isKilled() || n.rwCorpseLook!=null || n.faction==null
                    || n.faction.id!=faction || n.roleInterface instanceof RoleSlave || RoleSmart.is(n)) { continue; }
            String home=n.getEntityData().getString(North.HOME);
            if (!home.isEmpty() && !v.id.equals(home)) { continue; }
            String key=n.getUniqueID().toString();
            if (soldier(n)) {
                if (!muster.has(key)) { muster.addProperty(key,true); v.dirty=true; }
            } else if (citizen(n) && !travellers.has(key)) { civilians.add(n); }
        }
        if (losses.size()>0 && t-time("battleDeath")>=RAID && !unsafe(t)) { reset(); }
        if (!unsafe(t) || civilians.isEmpty() || !rout(losses.size(),muster.size(),t-time("plunder"),t-time("battleDeath"))) { return; }
        Village host=shelter(t);
        if (host==null) { return; }
        for (EntityNPCInterface n : civilians) {
            JsonObject r=new JsonObject();
            BlockPos home=n.ais.startPos();
            if (home==null || home.equals(BlockPos.ORIGIN)) { home=new BlockPos(n); }
            r.addProperty("home",home.toLong());
            n.getEntityData().setString(North.HOME,v.id);
            route(n,r,host,t);
            travellers.add(n.getUniqueID().toString(),r);
        }
        LogWriter.info("RWVILLAGE "+v.name+" evacuates "+civilians.size()+" to "+host.name);
    }

    private void route(EntityNPCInterface n,JsonObject r,Village to,long now) {
        BlockPos at=new BlockPos(n);
        BlockPos goal=to==v ? BlockPos.fromLong(r.get("home").getAsLong()) : to.refuge.centre();
        n.getEntityData().setString(GUEST,to.id);
        r.addProperty("host",to.id);
        r.addProperty("at",at.toLong());
        r.addProperty("due",now+Math.max(800,(long)(Math.sqrt(at.distanceSq(goal))*10)));
        r.addProperty("arrived",false);
        if (n.isRiding()) { n.dismountRidingEntity(); }
        n.setAttackTarget(null);
        n.getNavigator().clearPath();
        n.ais.setStartPos(at);
        v.dirty=true;
    }

    // Only keep the immediate route awake. Saved checkpoints also wake travellers after a restart.
    void chunks(LinkedHashSet<Long> want) {
        for (Map.Entry<String,JsonElement> e : travellers.entrySet()) {
            JsonObject r=e.getValue().getAsJsonObject();
            if (r.get("arrived").getAsBoolean()) { continue; }
            BlockPos at=BlockPos.fromLong(r.get("at").getAsLong());
            for (int x=-1;x<=1;x++) { for (int z=-1;z<=1;z++) {
                want.add(ChunkPos.asLong((at.getX()>>4)+x,(at.getZ()>>4)+z));
            } }
        }
    }

    private void travel(WorldServer w,long t) {
        if (travellers.size()==0) { return; }
        boolean home=!unsafe(t) && t-time("lastRaid")>=12000 && (fabric.clear() || t-time("lastRaid")>=24000);
        java.util.Iterator<Map.Entry<String,JsonElement>> it=travellers.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String,JsonElement> e=it.next();
            UUID id=UUID.fromString(e.getKey());
            if (Math.floorMod(id.hashCode(),20)!=t%20) { continue; }
            Entity entity=w.getEntityFromUuid(id);
            if (!(entity instanceof EntityNPCInterface)) { continue; }
            EntityNPCInterface n=(EntityNPCInterface)entity;
            if (n.isKilled() || !n.isEntityAlive() || !citizen(n)) { it.remove(); v.dirty=true; continue; }
            JsonObject r=e.getValue().getAsJsonObject();
            Village dest=Villages.get(r.get("host").getAsString());
            if (home && dest!=v) { dest=v; route(n,r,v,t); }
            if (!home && !accepts(dest,t)) {
                dest=shelter(t);
                if (dest==null) { n.getNavigator().clearPath(); continue; }
                route(n,r,dest,t);
            }
            if (r.get("arrived").getAsBoolean()) { continue; }
            BlockPos at=new BlockPos(n);
            BlockPos goal=home ? BlockPos.fromLong(r.get("home").getAsLong()) : dest.refuge.centre();
            n.setAttackTarget(null);
            if (!at.equals(n.ais.startPos())) { n.ais.setStartPos(at); }
            if (r.get("at").getAsLong()!=at.toLong()) { r.addProperty("at",at.toLong()); v.dirty=true; }
            if (at.distanceSq(goal)<(home?25:225)) {
                n.getNavigator().clearPath();
                n.ais.setStartPos(home ? goal : at);
                if (home) { n.getEntityData().removeTag(GUEST); it.remove(); } else { r.addProperty("arrived",true); }
                v.dirty=true;
                continue;
            }
            // If navigation stalls across water, finish the long crossing only out of sight, after travel time.
            if (t>=r.get("due").getAsLong() && w.getClosestPlayerToEntity(n,48)==null
                    && w.getClosestPlayer(goal.getX(),goal.getY(),goal.getZ(),48,false)==null) {
                BlockPos safe=Foreman.stand(w,goal.add(id.hashCode()%4,0,(id.hashCode()>>8)%4),5);
                if (safe!=null && !w.getBlockState(safe.down()).getMaterial().isLiquid()) {
                    n.getNavigator().clearPath();
                    n.setPositionAndUpdate(safe.getX()+0.5,safe.getY(),safe.getZ()+0.5);
                    n.fallDistance=0;
                    n.ais.setStartPos(safe);
                    r.addProperty("at",safe.toLong());
                    v.dirty=true;
                    continue;
                }
            }
            double[] p=ArmyWaypoints.next(n.posX,n.posY,n.posZ,goal.getX(),goal.getY(),goal.getZ(),
                Math.min(CustomNpcs.NpcNavRange,20),n.getNavigator().getPathSearchRange());
            if (p==null || !w.isBlockLoaded(new BlockPos(p[0],p[1],p[2]))) { continue; }
            BlockPos step=Foreman.stand(w,new BlockPos(p[0],p[1],p[2]),6);
            if (step!=null) { n.getNavigator().tryMoveToXYZ(step.getX()+0.5,step.getY(),step.getZ()+0.5,1.15); }
        }
    }

    void damage(WorldServer w,BlockPos p,net.minecraft.block.state.IBlockState state) {
        if (fabric==null) { fabric=VillageFabric.get(w,v.id); }
        if (fabric.remember(p,state)) { pillage(w.getTotalWorldTime()); }
    }

    void tick(WorldServer w,long t) {
        if (fabric==null) { fabric=VillageFabric.get(w,v.id); }
        fabric.scan(w,v,t);
        if (t>=nextSurvey) { nextSurvey=t+100; survey(w,t); }
        travel(w,t);
        if (t>=next) {
            next=t+100;
            fabric.works(w,v,t,unsafe(t));
        }
    }

    String report() {
        return "\nGarrison lost "+losses.size()+"/"+muster.size()+", displaced "+travellers.size()
            +(travellers.size()==0 ? "" : " towards "+travellers.entrySet().iterator().next().getValue().getAsJsonObject().get("host").getAsString())
            +", damaged blocks "+(fabric==null ? 0 : fabric.missing());
    }
}
