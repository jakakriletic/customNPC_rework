package noppes.npcs.rework.slave.client;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.nbt.NBTTagCompound;
import noppes.npcs.client.Client;
import noppes.npcs.client.gui.util.GuiButtonBiDirectional;
import noppes.npcs.client.gui.util.GuiNPCInterface2;
import noppes.npcs.client.gui.util.GuiNpcButton;
import noppes.npcs.client.gui.util.GuiNpcLabel;
import noppes.npcs.constants.EnumPacketServer;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.slave.RoleSlave;
import noppes.npcs.rework.slave.Slaves;

/** The editor page of role 9. */
public final class GuiSlaveRole extends GuiNPCInterface2 {
    private final RoleSlave role;
    public GuiSlaveRole(EntityNPCInterface npc) { super(npc); role = (RoleSlave) npc.roleInterface; }

    static String[] orders() {
        return new String[] {Slaves.t("Sam odloča", "Decides himself"), Slaves.t("Gradi", "Builds"), Slaves.t("Koplje", "Mines"), Slaves.t("Seka les", "Fells trees"), Slaves.t("Sledi", "Follows"), Slaves.t("Stoji", "Stays"), Slaves.t("Počiva", "Rests")};
    }

    @Override public void initGui() {
        super.initGui();
        int x = guiLeft + 8, y = guiTop + 12;
        addLabel(new GuiNpcLabel(1, Slaves.t("Naročilo", "Order"), x, y + 6));
        addButton(new GuiButtonBiDirectional(1, guiLeft + 100, y, 190, 20, orders(), role.order.ordinal()));
        addLabel(new GuiNpcLabel(2, Slaves.t("Gospodar", "Master") + ": " + (role.ownerName.isEmpty() ? "-" : role.ownerName), x, y + 32));
        if (!role.status.isEmpty()) { addLabel(new GuiNpcLabel(3, role.status, x, y + 46)); }
        String[] help = {Slaves.t("Desni klik s piščalko: suženj postane tvoj.", "Right-click with the whistle: the slave becomes yours."), Slaves.t("Piščalka odpre meni: načrti mest, naročila, rudnik.", "The whistle opens the menu: towns, orders, the mine."), Slaves.t("Potrebuje vsaj eno skrinjo za sužnje.", "Needs at least one slave chest.")};
        for (int i = 0; i < help.length; i++) { addLabel(new GuiNpcLabel(10 + i, help[i], x, y + 72 + i * 12)); }
    }
    @Override protected void actionPerformed(GuiButton b) { if (b.id == 1) { role.order = RoleSlave.Order.values()[((GuiNpcButton) b).getValue()]; } }
    @Override public void save() { Client.sendData(EnumPacketServer.RoleSave, role.writeToNBT(new NBTTagCompound())); }
}
