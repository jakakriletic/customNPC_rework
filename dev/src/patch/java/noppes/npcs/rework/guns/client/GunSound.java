package noppes.npcs.rework.guns.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.MovingSound;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.entity.Entity;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.Vec3d;
import noppes.npcs.rework.guns.GunSpec;

/** Sounds of guns: near, far (duller, later: sound needs a while) and at the ear. */
final class GunSound {
    private GunSound() { }

    private static float vary(float by) { return 1 + (float) (Math.random() * 2 - 1) * by; }

    /** In his own hands. */
    static void own(String name, float volume, float pitch) {
        Entity p = Minecraft.getMinecraft().getRenderViewEntity();
        if (p == null) { return; }
        Minecraft.getMinecraft().getSoundHandler().playSound(new PositionedSoundRecord(new ResourceLocation("rwguns", name), SoundCategory.PLAYERS, volume, pitch, false, 0, ISound.AttenuationType.NONE, (float) p.posX, (float) p.posY + p.getEyeHeight(), (float) p.posZ));
    }
    static void at(String name, Vec3d v, float volume, float pitch, int late) {
        PositionedSoundRecord s = new PositionedSoundRecord(new ResourceLocation("rwguns", name), SoundCategory.PLAYERS, volume, pitch, false, 0, ISound.AttenuationType.LINEAR, (float) v.x, (float) v.y, (float) v.z);
        if (late > 1) { Minecraft.getMinecraft().getSoundHandler().playDelayedSound(s, late); } else { Minecraft.getMinecraft().getSoundHandler().playSound(s); }
    }

    static void shot(GunSpec g, Vec3d at, boolean mine) {
        float p = vary(0.035F);
        if (mine) { own(g.sound, 0.85F, p); return; }
        Entity me = Minecraft.getMinecraft().getRenderViewEntity();
        if (me == null) { return; }
        double d = me.getPositionVector().distanceTo(at);
        int late = (int) (d / 17);
        if (d < 56) { at(g.sound, at, 4, p, late); }
        if (d > 32 && (!g.pixel || g.ammo.equals("bullet"))) { far(g.type.equals("sniper") ? "far_sniper" : g.type.equals("shotgun") ? "far_shotgun" : g.type.equals("pistol") || g.type.equals("smg") ? "far_small" : "far_rifle", me, at, d, late, 0.85F); }
    }
    /** The game does not carry a sound that far: it is played close by, from the right side, softer. */
    private static void far(String name, Entity me, Vec3d at, double d, int late, float volume) {
        double k = 6 / d;
        float v = volume * (float) Math.pow(Math.max(0, 1 - d / 230), 1.4) * (float) Math.min(1, (d - 32) / 24 + 0.25);
        Vec3d e = me.getPositionEyes(1), q = e.add(at.subtract(e).scale(k));
        PositionedSoundRecord s = new PositionedSoundRecord(new ResourceLocation("rwguns", name), SoundCategory.PLAYERS, v, vary(0.05F), false, 0, ISound.AttenuationType.NONE, (float) q.x, (float) q.y, (float) q.z);
        if (late > 1) { Minecraft.getMinecraft().getSoundHandler().playDelayedSound(s, late); } else { Minecraft.getMinecraft().getSoundHandler().playSound(s); }
    }
    static void blast(Vec3d at) {
        Entity me = Minecraft.getMinecraft().getRenderViewEntity();
        if (me == null) { return; }
        double d = me.getPositionVector().distanceTo(at);
        int late = (int) (d / 17);
        if (d < 72) { at("blast", at, 5, vary(0.08F), late); }
        if (d > 40) { far("far_shotgun", me, at, d, late, 1); }
    }

    /** A sound that goes on while something does: barrels that turn, a flame, a rocket. */
    static final class Loop extends MovingSound {
        interface While { float volume(); }
        private final While on;
        private final Entity of;
        private final float top, low;
        Loop(String name, Entity of, float low, float top, While on) { super(SoundEvents.BLOCK_STONE_HIT, SoundCategory.PLAYERS); positionedSoundLocation = new ResourceLocation("rwguns", name); this.on = on; this.of = of; this.low = low; this.top = top; repeat = true; repeatDelay = 0; volume = 0.01F; pitch = low; update(); }
        @Override public void update() {
            float v = of.isDead ? 0 : on.volume();
            if (v <= 0.01F) { donePlaying = true; return; }
            volume = v; pitch = low + (top - low) * Math.min(1, v);
            xPosF = (float) of.posX; yPosF = (float) of.posY + 1; zPosF = (float) of.posZ;
        }
        void start() { Minecraft.getMinecraft().getSoundHandler().playSound(this); }
    }
}
