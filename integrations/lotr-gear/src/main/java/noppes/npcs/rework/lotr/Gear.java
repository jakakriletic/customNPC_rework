package noppes.npcs.rework.lotr;

import java.io.*;
import java.util.*;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.*;
import net.minecraft.util.*;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.*;
import net.minecraftforge.fml.relauncher.*;

@Mod.EventBusSubscriber(modid="customnpcs")
public final class Gear {
    public static final Map<String,Gear> all=new LinkedHashMap<>();
    private static final Map<Item,Gear> index=new IdentityHashMap<>();
    static final CreativeTabs tab=new CreativeTabs("rework_lotr"){
        public ItemStack createIcon(){return new ItemStack(all.get("anduril").item);}
        @SideOnly(Side.CLIENT) public String getTranslationKey(){return "LOTR - Middle-earth";}
    };
    public final String id,kind,title;
    final int uses,enchant,draw;
    final float damage,factor;
    final boolean big,glow,poison,frost;
    public final Item item;
    Gear(String[] v){
        id=v[0];kind=v[1];title=v[2];uses=Integer.parseInt(v[3]);damage=Float.parseFloat(v[4]);
        enchant=Integer.parseInt(v[5]);draw=Integer.parseInt(v[6]);factor=Float.parseFloat(v[7]);
        big=v[8].equals("1");glow=v[9].equals("1");poison=id.endsWith("_poisoned");frost=id.startsWith("ice_");
        switch(kind){
            case "Bow":case "Crossbow":case "Blowgun":case "Sling":item=new Launcher(this);break;
            case "ArrowPoisoned":item=new Shot.PoisonArrow(this);break;
            case "Dart":case "CrossbowBolt":case "Pebble":case "FirePot":case "ThrowingAxe":item=new Shot.Supply(this);break;
            default:item=new Blade(this);
        }
        item.setRegistryName("customnpcs","lotr/"+id);
        item.setTranslationKey("rework.lotr."+id).setCreativeTab(tab);
    }
    public static Gear of(ItemStack stack){return stack.isEmpty()?null:index.get(stack.getItem());}
    static ItemStack one(String id){return new ItemStack(all.get(id).item);}
    @SubscribeEvent public static void register(RegistryEvent.Register<Item> e){
        try(BufferedReader in=new BufferedReader(new InputStreamReader(
            Gear.class.getResourceAsStream("/assets/customnpcs/lotr/catalog.tsv"),"UTF-8"))){
            String line;
            while((line=in.readLine())!=null){
                Gear gear=new Gear(line.split("\\t"));
                if(all.put(gear.id,gear)!=null)throw new IllegalStateException(gear.id);
                index.put(gear.item,gear);
                e.getRegistry().register(gear.item);
            }
        }catch(IOException ex){throw new IllegalStateException(ex);}
        Armor.register(e);
        Shield.register(e);
    }
    @SubscribeEvent public static void entities(RegistryEvent.Register<EntityEntry> e){
        e.getRegistry().register(EntityEntryBuilder.<Shot>create().entity(Shot.class)
            .id(new ResourceLocation("customnpcs","lotr_shot"),3715).name("rework_lotr_shot")
            .tracker(80,2,true).build());
    }
    double reach(){
        switch(kind){
            case "Lance":case "Pike":return 5.65;
            case "PolearmLong":return 5.1;
            case "Spear":case "Trident":case "Polearm":return 4.35;
            default:return 3;
        }
    }
    double speed(){
        switch(kind){
            case "Dagger":case "Sting":return 3;
            case "Axe":case "Battleaxe":case "Hammer":case "SauronMace":return 1;
            case "Lance":case "Pike":case "PolearmLong":return 1.15;
            case "Trident":case "Polearm":case "Spear":return 1.35;
            default:return 1.7;
        }
    }
    boolean is(String type){return kind.equals(type);}
    String tip(){
        switch(kind){
            case "Bow":return "Arrows  /  "+draw/20f+"s draw";
            case "Crossbow":return "Hold to load a bolt, click again to fire";
            case "Blowgun":return "Hold briefly, release to fire a dart";
            case "Sling":return "Right click with pebbles in your inventory";
            case "Spear":return "Hold to throw  /  Recover after impact";
            case "ThrowingAxe":return "Right click to throw  /  Recover after impact";
            case "Trident":return "Charge and release over water to fish";
            case "Lance":return "Mounted charge bonus";
            case "Hammer":return "Heavy knockback";
            case "Battleaxe":case "Axe":return "Chops wood";
            case "SauronMace":return "Hold to unleash a shockwave";
            case "GandalfStaffWhite":return "Hold to call a burst of white fire";
            case "BalrogWhip":return "Hold for a fiery lash";
            case "CommandSword":return "Right click to direct followers  /  Sneak to recall";
            case "FirePot":case "Pebble":return "Right click to throw";
            default:return "";
        }
    }
}
