package noppes.npcs.rework.soul.client;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import noppes.npcs.CustomNpcs;
import noppes.npcs.LogWriter;
import noppes.npcs.rework.soul.Adpcm;
import noppes.npcs.rework.soul.Voice;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.Display;

/** Hold the key and speak: the nearest one with a soul listens. What they answer sounds from where they stand. */
public final class VoiceClient {
    private VoiceClient() { }

    private static final class Who { int id; boolean lord; String name; }
    /** Who can be spoken to, as the server last said. */
    private static final Map<Integer, Who> WHO = new LinkedHashMap<Integer, Who>();
    private static boolean understands, told;
    /** With whom a talk goes on; then nobody needs his name. */
    private static String partner = "";
    private static boolean speaking;
    private static KeyBinding key;
    private static boolean talking, was;
    private static Who to;
    private static long began, waiting, noteUntil, hinted;
    private static String note = "";
    private static boolean bad;
    private static int hintFor;
    static final Mic MIC = new Mic();

    public static void install() {
        key = new KeyBinding(sl() ? "Govori z NPC-ji (drži; kratko = prosto)" : "Speak to NPCs (hold; tap = hands-free)", KeyConflictContext.IN_GAME, Keyboard.KEY_Y, "CustomNPCs");
        ClientRegistry.registerKeyBinding(key);
        MinecraftForge.EVENT_BUS.register(new VoiceClient());
        Voice.client = new Voice.Ear() { @Override public void hear(final ByteBuf b) { Minecraft.getMinecraft().addScheduledTask(new Runnable() { @Override public void run() { take(b); } }); } };
    }
    private static boolean sl() { return !"en".equalsIgnoreCase(CustomNpcs.RwSmartLanguage); }
    private static String t(String a, String b) { return sl() ? a : b; }

    private static void take(ByteBuf b) {
        switch (b.readByte()) {
            case Voice.WHO: {
                WHO.clear();
                understands = b.readBoolean();
                for (int n = b.readUnsignedByte(); n > 0; n--) { Who w = new Who(); w.id = b.readInt(); w.lord = b.readBoolean(); w.name = Voice.text(b); WHO.put(w.id, w); }
                // The microphone needs a moment to wake up; without this the first word would be lost.
                if (!WHO.isEmpty() && understands) { MIC.ready(); }
                return;
            }
            case Voice.HEARD: {
                String s = Voice.text(b), w = Voice.text(b), who = Voice.text(b);
                boolean sure = b.readBoolean();
                waiting = 0;
                if (!w.isEmpty()) { say(w, true); } else if (!s.isEmpty()) { say(who + (sure ? " \u00ab " : " ? \u00ab ") + s, false); noteUntil += Math.min(4000, s.length() * 40); }
                return;
            }
            case Voice.TALK: partner = Voice.text(b); return;
            case Voice.HUSH: Speech.stop(b.readInt()); return;
            case Voice.SOUND: {
                int id = b.readInt(), turn = b.readInt(), rate = b.readInt();
                float pitch = b.readFloat();
                boolean far = b.readBoolean();
                Vec3d at = new Vec3d(b.readDouble(), b.readDouble(), b.readDouble());
                byte[] a = new byte[b.readableBytes()];
                b.readBytes(a);
                Speech.play(id, Adpcm.open(a), rate, pitch, far, at);
                return;
            }
            default:
        }
    }
    /** For tests. */
    public static String state() { StringBuilder b = new StringBuilder("speech " + understands + " key " + key.getKeyCode() + " down " + key.isKeyDown() + " talking " + talking + " to " + (to == null ? "-" : to.name) + " open " + MIC.open() + " partner '" + partner + "' note '" + note + "' mic '" + MIC.wrong + "' heard " + Speech.played + " who"); for (Who w : WHO.values()) { b.append(" ").append(w.id).append(w.name).append(w.lord ? "*" : ""); } return b.toString(); }
    static void say(String s, boolean wrong) { note = s; bad = wrong; noteUntil = System.currentTimeMillis() + 3500; }

