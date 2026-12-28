package noppes.npcs.rework.smart;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.concurrent.Future;
import io.netty.util.concurrent.GenericFutureListener;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.EnumPacketDirection;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.CPacketChatMessage;
import net.minecraft.network.play.server.SPacketChat;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.PlayerInteractionManager;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import noppes.npcs.LogWriter;
import noppes.npcs.entity.EntityNPCInterface;

/**
 * M31: a player without a screen, who walks among the smart NPCs, talks to them, commands them and strikes them, and a journal of what they do meanwhile. He is as
 * real to the server as any other. Exists only with {@code -Drework.diag.player=true}, never on a normal server.
 */
public final class Tester {
    public static final boolean ALLOWED = Boolean.getBoolean("rework.diag.player");
    private static final Map<String, Tester> ALL = new LinkedHashMap<String, Tester>();
    private static final Map<UUID, Watch> WATCHES = new LinkedHashMap<UUID, Watch>();
    private static boolean on;

    private final EntityPlayerMP p;
    private Vec3d to, deck;
    private Object ship;
    private Entity after, look;
    private double keep, pace = 0.216;
    private int stuck;

    /** What one NPC does, second by second, only what has changed. */
    private static final class Watch {
        EntityNPCInterface n; int left, still, ticks, turns, rest, near, faces, crowd; double way, x, z; float head; String was = "";
    }

    private Tester(EntityPlayerMP p) { this.p = p; }

    private static final class Ear extends NetworkManager {
        String name = "";
        Ear() { super(EnumPacketDirection.SERVERBOUND); new EmbeddedChannel(this).attr(net.minecraftforge.fml.common.network.NetworkRegistry.FML_MARKER).set(true); }
        @Override public void sendPacket(Packet<?> k) {
            if (k instanceof SPacketChat) {
                try { java.lang.reflect.Field f = null; for (java.lang.reflect.Field g : SPacketChat.class.getDeclaredFields()) { if (net.minecraft.util.text.ITextComponent.class.isAssignableFrom(g.getType())) { f = g; } } f.setAccessible(true); LogWriter.info("RWTEST " + name + " reads: " + ((net.minecraft.util.text.ITextComponent) f.get(k)).getUnformattedText()); }
                catch (ReflectiveOperationException | RuntimeException none) { /* only an ear */ }
            }
        }
        @Override @SafeVarargs public final void sendPacket(Packet<?> k, GenericFutureListener<? extends Future<? super Void>> l, GenericFutureListener<? extends Future<? super Void>>... more) { sendPacket(k); }
        @Override public boolean isChannelOpen() { return true; }
    }

