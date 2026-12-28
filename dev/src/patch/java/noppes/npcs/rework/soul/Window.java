package noppes.npcs.rework.soul;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.google.gson.JsonObject;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.PacketBuffer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.network.FMLEventChannel;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.internal.FMLProxyPacket;
import noppes.npcs.LogWriter;
import noppes.npcs.rework.smart.Puppet;

/** M35: the window of one with a soul: the whole talk with him, his things, quick orders and what he remembers. The server decides everything here. */
public final class Window {
    private static final String CHANNEL = "RwSoulWindow";
    public static final byte OPEN = 1, LINES = 2, STATE = 3, MEMORY = 4, NOTE = 5, SAY = 10, ORDER = 11, MORE = 12, FORGET = 13;
    public static final int MOST = 500, PAGE = 120;
    public static Voice.Ear client;
    private static FMLEventChannel channel;
    private static final Window ONE = new Window();
    private static final class View { EntityPlayerMP p; Soul s; Satchel c; int rank; Map<String, Integer> before; String state = ""; int memory = -1, sent; }
    private static final Map<UUID, View> VIEWS = new HashMap<UUID, View>();
    private Window() { }

    static void install() {
        if (channel != null) { return; }
        channel = NetworkRegistry.INSTANCE.newEventDrivenChannel(CHANNEL);
        channel.register(ONE);
    }
    static void clear() { VIEWS.clear(); }

    // ---- the wire

    public static void toServer(ByteBuf b) { channel.sendToServer(new FMLProxyPacket(new PacketBuffer(b), CHANNEL)); }
    private static void send(EntityPlayerMP p, ByteBuf b) { channel.sendTo(new FMLProxyPacket(new PacketBuffer(b), CHANNEL), p); }
    @SubscribeEvent public void client(FMLNetworkEvent.ClientCustomPacketEvent e) { if (client != null) { client.hear(Unpooled.copiedBuffer(e.getPacket().payload())); } }
    @SubscribeEvent public void server(FMLNetworkEvent.ServerCustomPacketEvent e) {
        ByteBuf b = e.getPacket().payload();
        if (!(e.getHandler() instanceof NetHandlerPlayServer) || b.readableBytes() < 1 || b.readableBytes() > 4000) { return; }
        final EntityPlayerMP p = ((NetHandlerPlayServer) e.getHandler()).player;
        final ByteBuf c = Unpooled.copiedBuffer(b);
        p.getServerWorld().addScheduledTask(new Runnable() { @Override public void run() { try { from(p, c); } catch (IndexOutOfBoundsException odd) { LogWriter.info("RWSOUL odd words from the window of " + p.getName()); } } });
    }

    // ---- open and close

