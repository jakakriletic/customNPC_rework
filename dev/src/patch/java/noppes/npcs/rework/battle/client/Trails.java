package noppes.npcs.rework.battle.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import noppes.npcs.entity.EntityNPCInterface;
import org.lwjgl.opengl.GL11;

/** The bright arc a blade leaves in the air: computed from the clip itself, near the camera only, one draw call. */
final class Trails {
    private static final int STEPS = 8, MOST = 70;
    private static final double NEAR = 34;
    private static final float[] SAMPLE = new float[Baked.SIZE], M = new float[9], N = new float[9];

    private Trails() { }

    static void draw(float pt) {
        if (BattleClient.MEN.isEmpty()) { return; }
        Minecraft mc = Minecraft.getMinecraft();
        Entity cam = mc.getRenderViewEntity();
        if (cam == null) { return; }
        double cx = cam.lastTickPosX + (cam.posX - cam.lastTickPosX) * pt, cy = cam.lastTickPosY + (cam.posY - cam.lastTickPosY) * pt, cz = cam.lastTickPosZ + (cam.posZ - cam.lastTickPosZ) * pt;
        BufferBuilder b = null;
        int n = 0;
        float time = BattleClient.time();
        for (Posture p : BattleClient.MEN.values()) {
            if (p.move == null || p.move.hit <= 0 || p.move.kind.equals("shoot") || p.move.sound.equals("kick") || p.move.sound.equals("punch") || p.move.sound.equals("bash") || (p.stance & 7) == 4 || (p.stance & 7) == Posture.PIKE) { continue; }
            float in = p.into(time), from = p.move.hit - 0.17f, to = p.move.hit + 0.10f;
            if (in < from || in > to + 0.09f) { continue; }
            Entity e = mc.world.getEntityByID(p.id);
            if (!(e instanceof EntityNPCInterface) || e.getDistanceSq(cx, cy, cz) > NEAR * NEAR || ((EntityNPCInterface) e).getHeldItemMainhand().isEmpty()) { continue; }
            if (b == null) { b = begin(); }
            strip(b, (EntityNPCInterface) e, p, Math.max(from, in - 0.085f), Math.min(to, in), pt, cx, cy, cz);
            if (++n >= MOST) { break; }
        }
        if (b != null) { end(); }
    }

    private static BufferBuilder begin() {
        GlStateManager.pushMatrix();
        GlStateManager.disableTexture2D(); GlStateManager.disableLighting(); GlStateManager.disableCull(); GlStateManager.enableBlend(); GlStateManager.depthMask(false);
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        GlStateManager.disableAlpha(); GlStateManager.shadeModel(GL11.GL_SMOOTH);
        BufferBuilder b = Tessellator.getInstance().getBuffer();
        b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        return b;
    }

    private static void end() {
        Tessellator.getInstance().draw();
        GlStateManager.shadeModel(GL11.GL_FLAT); GlStateManager.enableAlpha();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.depthMask(true); GlStateManager.disableBlend(); GlStateManager.enableCull(); GlStateManager.enableTexture2D();
        GlStateManager.popMatrix();
    }

    private static final double[] BASE = new double[3], TIP = new double[3], OB = new double[3], OT = new double[3];

