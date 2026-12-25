package noppes.npcs.rework.climb.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.item.ItemShield;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;
import noppes.npcs.entity.EntityNPCInterface;

/**
 * M20, client: a man on a ladder goes up hand over hand, as far as he really moves, his weapon and shield on his back; one
 * who carries a siege ladder steadies it on his shoulder, and one who raises it pushes. Laid over the finished angles of
 * every biped model, armour included.
 */
public final class ClimbPose {
    private ClimbPose() { }

    public static void limbs(ModelBiped m, EntityNPCInterface npc) {
        if (npc.rwClimbs()) { climb(m, npc); return; }
        if (npc.rwPush > npc.ticksExisted) {
            float k = MathHelper.sin((npc.ticksExisted + Minecraft.getMinecraft().getRenderPartialTicks()) * 0.45f) * 0.12f;
            m.bipedRightArm.rotateAngleX = -2.35f + k; m.bipedLeftArm.rotateAngleX = -2.35f - k;
            m.bipedRightArm.rotateAngleY = m.bipedLeftArm.rotateAngleY = 0;
            m.bipedRightArm.rotateAngleZ = 0.12f; m.bipedLeftArm.rotateAngleZ = -0.12f;
            m.bipedRightLeg.rotateAngleX = 0.45f; m.bipedLeftLeg.rotateAngleX = -0.3f;
            return;
        }
        if (npc.rwLadder == 1) {
            m.bipedRightArm.rotateAngleX = -2.0f + 0.06f * MathHelper.cos(npc.limbSwing * 0.6662f) * npc.limbSwingAmount;
            m.bipedRightArm.rotateAngleY = -0.25f; m.bipedRightArm.rotateAngleZ = 0.1f;
        }
    }

    private static void climb(ModelBiped m, EntityNPCInterface npc) {
        float pt = Minecraft.getMinecraft().getRenderPartialTicks();
        double y = npc.lastTickPosY + (npc.posY - npc.lastTickPosY) * pt;
        // Two rungs, half a block apart, to a full round of both hands.
        float s = MathHelper.sin((float) (y * Math.PI * 1.15 + npc.getEntityId() % 7)), c = Math.max(0, MathHelper.cos((float) (y * Math.PI * 1.15 + npc.getEntityId() % 7)));
        m.bipedRightArm.rotateAngleX = -2.35f - 0.55f * s; m.bipedLeftArm.rotateAngleX = -2.35f + 0.55f * s;
        m.bipedRightArm.rotateAngleY = -0.12f; m.bipedLeftArm.rotateAngleY = 0.12f;
        m.bipedRightArm.rotateAngleZ = 0.06f; m.bipedLeftArm.rotateAngleZ = -0.06f;
        m.bipedRightLeg.rotateAngleX = -0.55f + 0.5f * s; m.bipedLeftLeg.rotateAngleX = -0.55f - 0.5f * s;
        m.bipedRightLeg.rotateAngleY = 0.12f; m.bipedLeftLeg.rotateAngleY = -0.12f;
        m.bipedRightLeg.rotateAngleZ = 0.05f; m.bipedLeftLeg.rotateAngleZ = -0.05f;
        m.bipedBody.rotateAngleX = 0; m.bipedBody.rotateAngleY = 0.07f * s;
        boolean up = npc.posY >= npc.lastTickPosY - 0.01;
        m.bipedHead.rotateAngleX = up ? -0.62f - 0.08f * c : 0.45f; m.bipedHead.rotateAngleY = up ? 0 : 0.5f;
        ModelBiped.copyModelAngles(m.bipedHead, m.bipedHeadwear);
    }

    /** He faces the wall, whatever the game makes of his sideways steps. */
    public static float yaw(EntityNPCInterface npc, float pt) { return npc.prevRotationYaw + MathHelper.wrapDegrees(npc.rotationYaw - npc.prevRotationYaw) * pt; }

    /** Weapon and shield on the back of a man who needs both hands. */
    public static void slung(ModelBiped m, EntityNPCInterface npc) {
        ItemStack main = npc.getHeldItemMainhand(), off = npc.getHeldItemOffhand();
        if (npc.rwPike || npc.rwLadder != 0) { main = ItemStack.EMPTY; }
        if (main.isEmpty() && off.isEmpty()) { return; }
        GlStateManager.pushMatrix();
        m.bipedBody.postRender(0.0625f);
        on(npc, main, 0.19f, 8); on(npc, off, main.isEmpty() ? 0.19f : 0.25f, 0);
        GlStateManager.popMatrix();
    }

    private static void on(EntityNPCInterface npc, ItemStack stack, float out, float turn) {
        if (stack.isEmpty()) { return; }
        boolean shield = stack.getItem() instanceof ItemShield;
        GlStateManager.pushMatrix();
        GlStateManager.translate(0, shield ? 0.38f : 0.42f, out);
        if (shield) {
            GlStateManager.rotate(180, 1, 0, 0);
            GlStateManager.translate(0.5f, 0.5f, 0.5f);
        } else {
            GlStateManager.rotate(turn, 0, 0, 1);
            GlStateManager.scale(0.95f, 0.95f, 0.95f);
        }
        Minecraft.getMinecraft().getItemRenderer().renderItemSide(npc, stack, ItemCameraTransforms.TransformType.NONE, false);
        GlStateManager.popMatrix();
    }
}