    /** /rwdiag player name verb ... ; what came of it. */
    public static String command(MinecraftServer mc, String[] a) {
        if (!ALLOWED) { return "RWTEST off (-Drework.diag.player=true)"; }
        if (!on) { on = true; MinecraftForge.EVENT_BUS.register(new Hook()); }
        if (a.length < 3) { return "RWTEST player <name> join x z [creative] | leave | say .. | go x z | run x z | to <npc> [distance] | deck [ship number] | look <npc> | hit <npc> | hold <item> | where ; player <npc> watch <seconds>"; }
        String n = a[1], v = a[2].toLowerCase(Locale.ROOT);
        StringBuilder rest = new StringBuilder();
        for (int i = 3; i < a.length; i++) { rest.append(i > 3 ? " " : "").append(a[i]); }
        String r = rest.toString();
        if (v.equals("watch")) { Entity e = find(mc.getWorld(0), n, null); if (!(e instanceof EntityNPCInterface)) { return "RWTEST nobody called " + n; } Watch w = new Watch(); w.n = (EntityNPCInterface) e; w.left = Integer.parseInt(r) * 20; w.x = e.posX; w.z = e.posZ; WATCHES.put(e.getUniqueID(), w); return "RWTEST watching " + n; }
        if (v.equals("ground")) { mc.getWorld(0).getChunkFromBlockCoords(new BlockPos(Integer.parseInt(a[3]), 64, Integer.parseInt(a[4]))); BlockPos g = Places.surface(mc.getWorld(0), Integer.parseInt(a[3]), Integer.parseInt(a[4])); return "RWTEST ground " + g.getY() + " " + mc.getWorld(0).getBlockState(g.down()).getBlock().getRegistryName().getResourcePath() + " " + mc.getWorld(0).getBiome(g).getRegistryName().getResourcePath(); }
        if (v.equals("state") || v.equals("own") && !ALL.containsKey(n)) { // of an NPC
            Entity e = find(mc.getWorld(0), n, null); Puppet q = e instanceof EntityNPCInterface ? Puppet.of((EntityNPCInterface) e) : null;
            if (q == null) { return "RWTEST nobody called " + n; }
            if (v.equals("own")) { q.give(new ItemStack(Item.getByNameOrId(a[3]), a.length > 4 ? Integer.parseInt(a[4]) : 1)); return "RWTEST has " + r; }
            return "RWTEST state " + n + " " + new BlockPos(e) + " riding=" + (e.getRidingEntity() == null ? "none" : String.valueOf(net.minecraft.entity.EntityList.getKey(e.getRidingEntity()))) + " asleep=" + q.asleep() + " " + q.status() + " legs=" + q.legs() + " trouble=" + q.trouble() + " carries " + q.carries();
        }
        Tester t = ALL.get(n);
        if (v.equals("join")) {
            if (t != null) { return "RWTEST is here"; }
            WorldServer w = mc.getWorld(0);
            int x = Integer.parseInt(a[3]), z = Integer.parseInt(a[4]);
            w.getChunkFromBlockCoords(new BlockPos(x, 64, z));
            EntityPlayerMP p = new EntityPlayerMP(mc, w, new GameProfile(UUID.nameUUIDFromBytes(("OfflinePlayer:" + n).getBytes(java.nio.charset.StandardCharsets.UTF_8)), n), new PlayerInteractionManager(w));
            Ear ear = new Ear(); ear.name = n;
            new NetHandlerPlayServer(mc, ear, p);
            mc.getPlayerProfileCache().addEntry(p.getGameProfile());
            mc.getPlayerList().playerLoggedIn(p);
            net.minecraftforge.fml.common.FMLCommonHandler.instance().firePlayerLoggedIn(p);
            BlockPos s = Places.surface(w, x, z);
            p.setPositionAndUpdate(x + 0.5, s.getY(), z + 0.5);
            p.setGameType(a.length > 5 ? GameType.CREATIVE : GameType.SURVIVAL);
            ALL.put(n, new Tester(p));
            return "RWTEST " + n + " has joined at " + s;
        }
        if (t == null) { return "RWTEST no such player"; }
        EntityPlayerMP p = t.p;
        switch (v) {
            case "leave": mc.getPlayerList().playerLoggedOut(p); ALL.remove(n); return "RWTEST gone";
            case "say": LogWriter.info("RWTEST " + n + " says: " + r); p.connection.processChatMessage(new CPacketChatMessage(r)); return "RWTEST said";
            case "go": case "run": t.clear(); t.pace = v.equals("run") ? 0.28 : 0.216; t.to = new Vec3d(Integer.parseInt(a[3]) + 0.5, 0, Integer.parseInt(a[4]) + 0.5); p.setSprinting(v.equals("run")); return "RWTEST goes";
            case "to": { Entity e = find(p.world, a[3], p); if (e == null) { return "RWTEST nobody called " + a[3]; } t.clear(); t.after = t.look = e; t.keep = a.length > 4 ? Double.parseDouble(a[4]) : 2.5; return "RWTEST goes to " + e.getName(); }
            case "look": t.look = find(p.world, a[3], p); return "RWTEST looks";
            case "stop": t.clear(); return "RWTEST stands";
            case "deck": {
                Object s = Ferry.meant(p.world, null, new BlockPos(p));
                if (s == null) { return "RWTEST no ship near"; }
                Vessel q = new Vessel(new Ferry(new Team("test")), p.world, Ships.id(s));
                if (!q.there() || !q.survey()) { return "RWTEST she has no deck"; }
                if (!q.place(p)) { return "RWTEST no place"; }
                t.clear();
                BlockPos b = q.places.get(p.getUniqueID());
                t.ship = s; t.deck = new Vec3d(b.getX() + 0.5, b.getY() + 0.02, b.getZ() + 0.5);
                return "RWTEST on deck of " + Ships.id(s) + " at " + new BlockPos(Ships.world(s, t.deck)) + ", room for " + q.size();
            }
            case "hit": { Entity e = find(p.world, a[3], p); if (e == null || e.getDistanceSq(p) > 25) { return "RWTEST out of reach"; } p.attackTargetEntityWithCurrentItem(e); p.swingArm(EnumHand.MAIN_HAND); return "RWTEST struck " + e.getName(); }
            case "hold": { Item i = Item.getByNameOrId(r); p.setHeldItem(EnumHand.MAIN_HAND, i == null ? ItemStack.EMPTY : new ItemStack(i)); return "RWTEST holds " + r; }
            case "click": { Entity e = find(p.world, a[3], p); if (e == null || e.getDistanceSq(p) > 36) { return "RWTEST out of reach"; } e.processInitialInteract(p, EnumHand.MAIN_HAND); return "RWTEST window " + p.openContainer.getClass().getSimpleName() + " with " + p.openContainer.inventorySlots.size() + " slots"; }
            case "own": { Item i = Item.getByNameOrId(a[3]); if (i == null) { return "RWTEST no such item"; } p.inventory.addItemStackToInventory(new ItemStack(i, a.length > 4 ? Integer.parseInt(a[4]) : 1, a.length > 5 ? Integer.parseInt(a[5]) : 0)); return "RWTEST has " + r; }
            case "slots": { StringBuilder b = new StringBuilder("RWTEST slots"); for (net.minecraft.inventory.Slot q : p.openContainer.inventorySlots) { if (q.getHasStack()) { b.append(" ").append(q.slotNumber).append(":").append(q.getStack().getCount()).append("x").append(q.getStack().getItem().getRegistryName().getResourcePath()); } } return b.append(" cursor ").append(p.inventory.getItemStack()).toString(); }
            case "shift": case "pick": p.openContainer.slotClick(Integer.parseInt(r), 0, v.equals("shift") ? net.minecraft.inventory.ClickType.QUICK_MOVE : net.minecraft.inventory.ClickType.PICKUP, p); return "RWTEST clicked " + r;
            case "close": p.closeContainer(); return "RWTEST closed";
            case "write": noppes.npcs.rework.soul.Window.act(p, noppes.npcs.rework.soul.Window.SAY, r); return "RWTEST written";
            case "sign": noppes.npcs.rework.soul.Window.act(p, noppes.npcs.rework.soul.Window.ORDER, r, r); return "RWTEST sign " + r;
            case "blocks": { String[] w = r.split(" "); int k = 0, R = Integer.parseInt(w[1]); for (BlockPos b : BlockPos.getAllInBoxMutable(new BlockPos(p).add(-R, -6, -R), new BlockPos(p).add(R, 8, R))) { if (String.valueOf(p.world.getBlockState(b).getBlock().getRegistryName()).endsWith(":" + w[0])) { k++; } } return "RWTEST blocks " + k; }
            case "pit": { // how much air lies below the land round about
                int k = 0, R = Integer.parseInt(r); for (int i = -R; i <= R; i++) { for (int j = -R; j <= R; j++) { BlockPos s = new BlockPos(p).add(i, 0, j); int y = Places.surface(p.world, s.getX(), s.getZ()).getY(), top = 0;
                    for (int q = -2; q <= 2; q++) { top = Math.max(top, Math.min(Places.surface(p.world, s.getX() + 4, s.getZ() + q).getY(), Places.surface(p.world, s.getX() - 4, s.getZ() + q).getY())); } if (top - y >= 2 && top - y < 5) { k += top - y; } } } return "RWTEST pit " + k; }
            case "where": return "RWTEST " + n + " at " + new BlockPos(p) + ", health " + p.getHealth() + ", on a ship: " + (Ships.under(p) != null);
            default: return "RWTEST ?";
        }
    }

