package noppes.npcs.rework.dragon.client;

import net.minecraft.client.Minecraft;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import noppes.npcs.rework.dragon.DragonPose;
import noppes.npcs.rework.dragon.EntityIceDragon;
import noppes.npcs.rework.rig.Pose;

/** What a client remembers of a dragon from tick to tick: every movement grows out of the last one. */
@SideOnly(Side.CLIENT)
public final class DragonLook {
    private final EntityIceDragon me;
    private DragonPose was = new DragonPose(), is = new DragonPose();
    private final DragonPose now = new DragonPose();
    /** Where his nose pointed in the last ticks, newest first. */
    private final float[] yaws = new float[40], noses = new float[40];
    private int seen = -1, actId = -1, actFor = 1000, last = -1;
    private float turn, wander;

    private DragonLook(EntityIceDragon me) {
        this.me = me;
        java.util.Arrays.fill(yaws, me.rotationYaw);
        is.fly = was.fly = me.aloft() ? 1 : 0; is.open = was.open = is.fly;
        actId = me.actNow();
    }
    static DragonLook of(EntityIceDragon d) { if (!(d.look instanceof DragonLook)) { d.look = new DragonLook(d); } return (DragonLook) d.look; }

    public static Pose pose(EntityIceDragon d, float partial) {
        DragonLook l = of(d);
        l.now.between(l.was, l.is, partial);
        Pose p = new Pose();
        l.now.apply(p);
        return p;
    }
    /** Where his mouth is in the world, or another point of the head (pixels at rest). */
    static Vec3d mouth(EntityIceDragon d, float partial) {
        double[] v = DragonPose.onHead(pose(d, partial), 0, 27, -79);
        double k = d.rwRig.scale * d.display.getSize() / 5.0 / 16, a = Math.toRadians(180 - (d.prevRotationYaw + MathHelper.wrapDegrees(d.rotationYaw - d.prevRotationYaw) * partial)), s = Math.sin(a), c = Math.cos(a);
        double x = (v[0] * c + v[2] * s) * k, z = (-v[0] * s + v[2] * c) * k;
        return new Vec3d(d.lastTickPosX + (d.posX - d.lastTickPosX) * partial + x, d.lastTickPosY + (d.posY - d.lastTickPosY) * partial + v[1] * k, d.lastTickPosZ + (d.posZ - d.lastTickPosZ) * partial + z);
    }

    private static float to(float a, float b, float most) { return a + MathHelper.clamp(b - a, -most, most); }

