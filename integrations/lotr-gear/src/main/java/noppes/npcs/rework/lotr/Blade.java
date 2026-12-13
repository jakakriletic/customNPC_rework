package noppes.npcs.rework.lotr;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.*;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.player.*;
import net.minecraft.init.*;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.*;
import net.minecraft.util.*;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

@Mod.EventBusSubscriber(modid="customnpcs")
public final class Blade extends ItemSword {
    private final Gear g;
    Blade(Gear gear){
        super(ToolMaterial.IRON);g=gear;
        setMaxDamage(g.uses);
        if(axe())setHarvestLevel("axe",2);
    }
    private boolean axe(){return g.is("Battleaxe")||g.is("Axe");}
    @Override public String getItemStackDisplayName(ItemStack stack){return g.title;}
    @Override public float getAttackDamage(){return Math.max(0,g.damage-1);}
    @Override public int getItemEnchantability(){return g.enchant;}
    @Override public Multimap<String,AttributeModifier> getItemAttributeModifiers(EntityEquipmentSlot slot){
        Multimap<String,AttributeModifier> out=HashMultimap.create();
        if(slot==EntityEquipmentSlot.MAINHAND){
            out.put(SharedMonsterAttributes.ATTACK_DAMAGE.getName(),new AttributeModifier(ATTACK_DAMAGE_MODIFIER,"Rework damage",g.damage-1,0));
            out.put(SharedMonsterAttributes.ATTACK_SPEED.getName(),new AttributeModifier(ATTACK_SPEED_MODIFIER,"Rework speed",g.speed()-4,0));
        }
        return out;
    }
    @Override public float getDestroySpeed(ItemStack s,IBlockState b){
        Material m=b.getMaterial();
        if(axe()&&(m==Material.WOOD||m==Material.GOURD||m==Material.PLANTS))return 7;
        return super.getDestroySpeed(s,b);
    }
    @Override public boolean canDisableShield(ItemStack stack,ItemStack shield,EntityLivingBase target,EntityLivingBase owner){return axe();}
    @Override public boolean hitEntity(ItemStack s,EntityLivingBase e,EntityLivingBase user){
        if(!user.world.isRemote){
            if(g.poison)Shot.poison(e);
            if(g.frost)Shot.frost(e);
            if(g.is("BalrogWhip"))e.setFire(4);
            if(g.is("Hammer")||g.is("SauronMace"))e.knockBack(user,.6f,user.posX-e.posX,user.posZ-e.posZ);
        }
        return super.hitEntity(s,e,user);
    }
    static final String FROST_TAG="rework_lotr_frost";
    /** Arrows and bolts shot from Ice Uruk launchers carry the frost of their bow. */
    @SubscribeEvent public static void frostShot(LivingHurtEvent event){
        Entity shot=event.getSource().getImmediateSource();
        if(shot!=null&&!shot.world.isRemote&&shot.getTags().contains(FROST_TAG))Shot.frost(event.getEntityLiving());
    }
    @SubscribeEvent public static void charge(LivingHurtEvent event){
        Entity attacker=event.getSource().getImmediateSource();
        if(!(attacker instanceof EntityLivingBase)||!attacker.isRiding()||event.getSource().isMagicDamage())return;
        Gear held=Gear.of(((EntityLivingBase)attacker).getHeldItemMainhand());
        if(held==null||!held.is("Lance"))return;
        Entity mount=attacker.getRidingEntity();
        double v=Math.hypot(mount.posX-mount.prevPosX,mount.posZ-mount.prevPosZ);
        event.setAmount(event.getAmount()*(float)(1+Math.min(1.25,2.4*v)));
    }
    @Override public int getMaxItemUseDuration(ItemStack s){
        switch(g.kind){
            case "Spear":case "Trident":return 72000;
            case "BalrogWhip":return 20;
            case "SauronMace":case "GandalfStaffWhite":return 40;
            default:return 0;
        }
    }
    @Override public EnumAction getItemUseAction(ItemStack stack){return getMaxItemUseDuration(stack)>0?EnumAction.BOW:EnumAction.NONE;}
    @Override public ActionResult<ItemStack> onItemRightClick(World w,EntityPlayer p,EnumHand hand){
        ItemStack s=p.getHeldItem(hand);
        if(g.is("CommandSword")){
            if(!w.isRemote)Effects.command(p);
        }else if(getMaxItemUseDuration(s)>0)p.setActiveHand(hand);
        else return super.onItemRightClick(w,p,hand);
        return new ActionResult<>(EnumActionResult.SUCCESS,s);
    }
    @Override public void onPlayerStoppedUsing(ItemStack s,World w,EntityLivingBase user,int left){
        if(!(user instanceof EntityPlayer)||w.isRemote)return;
        EntityPlayer p=(EntityPlayer)user;
        int ticks=getMaxItemUseDuration(s)-left;
        if(g.is("Spear")&&ticks>=3)Shot.toss(p,s,g,ItemBow.getArrowVelocity(ticks));
        if(g.is("Trident")&&ticks>=10)Effects.fish(p,s);
    }
    @Override public ItemStack onItemUseFinish(ItemStack s,World w,EntityLivingBase user){
        if(!w.isRemote&&user instanceof EntityPlayer)Effects.relic((EntityPlayer)user,g,s);
        return s;
    }
}