    /** Whom he means: the one he looks at, else the nearest, else his own general wherever that one is. */
    private static Who target() {
        Minecraft mc = Minecraft.getMinecraft();
        Who best = null;
        double low = Double.MAX_VALUE;
        Vec3d eye = mc.player.getPositionEyes(1), look = mc.player.getLook(1);
        for (Who w : WHO.values()) {
            Entity e = mc.world.getEntityByID(w.id);
            double d;
            if (e == null) { if (!w.lord) { continue; } d = 100000; }
            else { Vec3d v = e.getPositionVector().addVector(0, e.height * 0.7, 0).subtract(eye); double l = v.lengthVector(); if (l > 48 && !w.lord) { continue; } d = l * (1.6 - v.normalize().dotProduct(look)); }
            if (d < low) { low = d; best = w; }
        }
        return best;
    }

    // ---- the key

    /** Another mod may want the same key: while somebody listens it is ours. */
    @SubscribeEvent(priority = EventPriority.HIGHEST) public void press(InputEvent.KeyInputEvent e) {
        if (WHO.isEmpty() || !Keyboard.getEventKeyState() || Keyboard.getEventKey() != key.getKeyCode() || Minecraft.getMinecraft().currentScreen != null) { return; }
        ours();
    }
    private static void ours() {
        for (KeyBinding k : Minecraft.getMinecraft().gameSettings.keyBindings) {
            if (k == key || k.getKeyCode() != key.getKeyCode()) { continue; }
            while (k.isPressed()) { }
            ObfuscationReflectionHelper.setPrivateValue(KeyBinding.class, k, false, "field_74513_e", "pressed");
        }
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST) public void open(GuiOpenEvent e) { if (talking && e.getGui() != null && e.getGui().getClass().getName().startsWith("xaero.")) { e.setCanceled(true); } }

