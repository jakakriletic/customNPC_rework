package noppes.npcs.rework.staffs.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.biome.BiomeColorHelper;
import noppes.npcs.rework.staffs.Casts;
import noppes.npcs.rework.staffs.Spell;
import noppes.npcs.rework.staffs.Staff;
import noppes.npcs.rework.staffs.Staffs;
import noppes.npcs.rework.staffs.Wizard;

/** Somebody with a staff: how far he is with his spell, and what gathers round it meanwhile. */
final class Hold {
    final EntityLivingBase e;
    Staff spell, thrown;
    /** What he gathers, and what the server said last about it. */
    Spell now, told, cast;
    boolean active;
    /** Ticks held; ticks since he let go; how far the staff is raised, before and now. */
    int t, loose = 99;
    double c0, c;
    int ready, forged, flash = 99;
    Light.Ray ray;
    /** Where the head of the staff is, from his feet; and when that was seen. */
    Vec3d gem;
    long seen;
    /** For himself: as the eye sees it. */
    float[] mine;
    private Vec3d step, last;
    private Mark place, circle;
    private net.minecraft.block.state.IBlockState[] stuff;

    Hold(EntityLivingBase e) { this.e = e; }

    double raised(float t) { return Show.soft(c0 + (c - c0) * t); }
    double far(float p) { return Show.clamp((t + p) / now.charge); }

    void tick() {
        Staff k = e.isEntityAlive() && e.isHandActive() ? Staff.of(e.getActiveItemStack()) : null;
        if (k != null && (!active || k != spell)) { t = 0; ready = 0; forged = 0; flash = 99; spell = k; stuff = null; place = null; step = null; circle = null; now = e == Minecraft.getMinecraft().player ? Wizard.mine.chosen(k) : told != null && told.staff() == k ? told : k.spell(1); }
        if (active && k == null) { ray = null; place = null; circle = null; }
        active = k != null;
        c0 = c;
        c = active ? Math.min(1, c + 0.19) : Math.max(0, c - (loose < 3 ? 0 : 0.14));
        loose++; flash++;
        if (!active) { return; }
        t++; forged++;
        if (t == now.charge && !now.held()) { flash = 0; }
        gathers();
    }

    private Motes.Mote mote(int look, int cell, Vec3d at) { return StaffClient.it.motes.add(look, cell, at); }

