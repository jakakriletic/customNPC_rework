package noppes.npcs.rework.battle.client;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.EnumHandSide;
import noppes.npcs.entity.EntityNPCInterface;

/**
 * Lays the angles of a {@link Posture} on the models. Called at the end of every ModelBiped.setRotationAngles (body and
 * all armour alike) and from RenderNPCInterface.applyRotations; does nothing for an NPC that is not in a battle.
 */
public final class BattlePose {
    /** Models whose pivots were moved, with the original pivots: put back before anybody else is drawn with them. Weak: some mods make a new armour model for every drawing. */
    private static final Map<ModelBiped, float[]> MOVED = new WeakHashMap<ModelBiped, float[]>();
    private static Posture current;
    /** His shield is over his head: the arm comes from ShieldPose, and the wrist stays straight. */
    private static boolean overhead;
    private static float carry;

    private static float carry(Entity e, Posture p) {
        if (!(e instanceof EntityNPCInterface)) { return 0; }
        EntityNPCInterface n = (EntityNPCInterface) e;
        if (!n.rwCarrySpear || n.rwPike || n.rwLadder != 0 || n.rwClimbs() || n.rwAir() != 0 || n.isRiding()
                || n.rwCorpseLook != null || !n.isEntityAlive() || n.isSneaking()
                || !noppes.npcs.rework.battle.SpearCarry.weapon(n.getHeldItemMainhand().getItem().getRegistryName())) { return 0; }
        return p == null ? 1 : 1 - p.angles()[Baked.SAYS + Baked.ARM_R];
    }

    private static void shoulder(ModelRenderer arm) {
        if (carry <= 0) { return; }
        arm.rotateAngleX += (noppes.npcs.rework.battle.SpearCarry.ARM * 0.017453292f - arm.rotateAngleX) * carry;
        arm.rotateAngleY *= 1 - carry;
        arm.rotateAngleZ += (-0.055f - arm.rotateAngleZ) * carry;
    }

    private BattlePose() { }

    static Posture of(Entity e) {
        if (!(e instanceof EntityNPCInterface) || !(((EntityNPCInterface) e).rwFighter instanceof Posture) || ((EntityNPCInterface) e).rwClimbs()) { return null; }
        Posture p = (Posture) ((EntityNPCInterface) e).rwFighter;
        p.compute(BattleClient.frame, BattleClient.time());
        return p;
    }

    private static EntityNPCInterface dead;
    private static float fallen;
    /** The model that is posed now is a body on the ground. */
    public static void lies(EntityNPCInterface npc, float progress) { dead = npc; fallen = progress; }

    public static void limbs(ModelBiped m, Entity e) {
        dead = null;
        Posture p = MOVED.isEmpty() && !(e instanceof EntityNPCInterface && ((EntityNPCInterface) e).rwFighter != null) ? null : of(e);
        carry = carry(e, p);
        if (p == null) {
            shoulder(m.bipedRightArm);
            current = null;
            if (!MOVED.isEmpty()) { back(m); }
            return;
        }
        current = p; overhead = ((EntityNPCInterface) e).rwShieldLift > 1.4f;
        if (!MOVED.containsKey(m)) { MOVED.put(m, pivots(m)); }
        set(m.bipedBody, p.body);
        arm(m.bipedRightArm, p.armR, p.angles()[Baked.SAYS + Baked.ARM_R]);
        shoulder(m.bipedRightArm);
        arm(m.bipedLeftArm, p.armL, p.angles()[Baked.SAYS + Baked.ARM_L]);
        ModelRenderer h = m.bipedHead;
        h.rotationPointX = p.neck[0]; h.rotationPointY = p.neck[1]; h.rotationPointZ = p.neck[2];
        // He keeps his eyes on the enemy whatever his body does.
        float root = p.angles()[1] * 0.017453292f;
        boolean own = p.move != null && p.move.ownHead;
        float twist = p.body[4], look = wrap(h.rotateAngleY - root) + (own ? p.headY : 0);
        h.rotateAngleY = twist + Math.max(-1.3f, Math.min(1.3f, wrap(look - twist)));
        h.rotateAngleX = h.rotateAngleX - p.angles()[0] * 0.012f + p.headX * (own ? 1 : 0.5f);
        h.rotateAngleZ = p.headZ;
        if (!m.isRiding) {
            m.bipedRightLeg.rotateAngleX += p.legRX; m.bipedRightLeg.rotateAngleY += p.legRY; m.bipedRightLeg.rotateAngleZ += p.legRZ;
            m.bipedLeftLeg.rotateAngleX += p.legLX; m.bipedLeftLeg.rotateAngleY += p.legLY; m.bipedLeftLeg.rotateAngleZ += p.legLZ;
        }
        ModelBiped.copyModelAngles(h, m.bipedHeadwear);
    }

    private static float wrap(float a) { while (a > Math.PI) { a -= 2 * Math.PI; } while (a < -Math.PI) { a += 2 * Math.PI; } return a; }

