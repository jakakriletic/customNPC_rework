package noppes.npcs.rework.guns;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.fml.common.FMLCommonHandler;
import noppes.npcs.EventHooks;
import noppes.npcs.api.NpcAPI;
import noppes.npcs.api.event.NpcEvent;
import noppes.npcs.api.item.IItemStack;
import noppes.npcs.api.wrapper.ItemStackWrapper;
import noppes.npcs.entity.EntityNPCInterface;

/** An NPC with a gun in his right hand shoots with it: strength, shots, accuracy, range and delays are those of his ranged stats. */
public final class GunNpc {
    private static final String OURS = "rwGunRounds";

    private GunNpc() { }

    /** Without a projectile an NPC never shoots, so the gun brings its own; it goes again with the gun. */
    static void arm(EntityNPCInterface npc) {
        IItemStack hand = npc.inventory.getRightHand(), shot = npc.inventory.getProjectile();
        GunSpec g = hand == null ? null : GunItem.of(hand.getMCItemStack());
        boolean ours = shot != null && shot.getMCItemStack().hasTagCompound() && shot.getMCItemStack().getTagCompound().getBoolean(OURS);
        if (g != null && shot == null) {
            ItemStack s = new ItemStack(GunItems.ammo(g.ammo));
            s.setTagCompound(new net.minecraft.nbt.NBTTagCompound());
            s.getTagCompound().setBoolean(OURS, true);
            npc.inventory.setProjectile(NpcAPI.Instance().getIItemStack(s));
            npc.updateAI = true;
        } else if (g == null && ours) { npc.inventory.setProjectile(null); npc.updateAI = true; }
    }

    /** Called first thing by EntityNPCInterface.attackEntityWithRangedAttack: true when the gun has done it. */
    public static boolean attack(EntityNPCInterface npc, EntityLivingBase target) {
        ItemStack s = npc.getHeldItemMainhand();
        GunSpec g = GunItem.of(s);
        if (g == null || target == null) { return false; }
        NpcEvent.RangedLaunchedEvent event = new NpcEvent.RangedLaunchedEvent(npc.wrappedNPC, target, npc.stats.ranged.getStrength());
        EventHooks.onNPCRangedLaunched(npc, event);
        // A fast gun fires three rounds that share the strength of one shot.
        int burst = g.auto && g.gap() < 130 ? 3 : 1;
        float damage = event.damage * Math.max(1, npc.stats.ranged.getShotCount()) / burst / g.pellets;
        BURSTS.add(new Burst(npc, target, g, s.copy(), damage, burst));
        return true;
    }

    private static final class Burst {
        final EntityNPCInterface npc; final EntityLivingBase target; final GunSpec gun; final ItemStack stack; final float damage; int left; double wait;
        Burst(EntityNPCInterface n, EntityLivingBase t, GunSpec g, ItemStack s, float d, int c) { npc = n; target = t; gun = g; stack = s; damage = d; left = c; }
    }
    private static final List<Burst> BURSTS = new ArrayList<Burst>();
    private static boolean on;
    static void install() { if (!on) { on = true; net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new Ticker()); } }
    public static final class Ticker {
        @net.minecraftforge.fml.common.eventhandler.SubscribeEvent public void tick(net.minecraftforge.fml.common.gameevent.TickEvent.ServerTickEvent e) {
            if (e.phase != net.minecraftforge.fml.common.gameevent.TickEvent.Phase.END || BURSTS.isEmpty()) { return; }
            List<Burst> l = new ArrayList<Burst>(BURSTS);
            for (Burst b : l) {
                if (!b.npc.isEntityAlive() || b.npc.world != b.target.world) { b.left = 0; continue; }
                for (b.wait -= 50; b.wait <= 0 && b.left > 0; b.left--) { b.wait += Math.max(50, b.gun.gap()); one(b); }
            }
            for (Iterator<Burst> i = BURSTS.iterator(); i.hasNext();) { if (i.next().left <= 0) { i.remove(); } }
        }
        @net.minecraftforge.fml.common.eventhandler.SubscribeEvent public void unload(net.minecraftforge.event.world.WorldEvent.Unload e) { if (!e.getWorld().isRemote) { for (Iterator<Burst> i = BURSTS.iterator(); i.hasNext();) { if (i.next().npc.world == e.getWorld()) { i.remove(); } } } }
    }

    private static void one(Burst b) {
        EntityNPCInterface n = b.npc;
        EntityLivingBase t = b.target;
        Vec3d eye = new Vec3d(n.posX, n.posY + n.getEyeHeight() - 0.1, n.posZ), at = new Vec3d(t.posX, t.getEntityBoundingBox().minY + t.height * 0.6, t.posZ);
        double far = eye.distanceTo(at);
        if (b.gun.shot != null && b.gun.shot.blast > 0) {
            // Rockets and grenades need a while: he leads the target and holds over, and aims at the feet.
            double ticks = far / b.gun.shot.speed;
            at = new Vec3d(t.posX + (t.posX - t.prevPosX) * ticks, t.getEntityBoundingBox().minY + 0.3 + b.gun.shot.drop * ticks * ticks / 2, t.posZ + (t.posZ - t.prevPosZ) * ticks);
        }
        float miss = Math.max(0, 100 - n.stats.ranged.getAccuracy()) * 0.055F + Math.max(b.gun.spreadAim, b.gun.pellets > 1 ? b.gun.spreadHip : 0);
        Guns.fire(n, eye, at.subtract(eye).normalize(), b.gun, b.stack, n.getRNG().nextInt(), miss, GunItems.power(b.stack), b.damage, b.damage, t, 0);
    }
}