    private static void strip(BufferBuilder b, EntityNPCInterface npc, Posture p, float t0, float t1, float pt, double cx, double cy, double cz) {
        if (t1 - t0 < 0.004f) { return; }
        double x = npc.lastTickPosX + (npc.posX - npc.lastTickPosX) * pt - cx, y = npc.lastTickPosY + (npc.posY - npc.lastTickPosY) * pt - cy, z = npc.lastTickPosZ + (npc.posZ - npc.lastTickPosZ) * pt - cz;
        float yaw = npc.prevRenderYawOffset + net.minecraft.util.math.MathHelper.wrapDegrees(npc.renderYawOffset - npc.prevRenderYawOffset) * pt;
        double a = Math.toRadians(180 - yaw), c = Math.cos(a), s = Math.sin(a), size = npc.scaleY / 5.0F * npc.display.getSize();
        boolean riding = npc.isRiding();
        double most = p.move.heavy ? 0.30 : 0.20;
        for (int i = 0; i <= STEPS; i++) {
            float k = i / (float) STEPS;
            p.move.sample(t0 + (t1 - t0) * k, SAMPLE);
            blade(SAMPLE, riding, 8.5f, BASE); blade(SAMPLE, riding, 14.5f, TIP);
            place(BASE, x, y, z, c, s, size); place(TIP, x, y, z, c, s, size);
            if (i > 0) {
                float a0 = (float) (most * Math.pow((i - 1) / (double) STEPS, 1.6)), a1 = (float) (most * Math.pow(k, 1.6));
                b.pos(OB[0], OB[1], OB[2]).color(0.9f, 0.94f, 1, 0).endVertex(); b.pos(OT[0], OT[1], OT[2]).color(0.95f, 0.97f, 1, a0).endVertex();
                b.pos(TIP[0], TIP[1], TIP[2]).color(0.95f, 0.97f, 1, a1).endVertex(); b.pos(BASE[0], BASE[1], BASE[2]).color(0.9f, 0.94f, 1, 0).endVertex();
            }
            System.arraycopy(BASE, 0, OB, 0, 3); System.arraycopy(TIP, 0, OT, 0, 3);
        }
    }

    private static void place(double[] v, double x, double y, double z, double c, double s, double size) {
        double vx = v[0] * size, vz = v[2] * size;
        v[0] = x + vx * c + vz * s; v[1] = y + v[1] * size; v[2] = z - vx * s + vz * c;
    }

    private static final float RAD = (float) (Math.PI / 180);

    /** Point on the blade, {@code along} pixels from the grip, in blocks about the feet (y up, looks to -z). */
    static void blade(float[] a, boolean riding, float along, double[] out) {
        float[] t = Turn.matrix(a[3] * RAD, a[4] * RAD, a[5] * RAD, Turn.A);
        float px = t[0] * -5 - 10 * t[1], py = 12 + t[3] * -5 - 10 * t[4], pz = t[6] * -5 - 10 * t[7];
        Turn.times(t, Turn.matrix(a[9] * RAD, a[10] * RAD, a[11] * RAD, Turn.B), M);
        px += M[0] * -1 + M[1] * 9; py += M[3] * -1 + M[4] * 9; pz += M[6] * -1 + M[7] * 9;
        Turn.times(M, Turn.matrix(a[21] * RAD, a[22] * RAD, a[23] * RAD, Turn.B), N);
        px -= N[2] * along; py -= N[5] * along; pz -= N[8] * along;
        double x = -px / 16, y = 1.501 - py / 16, z = pz / 16;
        if (!riding) {
            double r = Math.cos(a[15] * RAD) * Math.cos(a[17] * RAD), l = Math.cos(a[18] * RAD) * Math.cos(a[20] * RAD), sink = 12 * (1 - Math.max(0.2, Math.max(r, l)));
            // turned as BattlePose.root does it: z, then x, then y, then moved
            double g = -a[2] * RAD, co = Math.cos(g), si = Math.sin(g), u = x * co - y * si, w = x * si + y * co; x = u; y = w;
            g = -a[0] * RAD; co = Math.cos(g); si = Math.sin(g); u = y * co - z * si; w = y * si + z * co; y = u; z = w;
            g = -a[1] * RAD; co = Math.cos(g); si = Math.sin(g); u = x * co + z * si; w = -x * si + z * co; x = u; z = w;
            x -= a[Baked.POS] / 16; y += (a[Baked.POS + 1] - sink) / 16; z -= a[Baked.POS + 2] / 16;
        }
        out[0] = x; out[1] = y; out[2] = z;
    }
}
