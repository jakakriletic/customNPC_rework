/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.client.gui.GuiButton
 */
package noppes.npcs.client.gui;

import net.minecraft.client.gui.GuiButton;
import noppes.npcs.ai.EntityAIAnimation;
import noppes.npcs.client.gui.util.GuiNpcButton;
import noppes.npcs.client.gui.util.GuiNpcLabel;
import noppes.npcs.client.gui.util.GuiNpcTextField;
import noppes.npcs.client.gui.util.ITextfieldListener;
import noppes.npcs.client.gui.util.SubGuiInterface;
import noppes.npcs.entity.data.DataAI;
import noppes.npcs.rework.movement.FlightGui;
import noppes.npcs.rework.nav.GuiNavBackend;
import noppes.npcs.rework.nav.NavGuiState;

public class SubGuiNpcMovement
extends SubGuiInterface
implements ITextfieldListener {
    private DataAI ai;
    private final NavGuiState navigation;
    private final FlightGui flight;

    public SubGuiNpcMovement(DataAI ai) {
        this(ai, null, null);
    }

    public SubGuiNpcMovement(DataAI ai, NavGuiState navigation, FlightGui flight) {
        this.ai = ai;
        this.navigation = navigation;
        this.flight = flight;
        this.setBackground("menubg.png");
        this.xSize = 256;
        this.ySize = 216;
        this.closeOnEsc = true;
    }

    @Override
    public void initGui() {
        super.initGui();
        int y = this.guiTop + 4;
        this.addLabel(new GuiNpcLabel(0, "movement.type", this.guiLeft + 4, y + 5));
        this.addButton(new GuiNpcButton(0, this.guiLeft + 80, y, 100, 20, new String[]{"ai.standing", "ai.wandering", "ai.movingpath"}, this.ai.getMovingType()));
        // P6: RwFlightMode; only for flying NPCs and after the server reply.
        if (this.flight != null && this.flight.ready() && this.ai.movementType == 1) {
            this.addButton(new GuiNpcButton(17, this.guiLeft + 184, y, 68, 20, this.flight.labels(), this.flight.buttonValue()));
            this.getButton(17).setEnabled(this.flight.selectable());
        }
        if (this.flight != null && this.flight.ready() && this.ai.movementType == 0) { this.addButton(new GuiNpcButton(18, this.guiLeft + 184, y, 68, 20, this.flight.airs(), this.flight.air())); }
        this.addButton(new GuiNpcButton(15, this.guiLeft + 80, y += 22, 100, 20, new String[]{"movement.ground", "movement.flying", "movement.swimming"}, this.ai.movementType));
        this.addLabel(new GuiNpcLabel(15, "movement.navigation", this.guiLeft + 4, y + 5));
        if (this.navigation != null) {
            this.addButton(new GuiNpcButton(16, this.guiLeft + 184, y, 68, 20, "Backend"));
        }
        if (this.ai.getMovingType() == 1) {
            this.addTextField(new GuiNpcTextField(4, this, this.guiLeft + 100, y += 22, 40, 20, this.ai.walkingRange + ""));
            this.getTextField((int)4).numbersOnly = true;
            this.getTextField(4).setMinMaxDefault(0, 1000, 10);
            this.addLabel(new GuiNpcLabel(4, "gui.range", this.guiLeft + 4, y + 5));
            this.addButton(new GuiNpcButton(5, this.guiLeft + 100, y += 22, 50, 20, new String[]{"gui.no", "gui.yes"}, this.ai.npcInteracting ? 1 : 0));
            this.addLabel(new GuiNpcLabel(5, "movement.wanderinteract", this.guiLeft + 4, y + 5));
            this.addButton(new GuiNpcButton(9, this.guiLeft + 80, y += 22, 80, 20, new String[]{"gui.no", "gui.yes"}, this.ai.movingPause ? 1 : 0));
            this.addLabel(new GuiNpcLabel(9, "movement.pauses", this.guiLeft + 4, y + 5));
        } else if (this.ai.getMovingType() == 0) {
            this.addTextField(new GuiNpcTextField(7, this, this.guiLeft + 99, y += 22, 24, 20, (int)this.ai.bodyOffsetX + ""));
            this.addLabel(new GuiNpcLabel(17, "spawner.posoffset", this.guiLeft + 4, y + 5));
            this.addLabel(new GuiNpcLabel(7, "X:", this.guiLeft + 115, y + 5));
            this.getTextField((int)7).numbersOnly = true;
            this.getTextField(7).setMinMaxDefault(0, 10, 5);
            this.addLabel(new GuiNpcLabel(8, "Y:", this.guiLeft + 125, y + 5));
            this.addTextField(new GuiNpcTextField(8, this, this.guiLeft + 135, y, 24, 20, (int)this.ai.bodyOffsetY + ""));
            this.getTextField((int)8).numbersOnly = true;
            this.getTextField(8).setMinMaxDefault(0, 10, 5);
            this.addLabel(new GuiNpcLabel(9, "Z:", this.guiLeft + 161, y + 5));
            this.addTextField(new GuiNpcTextField(9, this, this.guiLeft + 171, y, 24, 20, (int)this.ai.bodyOffsetZ + ""));
            this.getTextField((int)9).numbersOnly = true;
            this.getTextField(9).setMinMaxDefault(0, 10, 5);
            this.addButton(new GuiNpcButton(3, this.guiLeft + 80, y += 22, 100, 20, new String[]{"stats.normal", "movement.sitting", "movement.lying", "movement.hug", "movement.sneaking", "movement.dancing", "movement.aiming", "movement.crawling"}, this.ai.animationType));
            this.addLabel(new GuiNpcLabel(3, "movement.animation", this.guiLeft + 4, y + 5));
            if (this.ai.animationType != 2) {
                this.addButton(new GuiNpcButton(4, this.guiLeft + 80, y += 22, 80, 20, new String[]{"movement.body", "movement.manual", "movement.stalking", "movement.head"}, this.ai.getStandingType()));
                this.addLabel(new GuiNpcLabel(1, "movement.rotation", this.guiLeft + 4, y + 5));
            } else {
                this.addTextField(new GuiNpcTextField(5, this, this.guiLeft + 99, y += 22, 40, 20, this.ai.orientation + ""));
                this.getTextField((int)5).numbersOnly = true;
                this.getTextField(5).setMinMaxDefault(0, 359, 0);
                this.addLabel(new GuiNpcLabel(6, "movement.rotation", this.guiLeft + 4, y + 5));
                this.addLabel(new GuiNpcLabel(5, "(0-359)", this.guiLeft + 142, y + 5));
            }
            if (this.ai.getStandingType() == 1 || this.ai.getStandingType() == 3) {
                this.addTextField(new GuiNpcTextField(5, this, this.guiLeft + 165, y, 40, 20, this.ai.orientation + ""));
                this.getTextField((int)5).numbersOnly = true;
                this.getTextField(5).setMinMaxDefault(0, 359, 0);
                this.addLabel(new GuiNpcLabel(5, "(0-359)", this.guiLeft + 207, y + 5));
            }
        }
        if (this.ai.getMovingType() != 0) {
            this.addButton(new GuiNpcButton(12, this.guiLeft + 80, y += 22, 100, 20, new String[]{"stats.normal", "movement.sneaking", "movement.aiming", "movement.dancing", "movement.crawling", "movement.hug"}, EntityAIAnimation.getWalkingAnimationGuiIndex(this.ai.animationType)));
            this.addLabel(new GuiNpcLabel(12, "movement.animation", this.guiLeft + 4, y + 5));
        }
        if (this.ai.getMovingType() == 2) {
            this.addButton(new GuiNpcButton(8, this.guiLeft + 80, y += 22, 80, 20, new String[]{"ai.looping", "ai.backtracking"}, this.ai.movingPattern));
            this.addLabel(new GuiNpcLabel(8, "movement.name", this.guiLeft + 4, y + 5));
            this.addButton(new GuiNpcButton(9, this.guiLeft + 80, y += 22, 80, 20, new String[]{"gui.no", "gui.yes"}, this.ai.movingPause ? 1 : 0));
            this.addLabel(new GuiNpcLabel(9, "movement.pauses", this.guiLeft + 4, y + 5));
        }
        this.addButton(new GuiNpcButton(13, this.guiLeft + 100, y += 22, 50, 20, new String[]{"gui.no", "gui.yes"}, this.ai.stopAndInteract ? 1 : 0));
        this.addLabel(new GuiNpcLabel(13, "movement.stopinteract", this.guiLeft + 4, y + 5));
        this.addTextField(new GuiNpcTextField(14, this, this.guiLeft + 80, y += 22, 50, 18, this.ai.getWalkingSpeed() + ""));
        this.getTextField((int)14).numbersOnly = true;
        this.getTextField(14).setMinMaxDefault(0, 10, 4);
        this.addLabel(new GuiNpcLabel(14, "stats.movespeed", this.guiLeft + 5, y + 5));
        this.addButton(new GuiNpcButton(66, this.guiLeft + 190, this.guiTop + 190, 60, 20, "gui.done"));
    }

    @Override
    protected void actionPerformed(GuiButton guibutton) {
        GuiNpcButton button = (GuiNpcButton)guibutton;
        if (button.id == 0) {
            this.ai.setMovingType(button.getValue());
            if (this.ai.getMovingType() != 0) {
                this.ai.animationType = 0;
                this.ai.setStandingType(0);
                this.ai.bodyOffsetZ = 5.0f;
                this.ai.bodyOffsetY = 5.0f;
                this.ai.bodyOffsetX = 5.0f;
            }
            this.initGui();
        } else if (button.id == 3) {
            this.ai.animationType = button.getValue();
            this.initGui();
        } else if (button.id == 4) {
            this.ai.setStandingType(button.getValue());
            this.initGui();
        } else if (button.id == 5) {
            this.ai.npcInteracting = button.getValue() == 1;
        } else if (button.id == 8) {
            this.ai.movingPattern = button.getValue();
        } else if (button.id == 9) {
            this.ai.movingPause = button.getValue() == 1;
        } else if (button.id == 12) {
            if (button.getValue() == 0) {
                this.ai.animationType = 0;
            }
            if (button.getValue() == 1) {
                this.ai.animationType = 4;
            }
            if (button.getValue() == 2) {
                this.ai.animationType = 6;
            }
            if (button.getValue() == 3) {
                this.ai.animationType = 5;
            }
            if (button.getValue() == 4) {
                this.ai.animationType = 7;
            }
            if (button.getValue() == 5) {
                this.ai.animationType = 3;
            }
        } else if (button.id == 13) {
            this.ai.stopAndInteract = button.getValue() == 1;
        } else if (button.id == 15) {
            this.ai.movementType = button.getValue();
            this.initGui();
        } else if (button.id == 16 && this.navigation != null) {
            this.setSubGui(new GuiNavBackend(this.navigation));
        } else if (button.id == 17 && this.flight != null) {
            this.flight.choose(button.getValue());
        } else if (button.id == 18 && this.flight != null) {
            this.flight.air(button.getValue());
        } else if (button.id == 66) {
            this.close();
        }
    }

    @Override
    public void unFocused(GuiNpcTextField textfield) {
        if (textfield.getId() == 7) {
            this.ai.bodyOffsetX = textfield.getInteger();
        } else if (textfield.getId() == 8) {
            this.ai.bodyOffsetY = textfield.getInteger();
        } else if (textfield.getId() == 9) {
            this.ai.bodyOffsetZ = textfield.getInteger();
        } else if (textfield.getId() == 5) {
            this.ai.orientation = textfield.getInteger();
        } else if (textfield.getId() == 4) {
            this.ai.walkingRange = textfield.getInteger();
        } else if (textfield.getId() == 14) {
            this.ai.setWalkingSpeed(textfield.getInteger());
        }
    }
}