    @SubscribeEvent(priority = EventPriority.HIGHEST) public void tick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player == null || mc.world == null) { if (talking) { talking = false; MIC.stop(); } return; }
        if (e.phase != TickEvent.Phase.START) { Speech.tick(); return; }
        boolean down = key.isKeyDown() && mc.currentScreen == null;
        if (down && !WHO.isEmpty()) { ours(); }
        // Of several keys on the same button the game tells only one that it was pressed; so the moment it goes down counts.
        if (down && !was && !talking && !WHO.isEmpty()) { start(); }
        was = down;
        while (key.isPressed()) { }
        ears(mc);
        if (talking) {
            for (byte[] a : MIC.pieces()) { ByteBuf b = Unpooled.buffer(a.length + 1); b.writeByte(Voice.PIECE); b.writeBytes(a); Voice.toServer(b); }
            if (!MIC.wrong.isEmpty()) { say(t("Mikrofon ne dela: ", "No microphone: ") + MIC.wrong, true); finish(false); }
            else if (!down || System.currentTimeMillis() - began > 38000) { finish(true); }
        }
        if (waiting > 0 && System.currentTimeMillis() - waiting > 45000) { waiting = 0; }
    }
    /** The open microphone: only while somebody with a soul can hear, and while the game is in front. */
    private static void ears(Minecraft mc) {
        boolean want = CustomNpcs.RwVoiceOpen > 0 && understands && !WHO.isEmpty();
        if (want != told) { told = want; ByteBuf b = Unpooled.buffer(2); b.writeByte(Voice.OPEN); b.writeBoolean(want); Voice.toServer(b); }
        if (talking) { return; }
        want &= Display.isActive() || System.getProperty("rwsoul.mic") != null;
        if (want && !MIC.open()) { if (System.currentTimeMillis() < again) { return; } again = System.currentTimeMillis() + 5000; MIC.start(true); }
        else if (!want && MIC.open()) { quiet(); MIC.stop(); }
        if (!want) { return; }
        if (!MIC.wrong.isEmpty()) { say(t("Mikrofon ne dela: ", "No microphone: ") + MIC.wrong, true); quiet(); MIC.stop(); again = System.currentTimeMillis() + 60000; return; }
        for (byte[] a : MIC.pieces()) {
            if (a == Mic.BEGIN) { speaking = true; ByteBuf b = Unpooled.buffer(5); b.writeByte(Voice.START); b.writeInt(-1); Voice.toServer(b); }
            else if (a == Mic.END || a == Mic.NOTHING) { speaking = false; ByteBuf b = Unpooled.buffer(1); b.writeByte(a == Mic.END ? Voice.END : Voice.DROP); Voice.toServer(b); }
            else if (speaking) { ByteBuf b = Unpooled.buffer(a.length + 1); b.writeByte(Voice.PIECE); b.writeBytes(a); Voice.toServer(b); }
        }
    }
    private static long again;
    private static void quiet() { if (speaking) { speaking = false; ByteBuf b = Unpooled.buffer(1); b.writeByte(Voice.DROP); Voice.toServer(b); } }
    private static void start() {
        if (!understands) { say(t("Strežnik še ne razume govora. Napiši v klepet.", "The server does not understand speech yet. Use the chat."), true); return; }
        to = target();
        if (to == null) { return; }
        quiet();
        if (MIC.open()) { MIC.stop(); }
        talking = true;
        began = System.currentTimeMillis();
        ByteBuf b = Unpooled.buffer(5);
        b.writeByte(Voice.START); b.writeInt(to.id);
        Voice.toServer(b);
        Speech.hush(true);
        MIC.start();
    }
    private static void finish(boolean good) {
        talking = false;
        MIC.stop();
        Speech.hush(false);
        boolean tap = good && System.currentTimeMillis() - began <= 350;
        good &= !tap;
        again = 0;
        if (good) { for (byte[] a : MIC.pieces()) { ByteBuf b = Unpooled.buffer(a.length + 1); b.writeByte(Voice.PIECE); b.writeBytes(a); Voice.toServer(b); } waiting = System.currentTimeMillis(); }
        ByteBuf b = Unpooled.buffer(1);
        b.writeByte(good ? Voice.END : Voice.DROP);
        Voice.toServer(b);
        if (tap && MIC.wrong.isEmpty()) {
            CustomNpcs.RwVoiceOpen = CustomNpcs.RwVoiceOpen > 0 ? 0 : 1;
            CustomNpcs.Config.updateConfig();
            say(CustomNpcs.RwVoiceOpen > 0 ? t("Mikrofon je odprt: začni z imenom, potem samo govori.", "The microphone is open: begin with a name, then just talk.") : t("Mikrofon je zaprt. Drži tipko, kadar govoriš.", "The microphone is closed. Hold the key to speak."), false);
            noteUntil += 2500;
        }
    }
    @SubscribeEvent public void left(FMLNetworkEvent.ClientDisconnectionFromServerEvent e) { Minecraft.getMinecraft().addScheduledTask(new Runnable() { @Override public void run() { WHO.clear(); talking = false; waiting = 0; speaking = false; told = false; partner = ""; MIC.close(); Speech.clear(); } }); }

    // ---- what he sees of it

    @SubscribeEvent public void draw(RenderGameOverlayEvent.Post e) {
        if (e.getType() != RenderGameOverlayEvent.ElementType.HOTBAR) { return; }
        Minecraft mc = Minecraft.getMinecraft();
        ScaledResolution r = e.getResolution();
        int x = r.getScaledWidth() / 2, y = r.getScaledHeight() - 78;
        long now = System.currentTimeMillis();
        if (MIC.open()) {
            // A small microphone beside the hotbar: always to be seen while it is open.
            int mx = x + 100, my = r.getScaledHeight() - 17, c = MIC.hears ? 0xFF7CD65A : partner.isEmpty() ? 0xFFA8A8A8 : 0xFFF0C860;
            Gui.drawRect(mx - 3, my - 3, mx + 10 + (partner.isEmpty() ? 0 : mc.fontRenderer.getStringWidth(partner) + 5), my + 14, 0x90161210);
            Gui.drawRect(mx + 2, my, mx + 5, my + 6, c);
            Gui.drawRect(mx, my + 4, mx + 1, my + 7, c); Gui.drawRect(mx + 6, my + 4, mx + 7, my + 7, c); Gui.drawRect(mx + 1, my + 7, mx + 6, my + 8, c); Gui.drawRect(mx + 3, my + 8, mx + 4, my + 10, c); Gui.drawRect(mx + 1, my + 10, mx + 6, my + 11, c);
            if (!partner.isEmpty()) { mc.fontRenderer.drawStringWithShadow(partner, mx + 11, my + 2, c); }
            net.minecraft.client.renderer.GlStateManager.enableBlend(); net.minecraft.client.renderer.GlStateManager.color(1, 1, 1, 1);
        }
        if (talking && to != null) {
            Entity q = mc.world.getEntityByID(to.id);
            String s = to.name + (q == null || q.getDistanceSq(mc.player) > 48 * 48 ? t(" (bojni rog)", " (war horn)") : "");
            int w = Math.max(96, mc.fontRenderer.getStringWidth(s) + 34);
            box(x - w / 2, y - 14, x + w / 2, y + 12);
            int dot = (now / 400 & 1) == 0 ? 0xFFE03A2E : 0xFFA02A22;
            Gui.drawRect(x - w / 2 + 6, y - 9, x - w / 2 + 11, y - 4, dot);
            mc.fontRenderer.drawStringWithShadow(s, x - w / 2 + 16, y - 10, 0xFFF0D9A0);
            int n = (w - 12) / 3;
            for (int i = 0; i < n; i++) { float v = MIC.level(n - 1 - i); int h = Math.max(1, Math.round(v * 9)); Gui.drawRect(x - w / 2 + 6 + i * 3, y + 9 - h, x - w / 2 + 8 + i * 3, y + 9, v > 0.9F ? 0xFFE0703A : 0xFF8CC265); }
            return;
        }
        if (now < noteUntil) { int w = mc.fontRenderer.getStringWidth(note) + 12; box(x - w / 2, y - 4, x + w / 2, y + 11); mc.fontRenderer.drawStringWithShadow(note, x - w / 2 + 6, y, bad ? 0xFFFF9080 : 0xFFE0E0E0); return; }
        if (waiting > 0) { String s = t("poslušam", "listening") + "...".substring(0, 1 + (int) (now / 350 % 3)); int w = mc.fontRenderer.getStringWidth(t("poslušam", "listening") + "...") + 12; box(x - w / 2, y - 4, x + w / 2, y + 11); mc.fontRenderer.drawStringWithShadow(s, x - w / 2 + 6, y, 0xFFC8C8C8); return; }
        // Before somebody who listens, for the first seconds: how to talk to him.
        if (understands && mc.currentScreen == null && mc.objectMouseOver != null && mc.objectMouseOver.entityHit != null && WHO.containsKey(mc.objectMouseOver.entityHit.getEntityId())) {
            int id = mc.objectMouseOver.entityHit.getEntityId();
            if (hintFor != id) { hintFor = id; hinted = now; }
            if (now - hinted < 6000) { String s = "[" + key.getDisplayName() + "] " + (CustomNpcs.RwVoiceOpen > 0 ? t("samo reci", "just say") + " \"" + WHO.get(id).name + ", …\"" : t("drži in govori", "hold and speak") + " – " + WHO.get(id).name); int w = mc.fontRenderer.getStringWidth(s) + 12; box(x - w / 2, y - 4, x + w / 2, y + 11); mc.fontRenderer.drawStringWithShadow(s, x - w / 2 + 6, y, 0xFFE8E0C8); }
        } else if (now - hinted > 60000) { hintFor = 0; }
    }
    private static void box(int x0, int y0, int x1, int y1) { Gui.drawRect(x0 + 1, y0, x1 - 1, y1, 0xB0161210); Gui.drawRect(x0, y0 + 1, x0 + 1, y1 - 1, 0xB0161210); Gui.drawRect(x1 - 1, y0 + 1, x1, y1 - 1, 0xB0161210); Gui.drawRect(x0 + 1, y0, x1 - 1, y0 + 1, 0x60C8A060); net.minecraft.client.renderer.GlStateManager.enableBlend(); net.minecraft.client.renderer.GlStateManager.color(1, 1, 1, 1); }
}