    private static void set(ModelRenderer r, float[] v) {
        r.rotationPointX = v[0]; r.rotationPointY = v[1]; r.rotationPointZ = v[2];
        r.rotateAngleX = v[3]; r.rotateAngleY = v[4]; r.rotateAngleZ = v[5];
    }

    private static void arm(ModelRenderer r, float[] v, float says) {
        if (says > 0.999f) { set(r, v); return; }
        r.rotationPointX += (v[0] - r.rotationPointX) * says; r.rotationPointY += (v[1] - r.rotationPointY) * says; r.rotationPointZ += (v[2] - r.rotationPointZ) * says;
        r.rotateAngleX += (v[3] - r.rotateAngleX) * says; r.rotateAngleY += (v[4] - r.rotateAngleY) * says; r.rotateAngleZ += (v[5] - r.rotateAngleZ) * says;
    }

    private static ModelRenderer[] parts(ModelBiped m) { return new ModelRenderer[] {m.bipedBody, m.bipedHead, m.bipedHeadwear, m.bipedRightArm, m.bipedLeftArm}; }

    private static float[] pivots(ModelBiped m) {
        float[] out = new float[15];
        int i = 0;
        for (ModelRenderer r : parts(m)) { out[i++] = r.rotationPointX; out[i++] = r.rotationPointY; out[i++] = r.rotationPointZ; }
        return out;
    }

    private static void back(ModelBiped m) {
        float[] v = MOVED.remove(m);
        if (v == null) { return; }
        int i = 0;
        for (ModelRenderer r : parts(m)) { r.rotationPointX = v[i++]; r.rotationPointY = v[i++]; r.rotationPointZ = v[i++]; }
        m.bipedBody.rotateAngleZ = 0; // the only angle vanilla never sets itself
        m.bipedHead.rotateAngleZ = m.bipedHeadwear.rotateAngleZ = 0;
    }

    /** The whole body, after it was turned to its yaw: lunge, leap, lean, a fall and getting up. */
    public static void root(EntityNPCInterface npc) {
        if (!(npc.rwFighter instanceof Posture) || npc.isRiding() || npc.rwClimbs()) { return; }
        Posture p = of(npc);
        float[] a = p.angles();
        float s = npc.scaleY / 5.0F * npc.display.getSize() / 16;
        GlStateManager.translate(-a[Baked.POS] * s, (a[Baked.POS + 1] - p.sink) * s, -a[Baked.POS + 2] * s);
        if (a[1] != 0) { GlStateManager.rotate(-a[1], 0, 1, 0); }
        if (a[0] != 0) { GlStateManager.rotate(-a[0], 1, 0, 0); }
        if (a[2] != 0) { GlStateManager.rotate(-a[2], 0, 0, 1); }
    }

    /** What a body still holds lies flat on the ground beside it: blades along the arm, shields face up. */
    private static void flat(EnumHandSide side) {
        boolean right = side == EnumHandSide.RIGHT;
        boolean shield = (right ? dead.getHeldItemMainhand() : dead.getHeldItemOffhand()).getItem() instanceof net.minecraft.item.ItemShield;
        float x = right ? -0.0625f : 0.0625f, y = 0.5625f;
        GlStateManager.translate(x, y, 0);
        GlStateManager.rotate((right ? 86 : -86) * fallen, 0, 1, 0);
        if (!shield) { GlStateManager.rotate(74 * fallen, 1, 0, 0); }
        GlStateManager.translate(-x, -y, 0);
    }

    /** The wrist, between arm and weapon: about the palm. */
    static void hand(EnumHandSide side) {
        if (dead != null) { flat(side); return; }
        if (side == EnumHandSide.RIGHT && carry > 0) {
            // Rotate about the palm, sliding the grip down the shaft to clear the ground.
            GlStateManager.translate(-0.0625f, 0.5625f, 0);
            GlStateManager.rotate(noppes.npcs.rework.battle.SpearCarry.WRIST * carry, 1, 0, 0);
            GlStateManager.translate(0.0625f, -0.5625f, -0.25f * carry);
            if (carry >= 1) { return; }
        }
        Posture p = current;
        if (p == null || side == EnumHandSide.LEFT && overhead) { return; }
        int b = (side == EnumHandSide.RIGHT ? Baked.HAND_R : Baked.HAND_L) * 3;
        float[] a = p.angles();
        if (a[b] == 0 && a[b + 1] == 0 && a[b + 2] == 0) { return; }
        float x = side == EnumHandSide.RIGHT ? -0.0625f : 0.0625f, y = 0.5625f;
        GlStateManager.translate(x, y, 0);
        if (a[b + 2] != 0) { GlStateManager.rotate(a[b + 2], 0, 0, 1); }
        if (a[b + 1] != 0) { GlStateManager.rotate(a[b + 1], 0, 1, 0); }
        if (a[b] != 0) { GlStateManager.rotate(a[b], 1, 0, 0); }
        GlStateManager.translate(-x, -y, 0);
    }
}
