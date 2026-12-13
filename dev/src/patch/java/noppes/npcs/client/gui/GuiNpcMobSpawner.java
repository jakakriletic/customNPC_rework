/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.client.Minecraft
 *  net.minecraft.client.gui.GuiButton
 *  net.minecraft.command.ICommandSender
 *  net.minecraft.entity.Entity
 *  net.minecraft.entity.EntityList
 *  net.minecraft.entity.EntityLiving
 *  net.minecraft.nbt.NBTTagCompound
 *  net.minecraft.nbt.NBTTagList
 *  net.minecraft.util.ResourceLocation
 *  net.minecraft.world.World
 *  net.minecraftforge.fml.common.registry.EntityEntry
 *  net.minecraftforge.fml.common.registry.ForgeRegistries
 */
package noppes.npcs.client.gui;

import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.registry.EntityEntry;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import noppes.npcs.client.Client;
import noppes.npcs.client.controllers.ClientCloneController;
import noppes.npcs.client.gui.util.GuiCustomScroll;
import noppes.npcs.client.gui.util.GuiMenuSideButton;
import noppes.npcs.client.gui.util.GuiMenuTopButton;
import noppes.npcs.client.gui.util.GuiNPCInterface;
import noppes.npcs.client.gui.util.GuiNpcButton;
import noppes.npcs.client.gui.util.GuiNpcTextField;
import noppes.npcs.client.gui.util.IGuiData;
import noppes.npcs.constants.EnumPacketServer;
import noppes.npcs.CustomNpcs;
import noppes.npcs.rework.linked.LinkedClient;
import noppes.npcs.rework.linked.LinkedGuiCodec;

