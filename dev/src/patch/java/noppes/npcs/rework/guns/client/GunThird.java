package noppes.npcs.rework.guns.client;

import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.client.model.ModelBiped;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;

import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.guns.GunItem;
import noppes.npcs.rework.guns.GunSpec;

/** How others hold a gun: low and ready, at the shoulder when they aim or shoot, with the left hand at work while they reload. */
public final class GunThird {
    private static final class Look { boolean aim; long shot, reload, seen; float up, kick, busy; }
    private static final Map<Entity, Look> ALL = new WeakHashMap<Entity, Look>();

    /** How far the arm that carries a minigun is lifted when the gun is level. */
    static final float HIP = 0.45F;

    private GunThird() { }

    private static Look of(Entity e) { Look l = ALL.get(e); if (l == null) { ALL.put(e, l = new Look()); } return l; }
    private static long now() { return System.nanoTime() / 1000000L; }
    static void aims(Entity e, boolean on) { of(e).aim = on; }
    static void shot(Entity e) { Look l = of(e); l.shot = now(); l.kick = 1; }
    static void reloads(Entity e, float seconds) { of(e).reload = seconds <= 0 ? 0 : now() + (long) (seconds * 1000); }

    /** At the end of every ModelBiped.setRotationAngles, for the body and what it wears. */
    public static void limbs(ModelBiped m, Entity e) {
        if (!(e instanceof EntityLivingBase)) { return; }
        GunSpec g = GunItem.in((EntityLivingBase) e);
        if (g == null) { return; }
        Look l = of(e);
        long t = now();
        float dt = Math.min(0.2F, (t - l.seen) / 1000F);
        if (l.seen == 0) { dt = 0.2F; }
        l.seen = t;
        boolean up = l.aim || t - l.shot < 1800 || e instanceof EntityNPCInterface && ((EntityNPCInterface) e).isAttacking();
        boolean busy = l.reload > t;
        l.up += Math.signum((up && !busy ? 1 : 0) - l.up) * Math.min(Math.abs((up && !busy ? 1 : 0) - l.up), dt * 6);
        l.busy += Math.signum((busy ? 1 : 0) - l.busy) * Math.min(Math.abs((busy ? 1 : 0) - l.busy), dt * 6);
        l.kick *= (float) Math.exp(-dt * 14);
        float k = Mat.smooth(l.up), b = Mat.smooth(l.busy), px = m.bipedHead.rotateAngleX, py = m.bipedHead.rotateAngleY, half = (float) Math.PI / 2;
        boolean pistol = g.type.equals("pistol"), heavy = g.type.equals("heavy");
        boolean sprint = e.isSprinting() && k < 0.3F;
        // A swing of the arm twists the body: with a gun there is none.
        m.bipedBody.rotateAngleY = 0;
        m.bipedRightArm.rotationPointX = -5; m.bipedRightArm.rotationPointZ = 0; m.bipedLeftArm.rotationPointX = 5; m.bipedLeftArm.rotationPointZ = 0;
        float lowR = pistol ? -0.62F : heavy ? -0.95F : -0.78F, lowYR = pistol ? -0.12F : -0.28F, lowL = pistol ? -0.66F : heavy ? -1.15F : -0.98F, lowYL = pistol ? 0.42F : 0.5F;
        float breath = (float) Math.sin(t / 900.0) * 0.02F * (1 - k), stride = sprint ? (float) Math.sin(t / 95.0) * 0.12F : 0;
        float aimR = -half + px, aimYR = py - (pistol ? 0.06F : 0.02F), aimL = -half + px + (pistol ? 0.02F : heavy ? 0.12F : 0.06F), aimYL = py + (pistol ? 0.5F : 0.62F);
        float rx = lowR + (aimR - lowR) * k + breath + stride - l.kick * 0.09F, ry = lowYR + (aimYR - lowYR) * k, lx = lowL + (aimL - lowL) * k + breath + stride - l.kick * 0.07F, ly = lowYL + (aimYL - lowYL) * k;
        if (heavy) {
            // Low at the hip in both hands; it follows the eyes, not the shoulder.
            float tilt = Math.max(-0.9F, Math.min(0.7F, px)) * k + 0.08F * (1 - k), sway = breath + stride * 0.5F - l.kick * 0.05F;
            rx = -HIP + tilt + sway; ry = (py - 0.02F) * k; lx = -HIP - 0.5F + tilt * 0.8F + sway; ly = 0.5F + py * 0.6F * k;
        }
        if (b > 0) {
            // Down to the belt and up to the gun again.
            float w = (float) Math.sin(t / 170.0) * 0.5F + 0.5F;
            rx += ((heavy ? -HIP - 0.12F : -1.0F) - rx) * b; ry += (-0.35F - ry) * b;
            lx += (-0.35F - 0.75F * w - lx) * b; ly += (0.15F + 0.45F * w - ly) * b;
        }
        m.bipedRightArm.rotateAngleX = rx; m.bipedRightArm.rotateAngleY = ry; m.bipedRightArm.rotateAngleZ = 0;
        m.bipedLeftArm.rotateAngleX = lx; m.bipedLeftArm.rotateAngleY = ly; m.bipedLeftArm.rotateAngleZ = 0;
    }
}
