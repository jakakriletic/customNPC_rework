package noppes.npcs.rework.smart.client;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.nbt.NBTTagCompound;
import noppes.npcs.CustomNpcs;
import noppes.npcs.client.Client;
import noppes.npcs.client.gui.util.GuiButtonBiDirectional;
import noppes.npcs.client.gui.util.GuiNPCInterface2;
import noppes.npcs.client.gui.util.GuiNpcButton;
import noppes.npcs.client.gui.util.GuiNpcLabel;
import noppes.npcs.client.gui.util.GuiNpcTextField;
import noppes.npcs.client.gui.util.IGuiData;
import noppes.npcs.constants.EnumPacketServer;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.smart.Company;
import noppes.npcs.rework.smart.Persona;
import noppes.npcs.rework.smart.RoleSmart;
import noppes.npcs.rework.smart.Task;

/** The editor page of role 8: what he should do, with whom and how he is. */
public final class GuiSmart extends GuiNPCInterface2 implements IGuiData {
    private final RoleSmart role;
    private Task.Kind kind = Task.Kind.FREE;
    private String arg = "", n = "";
    private int ticks;

    public GuiSmart(EntityNPCInterface npc) {
        super(npc);
        role = (RoleSmart) npc.roleInterface;
        Task t = Task.parse(role.goal);
        if (t != null) { kind = t.kind; arg = t.arg; n = t.n > 0 ? "" + t.n : ""; }
    }

    private static boolean sl() { return !"en".equalsIgnoreCase(CustomNpcs.RwSmartLanguage); }
    private static String t(String sl, String en) { return sl() ? sl : en; }

    private static String kind(Task.Kind k) {
        switch (k) {
            case BEAT: return t("Premagaj Minecraft (zmaj)", "Beat Minecraft (dragon)");
            case KILL: return t("Atentat na tarčo", "Assassinate the target");
            case RAID: return t("Zberi vojsko in napadi", "Raise an army and attack");
            case SETTLE: return t("Postavi bazo in živi", "Build a base and live");
            case GATHER: return t("Naberi stvari", "Gather things");
            case FOLLOW: return t("Sledi igralcu", "Follow a player");
            case GUARD: return t("Varuj ta kraj", "Guard this place");
            case GO: return t("Pojdi na kraj", "Go to a place");
            case FIGHT: return t("Napadi takoj", "Attack at once");
            case RECRUIT: return t("Zberi svojo četo", "Gather your own company");
            case STOP: return t("Stoj", "Stand still");
            case SERVE: return t("Služi (značaj z AI)", "Serve (AI character)");
            default: return t("Prosto življenje", "Free life");
        }
    }

    private static String hint(Task.Kind k) {
        switch (k) {
            case KILL: case FIGHT: return t("Igralec, NPC ali ekipa", "Player, NPC or team");
            case RAID: return t("Ime ali x y z", "Name or x y z");
            case GATHER: return t("Predmet, npr. diamond", "Item, e.g. diamond");
            case FOLLOW: return t("Ime igralca", "Player name");
            case GO: return "x y z";
            default: return "";
        }
    }
    private static String count(Task.Kind k) { return k == Task.Kind.RAID ? t("Koliko mož", "How many men") : k == Task.Kind.GATHER ? t("Koliko", "How many") : k == Task.Kind.RECRUIT ? t("Mož na glavo", "Men each") : ""; }

    private static String persona(Persona p) {
        switch (p) {
            case BRAVE: return t("Pogumen", "Brave");
            case CAREFUL: return t("Previden", "Careful");
            case SNEAKY: return t("Prebrisan", "Sneaky");
            case GREEDY: return t("Pohlepen", "Greedy");
            case JOKER: return t("Šaljivec", "Joker");
            default: return t("Strog", "Stern");
        }
    }

