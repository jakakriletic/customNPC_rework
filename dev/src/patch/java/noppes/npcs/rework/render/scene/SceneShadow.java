package noppes.npcs.rework.render.scene;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.WorldVertexBufferUploader;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import noppes.npcs.entity.EntityNPCInterface;

/**
 * M17: Render.renderShadow for all NPCs of the scene in one draw. The quads are those of the original; shadows
 * write no depth and only darken, so their order among themselves does not matter.
 */
final class SceneShadow {
    private static final ResourceLocation TEXTURE = new ResourceLocation("textures/misc/shadow.png");
    private static final BufferBuilder BUFFER = new BufferBuilder(1 << 16);
    private static final WorldVertexBufferUploader UPLOADER = new WorldVertexBufferUploader();
    private static final BlockPos.MutableBlockPos AT = new BlockPos.MutableBlockPos(), BELOW = new BlockPos.MutableBlockPos();
    private static boolean open;

    private SceneShadow() {
    }

    static void add(World world, EntityNPCInterface npc, double x, double y, double z, float size, float strength, float pt) {
        float f = size * npc.getRenderSizeModifier();
        if (npc.isChild()) {
            f *= 0.5f;
        }
        double px = npc.lastTickPosX + (npc.posX - npc.lastTickPosX) * pt;
        double py = npc.lastTickPosY + (npc.posY - npc.lastTickPosY) * pt;
        double pz = npc.lastTickPosZ + (npc.posZ - npc.lastTickPosZ) * pt;
        int x0 = MathHelper.floor(px - f), x1 = MathHelper.floor(px + f);
        int y0 = MathHelper.floor(py - f), y1 = MathHelper.floor(py);
        int z0 = MathHelper.floor(pz - f), z1 = MathHelper.floor(pz + f);
        double dx = x - px, dy = y - py, dz = z - pz;
        for (int bz = z0; bz <= z1; ++bz) {
            for (int by = y0; by <= y1; ++by) {
                for (int bx = x0; bx <= x1; ++bx) {
                    IBlockState state = world.getBlockState(BELOW.setPos(bx, by - 1, bz));
                    if (state.getRenderType() == EnumBlockRenderType.INVISIBLE || !state.isFullCube()
                            || world.getLightFromNeighbors(AT.setPos(bx, by, bz)) <= 3) {
                        continue;
                    }
                    double a = (strength - (y - (by + dy)) / 2.0) * 0.5 * world.getLightBrightness(AT);
                    if (a < 0.0) {
                        continue;
                    }
                    float alpha = (float) Math.min(a, 1.0);
                    AxisAlignedBB box = state.getBoundingBox(world, AT);
                    double xa = bx + box.minX + dx, xb = bx + box.maxX + dx;
                    double h = by + box.minY + dy + 0.015625;
                    double za = bz + box.minZ + dz, zb = bz + box.maxZ + dz;
                    float u0 = (float) ((x - xa) / 2.0 / f + 0.5), u1 = (float) ((x - xb) / 2.0 / f + 0.5);
                    float v0 = (float) ((z - za) / 2.0 / f + 0.5), v1 = (float) ((z - zb) / 2.0 / f + 0.5);
                    if (!open) {
                        BUFFER.begin(7, DefaultVertexFormats.POSITION_TEX_COLOR);
                        open = true;
                    }
                    BUFFER.pos(xa, h, za).tex(u0, v0).color(1.0f, 1.0f, 1.0f, alpha).endVertex();
                    BUFFER.pos(xa, h, zb).tex(u0, v1).color(1.0f, 1.0f, 1.0f, alpha).endVertex();
                    BUFFER.pos(xb, h, zb).tex(u1, v1).color(1.0f, 1.0f, 1.0f, alpha).endVertex();
                    BUFFER.pos(xb, h, za).tex(u1, v0).color(1.0f, 1.0f, 1.0f, alpha).endVertex();
                }
            }
        }
    }

    static boolean any() {
        return open;
    }

    /** The base state of the entity pass must be applied; it is the same afterwards. */
    static void draw() {
        if (!open) {
            return;
        }
        open = false;
        BUFFER.finishDrawing();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        Minecraft.getMinecraft().getTextureManager().bindTexture(TEXTURE);
        GlStateManager.depthMask(false);
        UPLOADER.draw(BUFFER);
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
        GlStateManager.disableBlend();
        GlStateManager.depthMask(true);
    }

    static void drop() {
        if (open) {
            open = false;
            BUFFER.finishDrawing();
            BUFFER.reset();
        }
    }
}
