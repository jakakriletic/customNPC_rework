package noppes.npcs.rework.lotr;

import java.lang.reflect.Method;
import net.minecraft.block.material.Material;
import net.minecraft.entity.*;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.*;
import net.minecraft.item.*;
import net.minecraft.util.*;
import net.minecraft.util.math.*;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.*;

final class Effects {
    // The Rework role methods keep their names in the production jar.
    static Class<?> npc;
    static Method owner,faction,friendly;
    static {
        try{
            npc=Class.forName("noppes.npcs.entity.EntityNPCInterface",false,Effects.class.getClassLoader());
            owner=npc.getMethod("getOwner");
            faction=npc.getMethod("getFaction");
            friendly=faction.getReturnType().getMethod("isFriendlyToPlayer",EntityPlayer.class);
        }catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
    }
    static boolean follows(EntityLivingBase e,EntityPlayer p){
        if(!npc.isInstance(e))return false;
        try{return owner.invoke(e)==p;}catch(ReflectiveOperationException ex){return false;}
    }
    static boolean valid(Entity source,EntityLivingBase target){
        if(source==null||source==target||source.isOnSameTeam(target)||!target.isEntityAlive()||target==source.getRidingEntity())return false;
        if(!(source instanceof EntityPlayer))return true;
        EntityPlayer p=(EntityPlayer)source;
        if(target instanceof IEntityOwnable&&p.getUniqueID().equals(((IEntityOwnable)target).getOwnerId()))return false;
        if(target instanceof EntityPlayer){
            EntityPlayer q=(EntityPlayer)target;
            return !q.isCreative()&&!q.isSpectator()&&p.canAttackPlayer(q)&&p.getServer()!=null&&p.getServer().isPVPEnabled();
        }
        if(npc.isInstance(target)){
            try{
                Object f=faction.invoke(target);
                if(follows(target,p)||(f!=null&&Boolean.TRUE.equals(friendly.invoke(f,p))))return false;
            }catch(ReflectiveOperationException ex){return false;}
        }
        return true;
    }
    static void burst(Entity src,World world,Vec3d at,double radius,float amount,int fire,EnumParticleTypes particle){
        if(!(world instanceof WorldServer))return;
        WorldServer w=(WorldServer)world;
        for(int i=0;i<42;i++){
            double a=2*Math.PI*i/42;
            w.spawnParticle(particle,at.x+radius*.8*Math.cos(a),at.y+.18,at.z+radius*.8*Math.sin(a),3,.14,.24,.14,.05);
        }
        AxisAlignedBB box=new AxisAlignedBB(at.x-radius,at.y-radius,at.z-radius,at.x+radius,at.y+radius,at.z+radius);
        for(EntityLivingBase e:w.getEntitiesWithinAABB(EntityLivingBase.class,box)){
            Vec3d center=e.getPositionVector().add(0,e.height*.5,0);
            if(!valid(src,e)||center.distanceTo(at)>radius||w.rayTraceBlocks(at,center,false,true,false)!=null)continue;
            DamageSource damage=src instanceof EntityPlayer?DamageSource.causePlayerDamage((EntityPlayer)src):DamageSource.MAGIC;
            if(e.attackEntityFrom(damage,amount)){
                if(fire>0)e.setFire(fire);
                Vec3d push=center.subtract(at).normalize().scale(fire==0?1.45:.48);
                e.addVelocity(push.x,fire==0?.58:.19,push.z);e.velocityChanged=true;
            }
        }
    }
    static Vec3d end(EntityPlayer p,double range,boolean fluids){
        Vec3d eye=p.getPositionEyes(1),to=eye.add(p.getLookVec().scale(range));
        RayTraceResult hit=p.world.rayTraceBlocks(eye,to,fluids,!fluids,false);
        return hit==null?to:hit.hitVec.subtract(p.getLookVec().scale(.08));
    }
    static EntityLivingBase pointed(EntityPlayer p,Vec3d to){
        Vec3d eye=p.getPositionEyes(1);
        AxisAlignedBB lane=new AxisAlignedBB(eye.x,eye.y,eye.z,to.x,to.y,to.z).grow(1);
        EntityLivingBase target=null;double nearest=eye.distanceTo(to);
        for(EntityLivingBase e:p.world.getEntitiesWithinAABB(EntityLivingBase.class,lane)){
            if(e==p||!e.isEntityAlive()||!e.canBeCollidedWith()||e==p.getRidingEntity())continue;
            RayTraceResult hit=e.getEntityBoundingBox().grow(.13).calculateIntercept(eye,to);
            if(hit==null)continue;
            double distance=eye.distanceTo(hit.hitVec);
            if(distance<nearest&&p.canEntityBeSeen(e)){nearest=distance;target=e;}
        }
        return target;
    }
    static void command(EntityPlayer p){
        boolean cancel=p.isSneaking();
        EntityLivingBase target=cancel?null:pointed(p,end(p,32,false));
        if(!cancel&&(target==null||!valid(p,target))){
            p.sendStatusMessage(new TextComponentString("Aim at a target or sneak to recall followers"),true);return;
        }
        int count=0;
        for(EntityLiving e:p.world.getEntitiesWithinAABB(EntityLiving.class,p.getEntityBoundingBox().grow(32))){
            if(e.isEntityAlive()&&follows(e,p)){
                e.setAttackTarget(target);
                if(cancel)e.setRevengeTarget(null);
                count++;
            }
        }
        p.sendStatusMessage(new TextComponentString((cancel?"Orders cleared: ":"Followers ordered: ")+count),true);
        p.world.playSound(null,p.getPosition(),SoundEvents.BLOCK_NOTE_CHIME,SoundCategory.PLAYERS,.65f,cancel?.7f:1.3f);
    }
    static void fish(EntityPlayer p,ItemStack stack){
        Vec3d eye=p.getPositionEyes(1);
        RayTraceResult hit=p.world.rayTraceBlocks(eye,eye.add(p.getLookVec().scale(5)),true,false,false);
        if(hit==null||p.world.getBlockState(hit.getBlockPos()).getMaterial()!=Material.WATER)return;
        Vec3d v=hit.hitVec;
        WorldServer w=(WorldServer)p.world;
        w.spawnParticle(EnumParticleTypes.WATER_SPLASH,v.x,v.y,v.z,24,.25,.18,.25,.08);
        w.playSound(null,p.getPosition(),SoundEvents.ENTITY_PLAYER_SPLASH,SoundCategory.PLAYERS,.6f,1);
        if(p.getRNG().nextFloat()<.27f){
            ItemStack fish=new ItemStack(Items.FISH,1,p.getRNG().nextInt(4)==0?1:0);
            if(!p.inventory.addItemStackToInventory(fish))p.dropItem(fish,false);
        }
        stack.damageItem(1,p);p.getCooldownTracker().setCooldown(stack.getItem(),25);
    }
    static void relic(EntityPlayer p,Gear g,ItemStack stack){
        WorldServer w=(WorldServer)p.world;
        boolean mace=g.is("SauronMace"),whip=g.is("BalrogWhip");
        if(!mace&&!whip&&!g.is("GandalfStaffWhite"))return;
        Vec3d at=p.getPositionVector().add(0,.8,0);
        if(!mace){
            Vec3d eye=p.getPositionEyes(1);
            at=end(p,whip?16:36,false);
            EntityLivingBase victim=pointed(p,at);
            if(victim!=null)at=victim.getPositionVector().add(0,victim.height*.5,0);
            int steps=(int)(eye.distanceTo(at)*2)+1;
            for(int i=1;i<=steps;i++){
                double f=(double)i/steps;
                Vec3d v=eye.add(at.subtract(eye).scale(f)).add(0,whip?.45*Math.sin(f*9):0,0);
                w.spawnParticle(whip?EnumParticleTypes.FLAME:EnumParticleTypes.END_ROD,v.x,v.y,v.z,3,.04,.04,.04,.015);
            }
        }
        burst(p,w,at,mace?6:whip?1.65:3.6,mace?12:whip?8:11,mace?0:4,
            mace?EnumParticleTypes.EXPLOSION_NORMAL:whip?EnumParticleTypes.FLAME:EnumParticleTypes.END_ROD);
        w.playSound(null,p.getPosition(),mace?SoundEvents.BLOCK_ANVIL_LAND:SoundEvents.ENTITY_GHAST_SHOOT,SoundCategory.PLAYERS,.85f,.85f);
        p.getCooldownTracker().setCooldown(g.item,whip?25:60);stack.damageItem(1,p);
    }
}
