package noppes.npcs.rework.general.client;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

/**
 * M29: the eye of the eagle: the camera over the field. It looks at a place on the ground from a distance and an angle, everything glides. It is
 * only on this client and in no list of the world.
 */
final class Eye extends EntityLivingBase {
    static final double NEAR = 9, FAR = 120;
    private final Minecraft mc = Minecraft.getMinecraft();
    /** Where the player stood and looked when the eagle rose. */
    private double sx, sy, sz;
    private float syaw, spitch;
    /** The place looked at, distance, direction, and how much it is changed by hand (0 = from the height); wanted and present. */
    double fx, fy, fz, dist = 46, yaw;
    double wx, wz, wdist = 46, wyaw, tilt;
    private double wy;
    /** 0 at the eyes of the player, 1 at the eagle. */
    double up;
    boolean lands;
    private long last;
    private double[] flies;

    Eye(World w) {
        super(w);
        setSize(0.1F, 0.1F); noClip = true;
        Entity p = mc.player;
        sx = p.posX; sy = p.posY + p.getEyeHeight(); sz = p.posZ; syaw = p.rotationYaw; spitch = p.rotationPitch;
        wyaw = yaw = p.rotationYaw;
        fx = wx = p.posX - Math.sin(Math.toRadians(yaw)) * 14; fz = wz = p.posZ + Math.cos(Math.toRadians(yaw)) * 14; fy = wy = p.posY;
        put(sx, sy, sz, syaw, spitch);
    }

    /** How far his men can be led from here. */
    double reach() { return Math.max(48, Math.min(144, mc.gameSettings.renderDistanceChunks * 16 - 16)); }

    void go(double x, double z) {
        double dx = x - mc.player.posX, dz = z - mc.player.posZ, d = Math.hypot(dx, dz), r = reach();
        if (d > r) { dx *= r / d; dz *= r / d; }
        wx = mc.player.posX + dx; wz = mc.player.posZ + dz;
    }
    /** Along the screen: right and away from the viewer, in blocks. */
    void pan(double right, double away) {
        double a = Math.toRadians(wyaw);
        go(wx - Math.cos(a) * right - Math.sin(a) * away, wz - Math.sin(a) * right + Math.cos(a) * away);
    }
    void zoom(double k) { wdist = Math.max(NEAR, Math.min(FAR, wdist * k)); }

    double pitch() { return Math.max(18, Math.min(88, 38 + 30 * Math.min(1, (dist - NEAR) / 70) + tilt)); }

    /** Every frame, before the world is drawn. True while there is something to see; false when he has landed. */
    boolean frame() {
        long now = System.nanoTime();
        double dt = last == 0 ? 0 : Math.min(0.1, (now - last) * 1e-9);
        last = now;
        up = lands ? Math.max(0, up - dt / 0.9) : Math.min(1, up + dt / 2.4);
        double k = 1 - Math.exp(-dt * 9), slow = 1 - Math.exp(-dt * 3.5);
        fx += (wx - fx) * k; fz += (wz - fz) * k; dist += (wdist - dist) * k; yaw += (wyaw - yaw) * k;
        double g = ground(fx, fz);
        if (!Double.isNaN(g)) { wy = g; }
        fy += (wy - fy) * slow;
        double p = pitch(), pr = Math.toRadians(p), a = Math.toRadians(yaw), flat = Math.cos(pr) * dist;
        double x = fx + Math.sin(a) * flat, z = fz - Math.cos(a) * flat, y = fy + 1 + Math.sin(pr) * dist;
        double low = ground(x, z);
        if (!Double.isNaN(low)) { y = Math.max(y, low + 3); }
        if (up < 1) {
            // He goes up behind the eagle: first steep over the head of the player, then along to the field.
            double t = up * up * (3 - 2 * up), rise = Math.min(1, up * 1.6), h = rise * rise * (3 - 2 * rise);
            if (!lands) { sx = mc.player.posX; sy = mc.player.posY + mc.player.getEyeHeight(); sz = mc.player.posZ; }
            double back = Math.sin(Math.PI * Math.min(1, up * 1.2)) * 6, b = Math.toRadians(syaw);
            x = sx + (x - sx) * t + Math.sin(b) * back; z = sz + (z - sz) * t - Math.cos(b) * back; y = sy + (y - sy) * h + (1 - t) * Math.sin(Math.PI * rise) * 3;
            double turn = MathHelper.wrapDegrees(yaw - syaw);
            put(x, y, z, (float) (syaw + turn * t), (float) (spitch * (1 - Math.min(1, up * 4)) + p * t + 14 * Math.sin(Math.PI * t)));
        } else { put(x, y, z, (float) yaw, (float) p); }
        return !(lands && up <= 0);
    }

    private double ground(double x, double z) {
        int bx = MathHelper.floor(x), bz = MathHelper.floor(z);
        return mc.world == null || !mc.world.isBlockLoaded(new net.minecraft.util.math.BlockPos(bx, 64, bz), false) ? Double.NaN : mc.world.getHeight(bx, bz);
    }

    private void put(double x, double y, double z, float turn, float down) {
        posX = prevPosX = lastTickPosX = x; posY = prevPosY = lastTickPosY = y; posZ = prevPosZ = lastTickPosZ = z;
        rotationYaw = prevRotationYaw = turn; rotationPitch = prevRotationPitch = Math.max(-90, Math.min(90, down));
        rotationYawHead = prevRotationYawHead = turn;
        chunkCoordX = MathHelper.floor(x / 16); chunkCoordY = MathHelper.floor(y / 16); chunkCoordZ = MathHelper.floor(z / 16);
        setEntityBoundingBox(new net.minecraft.util.math.AxisAlignedBB(x - .05, y, z - .05, x + .05, y + .1, z + .05));
    }

    @Override public float getEyeHeight() { return 0; }
    @Override public void onUpdate() { }
    @Override public Iterable<ItemStack> getArmorInventoryList() { return java.util.Collections.<ItemStack>emptyList(); }
    @Override public ItemStack getItemStackFromSlot(EntityEquipmentSlot slot) { return ItemStack.EMPTY; }
    @Override public void setItemStackToSlot(EntityEquipmentSlot slot, ItemStack stack) { }
    @Override public EnumHandSide getPrimaryHand() { return EnumHandSide.RIGHT; }
    @Override public boolean isInvisible() { return true; }
    @Override public boolean isEntityInsideOpaqueBlock() { return false; }
}
