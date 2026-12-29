package noppes.npcs.rework.slave.client;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import noppes.npcs.rework.slave.Net;
import noppes.npcs.rework.slave.Plan;
import noppes.npcs.rework.slave.Slaves;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/** The whistle's menu: towns, slaves, and a new town out of words. */
final class GuiWhistle extends GuiScreen {
    private static final int PAPER = 0xf0122029, PANEL = 0xff1a2d38, HOVER = 0xff284452, ON = 0xff23645e, GOLD = 0xffffdb91, SEA = 0xff7de2cb, WHITE = 0xffe8eef0, MUTED = 0xff8fa6ae, RED = 0xffff8880;
    private static final String[] KINDS = {"VILLAGE", "HARBOUR", "FORT", "HAMLET"}, THEMES = {"", "VILLAGE", "HARBOUR", "NORDIC", "SOUTH", "DESERT"};
    private static final String[] ORDERS = {"AUTO", "BUILD", "MINE", "WOOD", "FOLLOW", "STAY", "REST"};
    private static final int[] PER = {8, 4, 4, 4};
    private static NBTTagList files = new NBTTagList();
    private static int tab, kind, theme, size;
    private static String text = "";
    private static Ghost small;

    private final List<Hit> hits = new ArrayList<Hit>();
    private int left, top, end, bottom, mx, my, offset;
    private float angle = 35;
    private int dragX;
    private boolean spinning;
    private String tip = "";
    private GuiTextField field;

    private abstract static class Hit { int x, y, w, h; abstract void go(); }

    static void forget() { if (small != null) { small.clear(); small = null; } }

    private static String t(String sl, String en) { return Slaves.t(sl, en); }
    static String how(NBTTagCompound p) {
        String s = p.getString("State");
        int part = (int) (p.getFloat("Part") * 100);
        return s.equals("DRAFT") ? t("predogled", "preview") : s.equals("PAUSED") ? t("ustavljeno ", "paused ") + part + " %" : s.equals("DONE") ? t("zgrajeno", "built") : t("gradijo ", "building ") + part + " %";
    }

    @Override public void initGui() {
        Keyboard.enableRepeatEvents(true);
        int w = Math.min(width - 12, 430), h = Math.min(height - 12, 260);
        left = (width - w) / 2; end = left + w; top = (height - h) / 2; bottom = top + h;
        field = new GuiTextField(0, fontRenderer, left + 14, top + 69, w - 28, 12);
        field.setMaxStringLength(400);
        field.setEnableBackgroundDrawing(false);
        field.setText(text);
        field.setFocused(true);
    }
    @Override public void onGuiClosed() { Keyboard.enableRepeatEvents(false); forget(); }
    @Override public boolean doesGuiPauseGame() { return false; }
    @Override public void updateScreen() { field.updateCursorCounter(); if (mc.world.getTotalWorldTime() % 20 == 0) { send("menu"); } }

    private static void send(String what, Object... kv) {
        NBTTagCompound c = new NBTTagCompound();
        c.setString("Do", what);
        for (int i = 0; i < kv.length; i += 2) {
            String k = (String) kv[i];
            Object v = kv[i + 1];
            if (v instanceof Integer) { c.setInteger(k, (Integer) v); } else if (v instanceof Boolean) { c.setBoolean(k, (Boolean) v); } else if (v instanceof Long) { c.setLong(k, (Long) v); } else { c.setString(k, (String) v); }
        }
        Net.order(c);
    }

    private boolean in(int x, int y, int w, int h) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    private void text(String s, int x, int y, int color, int max) { fontRenderer.drawString(fontRenderer.trimStringToWidth(s, max), x, y, color); }
    private void button(String s, int x, int y, int w, int h, boolean on, String hint, Hit go) {
        boolean over = in(x, y, w, h);
        drawRect(x, y, x + w, y + h, over ? HOVER : on ? ON : PANEL);
        String c = fontRenderer.trimStringToWidth(s, w - 4);
        fontRenderer.drawString(c, x + (w - fontRenderer.getStringWidth(c)) / 2, y + (h - 8) / 2, on || over ? SEA : WHITE);
        if (over && !hint.isEmpty()) { tip = hint; }
        area(x, y, w, h, go);
    }
    private void area(int x, int y, int w, int h, Hit go) { go.x = x; go.y = y; go.w = w; go.h = h; hits.add(go); }
    private static Hit say(final String what, final Object... kv) { return new Hit() { @Override void go() { send(what, kv); } }; }
    private Hit tab(final int n) { return new Hit() { @Override void go() { tab = n; offset = 0; } }; }

