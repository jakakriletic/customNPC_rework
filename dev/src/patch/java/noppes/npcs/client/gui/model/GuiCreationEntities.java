/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.client.Minecraft
 *  net.minecraft.client.gui.GuiButton
 *  net.minecraft.client.renderer.entity.RenderLivingBase
 *  net.minecraft.client.renderer.texture.TextureMap
 *  net.minecraft.entity.Entity
 *  net.minecraft.entity.EntityLiving
 *  net.minecraft.entity.EntityLivingBase
 *  net.minecraft.world.World
 *  net.minecraftforge.fml.common.registry.EntityEntry
 *  net.minecraftforge.fml.common.registry.ForgeRegistries
 */
package noppes.npcs.client.gui.model;

import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.renderer.entity.NPCRendererHelper;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.registry.EntityEntry;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import noppes.npcs.client.gui.model.GuiCreationScreenInterface;
import noppes.npcs.client.gui.util.GuiCustomScroll;
import noppes.npcs.client.gui.util.GuiNpcButton;
import noppes.npcs.client.gui.util.ICustomScrollListener;
import noppes.npcs.entity.EntityNPC64x32;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.entity.EntityNpcAlex;
import noppes.npcs.entity.EntityNpcClassicPlayer;

public class GuiCreationEntities
extends GuiCreationScreenInterface
implements ICustomScrollListener {
    public HashMap<String, Class<? extends EntityLivingBase>> data = new HashMap();
    private List<String> list;
    private GuiCustomScroll scroll;
    private boolean resetToSelected = true;
    /** Rework M16: list the special (rig) NPC models instead of entities; the pick is saved with the display. */
    private static boolean rwSpecial = false;
    private final Map<String, String> rwModels = new java.util.LinkedHashMap<String, String>();
    private String rwRigPick = null;

    public GuiCreationEntities(EntityNPCInterface npc) {
        super(npc);
        for (EntityEntry ent : ForgeRegistries.ENTITIES.getValues()) {
            String name = ent.getName();
            Class c = ent.getEntityClass();
            try {
                String s;
                if (!EntityLiving.class.isAssignableFrom(c) || c.getConstructor(World.class) == null || Modifier.isAbstract(c.getModifiers()) || !(Minecraft.getMinecraft().getRenderManager().getEntityClassRenderObject(c) instanceof RenderLivingBase) || (s = name).toLowerCase().contains("customnpc")) continue;
                this.data.put(name, c.asSubclass(EntityLivingBase.class));
            }
            catch (SecurityException e) {
                e.printStackTrace();
            }
            catch (NoSuchMethodException noSuchMethodException) {}
        }
        this.data.put("NPC 64x32", EntityNPC64x32.class);
        this.data.put("NPC Alex Arms", EntityNpcAlex.class);
        this.data.put("NPC Classic Player", EntityNpcClassicPlayer.class);
        this.list = new ArrayList<String>(this.data.keySet());
        this.list.add("NPC");
        Collections.sort(this.list, String.CASE_INSENSITIVE_ORDER);
        this.active = 1;
        this.xOffset = 60;
    }

    @Override
    public void initGui() {
        super.initGui();
        boolean special = rwSpecial && noppes.npcs.CustomNpcs.RwAnimCore == 1;
        this.addButton(new GuiNpcButton(10, this.guiLeft, this.guiTop + 46, 120, 20, special ? "Normal NPC model" : "Reset To NPC"));
        if (noppes.npcs.CustomNpcs.RwAnimCore == 1) {
            this.addButton(new GuiNpcButton(11, this.guiLeft + 122, this.guiTop + 46, 110, 20, special ? "Entity models" : "Special NPC models"));
        }
        if (this.scroll == null) {
            this.scroll = new GuiCustomScroll(this, 0);
            this.scroll.setUnsortedList(special ? this.rwModelList() : this.list);
        }
        if (special) {
            this.scroll.guiLeft = this.guiLeft;
            this.scroll.guiTop = this.guiTop + 68;
            this.scroll.setSize(130, this.ySize - 96);
            String current = this.rwRigPick != null ? this.rwRigPick : this.npc.rwRig.model;
            for (Map.Entry<String, String> en : this.rwModels.entrySet()) {
                if (en.getValue().equals(current)) { this.scroll.setSelected(en.getKey()); }
            }
            if (this.resetToSelected) {
                this.scroll.scrollTo(this.scroll.getSelected());
                this.resetToSelected = false;
            }
            this.addScroll(this.scroll);
            return;
        }
        this.scroll.guiLeft = this.guiLeft;
        this.scroll.guiTop = this.guiTop + 68;
        this.scroll.setSize(100, this.ySize - 96);
        String selected = "NPC";
        if (this.entity != null) {
            for (Map.Entry<String, Class<? extends EntityLivingBase>> en : this.data.entrySet()) {
                if (!en.getValue().toString().equals(this.entity.getClass().toString())) continue;
                selected = en.getKey();
            }
        }
        this.scroll.setSelected(selected);
        if (this.resetToSelected) {
            this.scroll.scrollTo(this.scroll.getSelected());
            this.resetToSelected = false;
        }
        this.addScroll(this.scroll);
    }

    @Override
    protected void actionPerformed(GuiButton btn) {
        super.actionPerformed(btn);
        if (btn.id == 11) {
            rwSpecial = !rwSpecial;
            this.scroll.setUnsortedList(rwSpecial ? this.rwModelList() : this.list);
            this.resetToSelected = true;
            this.initGui();
            return;
        }
        if (btn.id == 10 && rwSpecial && noppes.npcs.CustomNpcs.RwAnimCore == 1) {
            this.rwPick("");
            return;
        }
        if (btn.id == 10) {
            this.playerdata.setEntityClass(null);
            this.resetToSelected = true;
            this.initGui();
        }
    }

    @Override
    public void scrollClicked(int i, int j, int k, GuiCustomScroll scroll) {
        if (rwSpecial && noppes.npcs.CustomNpcs.RwAnimCore == 1) {
            String id = this.rwModels.get(scroll.getSelected());
            if (id != null) { this.rwPick(id); }
            return;
        }
        this.playerdata.setEntityClass(this.data.get(scroll.getSelected()));
        EntityLivingBase entity = this.playerdata.getEntity(this.npc);
        if (entity != null) {
            RenderLivingBase render = (RenderLivingBase)this.mc.getRenderManager().getEntityClassRenderObject(entity.getClass());
            if (!NPCRendererHelper.getTexture(render, (Entity)entity).equals(TextureMap.LOCATION_MISSING_TEXTURE.toString())) {
                this.npc.display.setSkinTexture(NPCRendererHelper.getTexture(render, (Entity)entity));
            }
        } else {
            this.npc.display.setSkinTexture("customnpcs:textures/entity/humanmale/steve.png");
        }
        this.initGui();
    }

    /** Special models: the server's creature packs and the built-in rigs (troll, warg, giant spider ...). */
    private List<String> rwModelList() {
        this.rwModels.clear();
        this.rwModels.put("Normal NPC", "");
        for (String id : noppes.npcs.rework.rig.RigModels.ids(true)) {
            this.rwModels.put(rwPretty(id), id);
        }
        return new ArrayList<String>(this.rwModels.keySet());
    }

    static String rwPretty(String id) {
        StringBuilder out = new StringBuilder();
        for (String word : id.split("[_\\-]+")) {
            if (word.isEmpty()) { continue; }
            if (out.length() > 0) { out.append(' '); }
            out.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        String pretty = out.length() == 0 ? id : out.toString();
        return pretty.equals("Normal NPC") ? id : pretty;
    }

    /** Shows the pick at once in the preview; the server applies it when this screen saves. */
    private void rwPick(String id) {
        this.rwRigPick = id;
        if (!id.isEmpty()) { this.playerdata.setEntityClass(null); }
        this.npc.rwRig.model = id;
        this.initGui();
    }

    @Override
    public void save() {
        if (this.rwRigPick == null) {
            super.save();
            return;
        }
        net.minecraft.nbt.NBTTagCompound model = this.playerdata.writeToNBT();
        net.minecraft.nbt.NBTTagCompound display = this.npc.display.writeToNBT(new net.minecraft.nbt.NBTTagCompound());
        display.setString("RwRigGuiModel", this.rwRigPick);
        noppes.npcs.client.Client.sendData(noppes.npcs.constants.EnumPacketServer.MainmenuDisplaySave, display);
        noppes.npcs.client.Client.sendData(noppes.npcs.constants.EnumPacketServer.ModelDataSave, model);
    }

    @Override
    public void scrollDoubleClicked(String selection, GuiCustomScroll scroll) {
    }
}

