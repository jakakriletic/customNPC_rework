package noppes.npcs.rework.slave;

import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufInputStream;
import io.netty.buffer.ByteBufOutputStream;
import io.netty.buffer.Unpooled;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.PacketBuffer;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.network.FMLEventChannel;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.internal.FMLProxyPacket;
import noppes.npcs.LogWriter;

/** Channel rwslave: previews and the state of the crew to the owner, his orders back. Everything is one NBT form with a "Do". */
public final class Net {
    static final String CHANNEL = "rwslave";
    static FMLEventChannel channel;
    /** The client side, when there is one. */
    public interface Ear { void hear(NBTTagCompound c); }
    public static Ear client;

    /** What a player has already been sent: plan id to version. */
    private static final class Seen { final Map<Integer, Integer> plans = new HashMap<Integer, Integer>(); boolean stale = true; int crewId; long menu; }
    private static final Map<UUID, Seen> SEEN = new HashMap<UUID, Seen>();

    private Net() { }

    static void install() {
        channel = NetworkRegistry.INSTANCE.newEventDrivenChannel(CHANNEL);
        channel.register(new Net());
    }

    static FMLProxyPacket pack(NBTTagCompound c) {
        ByteBuf b = Unpooled.buffer();
        try (ByteBufOutputStream o = new ByteBufOutputStream(b)) { CompressedStreamTools.writeCompressed(c, o); } catch (IOException never) { throw new IllegalStateException(never); }
        return new FMLProxyPacket(new PacketBuffer(b), CHANNEL);
    }
    private static NBTTagCompound open(FMLProxyPacket p) {
        try (ByteBufInputStream in = new ByteBufInputStream(p.payload().duplicate())) { return CompressedStreamTools.readCompressed(in); } catch (IOException | RuntimeException bad) { return new NBTTagCompound(); }
    }

    @SubscribeEvent public void server(FMLNetworkEvent.ServerCustomPacketEvent e) {
        if (!(e.getHandler() instanceof NetHandlerPlayServer) || e.getPacket().payload().readableBytes() > 32000) { return; }
        final NBTTagCompound c = open(e.getPacket());
        final EntityPlayerMP p = ((NetHandlerPlayServer) e.getHandler()).player;
        if (p.getServer() != null) { p.getServer().addScheduledTask(new Runnable() { @Override public void run() { Orders.from(p, c); } }); }
    }
    @SubscribeEvent public void client(FMLNetworkEvent.ClientCustomPacketEvent e) { if (client != null) { client.hear(open(e.getPacket())); } }

    public static void order(NBTTagCompound c) { channel.sendToServer(pack(c)); }

    static void send(EntityPlayerMP p, NBTTagCompound c) {
        FMLProxyPacket f = pack(c);
        if (f.payload().readableBytes() > 1040000) { LogWriter.info("RWSLAVE too much for one packet: " + c.getString("Do")); return; }
        channel.sendTo(f, p);
    }

    static void changed(Crew c) { for (Seen s : SEEN.values()) { s.stale = true; } }

    /** M27: a preview somebody else shows him, with nothing in his hand: whose plans, and until when by the clock of the server. */
    private static final class Shown { int until; UUID owner; }
    private static final Map<UUID, Shown> SHOWN = new HashMap<UUID, Shown>();
    static void show(EntityPlayerMP p, UUID owner, int seconds) {
        Shown w = SHOWN.get(p.getUniqueID());
        if (w == null) { SHOWN.put(p.getUniqueID(), w = new Shown()); }
        w.until = p.getServer().getTickCounter() + seconds * 20;
        w.owner = owner;
        Seen v = SEEN.get(p.getUniqueID());
        if (v != null) { v.stale = true; }
    }
    /** Once the work is ordered the pale town makes room for the real one; with the whistle in his hand he still sees it. */
    static void hide(UUID owner) { for (Shown w : SHOWN.values()) { if (owner.equals(w.owner)) { w.until = 0; } } }
    private static int shown(EntityPlayerMP p) { Shown w = SHOWN.get(p.getUniqueID()); return w == null ? 0 : Math.max(0, w.until - p.getServer().getTickCounter()); }

    private static boolean holds(EntityPlayerMP p) { return WhistleItem.held(p) || noppes.npcs.rework.builder.BuilderWand.held(p); }
    private static boolean shows(EntityPlayerMP p) { return holds(p) || shown(p) > 0; }

