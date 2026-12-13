/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.client.gui.GuiButton
 *  net.minecraft.command.ICommandSender
 *  net.minecraft.nbt.NBTBase
 *  net.minecraft.nbt.NBTTagCompound
 *  net.minecraft.nbt.NBTTagDouble
 *  net.minecraft.nbt.NBTTagList
 */
package noppes.npcs.client.gui;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.command.ICommandSender;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagDouble;
import net.minecraft.nbt.NBTTagList;
import noppes.npcs.client.Client;
import noppes.npcs.client.controllers.ClientCloneController;
import noppes.npcs.client.gui.util.GuiCustomScroll;
import noppes.npcs.client.gui.util.GuiMenuSideButton;
import noppes.npcs.client.gui.util.GuiNpcButton;
import noppes.npcs.client.gui.util.GuiNpcTextField;
import noppes.npcs.client.gui.util.IGuiData;
import noppes.npcs.client.gui.util.SubGuiInterface;
import noppes.npcs.constants.EnumPacketServer;

public class GuiNpcMobSpawnerSelector
extends SubGuiInterface
implements IGuiData {
    private GuiCustomScroll scroll;
    private List<String> list;
    private static String search = "";
    public int activeTab = 1;
    public boolean isServer = false;

    public GuiNpcMobSpawnerSelector() {
        this.xSize = 256;
        this.closeOnEsc = true;
        this.setBackground("menubg.png");
    }

    @Override
    public void initGui() {
        super.initGui();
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
        this.addButton(new GuiNpcButton(0, this.guiLeft + 171, this.guiTop + 80, 80, 20, "gui.done"));
        this.addButton(new GuiNpcButton(1, this.guiLeft + 171, this.guiTop + 103, 80, 20, "gui.cancel"));
        noppes.npcs.rework.clonetabs.CloneTabs.add(this, this.guiLeft, this.guiTop, this.activeTab, this.isServer);
        this.addLabel(new noppes.npcs.client.gui.util.GuiNpcLabel(20, "Tab " + this.activeTab + " note:", this.guiLeft + 171, this.guiTop + 130));
        GuiNpcTextField rwNote = new GuiNpcTextField(2, this, this.fontRenderer, this.guiLeft + 171, this.guiTop + 130 + 11, 80, 20, noppes.npcs.rework.clonetabs.CloneTabNotes.get(this.isServer, this.activeTab));
        rwNote.setMaxStringLength(noppes.npcs.rework.clonetabs.CloneTabNotes.MAX_NOTE);
        this.addTextField(rwNote);
        this.showClones();
    }

    public String getSelected() {
        return this.scroll.getSelected();
    }

    private void showClones() {
        if (this.isServer) {
            Client.sendData(EnumPacketServer.CloneList, this.activeTab);
            return;
        }
        ArrayList list = new ArrayList();
        this.list = new ArrayList<String>(ClientCloneController.Instance.getClones(this.activeTab));
        this.scroll.setList(this.getSearchList());
    }

    @Override
    public void keyTyped(char c, int i) {
        super.keyTyped(c, i);
        if (this.getTextField(2) != null && !this.getTextField(2).getText().trim().equals(noppes.npcs.rework.clonetabs.CloneTabNotes.get(this.isServer, this.activeTab))) {
            noppes.npcs.rework.clonetabs.CloneTabNotes.set(this.isServer, this.activeTab, this.getTextField(2).getText());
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

    public NBTTagCompound getCompound() {
        String sel = this.scroll.getSelected();
        if (sel == null) {
            return null;
        }
        return ClientCloneController.Instance.getCloneData((ICommandSender)this.player, sel, this.activeTab);
    }

    @Override
    public void buttonEvent(GuiButton guibutton) {
        int id = guibutton.id;
        if (id == 0) {
            this.close();
        }
        if (id == 1) {
            this.scroll.clear();
            this.close();
        }
        if (noppes.npcs.rework.clonetabs.CloneTabs.selected(guibutton) > 0) {
            this.activeTab = noppes.npcs.rework.clonetabs.CloneTabs.selected(guibutton);
            this.initGui();
        }
    }

    protected NBTTagList newDoubleNBTList(double ... par1ArrayOfDouble) {
        NBTTagList nbttaglist = new NBTTagList();
        double[] adouble = par1ArrayOfDouble;
        int i = par1ArrayOfDouble.length;
        for (int j = 0; j < i; ++j) {
            double d1 = adouble[j];
            nbttaglist.appendTag((NBTBase)new NBTTagDouble(d1));
        }
        return nbttaglist;
    }

    @Override
    public void save() {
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

