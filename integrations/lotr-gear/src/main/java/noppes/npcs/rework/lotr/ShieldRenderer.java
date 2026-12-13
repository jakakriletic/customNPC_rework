package noppes.npcs.rework.lotr;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.tileentity.TileEntityItemStackRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.*;
import org.lwjgl.opengl.GL11;

/**
 * Draws a LOTR shield where vanilla draws its shield plate (ModelShield plate, 12 x 22 x 1 px):
 * front art on the outer face, back art on the inner face (the art keeps its own transparent outline).
 */
@SideOnly(Side.CLIENT)
public final class ShieldRenderer extends TileEntityItemStackRenderer {
    @Override public void renderByItem(ItemStack stack){renderByItem(stack,1);}
    @Override public void renderByItem(ItemStack stack,float partial){
        if(!(stack.getItem() instanceof Shield))return;
        Shield s=(Shield)stack.getItem();
        Minecraft.getMinecraft().getTextureManager().bindTexture(new ResourceLocation("customnpcs","textures/lotr/shield/"+s.id+".png"));
        GlStateManager.pushMatrix();
        GlStateManager.scale(1,-1,-1);
        GlStateManager.disableCull();
        GlStateManager.enableAlpha();
        GlStateManager.alphaFunc(GL11.GL_GREATER,0.1f);
        float x0=-6/16f,x1=6/16f,y0=-11/16f,y1=11/16f,zf=-2/16f,zb=-1/16f;
        Tessellator t=Tessellator.getInstance();
        BufferBuilder b=t.getBuffer();
        b.begin(GL11.GL_QUADS,DefaultVertexFormats.POSITION_TEX_NORMAL);
        float fu0=0,fu1=24/64f,bu0=24/64f,bu1=48/64f,v0=0,v1=44/64f;
        // front (outer, -z)
        b.pos(x0,y0,zf).tex(fu0,v0).normal(0,0,-1).endVertex();
        b.pos(x1,y0,zf).tex(fu1,v0).normal(0,0,-1).endVertex();
        b.pos(x1,y1,zf).tex(fu1,v1).normal(0,0,-1).endVertex();
        b.pos(x0,y1,zf).tex(fu0,v1).normal(0,0,-1).endVertex();
        // back (inner, +z), mirrored so it reads correctly from behind
        b.pos(x1,y0,zb).tex(bu0,v0).normal(0,0,1).endVertex();
        b.pos(x0,y0,zb).tex(bu1,v0).normal(0,0,1).endVertex();
        b.pos(x0,y1,zb).tex(bu1,v1).normal(0,0,1).endVertex();
        b.pos(x1,y1,zb).tex(bu0,v1).normal(0,0,1).endVertex();
        t.draw();
        GlStateManager.enableCull();
        GlStateManager.popMatrix();
    }
}
