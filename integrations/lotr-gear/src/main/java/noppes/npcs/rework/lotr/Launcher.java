package noppes.npcs.rework.lotr;

import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.*;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.init.*;
import net.minecraft.item.*;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.*;
import net.minecraft.world.World;
import net.minecraftforge.event.ForgeEventFactory;

final class Launcher extends ItemBow {
    static final String LOAD="ReworkBolt";
    final Gear g;
    Launcher(Gear g){this.g=g;setMaxDamage(g.uses);}
    @Override public String getItemStackDisplayName(ItemStack s){return g.title;}
    @Override public int getItemEnchantability(){return g.enchant;}
    @Override public boolean getIsRepairable(ItemStack s,ItemStack other){
        return other.getItem()==(g.is("Sling")?Items.LEATHER:g.is("Blowgun")?Items.REEDS:g.is("Bow")?Items.STRING:Items.IRON_INGOT);
    }
    static boolean loaded(ItemStack bow){return bow.hasTagCompound()&&bow.getTagCompound().hasKey(LOAD,10);}
    boolean accepts(ItemStack ammo){
        if(ammo.isEmpty())return false;
        if(g.is("Bow"))return ammo.getItem() instanceof ItemArrow;
        Gear a=Gear.of(ammo);
        return a!=null && a.is(g.is("Crossbow")?"CrossbowBolt":g.is("Sling")?"Pebble":"Dart");
    }
    private ItemStack find(EntityPlayer p){
        if(accepts(p.getHeldItemOffhand()))return p.getHeldItemOffhand();
        for(int i=0;i<p.inventory.mainInventory.size();i++){
            ItemStack s=p.inventory.mainInventory.get(i);
            if(accepts(s))return s;
        }
        return ItemStack.EMPTY;
    }
    private ItemStack fallback(){
        if(g.is("Bow"))return new ItemStack(Items.ARROW);
        return Gear.one(g.is("Crossbow")?"crossbow_bolt":g.is("Sling")?"pebble":"tauredain_dart");
    }
    private boolean free(EntityPlayer p,ItemStack stack){
        return p.capabilities.isCreativeMode || (g.is("Bow")&&EnchantmentHelper.getEnchantmentLevel(Enchantments.INFINITY,stack)>0);
    }
    @Override public ActionResult<ItemStack> onItemRightClick(World w,EntityPlayer p,EnumHand h){
        ItemStack stack=p.getHeldItem(h);
        if(g.is("Crossbow")&&loaded(stack)){
            if(!w.isRemote){
                ItemStack bolt=new ItemStack(stack.getTagCompound().getCompoundTag(LOAD));
                if(!accepts(bolt)||fire(p,stack,bolt,1,!stack.getTagCompound().getBoolean("ReworkPaid")))
                    {stack.removeSubCompound(LOAD);stack.removeSubCompound("ReworkPaid");}
            }
        }else{
            ItemStack ammo=find(p);
            boolean valid=!ammo.isEmpty()||free(p,stack);
            if(g.is("Bow")){
                ActionResult<ItemStack> hook=ForgeEventFactory.onArrowNock(stack,w,p,h,valid);
                if(hook!=null)return hook;
            }
            if(!valid){
                if(!w.isRemote)p.sendStatusMessage(new net.minecraft.util.text.TextComponentString("Requires "+fallback().getDisplayName()),true);
                return new ActionResult<>(EnumActionResult.FAIL,stack);
            }
            if(g.is("Sling")){
                if(!w.isRemote&&fire(p,stack,ammo.isEmpty()?fallback():ammo,1,true)&&!p.capabilities.isCreativeMode)ammo.shrink(1);
            }else p.setActiveHand(h);
        }
        return new ActionResult<>(EnumActionResult.SUCCESS,stack);
    }
    @Override public boolean canContinueUsing(ItemStack a,ItemStack b){
        return g.is("Crossbow")&&a.getItem()==b.getItem()||super.canContinueUsing(a,b);
    }
    @Override public void onUsingTick(ItemStack stack,EntityLivingBase user,int left){
        if(!g.is("Crossbow")||!(user instanceof EntityPlayer)||user.world.isRemote||loaded(stack))return;
        if(getMaxItemUseDuration(stack)-left>=g.draw){
            load((EntityPlayer)user,stack);
        }
    }
    private void load(EntityPlayer p,ItemStack stack){
        if(loaded(stack))return;
        ItemStack ammo=find(p);
        if(ammo.isEmpty()&&!p.capabilities.isCreativeMode)return;
        ItemStack bolt=ammo.isEmpty()?fallback():ammo.copy();bolt.setCount(1);
        stack.setTagInfo(LOAD,bolt.writeToNBT(new NBTTagCompound()));
        stack.getTagCompound().setBoolean("ReworkPaid",!p.capabilities.isCreativeMode);
        if(!p.capabilities.isCreativeMode)ammo.shrink(1);
        p.inventory.markDirty();
        p.world.playSound(null,p.getPosition(),SoundEvents.BLOCK_TRIPWIRE_CLICK_ON,SoundCategory.PLAYERS,.75f,.6f);
    }
    @Override public void onPlayerStoppedUsing(ItemStack stack,World w,EntityLivingBase user,int left){
        if(!(user instanceof EntityPlayer)||w.isRemote)return;
        EntityPlayer p=(EntityPlayer)user;
        int time=getMaxItemUseDuration(stack)-left;
        if(g.is("Crossbow")){if(time>=g.draw)load(p,stack);return;}
        ItemStack ammo=find(p);
        boolean valid=free(p,stack)||!ammo.isEmpty();
        if(g.is("Bow"))time=ForgeEventFactory.onArrowLoose(stack,w,p,time,valid);
        if(!valid||time<1)return;
        float draw=ItemBow.getArrowVelocity(time*20/g.draw);
        if(draw<.1f)return;
        if(ammo.isEmpty())ammo=fallback();
        boolean infinite=p.capabilities.isCreativeMode || (ammo.getItem() instanceof ItemArrow&&((ItemArrow)ammo.getItem()).isInfinite(ammo,stack,p));
        if(fire(p,stack,ammo,draw,infinite)&&!infinite)ammo.shrink(1);
    }
    private boolean fire(EntityPlayer p,ItemStack stack,ItemStack ammo,float draw,boolean infinite){
        boolean bow=g.is("Bow"),cross=g.is("Crossbow");
        EntityArrow a=bow?((ItemArrow)ammo.getItem()).createArrow(p.world,ammo,p):new Shot(p,ammo);
        // LOTR applies the bow/crossbow factor to the launch speed (LOTRItemBow.getLaunchSpeedFactor), so better
        // bows shoot further; arrow damage grows with speed. Crossbow bolts also keep it as a damage factor.
        a.shoot(p,p.rotationPitch,p.rotationYaw,0,draw*(bow?3:cross?3.25f:2.1f)*g.factor,1);
        if(!bow)a.setDamage(cross?2.75*g.factor:1.3);
        if(draw>=1&&(bow||cross))a.setIsCritical(true);
        int power=EnchantmentHelper.getEnchantmentLevel(Enchantments.POWER,stack);
        if(power>0)a.setDamage(a.getDamage()+power*.5+.5);
        a.setKnockbackStrength(EnchantmentHelper.getEnchantmentLevel(Enchantments.PUNCH,stack));
        if(EnchantmentHelper.getEnchantmentLevel(Enchantments.FLAME,stack)>0)a.setFire(100);
        if(g.frost)a.addTag(Blade.FROST_TAG);
        a.pickupStatus=infinite?EntityArrow.PickupStatus.CREATIVE_ONLY:EntityArrow.PickupStatus.ALLOWED;
        if(!p.world.spawnEntity(a))return false;
        stack.damageItem(1,p);Shot.sound(p);
        if(!bow)p.getCooldownTracker().setCooldown(this,cross?10:5);
        return true;
    }
}