    private void clear() { to = null; deck = null; ship = null; after = null; stuck = 0; p.setSprinting(false); }

    private static Entity find(net.minecraft.world.World w, String name, Entity near) {
        Entity best = null;
        for (Entity e : w.loadedEntityList) { if (e != near && e instanceof EntityLivingBase && e.isEntityAlive() && e.getName().replace(" ", "_").equalsIgnoreCase(name) && (best == null || near != null && e.getDistanceSq(near) < best.getDistanceSq(near))) { best = e; } }
        return best;
    }

    /** A step to where he goes, over the ground as it lies. */
    private void tick() {
        if (!p.isEntityAlive()) { return; }
        if (ship != null) {
            Vec3d v = Ships.world(ship, deck);
            p.setPositionAndUpdate(v.x, v.y, v.z);
        } else {
            Vec3d g = after != null ? after.isEntityAlive() ? after.getPositionVector() : null : to;
            double dx = g == null ? 0 : g.x - p.posX, dz = g == null ? 0 : g.z - p.posZ, d = Math.sqrt(dx * dx + dz * dz), fall = p.isInWater() ? p.isInsideOfMaterial(net.minecraft.block.material.Material.WATER) ? 0.12 : 0 : -0.3;
            double s = g == null || d < (after != null ? keep : 0.3) ? 0 : Math.min(pace, d);
            if (s == 0 && after == null) { to = null; }
            double x = p.posX, z = p.posZ;
            p.stepHeight = 1.1F;
            p.move(net.minecraft.entity.MoverType.SELF, s == 0 ? 0 : dx / d * s, fall, s == 0 ? 0 : dz / d * s);
            if (s > 0) {
                p.rotationYaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
                if (Math.hypot(p.posX - x, p.posZ - z) < s * 0.3 && ++stuck > 40) { stuck = 0; BlockPos b = Places.surface(p.world, MathHelper.floor(p.posX + dx / d * 2), MathHelper.floor(p.posZ + dz / d * 2)); p.setPositionAndUpdate(b.getX() + 0.5, b.getY(), b.getZ() + 0.5); }
            }
        }
        if (look != null && (to == null || after != null)) {
            double dx = look.posX - p.posX, dz = look.posZ - p.posZ, dy = look.posY + look.getEyeHeight() - p.posY - p.getEyeHeight();
            p.rotationYaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
            p.rotationPitch = (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
        }
        p.rotationYawHead = p.rotationYaw;
        p.onUpdateEntity();
        p.getServerWorld().getPlayerChunkMap().updateMovingPlayer(p);
    }

    private static boolean watch(Watch w) {
        EntityNPCInterface n = w.n;
        if (n.isDead) { return false; }
        w.ticks++;
        double d = Math.hypot(n.posX - n.prevPosX, n.posZ - n.prevPosZ);
        w.way += d;
        if (d < 0.01) { w.still++; }
        // A turn begins when the head has been at rest; how many degrees it takes does not matter.
        if (Math.abs(MathHelper.wrapDegrees(n.rotationYawHead - w.head)) > 1.5) { if (w.rest > 4) { w.turns++; } w.rest = 0; } else { w.rest++; }
        w.head = n.rotationYawHead;
        EntityPlayerMP q = null;
        for (Tester t : ALL.values()) { if (q == null || t.p.getDistanceSq(n) < q.getDistanceSq(n)) { q = t.p; } }
        double far = q == null ? -1 : q.getDistance(n);
        if (q != null && far < 8) { w.near++; if (Math.abs(MathHelper.wrapDegrees(n.rotationYawHead - (float) Math.toDegrees(Math.atan2(n.posX - q.posX, q.posZ - n.posZ)))) < 25) { w.faces++; } if (far < 1.3) { w.crowd++; } }
        if (w.ticks % 20 == 0) {
            Mind m = Teams.mind(n);
            String s = (m == null ? "" : m.status()) + (n.getAttackTarget() == null ? "" : " fights " + n.getAttackTarget().getName()) + (n.isSneaking() ? " sneaks" : "") + (n.currentAnimation == 0 ? "" : " pose " + n.currentAnimation) + (n.getHeldItemMainhand().isEmpty() ? "" : " holds " + n.getHeldItemMainhand().getDisplayName()) + (w.still > w.ticks - 20 ? "" : " ") + (Math.hypot(n.posX - w.x, n.posZ - w.z) > 0.6 ? " walks" : " stands");
            if (!s.equals(w.was)) { LogWriter.info("RWTEST " + w.ticks / 20 + "s " + n.getName() + " " + (int) n.posX + " " + (int) n.posY + " " + (int) n.posZ + (q == null ? "" : " (" + Math.round(far * 10) / 10.0 + " from " + q.getName() + ")") + ": " + s); w.was = s; }
            w.x = n.posX; w.z = n.posZ;
        }
        if (--w.left > 0) { return true; }
        LogWriter.info("RWTEST " + n.getName() + " in " + w.ticks / 20 + " s: walked " + (int) w.way + ", still " + 100 * w.still / w.ticks + " %, looked about " + w.turns + " times" + (w.near == 0 ? "" : ", near a player " + 100 * w.near / w.ticks + " % of the time and facing him " + 100 * w.faces / w.near + " % of that, too close " + 100 * w.crowd / w.near + " %"));
        return false;
    }

    public static final class Hook {
        @SubscribeEvent public void tick(TickEvent.ServerTickEvent e) {
            if (e.phase != TickEvent.Phase.END) { return; }
            for (Tester t : ALL.values()) { t.tick(); }
            for (java.util.Iterator<Watch> i = WATCHES.values().iterator(); i.hasNext(); ) { if (!watch(i.next())) { i.remove(); } }
        }
    }
}