    private void gathers() {
        Vec3d g = StaffClient.gem(e, 1);
        boolean own = StaffClient.own(e);
        double z = own ? 0.5 : 1;
        boolean full = t >= now.charge;
        if (now.tier() >= 4) {
            Vec3d q = e.getPositionVector();
            double r = now.tier() == 6 ? 2.6 : now.tier() == 5 ? 2 : 1.5, y = Staffs.ground(e.world, q.x, q.y + 0.6, q.z, 2);
            if (!Double.isNaN(y) && (circle == null || circle.at().squareDistanceTo(q.x, y, q.z) > 0.0025)) { circle = new Mark(e.world, now.tier() == 6 ? "sigil" : "circle", q.x, y, q.z, r); circle.tint = spell.color; }
            double a = Motes.R.nextDouble() * 6.283;
            if (t % 2 == 0) { mote(Motes.TWINKLE, Paint.SPECK, q.addVector(Math.cos(a) * r, 0.1, Math.sin(a) * r)).color(0xFFFFFF, spell.color).size(0.08, 0.02).speed(0, 0.05 + 0.02 * now.tier() * Show.clamp((double) t / now.charge), 0).drag(0.98).live(14, 12); }
        }
        switch (spell) {
            case WOOD: {
                int c = BiomeColorHelper.getFoliageColorAtPos(e.world, new BlockPos(e));
                if (!full || t % 3 == 0) { double a = t * 1.1; mote(Motes.FLAT, Paint.LEAF, g.addVector(Math.cos(a) * 0.75 * z, -0.45 * z, Math.sin(a) * 0.75 * z)).color(c, 0xBFE86A).shaded(7).size(0.075 * z, 0.045 * z).speed(-Math.sin(a) * 0.09 * z, 0.05 * z, Math.cos(a) * 0.09 * z).to(g, 0.045).drag(0.9).spin(12).live(13, 5); }
                break;
            }
            case STONE:
                if (stuff == null) { stuff = Earth.states(Casts.stuff(e.world, e.getPositionVector())); }
                if (!full) {
                    for (int i = 0; i < 3; i++) { double a = Motes.R.nextDouble() * 6.28, r = 0.6 + Motes.R.nextDouble() * 0.7; Vec3d q = e.getPositionVector().addVector(Math.cos(a) * r, 0.05, Math.sin(a) * r); TextureAtlasSprite s = Minecraft.getMinecraft().getBlockRendererDispatcher().getBlockModelShapes().getTexture(stuff[1 + i % 2]); mote(Motes.CUBE, 0, q).skin(s).size(0.03 + Motes.R.nextDouble() * 0.035, -1).speed(Motes.rnd(0.02), 0.13 + Motes.R.nextDouble() * 0.12, Motes.rnd(0.02)).fall(0.02, true).spin(22).live(16, 14); }
                    if (own) { StaffClient.it.shake(e.getPositionVector(), 0.10); }
                }
                break;
            case BRONZE: if (t % 2 == 0) { mote(Motes.CUBE, 0, g).color(0xFFFFFF, t % 4 == 0 ? 0xC8681E : 0x2FC4C8).size(0.016 * z, 0.008 * z).speed(Motes.ball(0.05 * z)).fall(0.012, true).spin(30).live(7, 7); } break;
            case GOLD: { double a = t * 0.9; for (int i = 0; i < 2; i++) { mote(Motes.TWINKLE, Paint.SPARK, g.addVector(Math.cos(a + i * 3.14) * 0.6 * z, Motes.rnd(0.35 * z), Math.sin(a + i * 3.14) * 0.6 * z)).color(0xFFB52E, 0xFFF6C8).size(0.06 * z, 0.03 * z).to(g, 0.05).drag(0.84).live(9, 5); } break; }
            case DIAMOND: if (t < Casts.RAY_START || now != Spell.PRISM && !full) { Vec3d d = Motes.ball(0.5 * z); mote(Motes.TWINKLE, Paint.SPECK, g.add(d)).color(Light.RAINBOW[t % 7], 0xFFFFFF).size(0.07 * z, 0.03 * z).to(g, 0.09).drag(0.8).live(6, 3); } break;
            case EMERALD: {
                Vec3d to = now == Spell.MIRROR ? Casts.step(e) : null;
                if (own || e == Minecraft.getMinecraft().player) { if (to != null && (step == null || to.squareDistanceTo(step) > 0.0025)) { last = step == null ? to : step; step = to; place = new Mark(e.world, "mirror", to.x, to.y, to.z, 0.8); } else if (to == null) { step = null; place = null; } else { last = step; } }
                if (t % 2 == 0) { mote(Motes.SHARD, 0, g.add(Motes.ball(0.45 * z))).color(t % 6 == 0 ? 0xD98BFF : 0x4FE08A, 0xEAFFD8).size(0.022 * z, 0.012 * z).to(g, 0.05).drag(0.86).spin(24).live(9, 5); }
                break;
            }
            case FROST: { double a = t * 1.3; mote(Motes.TWINKLE, t % 2 == 0 ? Paint.FLAKE : Paint.SPECK, g.addVector(Math.cos(a) * 0.65 * z, Motes.rnd(0.4 * z), Math.sin(a) * 0.65 * z)).color(0xFFFFFF, 0xBFE2FF).size(0.09 * z, 0.04 * z).speed(-Math.sin(a) * 0.06 * z, 0, Math.cos(a) * 0.06 * z).to(g, 0.04).drag(0.88).live(11, 5); break; }
            case MITHRIL: if (t % 3 == 0) { double a = Motes.R.nextDouble() * 6.28; mote(Motes.TWINKLE, Paint.SPECK, e.getPositionVector().addVector(Math.cos(a) * 0.9, 0.1, Math.sin(a) * 0.9)).color(0xFFFFFF, 0x9FD4FF).size(0.07, 0.03).speed(0, 0.05, 0).drag(0.99).live(18, 10); } break;
            case DEMONIC: for (int i = 0; i < 2; i++) { double a = Motes.R.nextDouble() * 6.28; Vec3d q = own ? g.add(Motes.ball(0.4)) : e.getPositionVector().addVector(Math.cos(a) * 0.8, 0.1, Math.sin(a) * 0.8); mote(Motes.FLAT, i == 0 ? Paint.DUST : Paint.SPARK, q).color(i == 0 ? 0x32101A : 0xFF2E22, 0x12060A).size((i == 0 ? 0.10 : 0.05) * z, 0.03 * z).alpha(i == 0 ? 0.6 : 1).to(g, 0.022).drag(0.86).spin(6).live(14, 6); } break;
            default:
        }
        if (flash == 0) { mote(Motes.FLAT, Paint.STAR, g).color(0xFFFFFF, spell.color).size(0.36 * z, 0.05 * z).live(6, 0); mote(Motes.FLAT, Paint.RING, g).color(0xFFFFFF, spell.color).size(0.05 * z, 0.5 * z).alpha(0.9).live(7, 0); }
        if (now == Spell.PRISM && t >= Casts.RAY_START) { if (ray == null) { ray = new Light.Ray(e); ray.split = split; Minecraft.getMinecraft().getSoundHandler().playSound(new Hum(this)); } ray.tick(); }
    }
    int[] split = {};

