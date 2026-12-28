package noppes.npcs.rework.battle.client;

import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.client.renderer.entity.layers.LayerHeldItem;
import net.minecraft.util.EnumHandSide;

/** The vanilla layer, with a wrist while its NPC is in a battle. */
public final class BattleHeldLayer extends LayerHeldItem {
    public BattleHeldLayer(RenderLivingBase<?> renderer) { super(renderer); }

    /** A pikeman of an army has both hands on his pike ({@link Pikes}); the item itself is not drawn. */
    @Override
    public void doRenderLayer(net.minecraft.entity.EntityLivingBase e, float limbSwing, float limbSwingAmount, float partialTicks, float age, float yaw, float pitch, float scale) {
        if (!(e instanceof noppes.npcs.entity.EntityNPCInterface) || !noppes.npcs.rework.shield.client.ShieldPose.faces((noppes.npcs.entity.EntityNPCInterface) e)) { layer(e, limbSwing, limbSwingAmount, partialTicks, age, yaw, pitch, scale); return; }
        noppes.npcs.entity.EntityNPCInterface n = (noppes.npcs.entity.EntityNPCInterface) e;
        n.rwShieldFaces = true;
        try { layer(e, limbSwing, limbSwingAmount, partialTicks, age, yaw, pitch, scale); } finally { n.rwShieldFaces = false; }
    }

    private void layer(net.minecraft.entity.EntityLivingBase e, float limbSwing, float limbSwingAmount, float partialTicks, float age, float yaw, float pitch, float scale) {
        if (e instanceof noppes.npcs.entity.EntityNPCInterface) {
            noppes.npcs.entity.EntityNPCInterface npc = (noppes.npcs.entity.EntityNPCInterface) e;
            if (npc.rwClimbs()) { noppes.npcs.rework.climb.client.ClimbPose.slung((net.minecraft.client.model.ModelBiped) this.livingEntityRenderer.getMainModel(), npc); return; }
            if (npc.rwPike) { return; }
            if (npc.rwCorpseLook == null && npc.isEntityAlive() && noppes.npcs.rework.shield.client.ShieldPose.upright(npc.getHeldItemOffhand())) {
                // The shield stands by itself, whatever the arm behind it does.
                noppes.npcs.rework.shield.client.ShieldPose.draw((net.minecraft.client.model.ModelBiped) this.livingEntityRenderer.getMainModel(), npc);
                if (npc.rwLadder != 0) { if (npc.rwLadder == 2) { hold(npc, SWORD, EnumHandSide.RIGHT); } }
                else if (!noppes.npcs.rework.render.StandardLayer.is(npc.getHeldItemMainhand())) { hold(npc, npc.getHeldItemMainhand(), EnumHandSide.RIGHT); }
                return;
            }
            if (!noppes.npcs.rework.render.StandardLayer.of(npc).isEmpty()) {   // the banner itself stands on his back
                if (!noppes.npcs.rework.render.StandardLayer.is(npc.getHeldItemMainhand())) { hold(npc, npc.getHeldItemMainhand(), EnumHandSide.RIGHT); }
                if (!noppes.npcs.rework.render.StandardLayer.is(npc.getHeldItemOffhand())) { hold(npc, npc.getHeldItemOffhand(), EnumHandSide.LEFT); }
                return;
            }
            if (npc.rwLadder != 0 && npc.rwCorpseLook == null) {
                // His ladder is drawn by itself; when it stands at the wall he draws his sword.
                if (npc.rwLadder == 2) { hold(npc, SWORD, EnumHandSide.RIGHT); }
                hold(npc, npc.getHeldItemOffhand(), EnumHandSide.LEFT);
                return;
            }
        }
        super.doRenderLayer(e, limbSwing, limbSwingAmount, partialTicks, age, yaw, pitch, scale);
    }

    private static final net.minecraft.item.ItemStack SWORD = new net.minecraft.item.ItemStack(net.minecraft.init.Items.IRON_SWORD);
    private void hold(net.minecraft.entity.EntityLivingBase e, net.minecraft.item.ItemStack stack, EnumHandSide side) {
        if (stack.isEmpty()) { return; }
        net.minecraft.client.renderer.GlStateManager.pushMatrix();
        this.translateToHand(side);
        net.minecraft.client.renderer.GlStateManager.rotate(-90, 1, 0, 0); net.minecraft.client.renderer.GlStateManager.rotate(180, 0, 1, 0);
        boolean left = side == EnumHandSide.LEFT;
        net.minecraft.client.renderer.GlStateManager.translate((left ? -1 : 1) / 16f, 0.125f, -0.625f);
        net.minecraft.client.Minecraft.getMinecraft().getItemRenderer().renderItemSide(e, stack, left ? net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType.THIRD_PERSON_LEFT_HAND
                : net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType.THIRD_PERSON_RIGHT_HAND, left);
        net.minecraft.client.renderer.GlStateManager.popMatrix();
    }

    @Override
    protected void translateToHand(EnumHandSide side) {
        super.translateToHand(side);
        BattlePose.hand(side);
    }
}
