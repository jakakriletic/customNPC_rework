package noppes.npcs.rework.battle.client;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.network.PacketBuffer;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import noppes.npcs.LogWriter;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.battle.BattleNet;
import noppes.npcs.rework.battle.MoveFile;

/** M19, client: hears what happens in the battles near the player and lets it be seen and heard. */
public final class BattleClient {
    private static final String[] ARMS = {"blade", "shield", "heavy", "spear", "fists", "bow", "pike"};
    private static final Map<String, Baked> CLIPS = new HashMap<String, Baked>();
    private static final Baked[][] HOLDS = new Baked[8][ARMS.length];
    private static Baked[] moves = new Baked[0];
    static final Int2ObjectOpenHashMap<Posture> MEN = new Int2ObjectOpenHashMap<Posture>();
    static World world;
    static int frame, ticks;
    static float partial;

    private BattleClient() { }

    public static void install() {
        BattleNet.init().register(new Net());
        MinecraftForge.EVENT_BUS.register(new Events());
        load();
    }

    static float time() { return ticks + partial; }

    /** Reads the clips (again). */
    public static int load() {
        CLIPS.clear();
        TreeMap<String, MoveFile.Entry> all = MoveFile.read(Minecraft.getMinecraft().mcDataDir);
        for (Map.Entry<String, MoveFile.Entry> e : all.entrySet()) { CLIPS.put(e.getKey(), new Baked(e.getValue())); }
        String[] kinds = {null, "guard.", "run.", "ride.", "first.", "second.", "third.", "rear."};
        for (int k = 1; k < 8; k++) { for (int a = 0; a < ARMS.length; a++) { HOLDS[k][a] = CLIPS.get(kinds[k] + ARMS[a]); } }
        for (int i = 0; i < moves.length; i++) { if (moves[i] != null) { moves[i] = CLIPS.get(moves[i].name); } }
        return CLIPS.size();
    }

    static Baked clip(String name) { return CLIPS.get(name); }

    public static final class Net {
        @SubscribeEvent
        public void packet(FMLNetworkEvent.ClientCustomPacketEvent event) {
            ByteBuf in = event.getPacket().payload();
            byte[] data = new byte[in.readableBytes()];
            in.getBytes(in.readerIndex(), data);
            Minecraft.getMinecraft().addScheduledTask(() -> read(new PacketBuffer(Unpooled.wrappedBuffer(data))));
        }
    }

    private static void read(PacketBuffer b) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null) { return; }
        enter(mc.world);
        try {
            switch (b.readByte()) {
                case BattleNet.NAMES: {
                    String[] names = BattleNet.readNames(b);
                    if (names == null) { return; }
                    moves = new Baked[names.length];
                    for (int i = 0; i < names.length; i++) { moves[i] = CLIPS.get(names[i]); }
                    break;
                }
                case BattleNet.ACTS: while (b.isReadable()) { act(b.readVarInt(), b.readUnsignedByte()); } break;
                case BattleNet.HORN: BattleSounds.horn(b.readByte(), b.readFloat(), b.readFloat(), b.readFloat()); break;
                case BattleNet.ARROWS: while (b.isReadable(15)) { Shafts.stick(mc.world, b.readFloat(), b.readFloat(), b.readFloat(), b.readByte() / 127f, b.readByte() / 127f, b.readByte() / 127f); } break;
                default: break;
            }
        } catch (RuntimeException e) { LogWriter.error("RWBATTLE packet", e); }
    }

    private static void enter(World w) {
        if (world == w) { return; }
        world = w; MEN.clear(); Debris.clear(); Banners.clear(); Pikes.clear(); Shafts.clear(); BattleSounds.stop();
    }

    private static void act(int id, int code) {
        Posture p = MEN.get(id);
        if (p == null) { if (code == 0) { return; } MEN.put(id, p = new Posture(id)); }
        p.heard = ticks;
        Entity e = world.getEntityByID(id);
        EntityNPCInterface npc = e instanceof EntityNPCInterface ? (EntityNPCInterface) e : null;
        if (npc != null && npc.rwFighter != p) { npc.rwFighter = p; }
        if (code < BattleNet.HIT) {
            int kind = code >> 3, arms = code & 7;
            p.stance(code, kind > 0 && kind < 8 && arms < ARMS.length ? HOLDS[kind][arms] : null, ticks);
        } else if (code >= BattleNet.MOVE) {
            Baked m = code - BattleNet.MOVE < moves.length ? moves[code - BattleNet.MOVE] : null;
            if (m != null) { p.move(m, ticks); if (npc != null) { BattleSounds.move(npc, m); } }
        } else if (e != null) {
            BattleSounds.happened(e, code);
            Debris.happened(e, code);
            if (code >= BattleNet.FELL && npc != null && npc.rwBanner) { Banners.fell(npc); }
            if (code >= BattleNet.FELL && npc != null && npc.rwPike) { Pikes.fell(npc); }
        }
    }

    public static final class Events {
        @SubscribeEvent public void render(TickEvent.RenderTickEvent e) {
            if (e.phase == TickEvent.Phase.START) { frame++; partial = Minecraft.getMinecraft().isGamePaused() ? partial : e.renderTickTime; }
        }

        @SubscribeEvent public void tick(TickEvent.ClientTickEvent e) {
            Minecraft mc = Minecraft.getMinecraft();
            if (e.phase != TickEvent.Phase.END || mc.isGamePaused()) { return; }
            if (mc.world == null) { if (world != null) { enter(null); } return; }
            enter(mc.world);
            Banners.tick(mc.world);
            Pikes.tick(mc.world);
            Shafts.tick();
            if (MEN.isEmpty() && Debris.empty() && !BattleSounds.playing()) { ticks++; return; }
            ticks++;
            for (Iterator<Posture> it = MEN.values().iterator(); it.hasNext();) {
                Posture p = it.next();
                boolean gone = ticks - p.heard > 120;
                if (gone || p.over(ticks)) {
                    it.remove();
                    Entity en = world.getEntityByID(p.id);
                    if (en instanceof EntityNPCInterface && ((EntityNPCInterface) en).rwFighter == p) { ((EntityNPCInterface) en).rwFighter = null; }
                } else if ((ticks + p.id) % 20 == 0) {
                    Entity en = world.getEntityByID(p.id); // came into sight later
                    if (en instanceof EntityNPCInterface && ((EntityNPCInterface) en).rwFighter == null) { ((EntityNPCInterface) en).rwFighter = p; }
                }
            }
            Debris.tick();
            BattleSounds.tick();
        }

        @SubscribeEvent public void last(RenderWorldLastEvent e) { Banners.draw(e.getPartialTicks()); Pikes.draw(e.getPartialTicks()); Shafts.draw(e.getPartialTicks()); Trails.draw(e.getPartialTicks()); Debris.draw(e.getPartialTicks()); }

        @SubscribeEvent public void sound(PlaySoundEvent e) { BattleSounds.other(e); }
    }

    /** For diagnostics. */
    /** M31: a pike on a screen, its head to the right. */
    public static void showPike(String look, noppes.npcs.rework.battle.PikeStyle own, double x, double y, double length) { Pikes.show(look, own, x, y, length); }

    public static String status() { return String.format(Locale.ROOT, "men=%d pikes=%d debris=%d arrows=%d clips=%d", MEN.size(), Pikes.count(), Debris.count(), Shafts.count(), CLIPS.size()); }
}
