package noppes.npcs.rework.shield.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.shield.Shields;

/**
 * The shield arm as others see it: down at his side in peace, raised before him when an enemy comes, over his head under a rain of arrows, torn
 * aside when it was beaten down. In a battle of armies the clips of the battle move the arm; only the roof overhead comes from here.
 */
public final class ShieldPose {
    private ShieldPose() { }

    /** 0 = down, 1 = before him, 2 = overhead; -1 = beaten aside. Moves smoothly, once per frame. */
    private static float lift(EntityNPCInterface n) {
        float now = n.ticksExisted + Minecraft.getMinecraft().getRenderPartialTicks(), past = now - n.rwShieldAt;
        if (past != 0) {
            n.rwShieldAt = now;
            int s = n.rwShield();
            float to = s == Shields.BROKEN ? -1 : s;
            if (past < 0 || past > 40) { n.rwShieldLift = to; } else {
                float step = past * (s == Shields.BROKEN ? 0.45f : 0.2f), d = to - n.rwShieldLift;
                n.rwShieldLift += Math.max(-step, Math.min(step, d));
            }
        }
        return n.rwShieldLift;
    }

    public static void limbs(ModelBiped m, EntityNPCInterface n) {
        if (n.rwShield() == 0 && n.rwShieldLift == 0 || n.rwClimbs()) { n.rwShieldAt = n.ticksExisted + Minecraft.getMinecraft().getRenderPartialTicks(); return; }
        float l = lift(n);
        ModelRenderer a = m.bipedLeftArm;
        boolean battle = n.rwFighter != null;
        if (l < 0) { to(a, -0.35f, -0.2f, -1.05f, -l); return; }
        if (!battle && l > 0) { to(a, a.rotateAngleX * 0.25f - 0.95f, 0.52f, 0, Math.min(1, l)); }
        if (l > 1) {
            to(a, -2.45f, 0.3f, 0, l - 1);
            m.bipedHead.rotateAngleX += 0.12f * (l - 1);
        }
    }

    private static void to(ModelRenderer r, float x, float y, float z, float w) {
        float k = w * w * (3 - 2 * w);
        r.rotateAngleX += (x - r.rotateAngleX) * k; r.rotateAngleY += (y - r.rotateAngleY) * k; r.rotateAngleZ += (z - r.rotateAngleZ) * k;
    }

    /** Whether he holds the face of the shield towards the enemy: the item is drawn as that of a player who blocks. */
    public static boolean faces(EntityNPCInterface n) { return n.rwFighter != null ? n.rwShieldLift > 1.4f : n.rwShieldLift > 0.45f; }
}