    @Override public void drawScreen(int x, int y, float partial) {
        mx = x; my = y;
        hits.clear();
        tip = "";
        drawDefaultBackground();
        drawRect(left - 1, top - 1, end + 1, bottom + 1, 0xff55717a);
        drawRect(left, top, end, bottom, PAPER);
        drawRect(left, top, end, top + 2, GOLD);
        NBTTagCompound s = SlaveClient.state;
        text(t("Sužnji", "Slaves"), left + 8, top + 9, GOLD, 100);
        int[] have = s.getIntArray("Stock"), need = s.getIntArray("Missing");
        String[] what = {t("les", "wood"), t("kamen", "stone"), t("ruda", "ore"), t("zemlja", "earth")};
        for (int i = 0, q = left + 62; i < 4 && have.length == 4 && need.length == 4; i++) {
            String a = what[i] + " " + have[i] / PER[i] + (need[i] > 0 ? " (−" + (need[i] + PER[i] - 1) / PER[i] + ")" : "");
            text(a, q, top + 9, need[i] > 0 ? RED : MUTED, end - q - 24);
            q += fontRenderer.getStringWidth(a) + 9;
        }
        button("x", end - 20, top + 5, 15, 15, false, "", new Hit() { @Override void go() { mc.displayGuiScreen(null); } });
        if (s.hasKey("Files")) { files = s.getTagList("Files", 8); }
        String[] tabs = {t("Načrti", "Plans"), t("Sužnji", "Slaves") + " " + s.getTagList("Slaves", 10).tagCount(), t("Novo naselje", "New settlement"), t("Shranjeno", "Kept")};
        int w = (end - left - 16) / 4;
        for (int i = 0; i < 4; i++) { button(tabs[i], left + 6 + i * (w + 2), top + 25, w, 18, tab == i, "", tab(i)); }
        if (tab == 0) { plans(s, partial); } else if (tab == 1) { slaves(s); } else if (tab == 2) { fresh(); } else { kept(); }
        if (!tip.isEmpty()) { drawHoveringText(tip, mx, my); }
        GlStateManager.disableLighting();
    }

    // ---- plans

