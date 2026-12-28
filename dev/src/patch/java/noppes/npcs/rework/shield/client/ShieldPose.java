package noppes.npcs.rework.shield.client;

import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.shield.Scutum;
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
        float k = smooth(w);
        r.rotateAngleX += (x - r.rotateAngleX) * k; r.rotateAngleY += (y - r.rotateAngleY) * k; r.rotateAngleZ += (z - r.rotateAngleZ) * k;
    }

    /** Shields made like the vanilla one, about their middle and facing south: they are placed by the body and not by the wrist. */
    public static boolean upright(ItemStack s) {
        if (s.isEmpty()) { return false; }
        Boolean b = KINDS.get(s.getItem());
        if (b == null) {
            ResourceLocation id = s.getItem().getRegistryName();
            KINDS.put(s.getItem(), b = s.getItem() instanceof Scutum || s.getItem() == Items.SHIELD || id != null && id.getResourcePath().startsWith("lotr/shield_"));
        }
        return b;
    }
    private static final Map<Item, Boolean> KINDS = new IdentityHashMap<Item, Boolean>();

    // Where the middle of the shield is (model pixels from his neck: left, down, back) and how it is turned (yaw, pitch, roll).
    private static final float[] FRONT = {2.6f, 8.5f, -6.5f, -9, 0, 0}, ROOF = {0, -10.5f, -2.5f, 0, -74, 0};

    /** At his side in peace, before his body in a fight, over his head under arrows, flung wide when it was beaten aside. */
    public static void draw(ModelBiped m, EntityNPCInterface n) {
        ModelRenderer a = m.bipedLeftArm;
        float cz = MathHelper.cos(a.rotateAngleZ), sz = MathHelper.sin(a.rotateAngleZ), y1 = 9 * MathHelper.cos(a.rotateAngleX), z1 = 9 * MathHelper.sin(a.rotateAngleX);
        float x1 = z1 * MathHelper.sin(a.rotateAngleY);
        float hx = a.rotationPointX + x1 * cz - y1 * sz, hy = a.rotationPointY + x1 * sz + y1 * cz, hz = a.rotationPointZ + z1 * MathHelper.cos(a.rotateAngleY);
        float l = n.rwShieldLift, up = smooth(Math.min(1, Math.max(0, l))), roof = smooth(Math.max(0, l - 1)), open = smooth(Math.max(0, -l));
        boolean rides = n.isRiding();
        float[] p = {hx + (rides ? 3.5f : 1.2f) + 2 * open, hy - (rides ? 5 : 2.5f), hz - 0.5f, -82 - 25 * open, 0, 32 * open};
        for (int i = 0; i < 6; i++) {
            float front = i < 3 ? FRONT[i] + 0.25f * ((i == 0 ? hx : i == 1 ? hy : hz) - (i == 0 ? 3 : i == 1 ? 6 : -7)) : FRONT[i];
            if (i == 2) { front = Math.min(front, hz - 3.2f); }   // never behind his fist
            p[i] += (front - p[i]) * up;
            p[i] += (ROOF[i] - p[i]) * roof;
        }
        GlStateManager.pushMatrix();
        GlStateManager.translate(p[0] / 16, p[1] / 16, p[2] / 16);
        GlStateManager.rotate(p[3], 0, 1, 0);
        if (p[4] != 0) { GlStateManager.rotate(p[4], 1, 0, 0); }
        if (p[5] != 0) { GlStateManager.rotate(p[5], 0, 0, 1); }
        GlStateManager.rotate(180, 1, 0, 0);
        GlStateManager.translate(0.5f, 0.5f, 0.5f);
        Minecraft.getMinecraft().getItemRenderer().renderItemSide(n, n.getHeldItemOffhand(), ItemCameraTransforms.TransformType.NONE, false);
        GlStateManager.popMatrix();
    }

    private static float smooth(float w) { return w * w * (3 - 2 * w); }

    /** Whether he holds the face of the shield towards the enemy: the item is drawn as that of a player who blocks. */
    public static boolean faces(EntityNPCInterface n) { return !upright(n.getHeldItemOffhand()) && (n.rwFighter != null ? n.rwShieldLift > 1.4f : n.rwShieldLift > 0.45f); }
}