public class GuiNpcMobSpawner
extends GuiNPCInterface
implements IGuiData {
    private GuiCustomScroll scroll;
    private int posX;
    private int posY;
    private int posZ;
    private List<String> list;
    private static int showingClones = 0;
    private static String search = "";
    private int activeTab = 1;
    private int rwRequest = -1;
    private boolean rwAllowed, rwLinked;

    public GuiNpcMobSpawner(int i, int j, int k) {
        this.xSize = 256;
        this.posX = i;
        this.posY = j;
        this.posZ = k;
        this.closeOnEsc = true;
        this.setBackground("menubg.png");
        if (CustomNpcs.RwLinkedGroups == 1) {
            this.rwRequest = LinkedClient.send(LinkedGuiCodec.Op.GET, noppes.npcs.rework.linked.LinkedCategories.ALL, "");
        }
    }

    @Override
    public void initGui() {
        super.initGui();
        this.guiTop += 10;
        if (this.scroll == null) {
            this.scroll = new GuiCustomScroll(this, 0);
            this.scroll.setSize(165, 188);
        } else {
            this.scroll.clear();
        }
        this.scroll.guiLeft = this.guiLeft + 4;
        this.scroll.guiTop = this.guiTop + 26;
        this.addScroll(this.scroll);
        this.addTextField(new GuiNpcTextField(1, this, this.fontRenderer, this.guiLeft + 4, this.guiTop + 4, 165, 20, search));
        GuiMenuTopButton button = new GuiMenuTopButton(3, this.guiLeft + 4, this.guiTop - 17, "spawner.clones");
        this.addTopButton(button);
        button.active = showingClones == 0;
        button = new GuiMenuTopButton(4, button, "spawner.entities");
        this.addTopButton(button);
        button.active = showingClones == 1;
        button = new GuiMenuTopButton(5, button, "gui.server");
        this.addTopButton(button);
        button.active = showingClones == 2;
        this.addButton(new GuiNpcButton(1, this.guiLeft + 170, this.guiTop + 6, 82, 20, "item.monsterPlacer.name"));
        this.addButton(new GuiNpcButton(2, this.guiLeft + 170, this.guiTop + 100, 82, 20, "spawner.mobspawner"));
        if (this.rwAllowed && showingClones != 1) {
            this.getButton(2).enabled = !this.rwLinked;
            this.addButton(new GuiNpcButton(7, this.guiLeft + 170, this.guiTop + 56, 82, 20,
                    this.rwLinked ? "Linked: Yes" : "Linked: No"));
            this.addLabel(new noppes.npcs.client.gui.util.GuiNpcLabel(7, "Clone = group", this.guiLeft + 170, this.guiTop + 80));
        }
        if (showingClones == 0 || showingClones == 2) {
            noppes.npcs.rework.clonetabs.CloneTabs.add(this, this.guiLeft, this.guiTop, this.activeTab, showingClones == 2);
            this.addLabel(new noppes.npcs.client.gui.util.GuiNpcLabel(20, "Tab " + this.activeTab + " note:", this.guiLeft + 170, this.guiTop + 130));
            GuiNpcTextField rwNote = new GuiNpcTextField(2, this, this.fontRenderer, this.guiLeft + 170, this.guiTop + 130 + 11, 82, 20, noppes.npcs.rework.clonetabs.CloneTabNotes.get(showingClones == 2, this.activeTab));
            rwNote.setMaxStringLength(noppes.npcs.rework.clonetabs.CloneTabNotes.MAX_NOTE);
            this.addTextField(rwNote);
            this.addButton(new GuiNpcButton(6, this.guiLeft + 170, this.guiTop + 30, 82, 20, "gui.remove"));
            this.showClones();
        } else {
            this.showEntities();
        }
    }

    private void showEntities() {
        ArrayList<String> list = new ArrayList<String>();
        ArrayList<Class> classes = new ArrayList<Class>();
        for (EntityEntry ent : ForgeRegistries.ENTITIES.getValues()) {
            Class c = ent.getEntityClass();
            String name = ent.getName();
            try {
                if (classes.contains(c) || !EntityLiving.class.isAssignableFrom(c) || c.getConstructor(World.class) == null || Modifier.isAbstract(c.getModifiers())) continue;
                list.add(name.toString());
                classes.add(c);
            }
            catch (SecurityException e) {
                e.printStackTrace();
            }
            catch (NoSuchMethodException noSuchMethodException) {}
        }
        this.list = list;
        this.scroll.setList(this.getSearchList());
    }

    private void showClones() {
        if (showingClones == 2) {
            Client.sendData(EnumPacketServer.CloneList, this.activeTab);
            return;
        }
        ArrayList list = new ArrayList();
        this.list = ClientCloneController.Instance.getClones(this.activeTab);
        this.scroll.setList(this.getSearchList());
    }

    @Override
    public void keyTyped(char c, int i) {
        super.keyTyped(c, i);
        if (this.getTextField(2) != null && !this.getTextField(2).getText().trim().equals(noppes.npcs.rework.clonetabs.CloneTabNotes.get(showingClones == 2, this.activeTab))) {
            noppes.npcs.rework.clonetabs.CloneTabNotes.set(showingClones == 2, this.activeTab, this.getTextField(2).getText());
            if (this.getSideButton(20 + this.activeTab) instanceof noppes.npcs.rework.clonetabs.GuiCloneTabButton) {
                ((noppes.npcs.rework.clonetabs.GuiCloneTabButton) this.getSideButton(20 + this.activeTab)).setNote(this.getTextField(2).getText().trim());
            }
        }
        if (search.equals(this.getTextField(1).getText())) {
            return;
        }
        search = this.getTextField(1).getText().toLowerCase();
        this.scroll.setList(this.getSearchList());
    }

    private List<String> getSearchList() {
        if (search.isEmpty()) {
            return new ArrayList<String>(this.list);
        }
        ArrayList<String> list = new ArrayList<String>();
        for (String name : this.list) {
            if (!name.toLowerCase().contains(search)) continue;
            list.add(name);
        }
        return list;
    }

    private NBTTagCompound getCompound() {
        String sel = this.scroll.getSelected();
        if (sel == null) {
            return null;
        }
        if (showingClones == 0) {
            return ClientCloneController.Instance.getCloneData((ICommandSender)this.player, sel, this.activeTab);
        }
        Entity entity = EntityList.createEntityByIDFromName((ResourceLocation)new ResourceLocation(sel), (World)Minecraft.getMinecraft().world);
        if (entity == null) {
            return null;
        }
        NBTTagCompound compound = new NBTTagCompound();
        entity.writeToNBTAtomically(compound);
        return compound;
    }

    @Override
    protected void actionPerformed(GuiButton guibutton) {
        NBTTagCompound compound;
        String sel;
        int id = guibutton.id;
        if (id == 7) {
            this.rwLinked = !this.rwLinked;
            ((GuiNpcButton)guibutton).displayString = this.rwLinked ? "Linked: Yes" : "Linked: No";
            this.getButton(2).enabled = !this.rwLinked;
            return;
        }
        if (id == 0) {
            this.close();
        }
        if (id == 1) {
            if (showingClones == 2) {
                sel = this.scroll.getSelected();
                if (sel == null) {
                    return;
                }
                if (this.rwAllowed && this.rwLinked) {
                    Client.sendData(EnumPacketServer.SpawnMob, true, this.posX, this.posY, this.posZ, sel, this.activeTab, true, sel);
                } else {
                    Client.sendData(EnumPacketServer.SpawnMob, true, this.posX, this.posY, this.posZ, sel, this.activeTab);
                }
                this.close();
            } else {
                compound = this.getCompound();
                if (compound == null) {
                    return;
                }
                if (this.rwAllowed && this.rwLinked && showingClones == 0) {
                    Client.sendData(EnumPacketServer.SpawnMob, false, this.posX, this.posY, this.posZ, compound, true, this.scroll.getSelected());
                } else {
                    Client.sendData(EnumPacketServer.SpawnMob, false, this.posX, this.posY, this.posZ, compound);
                }
                this.close();
            }
        }
        if (id == 2) {
            if (showingClones == 2) {
                sel = this.scroll.getSelected();
                if (sel == null) {
                    return;
                }
                Client.sendData(EnumPacketServer.MobSpawner, true, this.posX, this.posY, this.posZ, sel, this.activeTab);
                this.close();
            } else {
                compound = this.getCompound();
                if (compound == null) {
                    return;
                }
                Client.sendData(EnumPacketServer.MobSpawner, false, this.posX, this.posY, this.posZ, compound);
                this.close();
            }
        }
        if (id == 3) {
            showingClones = 0;
            this.initGui();
        }
        if (id == 4) {
            showingClones = 1;
            this.initGui();
        }
        if (id == 5) {
            showingClones = 2;
            this.initGui();
        }
        if (id == 6 && this.scroll.getSelected() != null) {
            if (showingClones == 2) {
                Client.sendData(EnumPacketServer.CloneRemove, this.activeTab, this.scroll.getSelected());
                return;
            }
            ClientCloneController.Instance.removeClone(this.scroll.getSelected(), this.activeTab);
            this.scroll.selected = -1;
            this.initGui();
        }
        if (noppes.npcs.rework.clonetabs.CloneTabs.selected(guibutton) > 0) {
            this.activeTab = noppes.npcs.rework.clonetabs.CloneTabs.selected(guibutton);
            this.initGui();
        }
    }

    @Override
    public void save() {
    }

    /** Capability and rights must come from this server, never from a previous screen. */
    public void rwReply(LinkedGuiCodec.Response reply) {
        if (reply.id != this.rwRequest) return;
        this.rwAllowed = reply.result == LinkedGuiCodec.RESULT_OK && LinkedGuiCodec.CLONER_CAPABILITY.equals(reply.text);
        this.rwLinked = false;
        this.initGui();
    }

    @Override
    public void setGuiData(NBTTagCompound compound) {
        NBTTagList nbtlist = compound.getTagList("List", 8);
        ArrayList<String> list = new ArrayList<String>();
        for (int i = 0; i < nbtlist.tagCount(); ++i) {
            list.add(nbtlist.getStringTagAt(i));
        }
        this.list = list;
        this.scroll.setList(this.getSearchList());
    }
}

