package noppes.npcs.rework.soul.client;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import noppes.npcs.CustomNpcs;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.smart.Pack;
import noppes.npcs.rework.soul.Satchel;
import noppes.npcs.rework.soul.Voice;
import noppes.npcs.rework.soul.Window;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

/** M35: the window of one with a soul. Left he himself; right his talk, his things, orders and what he remembers. */
public final class GuiSoul extends GuiContainer {
    private static final int W = 340, H = 214, L = 96, TALK = 0, THINGS = 1, ORDERS = 2, MEMORY = 3;
    private static final int GOLD = 0xFFF2CE73, CREAM = 0xFFEFE3C8, GREY = 0xFF9C9284, DARK = 0xFF17120E, RED = 0xFFFF8A78;
    private static boolean sl() { return !"en".equalsIgnoreCase(CustomNpcs.RwSmartLanguage); }
    private static String t(String a, String b) { return sl() ? a : b; }

    private static final class Line { long at; int kind; String who, text; }
    private static final class Row { String text; int color, x, y, h, w; int box; String head; ResourceLocation face; boolean right; }
    private static final class Button { int page, x, y, w; String id, label, tip; boolean ask; }
    /** What one was about to write is still there when the window opens again. */
    private static final Map<Integer, String> DRAFTS = new HashMap<Integer, String>();
    private static int page = TALK;
    private static boolean deeds;

    private final Satchel satchel;
    private final int id, rank;
    private final String name, title;
    private final List<Line> lines = new ArrayList<Line>();
    private final List<Button> buttons = new ArrayList<Button>();
    private final List<Row> rows = new ArrayList<Row>();
    private boolean stale = true, asked, thinking, near = true, favoured, awake = true;
    private int earlier, tall, scroll, health = 1, most = 1, men, temper, weapon = -1, memoryScroll, memoryTall;
    private float bar = -1;
    private String status = "", trouble = "", how = "", note = "";
    private long noteUntil;
    private final List<String> memory = new ArrayList<String>(), trusted = new ArrayList<String>(), alarms = new ArrayList<String>();
    private GuiTextField field;
    private String hover;

    GuiSoul(Satchel s, int id, int rank, String name, String title) {
        super(s);
        satchel = s; this.id = id; this.rank = rank; this.name = name; this.title = title;
        xSize = W; ySize = H;
        if (rank == 0) { page = TALK; }
        int x = L + 8, w = 112, y = 40;
        String[][] o = {
            {"follow", t("Sledi mi", "Follow me"), ""}, {"come", t("Pridi sem", "Come here"), t("Pride na mesto, kjer zdaj stojiš, in tam počaka.", "He comes to where you stand now and waits there.")},
            {"stay", t("Ostani tu", "Stay here"), ""}, {"guard", t("Straži tu", "Stand guard"), t("Stoji na straži in se ne premika okoli.", "He stands guard and does not walk about.")},
            {"free", t("Prosto", "Off duty"), t("Živi svoj dan: sprehodi, ogenj, možje.", "He lives his own day: walks, fire, his men.")}, {"rounds", t("Obhodi gradbišča", "Walk the sites"), t("Hodi med gradbišči in nadzira sužnje.", "He walks among the sites and watches the slaves.")},
            {"gather", t("Zberi može", "Gather the men"), t("Gre po može v okolici in jih pripelje.", "He walks to the men near here and leads them.")}, {"line_up", t("Postroji se", "Line up"), t("Njegova četa se postroji pred tabo.", "His company falls into ranks before you.")},
            {"men_follow", t("Možje za tabo", "Men follow him"), t("Četa spet hodi za njim.", "The company walks behind him again.")}, {"men_hold", t("Možje čakajo", "Men hold"), t("Četa ostane tu in brani to mesto.", "The company stays and defends this place.")},
            {"men_dismiss", t("Razpusti može", "Dismiss the men"), t("Možje ostanejo tu sami zase.", "The men stay here on their own.")}, {"hush", t("Tiho", "Hush"), t("Takoj neha govoriti.", "He stops talking at once.")}};
        for (int i = 0; i < o.length; i++) { add(ORDERS, x + i % 2 * (w + 4), y + i / 2 * 17, w, o[i][0], o[i][1], o[i][2], false); }
        String[][] n = {{"temper0", t("miren", "calm"), t("Hodi počasi, malo govori, dolgo počiva.", "Walks slowly, speaks little, rests long.")}, {"temper1", t("običajen", "usual"), ""}, {"temper2", t("živahen", "lively"), t("Hiter, zgovoren, ves čas na nogah.", "Quick, talkative, always on his feet.")}};
        for (int i = 0; i < 3; i++) { add(ORDERS, x + 50 + i * 60, 146, 58, n[i][0], n[i][1], n[i][2], false); }
        String[][] q = {{t("Kako si?", "How are you?")}, {t("Kaj vidiš?", "What do you see?")}, {t("Kaj svetuješ?", "Your advice?")}, {t("Povej zgodbo", "Tell a story")}, {t("Kaj rabiš?", "What do you need?")}, {t("Poročaj", "Report")}};
        String[] full = {t("Kako si? Kaj te danes tare?", "How are you today? What is on your mind?"), t("Poglej okoli sebe in mi povej, kaj vidiš.", "Look around you and tell me what you see."), t("Kaj bi ti na mojem mestu naredil zdaj?", "What would you do now in my place?"), t("Povej mi kratko zgodbo iz svojega življenja.", "Tell me a short story out of your life."), t("Kaj potrebuješ? Preglej svoje stvari in povej, kaj ti manjka.", "What do you need? Look through your things and tell me what is missing."), t("Poročaj: kako je z možmi, sužnji in deli?", "Report: how are the men, the slaves and the works?")};
        for (int i = 0; i < 6; i++) { add(ORDERS, x + i % 3 * 76, 178 + i / 3 * 17, 74, full[i], q[i][0], full[i], true); }
    }
    private void add(int p, int x, int y, int w, String id, String label, String tip, boolean ask) { Button b = new Button(); b.page = p; b.x = x; b.y = y; b.w = w; b.id = id; b.label = label; b.tip = tip; b.ask = ask; buttons.add(b); }