    static void open(Puppet q, EntityPlayerMP p) {
        if (channel == null || p.isSpectator() || p.openContainer instanceof Satchel) { return; }
        Soul s = Souls.of(q);
        if (s == null) { return; }
        if (p.openContainer != p.inventoryContainer) { p.closeScreen(); }
        View v = new View();
        v.p = p; v.s = s; v.rank = s.rank(p);
        p.getNextWindowId();
        ByteBuf b = Unpooled.buffer();
        b.writeByte(OPEN); b.writeInt(p.currentWindowId); b.writeInt(q.npc().getEntityId()); b.writeByte(v.rank);
        Voice.text(b, q.name()); Voice.text(b, s.who.title);
        send(p, b);
        v.c = new Satchel(p, q, q.npc(), v.rank > Soul.STRANGER);
        v.c.windowId = p.currentWindowId;
        v.before = count(q);
        p.openContainer = v.c;
        p.openContainer.addListener(p);
        MinecraftForge.EVENT_BUS.post(new PlayerContainerEvent.Open(p, v.c));
        VIEWS.put(p.getUniqueID(), v);
        page(v, s.talk.lines.size(), true);
        state(v);
    }
    private static Map<String, Integer> count(Puppet q) {
        Map<String, Integer> m = new LinkedHashMap<String, Integer>();
        List<ItemStack> l = q.pack().all();
        for (net.minecraft.inventory.EntityEquipmentSlot e : Satchel.WORN) { ItemStack x = q.npc().getItemStackFromSlot(e); if (!x.isEmpty()) { l.add(x); } }
        for (ItemStack x : l) { Integer k = m.get(x.getDisplayName()); m.put(x.getDisplayName(), (k == null ? 0 : k) + x.getCount()); }
        return m;
    }
    /** What was given and what was taken; he notices it and takes the best at once. */
    static void closed(EntityPlayer p, Satchel c) {
        View v = VIEWS.get(p.getUniqueID());
        if (v == null || v.c != c) { return; }
        VIEWS.remove(p.getUniqueID());
        if (v.rank == Soul.STRANGER) { return; }
        String t = change(v.before, count(c.who));
        if (t.isEmpty()) { return; }
        c.who.tidyUp();
        v.s.speaker = p.getUniqueID();
        v.s.event((p.getUniqueID().equals(c.who.lord()) ? "Your lord" : Soul.safe(p.getName())) + " has just been at your things and " + t + ". Now " + c.who.things() + ". Say one sentence about it, as you would.", true,
                Soul.sl() ? p.getName() + ": " + t.replace("gave you", "mu da").replace(" and took ", "; vzame ").replaceFirst("^took ", "vzame ") : p.getName() + " " + t.replace("gave you", "gave him"));
    }
    static String change(Map<String, Integer> a, Map<String, Integer> b) {
        List<String> got = new ArrayList<String>(), gone = new ArrayList<String>();
        for (Map.Entry<String, Integer> e : b.entrySet()) { int k = e.getValue() - (a.containsKey(e.getKey()) ? a.get(e.getKey()) : 0); if (k > 0) { got.add(k + " " + e.getKey()); } }
        for (Map.Entry<String, Integer> e : a.entrySet()) { int k = e.getValue() - (b.containsKey(e.getKey()) ? b.get(e.getKey()) : 0); if (k > 0) { gone.add(k + " " + e.getKey()); } }
        return (got.isEmpty() ? "" : "gave you " + String.join(", ", got)) + (got.isEmpty() || gone.isEmpty() ? "" : " and ") + (gone.isEmpty() ? "" : "took " + String.join(", ", gone));
    }

    // ---- what the window shows

    private static void line(ByteBuf b, Chronicle.Line l) { b.writeLong(l.at); b.writeByte(l.kind); Voice.text(b, l.who); Voice.text(b, l.text); }
    /** The lines before this one; from says where the next page ends. */
    private static void page(View v, int before, boolean first) {
        List<Chronicle.Line> all = v.s.talk.lines, l = new ArrayList<Chronicle.Line>();
        int i = Math.min(before, all.size());
        while (i > 0 && l.size() < PAGE) { Chronicle.Line x = all.get(--i); if (v.rank > Soul.STRANGER || x.open(v.p.getName())) { l.add(0, x); } }
        ByteBuf b = Unpooled.buffer();
        b.writeByte(LINES); b.writeByte(first ? 0 : 1); b.writeInt(i); b.writeShort(l.size());
        for (Chronicle.Line x : l) { line(b, x); }
        send(v.p, b);
    }
    /** Something new was said or done. */
    static void add(Soul s, Chronicle.Line l) {
        for (View v : VIEWS.values()) {
            if (v.s != s || v.rank == Soul.STRANGER && !l.open(v.p.getName())) { continue; }
            ByteBuf b = Unpooled.buffer();
            b.writeByte(LINES); b.writeByte(2); b.writeInt(-1); b.writeShort(1); line(b, l);
            send(v.p, b);
        }
    }
    private static void state(View v) {
        Puppet q = v.s.p;
        boolean own = v.rank > Soul.STRANGER;
        String now = q.status() + "|" + q.trouble() + "|" + q.how() + "|" + (int) q.npc().getHealth() + "|" + (int) q.npc().getMaxHealth() + "|" + q.followers() + "|" + q.temper() + "|" + (v.s.busy() ? 1 : 0) + "|" + (v.p.getDistanceSq(q.npc()) < 9 * 9 ? 1 : 0) + "|" + (own ? q.pack().weapon() : -1) + "|" + (q.pack().favour.isEmpty() ? 0 : 1) + "|" + (Souls.on() ? 1 : 0);
        if (!now.equals(v.state)) {
            v.state = now;
            ByteBuf b = Unpooled.buffer();
            b.writeByte(STATE);
            Voice.text(b, q.status()); Voice.text(b, own ? q.trouble() : ""); Voice.text(b, q.how());
            b.writeInt((int) Math.ceil(q.npc().getHealth())); b.writeInt((int) q.npc().getMaxHealth()); b.writeShort(q.followers()); b.writeByte(q.temper());
            b.writeBoolean(v.s.busy()); b.writeBoolean(v.p.getDistanceSq(q.npc()) < 9 * 9); b.writeByte(own ? q.pack().weapon() : -1); b.writeBoolean(!q.pack().favour.isEmpty()); b.writeBoolean(Souls.on());
            send(v.p, b);
        }
        int m = v.s.memory.hashCode() * 31 + v.s.trusted.hashCode() * 7 + v.s.alarmTexts.hashCode();
        if (own && m != v.memory) {
            v.memory = m;
            ByteBuf b = Unpooled.buffer();
            b.writeByte(MEMORY);
            b.writeShort(v.s.memory.size()); for (String x : v.s.memory) { Voice.text(b, x); }
            b.writeByte(Math.min(100, v.s.trusted.size())); int n = 0; for (String x : v.s.trusted.values()) { if (n++ < 100) { Voice.text(b, x); } }
            b.writeByte(v.s.alarmTexts.size());
            for (int i = 0; i < v.s.alarmTexts.size(); i++) { b.writeInt((int) Math.max(0, (v.s.alarms.get(i)[0] - System.currentTimeMillis()) / 60000)); Voice.text(b, v.s.alarmTexts.get(i)); }
            send(v.p, b);
        }
    }
    private static void note(EntityPlayerMP p, String t) { ByteBuf b = Unpooled.buffer(); b.writeByte(NOTE); Voice.text(b, t); send(p, b); }
    /** Twice a second. */
    static void tick() {
        for (Iterator<View> i = VIEWS.values().iterator(); i.hasNext(); ) {
            View v = i.next();
            if (v.p.openContainer != v.c || v.p.hasDisconnected()) { i.remove(); continue; }
            v.rank = Math.min(v.rank, v.s.rank(v.p));
            state(v);
        }
    }