    private void plans(NBTTagCompound s, float partial) {
        NBTTagList l = s.getTagList("Plans", 10);
        int split = left + (end - left) * 42 / 100, y0 = top + 49, row = 26, rows = Math.max(1, (bottom - y0 - 6) / row);
        if (l.tagCount() == 0) {
            text(t("Ni še nobenega načrta.", "No plans yet."), left + 10, y0 + 6, WHITE, end - left - 20);
            text(t("Opiši naselje v zavihku Novo naselje ali postavi stavbo z gradbeno palico.", "Describe one under New settlement, or place a building with the wand."), left + 10, y0 + 20, MUTED, end - left - 20);
            return;
        }
        offset = Math.max(0, Math.min(offset, l.tagCount() - rows));
        if (SlaveClient.plan(SlaveClient.chosen) == null) { SlaveClient.chosen = l.getCompoundTagAt(l.tagCount() - 1).getInteger("Id"); }
        for (int i = offset; i < l.tagCount() && i < offset + rows; i++) {
            NBTTagCompound p = l.getCompoundTagAt(i);
            final int id = p.getInteger("Id");
            int y = y0 + (i - offset) * row;
            boolean on = id == SlaveClient.chosen;
            drawRect(left + 6, y, split - 6, y + row - 2, on ? 0xff2a5156 : in(left + 6, y, split - left - 12, row - 2) ? HOVER : PANEL);
            text(p.getString("Name"), left + 11, y + 3, on ? GOLD : WHITE, split - left - 22);
            text(how(p), left + 11, y + 13, MUTED, split - left - 22);
            drawRect(left + 6, y + row - 4, left + 6 + (int) ((split - left - 12) * p.getFloat("Part")), y + row - 2, SEA);
            area(left + 6, y, split - left - 12, row - 2, new Hit() { @Override void go() { SlaveClient.chosen = id; } });
        }
        NBTTagCompound p = SlaveClient.plan(SlaveClient.chosen);
        if (p == null) { return; }
        final int id = p.getInteger("Id");
        String how = p.getString("State");
        boolean draft = how.equals("DRAFT"), service = p.getBoolean("Service"), town = p.getBoolean("Town");
        int x = split, w = end - 6 - x, low = bottom - (draft ? 70 : 48);
        drawRect(x, y0, end - 6, low, 0xff0e1c25);
        text(p.getString("Name"), x + 6, y0 + 5, GOLD, w - 12);
        text(p.getTagList("Lots", 10).tagCount() + t(" delov · ", " parts · ") + p.getInteger("All") + t(" kock", " blocks"), x + 6, y0 + 16, MUTED, w - 12);
        Ghost g = SlaveClient.ghosts.get(id);
        if (g != null) { picture(g, x + w / 2, (y0 + 26 + low) / 2, w - 12, low - y0 - 34); }
        int[] bill = p.getIntArray("Bill"), have = s.getIntArray("Stock");
        if (bill.length == 4 && have.length == 4 && !service) {
            String[] what = {t("les", "wood"), t("kamen", "stone"), t("ruda", "ore"), t("zemlja", "earth")};
            for (int i = 0, q = x; i < 4; i++) { if (bill[i] == 0) { continue; } String a = what[i] + " " + bill[i] / PER[i]; text(a, q, low + 3, have[i] >= bill[i] || s.getBoolean("Free") ? SEA : RED, end - q - 6); q += fontRenderer.getStringWidth(a) + 8; }
        }
        int y = low + 14, b = (w - 4) / 3;
        if (draft) {
            button(t("Zgradite!", "Build it!"), x, y, b, 17, true, t("Sužnji začnejo graditi", "The slaves start building"), say("build", "Plan", id));
            button(town ? t("Drugačno", "Another one") : t("Zavrti", "Turn"), x + b + 2, y, b, 17, false, town ? t("Isto naročilo, drugačna razporeditev", "The same wish, laid out differently") : "", town ? say("again", "Plan", id) : say("move", "Plan", id, "Turn", 1));
            button(t("Zavrzi", "Discard"), x + 2 * b + 4, y, b, 17, false, "", remove(id));
            y += 19;
            button(t("Prestavi sem", "Bring here"), x, y, b, 17, false, t("Na mesto, kjer stojiš", "To where you stand"), say("here", "Plan", id));
            String[] dir = {"S", "J", "Z", "V", "+", "−"}, dirEn = {"N", "S", "W", "E", "+", "−"};
            int[][] d = {{0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}, {0, 1, 0}, {0, -1, 0}};
            int n = (w - b - 2) / 6, k = isShiftKeyDown() ? 8 : 1;
            for (int i = 0; i < 6; i++) { button(t(dir[i], dirEn[i]), x + b + 2 + i * n, y, n - 1, 17, false, t("Premakni za ", "Move by ") + k + t(" (Shift: 8)", " (Shift: 8)"), say("move", "Plan", id, "X", d[i][0] * k, "Y", d[i][1] * k, "Z", d[i][2] * k)); }
        } else if (!how.equals("DONE")) {
            button(how.equals("PAUSED") ? t("Nadaljuj", "Go on") : t("Ustavi", "Pause"), x, y, b, 17, false, "", say("pause", "Plan", id));
            if (!service) { button(t("Opusti", "Give up"), x + b + 2, y, b, 17, false, t("Kar stoji, ostane; odre pospravijo", "What stands, stays; scaffolds go"), remove(id)); }
        } else if (!service) {
            button(t("Popravi", "Repair"), x, y, b, 17, false, t("Sužnji zapolnijo, kar manjka", "The slaves fill in what is missing"), say("build", "Plan", id));
            button(t("Pozabi", "Forget"), x + b + 2, y, b, 17, false, t("Naselje ostane, načrt se izbriše", "The town stays, its plan goes"), remove(id));
        }
        button("♥", end - 24, y0 + 3, 15, 13, false, t("Shrani načrt", "Keep the plan"), say("keep", "Plan", id));
        if (!s.getString("Trouble").isEmpty()) { text(s.getString("Trouble"), x, bottom - 12, RED, w); }
    }
    private Hit remove(final int id) { return new Hit() { @Override void go() { send("remove", "Plan", id); SlaveClient.chosen = 0; } }; }