    // ---- from the server

    void take(byte what, ByteBuf b) {
        switch (what) {
            case Window.LINES: {
                int how = b.readByte(), from = b.readInt(), n = b.readUnsignedShort(), at = 0, was = tall;
                boolean top = how == 1;
                if (how == 0) { lines.clear(); scroll = 0; }
                for (int i = 0; i < n; i++) { Line l = new Line(); l.at = b.readLong(); l.kind = b.readByte(); l.who = Voice.text(b); l.text = Voice.text(b); if (top) { lines.add(at++, l); } else { lines.add(l); } }
                if (from >= 0) { earlier = from; asked = false; }
                if (how == 2 && scroll > 0) { layout(); scroll += Math.max(0, tall - was); }
                stale = true;
                return;
            }
            case Window.STATE:
                status = Voice.text(b); trouble = Voice.text(b); how = Voice.text(b);
                health = b.readInt(); most = Math.max(1, b.readInt()); men = b.readUnsignedShort(); temper = b.readByte();
                thinking = b.readBoolean(); near = b.readBoolean(); weapon = b.readByte(); favoured = b.readBoolean(); awake = b.readBoolean();
                return;
            case Window.MEMORY:
                memory.clear(); trusted.clear(); alarms.clear();
                for (int i = b.readUnsignedShort(); i > 0; i--) { memory.add(Voice.text(b)); }
                for (int i = b.readUnsignedByte(); i > 0; i--) { trusted.add(Voice.text(b)); }
                for (int i = b.readUnsignedByte(); i > 0; i--) { int m = b.readInt(); alarms.add(t("čez ", "in ") + m + " min: " + Voice.text(b)); }
                return;
            case Window.NOTE: note = Voice.text(b); noteUntil = System.currentTimeMillis() + 5000; return;
            default:
        }
    }
    private static void send(byte what, String... s) { ByteBuf b = Unpooled.buffer(); b.writeByte(what); for (String x : s) { Voice.text(b, x); } Window.toServer(b); }

    // ---- life of the window

    @Override public void initGui() {
        super.initGui();
        Keyboard.enableRepeatEvents(true);
        String was = field != null ? field.getText() : DRAFTS.containsKey(id) ? DRAFTS.get(id) : "";
        field = new GuiTextField(0, fontRenderer, guiLeft + L + 11, guiTop + H - 18, W - L - 48, 10);
        field.setMaxStringLength(Window.MOST);
        field.setEnableBackgroundDrawing(false);
        field.setTextColor(0xF4ECDA);
        field.setText(was);
        show(page);
        stale = true;
    }
    private void show(int p) { page = p; satchel.shown = p == THINGS; field.setFocused(p == TALK); }
    @Override public void onGuiClosed() { super.onGuiClosed(); Keyboard.enableRepeatEvents(false); if (field.getText().trim().isEmpty()) { DRAFTS.remove(id); } else { DRAFTS.put(id, field.getText()); } }
    @Override public void updateScreen() { super.updateScreen(); field.updateCursorCounter(); bar = bar < 0 ? health : bar + (health - bar) * 0.25F; }

