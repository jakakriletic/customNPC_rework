package noppes.npcs.rework.builder;

import java.util.Map;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import org.lwjgl.opengl.GL11;

/** Only the current design lives on the GPU. Compile local coordinates once, then move the model matrix. */
final class ModelPreview {
    private static final EnumFacing[] FACES = EnumFacing.values();
    // XYZ corner bits (4,2,1), starting at the bottom left of each face.
    private static final int[][] CORNERS = {
        {0,4,5,1}, {1,5,4,0}, {4,0,2,6}, {1,5,7,3}, {0,1,3,2}, {5,4,6,7}
    };
    private static final float[] SHADE = {.52f,1f,.79f,.89f,.66f,.71f};
    private int list;
    private Blueprint plan;

    void clear() {
        if (list!=0) { GL11.glDeleteLists(list,2); }
        list = 0;
        plan = null;
    }

    private void prepare(Blueprint next) {
        if (plan==next) { return; }
        clear();
        plan = next;
        list = GL11.glGenLists(2);
        compile(list,1);
        compile(list+1,.53f);
    }

    private void compile(int id,float opacity) {
        Minecraft mc = Minecraft.getMinecraft();
        GL11.glNewList(id,GL11.GL_COMPILE);
        GL11.glBegin(GL11.GL_QUADS);
        for (Map.Entry<BlockPos,IBlockState> entry : plan.blocks.entrySet()) {
            BlockPos p = entry.getKey();
            TextureAtlasSprite sprite = mc.getBlockRendererDispatcher().getModelForState(entry.getValue()).getParticleTexture();
            for (int face=0; face<6; face++) {
                if (plan.blocks.containsKey(p.offset(FACES[face]))) { continue; }
                float brightness = SHADE[face];
                GL11.glColor4f(brightness,brightness,brightness,opacity);
                for (int i=0; i<4; i++) {
                    int bits = CORNERS[face][i] + (face<2 ? face*2 : 0);
                    GL11.glTexCoord2f(i==1 || i==2 ? sprite.getMaxU() : sprite.getMinU(),
                            i<2 ? sprite.getMaxV() : sprite.getMinV());
                    GL11.glVertex3i(p.getX()+(bits>>2),p.getY()+((bits>>1)&1),p.getZ()+(bits&1));
                }
            }
        }
        GL11.glEnd();
        GL11.glEndList();
    }

    void draw(Blueprint next,boolean ghost) {
        Minecraft.getMinecraft().getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
        prepare(next);
        GlStateManager.disableLighting();
        GlStateManager.enableDepth();
        GlStateManager.enableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,GlStateManager.SourceFactor.ONE,GlStateManager.DestFactor.ZERO);
        GlStateManager.enableCull();
        GlStateManager.depthMask(true);
        GL11.glCallList(list+(ghost ? 1 : 0));
        GlStateManager.resetColor();
        GlStateManager.color(1,1,1,1);
        GlStateManager.disableBlend();
    }

    void miniature(Blueprint b,int cx,int cy,int width,int height,float angle) {
        double radians = Math.toRadians(angle);
        double w = b.x1-b.x0+1, d = b.z1-b.z0+1;
        double cos = Math.abs(Math.cos(radians)), sin = Math.abs(Math.sin(radians));
        double scale = Math.min(width/(w*cos+d*sin),height/(b.height*.914+(w*sin+d*cos)*.407));
        GlStateManager.pushMatrix();
        GlStateManager.translate(cx,cy,160);
        GlStateManager.scale(scale,-scale,scale);
        GlStateManager.rotate(24,1,0,0);
        GlStateManager.rotate(angle,0,1,0);
        GlStateManager.translate(-(b.x0+b.x1+1)*.5,-b.height*.5,-(b.z0+b.z1+1)*.5);
        draw(b,false);
        GlStateManager.popMatrix();
        GlStateManager.disableDepth();
    }
}
