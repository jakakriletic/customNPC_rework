/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.client.gui.GuiButton
 */
package noppes.npcs.client.gui;

import net.minecraft.client.gui.GuiButton;
import noppes.npcs.client.gui.util.GuiButtonBiDirectional;
import noppes.npcs.client.gui.util.GuiNpcButton;
import noppes.npcs.client.gui.util.GuiNpcLabel;
import noppes.npcs.client.gui.util.GuiNpcTextField;
import noppes.npcs.client.gui.util.ITextfieldListener;
import noppes.npcs.client.gui.util.SubGuiInterface;
import noppes.npcs.entity.data.DataStats;

public class SubGuiNpcRespawn
extends SubGuiInterface
implements ITextfieldListener {
    private DataStats stats;

    public SubGuiNpcRespawn(DataStats stats) {
        this.stats = stats;
        this.setBackground("menubg.png");
        this.xSize = 256;
        this.ySize = 216;
        this.closeOnEsc = true;
    }

    @Override
    public void initGui() {
        super.initGui();
        this.addLabel(new GuiNpcLabel(0, "stats.respawn", this.guiLeft + 5, this.guiTop + 35));
        this.addButton(new GuiButtonBiDirectional(0, this.guiLeft + 122, this.guiTop + 30, 80, 20, new String[]{"gui.yes", "gui.day", "gui.night", "gui.no", "stats.naturally"}, this.stats.spawnCycle));
        if (this.stats.respawnTime > 0) {
            this.addLabel(new GuiNpcLabel(3, "gui.time", this.guiLeft + 5, this.guiTop + 57));
            this.addTextField(new GuiNpcTextField(2, this, this.fontRenderer, this.guiLeft + 122, this.guiTop + 53, 50, 18, this.stats.respawnTime + ""));
            this.getTextField((int)2).numbersOnly = true;
            this.getTextField(2).setMinMaxDefault(1, Integer.MAX_VALUE, 20);
            this.addLabel(new GuiNpcLabel(4, "stats.deadbody", this.guiLeft + 4, this.guiTop + 79));
            this.addButton(new GuiNpcButton(4, this.guiLeft + 122, this.guiTop + 74, 60, 20, new String[]{"gui.no", "gui.yes"}, this.stats.hideKilledBody ? 1 : 0));
        }
        // Rework: the fallen NPC leaves a dead body on the ground (any respawn setting).
        this.addLabel(new GuiNpcLabel(5, "rework.deadbody", this.guiLeft + 4, this.guiTop + 103));
        this.addButton(new GuiNpcButton(5, this.guiLeft + 122, this.guiTop + 98, 60, 20, new String[]{"gui.no", "gui.yes"}, this.stats.rwDeadBody ? 1 : 0));
        this.addButton(new GuiNpcButton(66, this.guiLeft + 82, this.guiTop + 190, 98, 20, "gui.done"));
    }

    @Override
    protected void actionPerformed(GuiButton guibutton) {
        int id = guibutton.id;
        GuiNpcButton button = (GuiNpcButton)guibutton;
        if (button.id == 0) {
            this.stats.spawnCycle = button.getValue();
            this.stats.respawnTime = this.stats.spawnCycle == 3 || this.stats.spawnCycle == 4 ? 0 : 20;
            this.initGui();
        } else if (button.id == 4) {
            boolean bl = this.stats.hideKilledBody = button.getValue() == 1;
        } else if (button.id == 5) {
            this.stats.rwDeadBody = button.getValue() == 1;
        }
        if (id == 66) {
            this.close();
        }
    }

    @Override
    public void unFocused(GuiNpcTextField textfield) {
        if (textfield.getId() == 2) {
            this.stats.respawnTime = textfield.getInteger();
        }
    }
}