    @Override public void initGui() {
        super.initGui();
        int x = guiLeft + 8, y = guiTop + 8, f = guiLeft + 120;
        String[] kinds = new String[Task.Kind.values().length], people = new String[Persona.values().length], buddies = new String[RoleSmart.MOST + 1];
        for (int i = 0; i < kinds.length; i++) { kinds[i] = kind(Task.Kind.values()[i]); }
        for (int i = 0; i < people.length; i++) { people[i] = persona(Persona.values()[i]); }
        for (int i = 0; i < buddies.length; i++) { buddies[i] = i == 0 ? t("sam", "alone") : "+" + i; }
        addLabel(new GuiNpcLabel(1, t("Cilj", "Goal"), x, y + 6));
        addButton(new GuiButtonBiDirectional(1, f, y, 190, 20, kinds, kind.ordinal()));
        y += 23;
        String h = hint(kind), c = count(kind);
        if (!h.isEmpty()) { addLabel(new GuiNpcLabel(2, h, x, y + 6)); addTextField(new GuiNpcTextField(2, this, fontRenderer, f + 1, y + 1, 128, 18, arg)); }
        if (!c.isEmpty()) { addTextField(new GuiNpcTextField(3, this, fontRenderer, f + 135, y + 1, 54, 18, n)); addLabel(new GuiNpcLabel(3, c, f + 194, y + 6)); }
        y += 23;
        addLabel(new GuiNpcLabel(4, t("Osebnost", "Personality"), x, y + 6));
        addButton(new GuiButtonBiDirectional(4, f, y, 190, 20, people, role.persona.ordinal()));
        addLabel(new GuiNpcLabel(12, t("General", "General"), f + 198, y + 6));
        addButton(new GuiNpcButton(12, f + 240, y, 44, 20, new String[] {"gui.no", "gui.yes"}, role.general ? 1 : 0));
        y += 23;
        if (role.general) { addLabel(new GuiNpcLabel(13, t("Vojska", "Army"), f + 198, y + 6)); addTextField(new GuiNpcTextField(13, this, fontRenderer, f + 241, y + 1, 62, 18, role.army)); }
        addLabel(new GuiNpcLabel(5, t("Prijatelji", "Friends"), x, y + 6));
        addButton(new GuiButtonBiDirectional(5, f, y, 90, 20, buddies, role.buddies));
        addLabel(new GuiNpcLabel(6, t("Ekipa", "Team"), f + 98, y + 6));
        addTextField(new GuiNpcTextField(6, this, fontRenderer, f + 131, y + 1, 58, 18, role.team));
        y += 23;
        String[] men = new String[Company.MAX + 1];
        for (int i = 0; i < men.length; i++) { men[i] = i == 0 ? t("brez", "none") : "" + i; }
        addLabel(new GuiNpcLabel(9, t("Lastna četa", "Own company"), x, y + 6));
        addButton(new GuiButtonBiDirectional(9, f, y, 90, 20, men, role.company));
        addLabel(new GuiNpcLabel(10, t("Boj", "Fights"), f + 98, y + 6));
        addButton(new GuiButtonBiDirectional(10, f + 126, y, 64, 20, new String[] {t("nerodno", "clumsy"), t("dobro", "well"), t("mojster", "master")}, role.skill - 1));
        y += 23;
        addLabel(new GuiNpcLabel(7, t("Pogovor s Claudom", "Talks with Claude"), x, y + 6));
        addButton(new GuiNpcButton(7, f, y, 50, 20, new String[] {"gui.no", "gui.yes"}, role.claude ? 1 : 0));
        addLabel(new GuiNpcLabel(11, t("Konj", "Horse"), f + 56, y + 6));
        addButton(new GuiNpcButton(11, f + 84, y, 44, 20, new String[] {"gui.no", "gui.yes"}, role.cavalry ? 1 : 0));
        addButton(new GuiNpcButton(8, f + 134, y, 56, 20, "§a" + t("Začni", "Start")));
        addLabel(new GuiNpcLabel(14, t("AI značaj", "AI soul"), f + 198, y + 6));
        addTextField(new GuiNpcTextField(14, this, fontRenderer, f + 241, y + 1, 62, 18, role.soul));
        y += 27;
        int i = 0;
        for (String s : role.status) { if (i >= 5) { break; } addLabel(new GuiNpcLabel(20 + i, fontRenderer.trimStringToWidth(s, 400), x, y + i * 11, i == 0 ? 0x205080 : 0x404040)); i++; }
        if (i == 0) { addLabel(new GuiNpcLabel(20, t("Z ukazi: /smart. V klepetu ga pokliči po imenu.", "Commands: /smart. In chat call him by name."), x, y)); }
    }

    private void read() {
        if (getTextField(2) != null) { arg = getTextField(2).getText().trim(); }
        if (getTextField(3) != null) { n = getTextField(3).getText().replaceAll("\\D", ""); }
        if (getTextField(13) != null) { role.army = getTextField(13).getText().trim().replaceAll("[^A-Za-z0-9_-]", ""); }
        if (getTextField(14) != null) { role.soul = getTextField(14).getText().trim().toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9_-]", ""); }
        if (getTextField(6) != null) { role.team = getTextField(6).getText().trim().replaceAll("[^\\p{L}\\p{N}_-]", ""); }
        role.goal = new Task(kind, kind == Task.Kind.BEAT || kind == Task.Kind.SETTLE || kind == Task.Kind.FREE || kind == Task.Kind.STOP ? "" : arg, n.isEmpty() || count(kind).isEmpty() ? 0 : Math.min(999, Integer.parseInt(n.length() > 4 ? "999" : n))).toString();
    }

    @Override protected void actionPerformed(GuiButton b) {
        read();
        int v = b instanceof GuiNpcButton ? ((GuiNpcButton) b).getValue() : 0;
        switch (b.id) {
            case 1: kind = Task.Kind.values()[v]; if (!hint(kind).isEmpty() && kind == Task.Kind.FOLLOW && arg.isEmpty()) { arg = player.getName(); } initGui(); break;
            case 4: role.persona = Persona.values()[v]; break;
            case 5: role.buddies = v; break;
            case 9: role.company = v; break;
            case 10: role.skill = v + 1; break;
            case 7: role.claude = v == 1; break;
            case 11: role.cavalry = v == 1; break;
            case 12: role.general = v == 1; initGui(); break;
            case 8:
                if (kind == Task.Kind.GUARD) { arg = (int) Math.floor(npc.posX) + " " + (int) Math.floor(npc.posY) + " " + (int) Math.floor(npc.posZ); read(); role.goal = "guard " + arg; }
                role.start = true;
                save();
                role.start = false;
                close();
                break;
            default:
        }
    }

    /** The state of the team, read anew now and then. */
    @Override public void updateScreen() {
        super.updateScreen();
        if (++ticks % 40 == 0) { Client.sendData(EnumPacketServer.RoleGet); }
    }

    @Override public void setGuiData(NBTTagCompound c) {
        if (!c.hasKey("RwSmartStatus")) { return; }
        role.status(c);
        boolean typing = false;
        for (int i : new int[] {2, 3, 6, 13}) { typing |= getTextField(i) != null && getTextField(i).isFocused(); }
        if (!typing) { read(); initGui(); }
    }

    @Override public void save() { read(); Client.sendData(EnumPacketServer.RoleSave, role.writeToNBT(new NBTTagCompound())); }
}
