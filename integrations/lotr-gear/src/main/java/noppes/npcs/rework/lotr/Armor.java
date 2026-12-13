package noppes.npcs.rework.lotr;

import java.io.*;
import java.util.*;
import net.minecraft.entity.Entity;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.*;
import net.minecraftforge.common.util.EnumHelper;
import net.minecraftforge.event.RegistryEvent;

/** LOTR armour pieces (armor.tsv from generate.py), worn by players and CustomNPCs like vanilla armour. */
public final class Armor extends ItemArmor {
    public static final Map<String,Armor> all=new LinkedHashMap<>();
    private static final Map<String,ArmorMaterial> materials=new HashMap<>();
    public final String id,title,layer;
    private final int enchant;
    Armor(String[] v,ArmorMaterial material,EntityEquipmentSlot slot){
        super(material,0,slot);
        id=v[0];title=v[2];enchant=Integer.parseInt(v[9]);layer=v[10];
        setRegistryName("customnpcs","lotr/"+id);
        setTranslationKey("rework.lotr."+id).setCreativeTab(Gear.tab);
    }
    @Override public String getItemStackDisplayName(ItemStack stack){return title;}
    @Override public int getItemEnchantability(){return enchant;}
    @Override public String getArmorTexture(ItemStack stack,Entity entity,EntityEquipmentSlot slot,String type){
        return "customnpcs:textures/lotr/armor/"+layer+".png";
    }
    static void register(RegistryEvent.Register<Item> e){
        try(BufferedReader in=new BufferedReader(new InputStreamReader(
            Armor.class.getResourceAsStream("/assets/customnpcs/lotr/armor.tsv"),"UTF-8"))){
            String line;
            while((line=in.readLine())!=null){
                if(line.isEmpty())continue;
                String[] v=line.split("\\t");
                ArmorMaterial m=materials.computeIfAbsent(v[3],k->EnumHelper.addArmorMaterial("REWORK_LOTR_"+k.toUpperCase(Locale.ROOT),
                    "customnpcs:lotr_"+k,Integer.parseInt(v[4]),new int[]{Integer.parseInt(v[5]),Integer.parseInt(v[6]),Integer.parseInt(v[7]),Integer.parseInt(v[8])},
                    Integer.parseInt(v[9]),SoundEvents.ITEM_ARMOR_EQUIP_IRON,0));
                Armor a=new Armor(v,m,EntityEquipmentSlot.fromString(v[1]));
                if(all.put(a.id,a)!=null)throw new IllegalStateException(a.id);
                e.getRegistry().register(a);
            }
        }catch(IOException ex){throw new IllegalStateException(ex);}
    }
}