    private void picture(Ghost g, int cx, int cy, int w, int h) {
        if (small == null || small.plan != g.plan) { forget(); small = new Ghost(g.plan, true); }
        Plan p = g.plan;
        long stop = System.nanoTime() + 6000000L;
        for (int i = 0; i < p.lots.size() && System.nanoTime() < stop; i++) { small.refresh(mc.world, i, 0); }
        if (!spinning) { angle += 0.25F; }
        double a = Math.toRadians(angle), c = Math.abs(Math.cos(a)), sn = Math.abs(Math.sin(a)), dx = p.x1 - p.x0 + 1, dz = p.z1 - p.z0 + 1, dy = p.y1 - p.y0 + 1;
        double k = Math.min(w / (dx * c + dz * sn), h / (dy * 0.87 + (dx * sn + dz * c) * 0.5));
        mc.getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
        GlStateManager.disableLighting();
        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        GlStateManager.enableTexture2D();
        GlStateManager.enableAlpha();
        GlStateManager.enableCull();
        GlStateManager.clear(256);
        GlStateManager.pushMatrix();
        GlStateManager.translate(cx, cy, 300);
        GlStateManager.scale(k, -k, Math.min(k, 200 / Math.max(dx, dz)));
        GlStateManager.rotate(30, 1, 0, 0);
        GlStateManager.rotate(angle, 0, 1, 0);
        GlStateManager.translate(-dx / 2, -dy / 2, -dz / 2);
        for (int i = 0; i < p.lots.size(); i++) { Plan.Lot l = p.lots.get(i); GlStateManager.pushMatrix(); GlStateManager.translate(l.x0 - p.x0, l.y0 - p.y0, l.z0 - p.z0); small.draw(i); GlStateManager.popMatrix(); }
        GlStateManager.popMatrix();
        GlStateManager.resetColor();
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.disableDepth();
        area(cx - w / 2, cy - h / 2, w, h, new Hit() { @Override void go() { spinning = true; dragX = mx; } });
    }

    // ---- slaves