    private void say(String s) {
        s = s.trim();
        if (s.isEmpty()) { return; }
        send(Window.SAY, s);
        scroll = 0;
    }
    @Override protected void keyTyped(char c, int key) throws IOException {
        if (page == TALK && key != Keyboard.KEY_ESCAPE) {
            if (key == Keyboard.KEY_RETURN || key == Keyboard.KEY_NUMPADENTER) { say(field.getText()); field.setText(""); return; }
            if (key == Keyboard.KEY_PRIOR) { scroll(70); return; }
            if (key == Keyboard.KEY_NEXT) { scroll(-70); return; }
            field.setFocused(true);
            field.textboxKeyTyped(c, key);
            return;
        }
        Slot s = getSlotUnderMouse();
        if (page == THINGS && key == Keyboard.KEY_F && s != null && s.slotNumber < Satchel.PACK && s.getHasStack()) { click(); send(Window.ORDER, "favour" + (favoured && s.getSlotIndex() == weapon ? -1 : s.getSlotIndex())); return; }
        super.keyTyped(c, key);
    }
    @Override protected void mouseClicked(int mx, int my, int b) throws IOException {
        int x = mx - guiLeft, y = my - guiTop;
        if (b == 0) {
            for (int i = 0; i < tabs(); i++) { if (in(x, y, L + 6 + i * 58, 6, 56, 16)) { click(); show(i); return; } }
            if (page == TALK && in(x, y, W - 32, H - 22, 24, 16)) { click(); say(field.getText()); field.setText(""); return; }
            if (page == TALK && rank > 0 && in(x, y, W - 60, 26, 52, 10)) { click(); deeds = !deeds; stale = true; return; }
            for (Button q : buttons) { if (q.page == page && in(x, y, q.x, q.y, q.w, 15)) { click(); if (q.ask) { say(q.id); show(TALK); } else { send(Window.ORDER, q.id, q.label); } return; } }
            if (page == MEMORY && rank == 2) { int i = fact(x, y); if (i >= 0 && x > W - 24) { click(); send(Window.FORGET, memory.get(i)); return; } }
        }
        field.mouseClicked(mx, my, b);
        if (page == TALK) { field.setFocused(true); if (x >= 0 && x < W && y >= 0 && y < H) { return; } }
        if (page == THINGS || x < 0 || y < 0 || x >= W || y >= H) { super.mouseClicked(mx, my, b); }
    }
    @Override public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int d = Mouse.getEventDWheel();
        if (d != 0) { scroll(d > 0 ? 24 : -24); }
    }
    private void scroll(int d) {
        if (page == MEMORY) { memoryScroll = Math.max(0, Math.min(Math.max(0, memoryTall - 174), memoryScroll - d)); return; }
        if (page != TALK) { return; }
        int max = Math.max(0, tall - view());
        scroll = Math.max(0, Math.min(max, scroll + d));
        if (scroll >= max - 40 && earlier > 0 && !asked) { asked = true; ByteBuf b = Unpooled.buffer(); b.writeByte(Window.MORE); b.writeInt(earlier); Window.toServer(b); }
    }
    private int tabs() { return rank > 0 ? 4 : 1; }
    private static boolean in(int x, int y, int l, int o, int w, int h) { return x >= l && y >= o && x < l + w && y < o + h; }
    private void click() { mc.getSoundHandler().playSound(PositionedSoundRecord.getMasterRecord(SoundEvents.UI_BUTTON_CLICK, 1)); }
    private Entity he() { return mc.world.getEntityByID(id); }

    // ---- drawing

    @Override public void drawScreen(int mx, int my, float f) {
        hover = null;
        drawDefaultBackground();
        super.drawScreen(mx, my, f);
        if (page == THINGS) { renderHoveredToolTip(mx, my); }
        if (hover != null && !hover.isEmpty()) { drawHoveringText(fontRenderer.listFormattedStringToWidth(hover, 170), mx, my); }
    }
    private static void field(int x, int y, int w, int h, int edge, int fill) { Gui.drawRect(x + 1, y, x + w - 1, y + h, edge); Gui.drawRect(x, y + 1, x + w, y + h - 1, edge); Gui.drawRect(x + 1, y + 1, x + w - 1, y + h - 1, fill); }

    @Override protected void drawGuiContainerBackgroundLayer(float f, int mx, int my) {
        int x = guiLeft, y = guiTop, ax = mx - x, ay = my - y;
        field(x - 3, y - 3, W + 6, H + 6, 0xFF0A0705, 0xFF6B4F2A);
        field(x - 1, y - 1, W + 2, H + 2, 0xFF2A1D11, 0xF0221A13);
        Gui.drawRect(x + L, y + 4, x + L + 1, y + H - 4, 0xFF4A3820);
        person(x, y, mx, my);
        String[] n = {t("Pogovor", "Talk"), t("Oprema", "Things"), t("Ukazi", "Orders"), t("Spomin", "Memory")};
        for (int i = 0; i < tabs(); i++) {
            int tx = L + 6 + i * 58;
            boolean on = page == i, over = in(ax, ay, tx, 6, 56, 16);
            field(x + tx, y + 6, 56, 16, on ? 0xFFB98A3C : 0xFF4A3820, on ? 0xFF4B3719 : over ? 0xFF3A2C1A : DARK);
            middle(n[i], x + tx + 28, y + 10, on ? GOLD : over ? CREAM : GREY);
        }
        switch (page) {
            case TALK: talk(x, y, ax, ay); break;
            case THINGS: things(x, y); break;
            case ORDERS: orders(x, y, ax, ay); break;
            default: memory(x, y, ax, ay);
        }
        if (System.currentTimeMillis() < noteUntil) {
            List<String> l = fontRenderer.listFormattedStringToWidth(note, W - 20);
            int h = l.size() * 10 + 6;
            field(x + 4, y + H + 6, W - 8, h, 0xFF8A3A2A, 0xF0301410);
            for (int i = 0; i < l.size(); i++) { fontRenderer.drawStringWithShadow(l.get(i), x + 10, y + H + 10 + i * 10, RED); }
        }
        GlStateManager.color(1, 1, 1, 1);
    }
    private void middle(String s, int x, int y, int c) { fontRenderer.drawStringWithShadow(s, x - fontRenderer.getStringWidth(s) / 2, y, c); }
    private void small(String s, float x, float y, int c) { GlStateManager.pushMatrix(); GlStateManager.translate(x, y, 0); GlStateManager.scale(0.75F, 0.75F, 1); fontRenderer.drawStringWithShadow(s, 0, 0, c); GlStateManager.popMatrix(); }
    private String cut(String s, int w) { return fontRenderer.getStringWidth(s) <= w ? s : fontRenderer.trimStringToWidth(s, w - 6) + "…"; }

    private void person(int x, int y, int mx, int my) {
        field(x + 5, y + 6, L - 11, 108, 0xFF4A3820, 0xFF120E0A);
        drawGradientRect(x + 6, y + 7, x + L - 7, y + 113, 0xFF2B2118, 0xFF0D0A07);
        Entity e = he();
        if (e instanceof EntityLivingBase) {
            float big = Math.max(0.3F, e.height);
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
            clip(x + 6, y + 7, L - 13, 106);
            int s = (int) Math.min(46, 84 / big);
            GlStateManager.color(1, 1, 1, 1);
            noppes.npcs.client.renderer.RenderNPCInterface.nameless = true;
            try { GuiInventory.drawEntityOnScreen(x + L / 2, y + 106, s, x + L / 2 - mx, y + 106 - big * s * 0.85F - my, (EntityLivingBase) e); }
            finally { noppes.npcs.client.renderer.RenderNPCInterface.nameless = false; }
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
        } else { middle(t("daleč stran", "far away"), x + L / 2, y + 56, GREY); }
        middle(cut(name, L - 8), x + L / 2, y + 118, GOLD);
        GlStateManager.pushMatrix(); GlStateManager.translate(x + L / 2F, y + 129, 0); GlStateManager.scale(0.75F, 0.75F, 1); String tt = cut(title, (int) ((L - 8) / 0.75F)); fontRenderer.drawStringWithShadow(tt, -fontRenderer.getStringWidth(tt) / 2, 0, GREY); GlStateManager.popMatrix();
        float k = Math.max(0, Math.min(1, (bar < 0 ? health : bar) / most));
        field(x + 6, y + 139, L - 13, 10, 0xFF0A0705, 0xFF2A1512);
        int hw = (int) ((L - 15) * k), c = k > 0.6F ? 0xFF4E9A3C : k > 0.3F ? 0xFFC08A2A : 0xFFB03428;
        Gui.drawRect(x + 7, y + 140, x + 7 + hw, y + 148, c); Gui.drawRect(x + 7, y + 140, x + 7 + hw, y + 143, 0x30FFFFFF);
        String hp = health + " / " + most;
        small(hp, x + L / 2F - fontRenderer.getStringWidth(hp) * 0.375F, y + 141.5F, 0xFFFFFFFF);
        List<String> l = new ArrayList<String>(fontRenderer.listFormattedStringToWidth(thinking ? t("razmišlja", "is thinking") + dots() : status, (int) ((L - 12) / 0.75F)));
        if (l.size() > 3) { l = l.subList(0, 3); }
        for (int i = 0; i < l.size(); i++) { small(l.get(i), x + 7, y + 154 + i * 8, thinking ? GOLD : CREAM); }
        if (men > 0) { small(t("četa: ", "company: ") + men, x + 7, y + 180, 0xFFA8C4E0); }
        if (!trouble.isEmpty()) { small("! " + cut(trouble, (int) ((L - 16) / 0.75F)), x + 7, y + 189, RED); }
        else if (!awake) { small(t("Claude je izklopljen", "Claude is off"), x + 7, y + 189, RED); }
        String[] r = {t("Tujec", "Stranger"), t("Zaupnik", "Trusted"), t("Gospodar", "Lord")};
        small(t("Ti: ", "You: ") + r[Math.max(0, Math.min(2, rank))], x + 7, y + 201, GREY);
    }
    private static String dots() { return "...".substring(0, 1 + (int) (System.currentTimeMillis() / 400 % 3)); }
    private void clip(int x, int y, int w, int h) { double k = mc.displayWidth / (double) width; double q = mc.displayHeight / (double) height; GL11.glScissor((int) (x * k), (int) (mc.displayHeight - (y + h) * q), (int) Math.ceil(w * k), (int) Math.ceil(h * q)); }

    // ---- the talk

    private int view() { return H - 26 - 38; }
    private ResourceLocation face(Entity e) {
        if (e instanceof EntityNPCInterface) { return ((EntityNPCInterface) e).textureLocation; }
        return e instanceof net.minecraft.client.entity.AbstractClientPlayer ? ((net.minecraft.client.entity.AbstractClientPlayer) e).getLocationSkin() : null;
    }
    private void layout() {
        stale = false;
        rows.clear();
        int w = W - L - 24, y = 0;
        SimpleDateFormat day = new SimpleDateFormat(sl() ? "d. M. yyyy" : "d MMM yyyy", java.util.Locale.ENGLISH), clock = new SimpleDateFormat("HH:mm");
        String date = "", before = "";
        long at = 0;
        for (Line l : lines) {
            if (l.kind == 3 && !deeds) { continue; }
            String d = day.format(new Date(l.at));
            if (!d.equals(date)) { date = d; before = ""; Row r = new Row(); r.text = d.equals(day.format(new Date())) ? t("danes", "today") : d; r.color = 0xFFB08D4E; r.y = y + 2; r.h = 12; r.box = 1; rows.add(r); y += 14; }
            if (l.kind == 2 || l.kind == 3) {
                List<String> q = fontRenderer.listFormattedStringToWidth(l.text, (int) (w / 0.75F) - 16);
                if (l.kind == 2 && !deeds && q.size() > 2) { String more = q.get(1); q = new ArrayList<String>(q.subList(0, 2)); q.set(1, more + "…"); }
                for (int i = 0; i < q.size(); i++) { Row r = new Row(); r.text = (i == 0 ? l.kind == 3 ? "\u2022 " : "\u2013 " : "  ") + q.get(i); r.color = l.kind == 3 ? 0xFF7E93A8 : 0xFF8C8272; r.y = y; r.h = 8; r.box = 2; rows.add(r); y += 8; }
                y += 3; before = "";
                continue;
            }
            boolean me = l.kind == 0 && l.who.equals(mc.player.getName());
            if (!l.who.equals(before) || l.at - at > 300000) { Row r = new Row(); r.head = l.who + "  " + clock.format(new Date(l.at)); r.text = ""; r.right = me; r.y = y + 1; r.h = 9; r.color = me ? 0xFF9DB7D6 : l.kind == 1 ? 0xFFD9B468 : 0xFFA3C495; r.box = 3; r.face = l.kind == 1 ? face(he()) : me ? face(mc.player) : null; rows.add(r); y += 11; }
            before = l.who; at = l.at;
            List<String> q = fontRenderer.listFormattedStringToWidth(l.text, w - 44);
            int wide = 0;
            for (String s : q) { wide = Math.max(wide, fontRenderer.getStringWidth(s)); }
            Row r = new Row();
            r.text = String.join("\n", q); r.w = wide + 8; r.h = q.size() * 10 + 5; r.y = y; r.right = me; r.color = CREAM;
            r.box = me ? 0xFF2B3B50 : l.kind == 1 ? 0xFF3D2F1C : 0xFF2C3A27;
            rows.add(r);
            y += r.h + 3;
        }
        tall = y;
    }
    private void talk(int x, int y, int ax, int ay) {
        if (stale) { layout(); }
        int l = x + L + 6, o = y + 37, w = W - L - 12, h = view();
        if (rank > 0) { boolean over = in(ax, ay, W - 60, 26, 52, 10); small((deeds ? "[x] " : "[ ] ") + t("dejanja", "deeds"), x + W - 56, y + 28, over ? CREAM : GREY); if (over) { hover = t("Pokaže tudi, kaj je pri tem naredil.", "Shows also what he did about it."); } }
        small(t("Vse, kar sta si povedala", "Everything that was said"), l + 2, y + 28, GREY);
        field(l, o - 1, w, h + 2, 0xFF3A2C1A, 0xFF120E0A);
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        clip(l + 1, o, w - 2, h);
        int off = tall < h ? 0 : h - tall + scroll, last = rows.size() - 1;
        for (int i = 0; i <= last; i++) {
            Row r = rows.get(i);
            int q = o + 3 + r.y + off - (tall < h ? 0 : 4);
            if (q + r.h < o || q > o + h) { continue; }
            if (r.box == 1) { int m = l + w / 2, k = fontRenderer.getStringWidth(r.text) / 2 + 6; Gui.drawRect(l + 10, q + 4, m - k, q + 5, 0xFF3A2C1A); Gui.drawRect(m + k, q + 4, l + w - 14, q + 5, 0xFF3A2C1A); middle(r.text, m, q, r.color); }
            else if (r.box == 2) { small(r.text, l + 8, q, r.color); }
            else if (r.box == 3) {
                int k = r.face == null ? 0 : 11, tw = (int) (fontRenderer.getStringWidth(r.head) * 0.75F), a = r.right ? l + w - 12 - tw - k : l + 6;
                if (r.face != null) { head(r.face, r.right ? l + w - 20 : a, q, 8); }
                small(r.head, r.right ? a : a + k, q + 1, r.color);
            } else {
                int a = r.right ? l + w - 12 - r.w : l + 6, n = 0;
                field(a, q, r.w, r.h, 0xFF0A0705, r.box);
                for (String s : r.text.split("\n")) { fontRenderer.drawStringWithShadow(s, a + 4, q + 3 + 10 * n++, r.color); }
            }
        }
        if (lines.isEmpty()) { middle(t("Pozdravi ga.", "Say hello."), l + w / 2, o + h / 2 - 4, GREY); }
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
        if (tall > h) { int k = Math.max(12, h * h / tall), p = (int) ((h - k) * (1 - scroll / (float) (tall - h))); Gui.drawRect(l + w - 5, o + 1, l + w - 2, o + h - 1, 0xFF1D1610); Gui.drawRect(l + w - 5, o + p, l + w - 2, o + p + k, 0xFF8A6A35); }
        if (thinking) { String s = name + t(" razmišlja", " is thinking") + dots(); int k = (int) (fontRenderer.getStringWidth(s) * 0.75F) + 8; field(l + 4, o + h - 12, k, 11, 0xFF6B4F2A, 0xFF1D1610); small(s, l + 8, o + h - 9, GOLD); }
        field(l, y + H - 23, w - 32, 18, field.isFocused() ? 0xFF8A6A35 : 0xFF4A3820, 0xFF0D0A07);
        if (field.getText().isEmpty()) { fontRenderer.drawString(cut(t("Napiši ", "Write to ") + name + (sl() ? "u" : "") + "…", w - 50), l + 12, y + H - 18, 0xFF5E564B); }
        field.drawTextBox();
        boolean over = in(ax, ay, W - 32, H - 22, 24, 16);
        field(x + W - 34, y + H - 23, 28, 18, 0xFFB98A3C, over ? 0xFF6A4C20 : 0xFF4B3719);
        middle("\u00bb", x + W - 20, y + H - 18, GOLD);
    }
    private void head(ResourceLocation skin, int x, int y, int s) {
        mc.getTextureManager().bindTexture(skin);
        int w = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH), h = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
        float th = w > 0 && h * 2 == w ? 32 : 64;
        GlStateManager.color(1, 1, 1, 1);
        Gui.drawScaledCustomSizeModalRect(x, y, 8, 8, 8, 8, s, s, 64, th);
        GlStateManager.enableBlend();
        Gui.drawScaledCustomSizeModalRect(x, y, 40, 8, 8, 8, s, s, 64, th);
    }

    // ---- his things

    private void things(int x, int y) {
        fontRenderer.drawStringWithShadow(cut(t("Nahrbtnik: ", "Pack of ") + name, 150), x + Satchel.X, y + 31, near ? GOLD : RED);
        small(t("Tvoje stvari", "Your things"), x + Satchel.X, y + 122, GREY);
        for (Slot s : inventorySlots.inventorySlots) {
            boolean his = s.slotNumber < Satchel.HIS, arm = his && s.slotNumber < Satchel.PACK && s.getSlotIndex() == weapon && s.getHasStack();
            int a = x + s.xPos - 1, o = y + s.yPos - 1;
            field(a, o, 18, 18, arm ? favoured ? 0xFFFFD75A : 0xFFB98A3C : his ? 0xFF5A4628 : 0xFF3C3A38, arm ? 0xFF4B3719 : his ? 0xFF1C1610 : 0xFF1B1A19);
            if (s.slotNumber >= Satchel.PACK && his && !s.getHasStack()) { String[] g = {t("čelada", "head"), t("prsi", "chest"), t("noge", "legs"), t("čevlji", "feet"), t("roka", "hand")}; GlStateManager.pushMatrix(); GlStateManager.translate(a + 9, o + 7, 0); GlStateManager.scale(0.5F, 0.5F, 1); String k = g[s.slotNumber - Satchel.PACK]; fontRenderer.drawString(k, -fontRenderer.getStringWidth(k) / 2, 0, 0xFF6A5A44); GlStateManager.popMatrix(); }
        }
        // What it all comes to.
        int food = 0, arrows = 0, armour = 0, k = 0;
        for (int i = 0; i < Satchel.HIS && i < inventorySlots.inventorySlots.size(); i++) {
            ItemStack s = inventorySlots.getSlot(i).getStack();
            if (s.getItem() instanceof net.minecraft.item.ItemFood) { food += s.getCount(); }
            if (s.getItem() instanceof net.minecraft.item.ItemArrow) { arrows += s.getCount(); }
            if (i >= Satchel.PACK && s.getItem() instanceof net.minecraft.item.ItemArmor) { armour += ((net.minecraft.item.ItemArmor) s.getItem()).damageReduceAmount; }
        }
        ItemStack arm = weapon >= 0 && weapon < Satchel.PACK ? inventorySlots.getSlot(weapon).getStack() : ItemStack.EMPTY;
        String[][] v = {{t("Udarec", "Blow"), arm.isEmpty() ? t("pest!", "fist!") : String.format(java.util.Locale.ENGLISH, "%.0f", Pack.damage(arm))}, {t("Oklep", "Armour"), "" + armour}, {t("Puščice", "Arrows"), "" + arrows}, {t("Hrana", "Food"), "" + food}};
        for (String[] q : v) { small(q[0], x + 294, y + 44 + k * 20, GREY); fontRenderer.drawStringWithShadow(q[1], x + 294, y + 51 + k++ * 20, arm.isEmpty() && k == 1 ? RED : CREAM); }
        small("[F] " + t("orožje", "weapon"), x + 292, y + 130, 0xFF7A705F);
        if (!near) { small(t("Predaleč:", "Too far:"), x + 292, y + 146, RED); small(t("stopi bliže", "go nearer"), x + 292, y + 154, RED); }
    }
    @Override protected void renderHoveredToolTip(int mx, int my) {
        super.renderHoveredToolTip(mx, my);
        if (mx > guiLeft + 288 && mx < guiLeft + W && my > guiTop + 126 && my < guiTop + 140) { drawHoveringText(fontRenderer.listFormattedStringToWidth(t("Z miško na orožju pritisni F: s tem se bo boril. Sicer vzame najboljše, obrobljeno z zlato.", "Point at a weapon and press F: he fights with that one. Otherwise he takes the best, framed in gold."), 170), mx, my); }
    }

    // ---- orders and memory

    private void orders(int x, int y, int ax, int ay) {
        fontRenderer.drawStringWithShadow(t("Znamenja z roko: uboga takoj", "Signs with the hand: he obeys at once"), x + L + 8, y + 28, GOLD);
        fontRenderer.drawStringWithShadow(t("Narava", "Nature"), x + L + 8, y + 150, GOLD);
        fontRenderer.drawStringWithShadow(t("Vprašaj ga", "Ask him"), x + L + 8, y + 166, GOLD);
        for (Button b : buttons) {
            boolean over = in(ax, ay, b.x, b.y, b.w, 15), on = b.id.equals("temper" + temper) || b.id.equals(how);
            field(x + b.x, y + b.y, b.w, 15, on ? 0xFFB98A3C : over ? 0xFF8A6A35 : 0xFF4A3820, on ? 0xFF4B3719 : over ? 0xFF3A2C1A : DARK);
            String s = b.label;
            if (b.ask) { GlStateManager.pushMatrix(); GlStateManager.translate(x + b.x + b.w / 2F, y + b.y + 4.5F, 0); GlStateManager.scale(0.85F, 0.85F, 1); fontRenderer.drawStringWithShadow(s, -fontRenderer.getStringWidth(s) / 2, 0, over ? GOLD : CREAM); GlStateManager.popMatrix(); }
            else { middle(cut(s, b.w - 4), x + b.x + b.w / 2, y + b.y + 4, on || over ? GOLD : CREAM); }
            if (over) { hover = b.tip; }
        }
    }
    private final List<int[]> facts = new ArrayList<int[]>();
    private int fact(int x, int y) { if (y < 26 || y > H - 8) { return -1; } for (int i = 0; i < facts.size(); i++) { if (in(x, y, L + 6, facts.get(i)[0], W - L - 12, facts.get(i)[1])) { return i; } } return -1; }
    private void memory(int x, int y, int ax, int ay) {
        int l = x + L + 6, w = W - L - 12, o = y + 28, h = 178, q = o - memoryScroll;
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        clip(l, o, w, h);
        fontRenderer.drawStringWithShadow(t("Kar si je zapomnil", "What he remembers") + " (" + memory.size() + ")", l + 2, q, GOLD); q += 13;
        facts.clear();
        for (int i = 0; i < memory.size(); i++) {
            List<String> s = fontRenderer.listFormattedStringToWidth(memory.get(i), (int) ((w - 26) / 0.75F));
            int k = s.size() * 8 + 5;
            boolean over = in(ax, ay, L + 6, q - y, w, k) && ay > 26;
            field(l, q, w, k, over ? 0xFF6B4F2A : 0xFF3A2C1A, DARK);
            for (int j = 0; j < s.size(); j++) { small(s.get(j), l + 5, q + 3 + j * 8, CREAM); }
            if (rank == 2 && over) { fontRenderer.drawStringWithShadow("x", l + w - 11, q + k / 2 - 4, ax > W - 24 ? RED : GREY); if (ax > W - 24) { hover = t("Naj to pozabi.", "Let him forget it."); } }
            facts.add(new int[] {q - y, k});
            q += k + 2;
        }
        if (memory.isEmpty()) { small(t("Še nič posebnega.", "Nothing special yet."), l + 4, q, GREY); q += 12; }
        q += 5;
        fontRenderer.drawStringWithShadow(t("Komu zaupaš, uboga tudi", "Those you trust, whom he obeys too"), l + 2, q, GOLD); q += 12;
        List<String> s = new ArrayList<String>(trusted.isEmpty() ? Arrays.asList(t("nikomur; reci mu: ", "nobody; tell him: ") + t("\"Zaupaj igralcu Ana.\"", "\"Trust the player Ana.\"")) : trusted);
        for (String k : s) { small(k, l + 4, q, trusted.isEmpty() ? GREY : CREAM); q += 9; }
        if (!alarms.isEmpty()) { q += 5; fontRenderer.drawStringWithShadow(t("Na kaj mora misliti", "What he has to think of"), l + 2, q, GOLD); q += 12; for (String k : alarms) { for (String z : fontRenderer.listFormattedStringToWidth(k, (int) ((w - 8) / 0.75F))) { small(z, l + 4, q, CREAM); q += 9; } } }
        memoryTall = q + memoryScroll - o;
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
    }
}