    /** The ray sings as long as it shines: the guardian's voice, higher. */
    private static final class Hum extends net.minecraft.client.audio.MovingSound {
        private final Hold of;
        Hum(Hold h) { super(net.minecraft.init.SoundEvents.ENTITY_GUARDIAN_ATTACK, net.minecraft.util.SoundCategory.PLAYERS); of = h; repeat = true; repeatDelay = 0; pitch = 1.55F; volume = 0.05F; update(); }
        @Override public void update() {
            if (of.ray == null || !of.active) { volume -= 0.12F; if (volume <= 0) { donePlaying = true; } return; }
            volume = Math.min(0.42F, volume + 0.07F);
            xPosF = (float) of.e.posX; yPosF = (float) (of.e.posY + of.e.height * 0.8); zPosF = (float) of.e.posZ;
        }
    }

    void draw(Paint p) {
        double k = active ? far(p.t) : 0, a = t + p.t, time = Minecraft.getMinecraft().world.getTotalWorldTime() % 100000 + p.t;
        if (active && ray != null) { ray.draw(p); }
        boolean own = StaffClient.own(e);
        if (!active) { return; }
        Vec3d g = StaffClient.gem(e, p.t);
        double z = own ? 0.42 : 1;
        // The light in the stone.
        if (!own) { p.skin(Paint.SOFT); double s = 0.16 + 0.22 * k + 0.03 * Math.sin(time * 0.9); p.sprite(Paint.INK, g, s * 0.8, 0, spell.color, (float) (0.35 * k), Paint.FULL); p.sprite(Paint.GLOW, g, s * 1.5, 0, spell.color, (float) (0.25 + 0.5 * k), Paint.FULL); }
        if (circle != null) { circle.turn = time * (now.tier() == 6 ? 1.1 : 1.8); p.mark(circle, (float) Show.clamp(k * 1.25), (float) (0.75 + 0.25 * k), Paint.FULL); if (now.tier() == 6) { p.skin(Paint.FADE); ring(p, circle.at(), 2.5, 0.5 + 0.9 * k, spell.color, 0.30F); } }
        if (now != Spell.BOULDER && now != Spell.BLADES && now != Spell.PRISM && now != Spell.MIRROR && now != Spell.REAPING) { orbits(p, g, k, z, time); }
        switch (spell) {
            case STONE: if (stuff != null && now == Spell.BOULDER) { Vec3d q = StaffClient.hang(e, p.t); Earth.boulder(p, q.addVector(0, Math.sin(time * 0.2) * 0.04, 0), time * 2.2, new Vec3d(0, 1, 0), stuff, k * 1.02, Show.pos(e, p.t), time); } break;
            case BRONZE: {
                int seed = e.getEntityId() * 7 + t / 2 * 131;
                for (int i = 0; i < 1 + (int) (3 * k); i++) { Vec3d u = around(seed + i * 5).scale(0.34 * z * (0.5 + 0.5 * k)), v = around(seed + i * 5 + 2).scale(0.34 * z * (0.5 + 0.5 * k)); Bolt.draw(p, Bolt.way(g.add(u), i % 2 == 0 ? g : g.add(v), seed + i, 1.6), 0.011 * z, Metal.Lightning.CORE, Metal.Lightning.RIM, 1); }
                break;
            }
            case IRON:
                if (now != Spell.BLADES) { break; }
                for (int i = 0; i < Math.min(Casts.BLADES, ready + 1); i++) {
                    double made = i < ready ? 2 : Show.clamp((forged + p.t) / (ready == 0 ? 9.0 : 7.0)), hot = i == ready - 1 ? 1 - (forged + p.t) / 6 : 0;
                    Frame f = Metal.slot(e, i, Math.max(ready + (ready < Casts.BLADES ? 1 : 0), 1), p.t, time);
                    Sword.draw(p, f.size(own ? 0.72 : Metal.BLADE), made, hot, 1, Paint.lift(p.light(f.x, f.y, f.z), 9));
                }
                break;
            case GOLD: Metal.Sun.star(p, g.addVector(0, 0.3 * z * k, 0), 0.24 * k * z, time, 1); break;
            case EMERALD: if (place != null && step != null) { Vec3d q = Show.mix(last == null ? step : last, step, p.t); place.turn = time * 2; p.mark(place, 1, (float) (0.55 + 0.35 * k), Paint.FULL); for (int i = 0; i < 6; i++) { double an = i * 1.047 + time * 0.09; p.skin(Paint.WHITE); p.relief = 0.5F; p.gem(Paint.BODY, Frame.at(q.addVector(Math.cos(an) * 0.6, 0.4 + 0.5 * k + 0.1 * Math.sin(time * 0.2 + i), Math.sin(an) * 0.6)).turn(time * 6, 1), 0.035, 0.1, i % 3 == 0 ? 0xD98BFF : 0x4FE08A, 1, Paint.FULL); p.relief = 1; } p.skin(Paint.FADE); ring(p, q, 0.62, 1.1 * k, 0x4FE08A, 0.32F); } break;
            case FROST: for (int i = 0; i < 9; i++) { double s = Show.back(k * 1.5 - i * 0.055); if (s > 0) { Dark.Lance.spike(p, p.block("ice_packed"), Frame.along(g, around(i * 7 + 3), i * 30 + time), 0.035 * z, (0.15 + 0.14 * Show.noise(i)) * z * s, 0xE6F6FF, Paint.FULL); } } break;
            case MITHRIL: {
                int n = (int) (10 * k + 0.01);
                Vec3d m = own ? g : Show.pos(e, p.t).addVector(0, e.height * 0.55, 0);
                for (int i = 0; i < n; i++) { double an = i * 0.6283 + time * 0.045, r = own ? 0.3 : 0.95; p.skin(Paint.RUNE + i); p.sprite(Paint.INK, m.addVector(Math.cos(an) * r, Math.sin(time * 0.1 + i * 1.7) * 0.12 * z, Math.sin(an) * r), 0.15 * (own ? 0.35 : 1), 0, i % 2 == 0 ? 0xF2FAFF : 0xB9D8FF, 0.95F, Paint.FULL); }
                break;
            }
            case DEMONIC: if (now == Spell.REAPING) { Vec3d d = e.getLook(p.t); if (k > 0.25) { Dark.Reaping.scythe(p, g.add(d.scale(-0.15 * z)), Frame.at(0, 0, 0).turn(-time * 14, 1).of(0, 0, 1), 0.5 * Show.soft((k - 0.25) / 0.75) * (own ? 0.2 : 1), k); } break; }
            default:
        }
    }
    /** What circles the head of the staff meanwhile: the more, the greater the spell. */
    private void orbits(Paint p, Vec3d g, double k, double z, double time) {
        int n = 1 + now.tier();
        for (int i = 0; i < n; i++) {
            double s = Show.back(k * 1.6 - i * 0.6 / n), a = i * 6.283 / n + time * 0.16, r = (0.30 + 0.03 * now.tier()) * z * (1.35 - 0.35 * k);
            if (s <= 0.02) { continue; }
            Vec3d q = g.addVector(Math.cos(a) * r, Math.sin(a * 2 + time * 0.05) * 0.10 * z, Math.sin(a) * r);
            Frame f = Frame.at(q).turn(time * 9 + i * 50, 1).turn(time * 5, 0).size(z * s);
            switch (spell) {
                case STONE: if (stuff != null) { p.model(stuff[i % 3], f.size(0.12 + 0.05 * Show.noise(i)), new BlockPos(e), p.light(q), 1); } break;
                case IRON: Sword.draw(p, Frame.along(q, new Vec3d(-Math.sin(a), 0.5, Math.cos(a)), 0).size(0.3 * z * s), 2, 1 - k, 1, Paint.FULL); break;
                case DIAMOND: p.skin(Paint.WHITE); p.relief = 0.5F; p.gem(Paint.BODY, f, 0.04, 0.10, Motes.mix(Light.RAINBOW[i], 0xFFFFFF, 0.4), 1, Paint.FULL); p.relief = 1; break;
                case EMERALD: p.skin(Paint.WHITE); p.relief = 0.5F; p.gem(Paint.BODY, f, 0.04, 0.09, i % 3 == 2 ? 0xF2C84B : 0x4FE08A, 1, Paint.FULL); p.relief = 1; break;
                case DEMONIC: p.skin(Paint.SOUL + ((int) (time / 6) + i & 1)); p.sprite(Paint.INK, q, 0.13 * z * s, Math.sin(time * 0.2 + i) * 12, 0xFFFFFF, 0.9F, Paint.FULL); break;
                default: return;
            }
        }
    }
    private static Vec3d around(int seed) { double y = Show.noise(seed, -1, 1), a = Show.noise(seed + 1, 0, 6.283), r = Math.sqrt(1 - y * y); return new Vec3d(Math.cos(a) * r, y, Math.sin(a) * r); }
    /** A low wall of light round a place. */
    private static void ring(Paint p, Vec3d q, double r, double high, int rgb, float alpha) {
        for (int i = 0; i < 16; i++) { double u = i * 0.3927, v = u + 0.3927; Vec3d a = q.addVector(Math.cos(u) * r, 0.01, Math.sin(u) * r), b = q.addVector(Math.cos(v) * r, 0.01, Math.sin(v) * r); p.quad(Paint.INK, b.addVector(0, high, 0), a.addVector(0, high, 0), a, b, rgb, rgb, 0, alpha, Paint.FULL); }
    }
}
