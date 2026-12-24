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
        if (e instanceof noppes.npcs.entity.EntityNPCInterface && ((noppes.npcs.entity.EntityNPCInterface) e).rwPike) { return; }
        super.doRenderLayer(e, limbSwing, limbSwingAmount, partialTicks, age, yaw, pitch, scale);
    }

    @Override
    protected void translateToHand(EnumHandSide side) {
        super.translateToHand(side);
        BattlePose.hand(side);
    }
}
