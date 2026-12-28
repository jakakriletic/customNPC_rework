package noppes.npcs.rework.staffs.client;

import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumHandSide;
import noppes.npcs.rework.staffs.Staff;

/** How others see a magician: the arms while he gathers and when he lets go. */
public final class StaffThird {
    /** The arm with the staff: x, y, z; the other: x, y, z, and how much of it is taken at all. */
    private static final double[][] GATHER = {{-2.5, -0.1, 0, 0, 0, 0, 0}, {-2.75, -0.25, 0.05, -2.75, 0.25, -0.05, 1}, {-1.05, 0.35, 0.1, -0.9, 0.5, 0, 0.6}, {-2.3, -0.15, 0, -0.5, 0.2, 0, 0.5}, {-2.1, -0.2, 0, -1.5, 0.5, 0, 0.9}, {-1.55, 0, 0, -1.45, 0.65, 0, 1}, {-1.7, -0.6, 0, -0.4, 0, 0, 0.4}, {-0.95, 0.45, 0.1, -1.2, 0.4, 0, 0.8}, {-2.35, -0.45, 0, -2.0, 0.6, 0, 0.9}, {-1.6, 1.0, 0.3, -0.7, 0.4, 0, 0.6}, {-2.95, -0.18, 0.05, -2.95, 0.18, -0.05, 1}};
    private static final double[][] STRIKE = {{-0.85, -0.1, 0, 0, 0, 0, 0}, {-1.1, -0.2, 0, -1.1, 0.2, 0, 1}, {-1.65, -0.05, 0, 0.3, 0, 0, 0.6}, {-1.6, -0.05, 0, 0.2, 0, 0, 0.5}, {-2.95, -0.1, 0, -2.6, 0.2, 0, 0.9}, {-1.55, 0, 0, -1.45, 0.65, 0, 1}, {-2.7, 0, 0, -0.4, 0, 0, 0.4}, {-1.65, -0.05, 0, 0.35, 0, 0, 0.8}, {-0.9, -0.3, 0, -1.2, 0.5, 0, 0.9}, {-1.45, -1.0, 0, 0.4, 0, 0, 0.6}, {-0.95, -0.28, 0, -0.95, 0.28, 0, 1}};
    /** Great spells are drawn down with the staff over the head, whichever staff it is. */
    static int row(Hold h, boolean gathers) { noppes.npcs.rework.staffs.Spell s = gathers ? h.now : h.cast; return s == null ? 0 : s.tier() >= 5 ? 10 : s.staff().ordinal(); }

    private StaffThird() { }

    /** At the end of every ModelBiped.setRotationAngles, for the body and what it wears. */
    public static void limbs(ModelBiped m, Entity e) {
        if (StaffClient.it == null || !(e instanceof EntityPlayer)) { return; }
        Hold h = StaffClient.it.held(e);
        if (h == null || !h.active && h.loose > 13 && h.c <= 0) { return; }
        EntityPlayer p = (EntityPlayer) e;
        EnumHand hand = h.active ? p.getActiveHand() : Staff.of(p.getHeldItemMainhand()) != null ? EnumHand.MAIN_HAND : EnumHand.OFF_HAND;
        Staff k = Staff.of(p.getHeldItem(hand));
        if (k == null) { return; }
        float t = net.minecraft.client.Minecraft.getMinecraft().getRenderPartialTicks();
        double l = h.loose + t, w = h.thrown == k && l < 13 ? 1 - Show.soft((l - 6) / 7) : h.raised(t);
        double[] o = GATHER[row(h, h.active)].clone();
        if (h.thrown == k && l < 13) { double s = l < 2.6 ? Show.out(l / 2.6) : 1; int n = row(h, false); for (int i = 0; i < 7; i++) { o[i] = GATHER[n][i] + (STRIKE[n][i] - GATHER[n][i]) * s; } }
        boolean right = hand == EnumHand.MAIN_HAND == (p.getPrimaryHand() == EnumHandSide.RIGHT);
        int i = right ? 1 : -1;
        // What is thrown where he looks follows the head.
        boolean aims = (h.active ? h.now : h.cast) != null && (h.active ? h.now : h.cast).tier() < 5 && (k == Staff.DIAMOND || k == Staff.BRONZE || k == Staff.FROST || k == Staff.IRON || k == Staff.DEMONIC);
        float px = aims && (h.active && h.now == noppes.npcs.rework.staffs.Spell.PRISM || l < 13) ? m.bipedHead.rotateAngleX : 0, py = aims ? m.bipedHead.rotateAngleY : 0;
        turn(right ? m.bipedRightArm : m.bipedLeftArm, o[0] + px, i * o[1] + py, i * o[2], w);
        turn(right ? m.bipedLeftArm : m.bipedRightArm, o[3] + px * 0.8, i * o[4] + py, i * o[5], w * o[6]);
    }
    private static void turn(ModelRenderer r, double x, double y, double z, double w) {
        r.rotateAngleX += (x - r.rotateAngleX) * w; r.rotateAngleY += (y - r.rotateAngleY) * w; r.rotateAngleZ += (z - r.rotateAngleZ) * w;
    }
}