    static void tick(MinecraftServer s) {
        if (s.getTickCounter() % 10 != 0) { return; }
        Set<UUID> here = new HashSet<UUID>();
        for (EntityPlayerMP p : s.getPlayerList().getPlayers()) {
            here.add(p.getUniqueID());
            if (!shows(p)) {
                // One last word, or his screen would show it until the old time runs out.
                Shown w = SHOWN.remove(p.getUniqueID());
                if (w != null && SEEN.containsKey(p.getUniqueID())) { send(p, state(Crews.of(w.owner), p, false)); }
                continue;
            }
            Seen v = SEEN.get(p.getUniqueID());
            if (v == null) { SEEN.put(p.getUniqueID(), v = new Seen()); }
            if (v.stale || s.getTickCounter() % 40 == 0) { send(p, Crews.of(holds(p) ? p.getUniqueID() : SHOWN.get(p.getUniqueID()).owner), v); }
        }
        SEEN.keySet().retainAll(here);
    }

    private static void send(EntityPlayerMP p, Crew c, Seen v) {
        v.stale = false;
        int sent = 0;
        for (Plan q : c.plans) {
            if (q.service || q.state == Plan.State.DONE) { continue; }
            Integer was = v.plans.get(q.id);
            if (was != null && was == q.version) { continue; }
            if (sent++ > 0) { v.stale = true; break; }
            v.plans.put(q.id, q.version);
            NBTTagCompound n = new NBTTagCompound();
            n.setString("Do", "plan");
            n.setTag("Plan", q.write(true));
            send(p, n);
        }
        for (Iterator<Integer> i = v.plans.keySet().iterator(); i.hasNext(); ) { int id = i.next(); boolean there = false; for (Plan q : c.plans) { there |= q.id == id && q.state != Plan.State.DONE; } if (!there) { i.remove(); } }
        send(p, state(c, p, false));
    }

    static void open(EntityPlayerMP p, Crew c) {
        Seen v = SEEN.get(p.getUniqueID());
        if (v != null) { v.stale = true; }
        NBTTagCompound s = state(c, p, true);
        s.setBoolean("Open", true);
        send(p, s);
    }

    static NBTTagCompound state(Crew c, EntityPlayerMP p, boolean menu) {
        NBTTagCompound n = new NBTTagCompound();
        n.setString("Do", "state");
        n.setString("Name", c.name); n.setInteger("Dim", c.dim); n.setInteger("Chests", c.chests.size());
        n.setInteger("Show", shown(p));
        n.setBoolean("Free", c.free); n.setBoolean("Human", c.human); n.setBoolean("May", may(p));
        n.setIntArray("Stock", c.store.stock()); n.setIntArray("Missing", c.missing());
        n.setString("Trouble", c.trouble); n.setBoolean("Mine", c.mine.exists());
        NBTTagList l = new NBTTagList();
        Map<UUID, Worker> live = new HashMap<UUID, Worker>();
        for (Worker m : c.workers) { live.put(m.npc.getUniqueID(), m); }
        for (Crew.Member m : c.members.values()) {
            NBTTagCompound t = new NBTTagCompound();
            Worker k = live.get(m.id);
            t.setUniqueId("Id", m.id); t.setString("Name", m.name);
            t.setString("Doing", k == null ? Slaves.t("daleč", "far away") : k.doing);
            t.setString("Order", k == null ? "" : k.role.order.name());
            if (k != null && k.life() != null) { t.setBoolean("Human", true); t.setInteger("Mood", (int) k.life().mood); t.setInteger("Energy", (int) k.life().energy); t.setInteger("Food", (int) k.life().food); }
            l.appendTag(t);
        }
        n.setTag("Slaves", l);
        NBTTagList fs = new NBTTagList();
        if (menu) { for (String f : Files.list()) { fs.appendTag(new net.minecraft.nbt.NBTTagString(f)); } }
        if (menu) { n.setTag("Files", fs); }
        l = new NBTTagList();
        for (Plan q : c.plans) {
            if (q.service && q.state == Plan.State.DONE) { continue; }
            NBTTagCompound t = q.write(false);
            t.setInteger("All", q.what.length);
            t.setIntArray("Bounds", new int[] {q.x0, q.y0, q.z0, q.x1, q.y1, q.z1});
            t.setIntArray("Bill", q.bill());
            double part = 0;
            for (Plan.Lot k : q.lots) { part += k.done ? k.to - k.from : 0; }
            for (Site s : c.sites) { if (s.plan == q && s.all > 0) { part += (s.lot.to - s.lot.from) * 0.95 * (s.all - s.left) / s.all; } }
            t.setFloat("Part", (float) (part / Math.max(1, q.what.length)));
            l.appendTag(t);
        }
        n.setTag("Plans", l);
        return n;
    }

    /** Whoever may have things for nothing: operators, and players in creative mode. */
    static boolean may(EntityPlayerMP p) { return p.isCreative() || p.canUseCommand(2, "slave"); }

    static void forget() { SEEN.clear(); SHOWN.clear(); }
}