    void tick() {
        if (seen == me.ticksExisted) { return; }
        seen = me.ticksExisted;
        DragonPose p = was; was = is; is = p; p.between(was, was, 1);
        int m = me.mode();
        boolean air = me.aloft(), gone = m == EntityIceDragon.FALLS || m == EntityIceDragon.LIES;
        double vx = me.posX - me.prevPosX, vy = me.posY - me.prevPosY, vz = me.posZ - me.prevPosZ, flat = Math.sqrt(vx * vx + vz * vz);
        p.time = me.ticksExisted / 20F;
        p.fly = to(p.fly, air ? 1 : 0, air ? .1F : .14F);
        p.open = to(p.open, air || me.is(EntityIceDragon.SPREADS) ? 1 : gone ? .55F : 0, .09F);
        p.hover = to(p.hover, m == EntityIceDragon.HOVERS ? 1 : 0, .06F);
        p.dive = to(p.dive, m == EntityIceDragon.DIVES ? me.rotationPitch > 12 ? 1 : .35F : 0, .07F);
        p.sleep = to(p.sleep, m == EntityIceDragon.SLEEPS ? 1 : 0, .035F);
        p.dead = to(p.dead, gone ? 1 : 0, gone ? .08F : .16F);
        // Beats when he climbs or stands in the air; on the level a few strokes, then a long glide.
        double level = Math.sin(me.ticksExisted * .024 + me.getEntityId());
        float want = !air || gone ? 0 : m == EntityIceDragon.HOVERS ? 1 : m == EntityIceDragon.DIVES ? .04F : vy > .07 ? 1 : vy < -.12 ? .05F : level > .25 ? .8F : .07F;
        p.flap = to(p.flap, want, .07F);
        float before = p.beat;
        p.beat += (me.lesser() ? 1.5F : 1) * (m == EntityIceDragon.HOVERS ? .37F : .25F + (float) Math.max(0, Math.min(.12, vy * .3))) * (.35F + .65F * Math.min(1, p.flap * 1.6F));
        int stroke = (int) Math.floor((p.beat - Math.PI * .6) / (Math.PI * 2));
        if (stroke != last && p.flap > .3F && last >= 0) { me.world.playSound(me.posX, me.posY, me.posZ, SoundEvents.ENTITY_ENDERDRAGON_FLAP, SoundCategory.HOSTILE, me.lesser() ? 1.6F : 5, (me.lesser() ? 1F : .55F) + me.getRNG().nextFloat() * .1F, false); }
        last = stroke;
        p.pitch = to(p.pitch, m == EntityIceDragon.HOVERS ? 0 : -me.rotationPitch, 5);
        float d = MathHelper.wrapDegrees(me.rotationYaw - me.prevRotationYaw);
        turn += (d - turn) * .25F;
        p.roll = to(p.roll, MathHelper.clamp(-turn * (m == EntityIceDragon.HOVERS ? 3 : 13), -54, 54), 3.5F);
        if (gone && air) { p.roll = to(p.roll, 40, 4); }

        // The tail follows where the body was; the neck is already where it will be.
        System.arraycopy(yaws, 0, yaws, 1, yaws.length - 1); System.arraycopy(noses, 0, noses, 1, noses.length - 1);
        yaws[0] = yaws[1] + MathHelper.wrapDegrees(me.rotationYaw - yaws[1]); noses[0] = p.pitch;
        float k = (float) MathHelper.clamp(1.2 / Math.max(.35, flat), .8, 3);
        for (int i = 0; i < DragonPose.TAIL; i++) {
            p.tailYaw[i] = MathHelper.clamp(-(at(yaws, k * (i + 1)) - at(yaws, k * i)) * (air ? 1 : .8F), -26, 26);
            p.tailPitch[i] = MathHelper.clamp(at(noses, k * (i + 1)) - at(noses, k * i), -14, 14);
        }
        for (int i = 0; i < DragonPose.NECK; i++) { p.neckYaw[i] = MathHelper.clamp(-turn * (air ? 1.9F : .8F), -11, 11); p.neckPitch[i] = MathHelper.clamp((noses[0] - noses[2]) * .8F, -7, 7); }

        p.stride = to(p.stride, air || gone ? 0 : (float) Math.min(1, flat * 5 + Math.abs(d) * .12), .12F);
        p.step += (float) Math.max(flat * 1.35, Math.abs(d) * .045);

        // ---- his eyes
        float hy = 0, hp = 0;
        if (me.is(EntityIceDragon.LOOKS) && !gone) {
            Vec3d a = me.aim(), o = me.at(3, 0, 4.4);
            double dx = a.x - o.x, dy = a.y - o.y, dz = a.z - o.z;
            hy = -MathHelper.clamp(MathHelper.wrapDegrees((float) (MathHelper.atan2(dz, dx) * 180 / Math.PI) - 90 - me.rotationYaw), -115, 115);
            hp = (float) (MathHelper.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 180 / Math.PI) + 32 * p.hover;
            hp = MathHelper.clamp(hp, -62, 48);
        } else if (m == EntityIceDragon.STANDS || m == EntityIceDragon.FLIES) {
            if (me.ticksExisted % 90 == 0) { wander = (me.getRNG().nextFloat() - .5F) * (air ? 30 : 80); }
            hy = wander; hp = air ? -6 : -3;
        }
        p.headYaw += (hy - p.headYaw) * .14F; p.headPitch += (hp - p.headPitch) * .14F;

        // ---- what he does
        int act = me.actNow();
        if (act != actId) { actId = act; actFor = 0; } else if (actFor < 1000) { actFor++; }
        int kind = act & 15;
        p.act = kind > 0 && kind < DragonPose.LENGTH.length && actFor < DragonPose.LENGTH[kind] ? kind : 0;
        p.at = p.act == 0 ? 0 : (actFor + 1F) / DragonPose.LENGTH[kind];
        boolean breathes = me.is(EntityIceDragon.BREATHES) && !gone;
        p.light = to(p.light, me.is(EntityIceDragon.CHARGES) && !gone ? 1 : 0, .055F);
        p.breath = to(p.breath, breathes ? 1 : 0, .22F);
        p.jaw = to(p.jaw, p.act == DragonPose.SNATCH ? .8F : 0, .15F);
        if (breathes) { DragonClient.breath(me); }
        else if (!gone && me.ticksExisted % 34 < 7 && p.sleep < 1) { DragonClient.mist(mouth(me, 1), me); }
        if (p.act == DragonPose.ROAR && p.at > .2 && p.at < .75) { DragonClient.shake(me.posX, me.posY, me.posZ, .5F, 60); }
        if (p.act == DragonPose.BUFFET && actFor % 3 == 0) { DragonClient.wind(me); }
        if (m == EntityIceDragon.HOVERS && me.ticksExisted % 4 == 0) { DragonClient.wind(me); }
    }
    private static float at(float[] a, float t) { int i = (int) t; if (i >= a.length - 1) { return a[a.length - 1]; } return a[i] + (a[i + 1] - a[i]) * (t - i); }
}
