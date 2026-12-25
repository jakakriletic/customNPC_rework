package noppes.npcs.rework.lotr;

import java.util.*;
import javax.vecmath.Matrix4f;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.block.model.*;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.entity.*;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.*;
import net.minecraft.util.math.*;
import net.minecraft.world.World;
import net.minecraftforge.client.event.*;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.apache.commons.lang3.tuple.Pair;

@Mod.EventBusSubscriber(modid="customnpcs",value=Side.CLIENT)
public final class GearClient {
    static ModelResourceLocation key(Gear g,String tail){
        return new ModelResourceLocation("customnpcs:lotr/"+g.id+tail,"inventory");
    }
    private static List<String> variants(Gear g){
        List<String> suffixes=new ArrayList<>();
        if(g.big)suffixes.add("_hand");
        if(g.glow){
            suffixes.add("_glow");
            if(g.big)suffixes.add("_glow_hand");
        }
        if(g.is("Bow")||g.is("Crossbow"))
            for(int i=0;i<3;i++)suffixes.add("_pull_"+i+(g.big?"_hand":""));
        return suffixes;
    }
    @SubscribeEvent public static void models(ModelRegistryEvent event){
        for(Gear g:Gear.all.values()){
            ModelLoader.setCustomModelResourceLocation(g.item,0,key(g,""));
            for(String suffix:variants(g))ModelBakery.registerItemVariants(g.item,key(g,suffix));
        }
        for(Armor a:Armor.all.values())
            ModelLoader.setCustomModelResourceLocation(a,0,new ModelResourceLocation("customnpcs:lotr/"+a.id,"inventory"));
        ShieldRenderer shields=new ShieldRenderer();
        for(Shield s:Shield.all.values()){
            ModelLoader.setCustomModelResourceLocation(s,0,new ModelResourceLocation("customnpcs:lotr/"+s.id,"inventory"));
            s.setTileEntityItemStackRenderer(shields);
        }
        RenderingRegistry.registerEntityRenderingHandler(Shot.class,Renderer::new);
    }
    @SubscribeEvent public static void bake(ModelBakeEvent event){
        List<String> missing=new ArrayList<>();
        for(Gear g:Gear.all.values()){
            if(variants(g).isEmpty())continue;
            Map<String,IBakedModel> found=new HashMap<>();
            found.put("",event.getModelRegistry().getObject(key(g,"")));
            for(String suffix:variants(g))found.put(suffix,event.getModelRegistry().getObject(key(g,suffix)));
            // Resources can be reloaded while the registry lacks an item (seen when leaving a server): an exception here makes the game drop all resource packs.
            if(found.containsValue(null)){missing.add(g.id);continue;}
            event.getModelRegistry().putObject(key(g,""),new Dual(g,found,""));
        }
        if(!missing.isEmpty())net.minecraftforge.fml.common.FMLLog.log.warn("CustomNPCs: LOTR models missing, left as they are: {}",missing);
    }
    private static final Map<EntityLivingBase,Integer> watch=new WeakHashMap<>();
    static boolean danger(EntityLivingBase user){
        int value=watch.getOrDefault(user,-1);
        if((value>>1)!=user.ticksExisted/8){
            boolean threat=false;
            for(EntityLiving e:user.world.getEntitiesWithinAABB(EntityLiving.class,user.getEntityBoundingBox().grow(15))){
                if(e!=user&&e.isEntityAlive()&&!user.isOnSameTeam(e)&&(e instanceof IMob||e.getAttackTarget()==user)){
                    threat=true;break;
                }
            }
            value=(user.ticksExisted/8)*2+(threat?1:0);
            watch.put(user,value);
        }
        return (value&1)==1;
    }
    /** GUI uses the small icon. A held stack uses the artist's 32/48px sprite. */
    static final class Dual implements IBakedModel {
        final Gear g;
        final Map<String,IBakedModel> models;
        final IBakedModel icon,held;
        final Map<String,Dual> states=new HashMap<>();
        Dual(Gear gear,Map<String,IBakedModel> found,String suffix){
            g=gear;models=found;
            icon=found.getOrDefault(suffix,found.get(""));
            held=found.getOrDefault(suffix+"_hand",icon);
        }
        final ItemOverrideList overrides=new ItemOverrideList(Collections.emptyList()){
            @Override public IBakedModel handleItemState(IBakedModel orig,ItemStack stack,World world,EntityLivingBase actor){return state(stack,actor);}
        };
        IBakedModel state(ItemStack stack,EntityLivingBase actor){
            String suffix="";
            if(g.glow&&actor!=null&&danger(actor))suffix="_glow";
            if(g.is("Crossbow")&&Launcher.loaded(stack))suffix="_pull_2";
            else if((g.is("Bow")||g.is("Crossbow"))&&actor!=null&&actor.isHandActive()&&actor.getActiveItemStack()==stack){
                float draw=(float)actor.getItemInUseMaxCount()/g.draw;
                suffix="_pull_"+(draw>=.9f?2:draw>=.55f?1:0);
            }
            return suffix.isEmpty()?this:states.computeIfAbsent(suffix,k->new Dual(g,models,k));
        }
        @Override public Pair<? extends IBakedModel,Matrix4f> handlePerspective(TransformType view){
            switch(view){
                case FIRST_PERSON_LEFT_HAND:case FIRST_PERSON_RIGHT_HAND:
                case THIRD_PERSON_LEFT_HAND:case THIRD_PERSON_RIGHT_HAND:
                    return held.handlePerspective(view);
                default:return icon.handlePerspective(view);
            }
        }
        @Override public List<BakedQuad> getQuads(IBlockState state,EnumFacing face,long seed){return icon.getQuads(state,face,seed);}
        @Override public boolean isAmbientOcclusion(){return icon.isAmbientOcclusion();}
        @Override public boolean isGui3d(){return icon.isGui3d();}
        @Override public boolean isBuiltInRenderer(){return false;}
        @Override public TextureAtlasSprite getParticleTexture(){return icon.getParticleTexture();}
        @Override public ItemOverrideList getOverrides(){return overrides;}
    }
    @SubscribeEvent public static void info(ItemTooltipEvent e){
        Gear g=Gear.of(e.getItemStack());
        List<String> t=e.getToolTip();
        if(g==null){
            if(e.getItemStack().getItem() instanceof Armor||e.getItemStack().getItem() instanceof Shield){
                if(String.valueOf(e.getItemStack().getItem().getRegistryName()).startsWith("customnpcs:lotr/ice_")
                        ||String.valueOf(e.getItemStack().getItem().getRegistryName()).equals("customnpcs:lotr/shield_ice_uruk"))t.add("§bForged in ice");
                t.add("§8LOTR  /  CustomNPCs Rework");
            }
            return;
        }
        if(g.is("Crossbow")&&Launcher.loaded(e.getItemStack()))t.add("§aLoaded");
        if(!g.tip().isEmpty())t.add("§7"+g.tip());
        if(g.glow)t.add("§bGlows near hostile mobs");
        if(g.reach()>3)t.add("§7Reach: "+g.reach());
        if(g.poison)t.add("§2Poison");
        if(g.frost)t.add("§bFrost: slows on hit");
        t.add("§8LOTR  /  CustomNPCs Rework");
    }
    // Extended attacks still go through vanilla's attack packet and server checks.
    @SubscribeEvent public static void reach(MouseEvent event){
        Minecraft mc=Minecraft.getMinecraft();
        EntityPlayer p=mc.player;
        if(!event.isButtonstate()||p==null||p.isSpectator()||p.isHandActive()||mc.currentScreen!=null||
            !mc.inGameHasFocus||!mc.gameSettings.keyBindAttack.isActiveAndMatches(event.getButton()-100))return;
        Gear g=Gear.of(p.getHeldItemMainhand());
        if(g==null||g.reach()<=3||mc.objectMouseOver!=null&&mc.objectMouseOver.entityHit!=null)return;
        EntityLivingBase e=Effects.pointed(p,Effects.end(p,g.reach(),false));
        if(e!=null&&p.getDistanceSq(e)<36){
            mc.playerController.attackEntity(p,e);p.swingArm(EnumHand.MAIN_HAND);event.setCanceled(true);
        }
    }
    static final class Renderer extends Render<Shot> {
        Renderer(RenderManager manager){super(manager);}
        @Override protected ResourceLocation getEntityTexture(Shot e){return TextureMap.LOCATION_BLOCKS_TEXTURE;}
        @Override public void doRender(Shot entity,double x,double y,double z,float yaw,float dt){
            ItemStack stack=entity.getArrowStack();
            Gear g=Gear.of(stack);
            if(g==null)return;
            GlStateManager.pushMatrix();
            try{
                GlStateManager.translate(x,y,z);
                GlStateManager.rotate(entity.prevRotationYaw+(entity.rotationYaw-entity.prevRotationYaw)*dt-90,0,1,0);
                GlStateManager.rotate(entity.prevRotationPitch+(entity.rotationPitch-entity.prevRotationPitch)*dt-45,0,0,1);
                if(g.is("ThrowingAxe")&&!entity.still())GlStateManager.rotate((entity.ticksExisted+dt)*-38,0,0,1);
                float scale=g.is("Spear")?1.65f:g.is("ThrowingAxe")?.93f:.68f;
                GlStateManager.scale(scale,scale,scale);
                Minecraft.getMinecraft().getRenderItem().renderItem(stack,TransformType.NONE);
            }finally{GlStateManager.popMatrix();}
            super.doRender(entity,x,y,z,yaw,dt);
        }
    }
}