    private void slaves(NBTTagCompound s) {
        String[] names = GuiSlaveRole.orders();
        int y = top + 48, w = (end - left - 12) / 7;
        for (int i = 0; i < 7; i++) { button(names[i], left + 6 + i * w, y, w - 2, 17, false, t("Vsi: ", "All: ") + names[i], say("order", "Who", "", "Order", ORDERS[i])); }
        NBTTagList l = s.getTagList("Slaves", 10);
        int y0 = y + 22, row = 15, rows = Math.max(1, (bottom - y0 - 28) / row);
        offset = Math.max(0, Math.min(offset, l.tagCount() - rows));
        if (l.tagCount() == 0) { text(t("Nimaš še sužnjev.", "You have no slaves yet."), left + 10, y0 + 4, WHITE, end - left - 20); }
        for (int i = offset; i < l.tagCount() && i < offset + rows; i++) {
            NBTTagCompound m = l.getCompoundTagAt(i);
            int yy = y0 + (i - offset) * row, k = 0;
            for (int j = 0; j < 7; j++) { if (ORDERS[j].equals(m.getString("Order"))) { k = j; } }
            drawRect(left + 6, yy, end - 6, yy + row - 1, PANEL);
            text(m.getString("Name"), left + 10, yy + 3, WHITE, 60);
            boolean human = m.getBoolean("Human");
            text(m.getString("Doing"), left + 74, yy + 3, MUTED, end - left - 74 - (human ? 196 : 158));
            String id = m.getUniqueId("Id").toString();
            if (human) {
                // Strength, food and mood.
                int[] v = {m.getInteger("Energy"), m.getInteger("Food"), m.getInteger("Mood")}, col = {0xff62b6e0, 0xffd9a24a, 0xffe07a9a};
                for (int j = 0; j < 3; j++) { int bx = end - 192, by = yy + 2 + j * 4; drawRect(bx, by, bx + 34, by + 3, 0xff0c171f); drawRect(bx, by, bx + 34 * v[j] / 100, by + 3, col[j]); }
                if (in(end - 192, yy, 34, row - 1)) { tip = t("Moč ", "Strength ") + v[0] + t(" · hrana ", " · food ") + v[1] + t(" · volja ", " · mood ") + v[2]; }
            }
            if (!m.getString("Order").isEmpty()) { button(human ? "☺" : "⚙", end - 154, yy, 24, row - 1, human, human ? t("Človek: dela in živi. Klikni za robota.", "A man: works and lives. Click for a machine.") : t("Robot: samo dela. Klikni za človeka.", "A machine: only works. Click for a man."), say("human", "Who", id, "On", !human)); }
            button(names[k], end - 126, yy, s.getBoolean("May") ? 104 : 120, row - 1, k > 0, t("Klikni za drugo naročilo", "Click for another order"), say("order", "Who", id, "Order", ORDERS[(k + 1) % 7]));
            if (s.getBoolean("May")) { button("x", end - 20, yy, 14, row - 1, false, t("Odslovi", "Dismiss"), say("dismiss", "Who", id)); }
        }
        y = bottom - 22;
        int q = left + 6;
        if (s.getBoolean("May")) {
            for (int n : new int[] {1, 5, 20}) { button("+" + n, q, y, 28, 17, false, t("Novi sužnji", "New slaves"), say("spawn", "N", n)); q += 30; }
            button(t("Skrinje", "Chests"), q, y, 52, 17, false, t("Štiri skrinje v tvojo torbo", "Four chests into your bag"), say("chests")); q += 54;
            button((s.getBoolean("Free") ? "[x] " : "[ ] ") + t("Zastonj", "Free"), q, y, 66, 17, s.getBoolean("Free"), t("Gradijo brez materiala", "They build without material"), say("free", "On", !s.getBoolean("Free"))); q += 68;
        }
        boolean people = s.getBoolean("Human");
        button(people ? t("☺ Ljudje", "☺ People") : t("⚙ Roboti", "⚙ Machines"), q, y, 62, 17, people, people ? t("Vsi delajo in živijo kot ljudje: počasneje. Klikni za robote.", "All work and live as people: slower. Click for machines.") : t("Vsi samo delajo. Klikni, da zaživijo kot ljudje.", "All only work. Click to let them live as people."), say("human", "Who", "", "On", !people)); q += 64;
        button(t("Vzemi pod svoje", "Take over"), q, y, 90, 17, false, t("Sužnji brez gospodarja v bližini", "Slaves nearby without a master"), say("recruit"));
    }

    // ---- files

    private void kept() {
        int y0 = top + 49, row = 17, rows = Math.max(1, (bottom - y0 - 8) / row);
        if (files.tagCount() == 0) { text(t("Shrani načrt, ki ti je všeč, in ga postavi še drugje.", "Keep a plan you like, and set it down elsewhere too."), left + 10, y0 + 6, WHITE, end - left - 20); text("customnpcs/slaves/files: .plan .schematic .nbt .json", left + 10, y0 + 20, MUTED, end - left - 20); }
        offset = Math.max(0, Math.min(offset, files.tagCount() - rows));
        for (int i = offset; i < files.tagCount() && i < offset + rows; i++) {
            final String f = files.getStringTagAt(i);
            button(f, left + 6, y0 + (i - offset) * row, end - left - 12, row - 2, false, t("Predogled tukaj", "Preview here"), new Hit() { @Override void go() { send("load", "File", f); tab = 0; SlaveClient.chosen = 0; } });
        }
    }

    // ---- a new town

