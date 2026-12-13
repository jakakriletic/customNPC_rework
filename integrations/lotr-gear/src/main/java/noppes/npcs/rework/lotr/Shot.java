package noppes.npcs.rework.lotr;

import net.minecraft.entity.*;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.init.*;
import net.minecraft.item.*;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.*;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.*;
import net.minecraft.util.math.*;
import net.minecraft.world.*;

public final class Shot extends EntityArrow {
    private static final DataParameter<ItemStack> PAYLOAD=EntityDataManager.createKey(Shot.class,DataSerializers.ITEM_STACK);
    boolean still(){return inGround;}
    public Shot(World w){super(w);}
    Shot(EntityLivingBase owner,ItemStack original){
        super(owner.world,owner);
        ItemStack unit=original.copy();unit.setCount(1);dataManager.set(PAYLOAD,unit);
    }
    @Override protected void entityInit(){super.entityInit();dataManager.register(PAYLOAD,ItemStack.EMPTY);}
    @Override protected ItemStack getArrowStack(){return dataManager.get(PAYLOAD).copy();}
    @Override public void writeEntityToNBT(NBTTagCompound tag){
        super.writeEntityToNBT(tag);tag.setTag("Gear",getArrowStack().writeToNBT(new NBTTagCompound()));
    }
    @Override public void readEntityFromNBT(NBTTagCompound tag){
        super.readEntityFromNBT(tag);dataManager.set(PAYLOAD,new ItemStack(tag.getCompoundTag("Gear")));
    }
    @Override protected void arrowHit(EntityLivingBase target){
        super.arrowHit(target);
        Gear g=Gear.of(getArrowStack());
        if(world.isRemote||g==null)return;
        if(g.poison)poison(target);
        if(g.frost)frost(target);
        if((g.is("Spear")||g.is("ThrowingAxe"))&&pickupStatus==PickupStatus.ALLOWED){
            pickupStatus=PickupStatus.DISALLOWED;
            entityDropItem(getArrowStack(),.15f);
        }
    }
    @Override protected void onHit(RayTraceResult hit){
        Gear g=Gear.of(getArrowStack());
        if(g!=null&&g.is("FirePot")){
            if(!world.isRemote){
                Vec3d at=hit.hitVec;
                if(at==null)at=getPositionVector();
                Effects.burst(shootingEntity,world,at,3,5,4,EnumParticleTypes.FLAME);
                world.playSound(null,new BlockPos(at),SoundEvents.ENTITY_SPLASH_POTION_BREAK,SoundCategory.PLAYERS,.8f,.8f);
                setDead();
            }
            return;
        }
        super.onHit(hit);
        if(g!=null&&g.is("Pebble")&&inGround)setDead();
    }
    /** Ice Uruk gear: Slowness II for 3 s and a brief Mining Fatigue, like being caught in frost. */
    static void frost(EntityLivingBase target){
        target.addPotionEffect(new net.minecraft.potion.PotionEffect(net.minecraft.init.MobEffects.SLOWNESS,60,1));
        target.addPotionEffect(new net.minecraft.potion.PotionEffect(net.minecraft.init.MobEffects.MINING_FATIGUE,40,0));
    }
    static void poison(EntityLivingBase target){
        if(!target.world.isRemote)target.addPotionEffect(new PotionEffect(MobEffects.POISON,80,0));
    }
    static void sound(EntityPlayer p){
        p.world.playSound(null,p.getPosition(),SoundEvents.ENTITY_ARROW_SHOOT,SoundCategory.PLAYERS,.8f,.94f+p.getRNG().nextFloat()*.16f);
    }
    static void toss(EntityPlayer p,ItemStack stack,Gear g,float draw){
        if(p.world.isRemote||stack.isEmpty())return;
        boolean gear=g.is("Spear")||g.is("ThrowingAxe");
        Shot obj=new Shot(p,stack);
        obj.shoot(p,p.rotationPitch,p.rotationYaw,0,gear?2.45f*draw:1.45f,1);
        obj.setDamage(gear?g.damage*.55:1.25);
        obj.setIsCritical(gear&&draw>=1);
        obj.pickupStatus=gear&&!p.capabilities.isCreativeMode?PickupStatus.ALLOWED:PickupStatus.DISALLOWED;
        if(gear){
            ItemStack copy=obj.getArrowStack();
            if(!p.capabilities.isCreativeMode)copy.damageItem(1,p);
            if(copy.isEmpty())obj.pickupStatus=PickupStatus.DISALLOWED;
            else obj.dataManager.set(PAYLOAD,copy);
            if(net.minecraft.enchantment.EnchantmentHelper.getEnchantmentLevel(Enchantments.FIRE_ASPECT,stack)>0)obj.setFire(80);
        }
        if(p.world.spawnEntity(obj)){
            p.getCooldownTracker().setCooldown(g.item,gear?10:6);
            if(!p.capabilities.isCreativeMode)stack.shrink(1);
            sound(p);
        }
    }
    static class PoisonArrow extends ItemArrow {
        final Gear g;
        PoisonArrow(Gear g){this.g=g;}
        @Override public String getItemStackDisplayName(ItemStack stack){return g.title;}
        @Override public EntityArrow createArrow(World w,ItemStack ammo,EntityLivingBase owner){return new Shot(owner,ammo);}
    }
    static class Supply extends Item {
        final Gear g;
        Supply(Gear g){
            this.g=g;
            if(g.is("ThrowingAxe")){setMaxStackSize(1);setMaxDamage(g.uses);}
            if(g.is("FirePot"))setMaxStackSize(16);
        }
        @Override public String getItemStackDisplayName(ItemStack stack){return g.title;}
        @Override public ActionResult<ItemStack> onItemRightClick(World w,EntityPlayer p,EnumHand hand){
            ItemStack stack=p.getHeldItem(hand);
            if(!g.is("ThrowingAxe")&&!g.is("FirePot")&&!g.is("Pebble"))return super.onItemRightClick(w,p,hand);
            toss(p,stack,g,1);
            return new ActionResult<>(EnumActionResult.SUCCESS,stack);
        }
    }
}