    // ---- what the player does in it

    /** The same from a player without a screen, for tests. */
    public static void act(EntityPlayerMP p, byte what, String... s) { ByteBuf b = Unpooled.buffer(); b.writeByte(what); for (String x : s) { Voice.text(b, x); } from(p, b); }
    private static void from(EntityPlayerMP p, ByteBuf b) {
        View v = VIEWS.get(p.getUniqueID());
        if (v == null || p.openContainer != v.c || !v.c.canInteractWith(p)) { return; }
        switch (b.readByte()) {
            case SAY: {
                String t = Soul.safe(Voice.text(b));
                if (t.length() > MOST) { t = t.substring(0, MOST); }
                int now = Souls.mc().getTickCounter();
                if (t.isEmpty() || now - v.sent < 8) { return; }
                v.sent = now;
                Address.written(p, v.s.p, t);
                return;
            }
            case MORE: page(v, Math.max(0, b.readInt()), false); return;
            case FORGET: {
                String t = Voice.text(b);
                if (v.rank == Soul.LORD && v.s.memory.remove(t)) { v.s.changed(); state(v); }
                return;
            }
            case ORDER: {
                String id = Voice.text(b);
                if (v.rank == Soul.STRANGER) { return; }
                try { order(v, id, b.isReadable() ? Voice.text(b) : id); } catch (Mcp.Refused no) { note(p, no.getMessage()); }
                state(v);
                return;
            }
            default:
        }
    }
    /** At once and without a thought: he only learns that it was so. */
    private static void order(View v, String id, String label) {
        Puppet q = v.s.p;
        if (id.startsWith("temper")) { q.temper(id.charAt(6) - '0'); return; }
        if (id.startsWith("favour")) { int k = Integer.parseInt(id.substring(6)); q.favour(k >= 0 && k < Satchel.PACK && !q.pack().getStackInSlot(k).isEmpty() ? k : -1); return; }
        JsonObject a = new JsonObject();
        String tool = "move";
        v.s.speaker = v.p.getUniqueID();
        switch (id) {
            case "hush": q.hush(); Voice.hush(q); return;
            case "follow": case "stay": case "guard": case "free": case "rounds": a.addProperty("how", id); break;
            case "come": a.addProperty("how", "goto"); a.addProperty("x", (int) Math.floor(v.p.posX)); a.addProperty("z", (int) Math.floor(v.p.posZ)); break;
            case "gather": case "line_up": tool = "my_men"; a.addProperty("do", id); break;
            case "men_follow": case "men_hold": case "men_dismiss": tool = "my_men"; a.addProperty("do", id.substring(4)); break;
            default: return;
        }
        v.s.order(v.p, v.rank, tool, a, label);
    }
}