    private void fresh() {
        int y = top + 49;
        text(t("Opiši, kaj naj zgradijo:", "Say what they shall build:"), left + 10, y + 3, WHITE, end - left - 20);
        drawRect(left + 8, y + 15, end - 8, y + 33, 0xff0c171f);
        field.drawTextBox();
        if (field.getText().isEmpty()) { text(t("npr. pristaniško mesto z majhnimi hišami, svetilnikom in tržnico", "e.g. a harbour town with little houses, a lighthouse and a market"), left + 14, top + 69, 0xff5d747c, end - left - 30); }
        y += 40;
        y = row(y, t("Vrsta", "Kind"), new String[] {t("iz opisa", "as told"), t("vas", "village"), t("pristan", "harbour"), t("utrdba", "fort"), t("zaselek", "hamlet")}, kind, 0);
        y = row(y, t("Slog", "Style"), new String[] {t("iz opisa", "as told"), t("podeželje", "rural"), t("obala", "coast"), t("sever", "north"), t("jug", "south"), t("puščava", "desert")}, theme, 1);
        y = row(y, t("Velikost", "Size"), new String[] {t("iz opisa", "as told"), t("majhno", "small"), t("srednje", "middle"), t("veliko", "large")}, size, 2);
        button(t("Pokaži predogled", "Show a preview"), left + 60, y + 6, 130, 20, true, "", new Hit() { @Override void go() { make(); } });
        fontRenderer.drawSplitString(t("Predogled se pokaže okoli tebe, bledo, in se vidi samo s piščalko ali palico v roki. Ko ti je všeč, klikni Zgradite!; šele tedaj sužnji začnejo.", "The preview appears around you, pale, only with the whistle or the wand in your hand. Once you like it, click Build it!; only then the slaves begin."), left + 10, y + 32, end - left - 20, MUTED);
    }
    private int row(int y, String name, String[] all, int now, final int which) {
        text(name, left + 10, y + 4, MUTED, 48);
        int w = (end - left - 68) / all.length;
        for (int i = 0; i < all.length; i++) { final int n = i; button(all[i], left + 60 + i * w, y, w - 2, 16, i == now, "", new Hit() { @Override void go() { if (which == 0) { kind = n; } else if (which == 1) { theme = n; } else { size = n; } } }); }
        return y + 20;
    }
    private void make() {
        List<Object> o = new ArrayList<Object>();
        o.add("Text"); o.add(field.getText());
        if (kind > 0) { o.add("Kind"); o.add(KINDS[kind - 1]); }
        if (theme > 0) { o.add("Theme"); o.add(THEMES[theme]); }
        if (size > 0) { o.add("Size"); o.add(size); }
        send("town", o.toArray());
        SlaveClient.chosen = 0;
        tab = 0;
    }

    // ---- input

    @Override protected void mouseClicked(int x, int y, int key) throws IOException {
        mx = x; my = y;
        if (tab == 2) { field.mouseClicked(x, y, key); }
        for (Hit h : new ArrayList<Hit>(hits)) {
            if (in(h.x, h.y, h.w, h.h)) { h.go(); mc.getSoundHandler().playSound(net.minecraft.client.audio.PositionedSoundRecord.getMasterRecord(net.minecraft.init.SoundEvents.UI_BUTTON_CLICK, 1)); return; }
        }
    }
    @Override protected void mouseClickMove(int x, int y, int key, long time) { if (spinning) { angle += x - dragX; dragX = x; } }
    @Override protected void mouseReleased(int x, int y, int key) { spinning = false; }
    @Override public void handleMouseInput() throws IOException { super.handleMouseInput(); offset -= Integer.signum(Mouse.getEventDWheel()) * 2; }
    @Override protected void keyTyped(char c, int key) throws IOException {
        if (key == Keyboard.KEY_ESCAPE) { mc.displayGuiScreen(null); return; }
        if (tab != 2) { if (key == mc.gameSettings.keyBindInventory.getKeyCode()) { mc.displayGuiScreen(null); } return; }
        if (key == Keyboard.KEY_RETURN || key == Keyboard.KEY_NUMPADENTER) { make(); return; }
        if (field.textboxKeyTyped(c, key)) { text = field.getText(); }
    }
}
