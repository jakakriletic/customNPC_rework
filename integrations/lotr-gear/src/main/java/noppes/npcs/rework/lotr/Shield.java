package noppes.npcs.rework.lotr;

import java.io.*;
import java.util.*;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.*;
import net.minecraftforge.event.RegistryEvent;

/** Middle-earth faction shields (shields.tsv): vanilla shield behaviour, LOTR shield art. */
public final class Shield extends ItemShield {
    public static final Map<String,Shield> all=new LinkedHashMap<>();
    public final String id,title;
    Shield(String[] v){
        id=v[0];title=v[1];
        setMaxDamage(id.equals("shield_ice_uruk")?560:420);
        setRegistryName("customnpcs","lotr/"+id);
        setTranslationKey("rework.lotr."+id).setCreativeTab(Gear.tab);
    }
    @Override public String getItemStackDisplayName(ItemStack stack){return title;}
    @Override public boolean isShield(ItemStack stack,EntityLivingBase entity){return true;}
    @Override public boolean getIsRepairable(ItemStack toRepair,ItemStack repair){return false;}
    static void register(RegistryEvent.Register<Item> e){
        try(BufferedReader in=new BufferedReader(new InputStreamReader(
            Shield.class.getResourceAsStream("/assets/customnpcs/lotr/shields.tsv"),"UTF-8"))){
            String line;
            while((line=in.readLine())!=null){
                if(line.isEmpty())continue;
                Shield s=new Shield(line.split("\\t"));
                if(all.put(s.id,s)!=null)throw new IllegalStateException(s.id);
                e.getRegistry().register(s);
            }
        }catch(IOException ex){throw new IllegalStateException(ex);}
    }
}
