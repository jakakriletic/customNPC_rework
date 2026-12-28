package noppes.npcs.rework.staffs.client;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.Vec3d;
import noppes.npcs.rework.staffs.Act;
import noppes.npcs.rework.staffs.Casts;
import noppes.npcs.rework.staffs.Spell;
import noppes.npcs.rework.staffs.Staffs;

/** M44: the looks of a spell that tells of itself in the words of {@link Act}, and what such looks have in common. */
abstract class Play extends Show {
    final Vec3d at, to;
    final int num;
    final List<Entity> on = new ArrayList<Entity>();

    Play(int id, Spell k, Entity by, PacketBuffer b) {
        super(id, k, by);
        at = read(b); to = read(b); num = b.readVarInt();
        for (int n = b.readByte(); n > 0; n--) { Entity e = w.getEntityByID(b.readVarInt()); if (e != null) { on.add(e); } }
    }
    @Override final void event(int kind, PacketBuffer b) { Vec3d q = read(b), v = way(b); int e = b.readVarInt(); happens(kind, q, v, e < 0 ? null : w.getEntityByID(e), b.readVarInt()); }
    void happens(int kind, Vec3d q, Vec3d v, Entity e, int n) { }

    // ---- the place

    double top(double x, double y, double z) { double g = Staffs.ground(w, x, y + 1.6, z, 6); return Double.isNaN(g) ? y : g; }
    Vec3d down(double x, double y, double z) { return new Vec3d(x, top(x, y, z), z); }
    /** What the ground there is made of, to break pieces off it. */
    IBlockState stuff(Vec3d q) {
        IBlockState s = w.getBlockState(Motes.under(q));
        return s.getMaterial() == Material.GRASS ? Blocks.DIRT.getDefaultState() : s.getRenderType() != EnumBlockRenderType.MODEL || s.getMaterial() == Material.AIR || !s.isFullCube() ? Blocks.STONE.getDefaultState() : s;
    }
    TextureAtlasSprite tex(IBlockState s) { return mc.getBlockRendererDispatcher().getBlockModelShapes().getTexture(s); }
    int light(Paint p, Vec3d q, int least) { return Paint.lift(p.light(q), least); }
    void play(Vec3d q, SoundEvent s, double volume, double pitch) { w.playSound(q.x, q.y, q.z, s, SoundCategory.PLAYERS, (float) volume, (float) pitch, false); }

    // ---- small things in heaps

    void chips(Vec3d q, int n, double wide, double speed, double up) {
        TextureAtlasSprite t = tex(stuff(q));
        for (int i = 0; i < n; i++) { mote(Motes.CUBE, 0, q.addVector(Motes.rnd(wide), 0.1, Motes.rnd(wide))).skin(t).size(0.03 + Motes.R.nextDouble() * 0.06, -1).speed(Motes.rnd(speed), up * (0.4 + Motes.R.nextDouble()), Motes.rnd(speed)).fall(0.04, true).spin(30).live(18, 20); }
    }
    /** A ring of dust that runs over the ground. */
    void dust(Vec3d q, int n, int rgb, double size, double wide, double speed) {
        for (int i = 0; i < n; i++) { double a = i * 6.283 / n + Motes.rnd(0.1); mote(Motes.FLAT, Paint.DUST, q.addVector(Math.cos(a) * wide, 0.15, Math.sin(a) * wide)).color(rgb, -1).shaded(0).size(size, size * 2.4).alpha(0.4).speed(Math.cos(a) * speed, 0.015, Math.sin(a) * speed).drag(0.87).spin(5).live(16, 12); }
    }
    void puff(Vec3d q, int n, int rgb, double size, double r) {
        for (int i = 0; i < n; i++) { mote(Motes.FLAT, Paint.DUST, q.add(Motes.ball(r * Motes.R.nextDouble()))).color(rgb, -1).shaded(0).size(size, size * 1.9).alpha(0.38).speed(Motes.rnd(0.03), 0.02 + Motes.R.nextDouble() * 0.04, Motes.rnd(0.03)).drag(0.93).spin(3).live(20, 16); }
    }
    void sparks(Vec3d q, int n, int a, int b, double size, double speed, double up) {
        for (int i = 0; i < n; i++) { mote(Motes.CUBE, 0, q).color(a, b).size(size * (0.6 + 0.8 * Motes.R.nextDouble()), size * 0.4).speed(Motes.ball(speed * (0.4 + Motes.R.nextDouble()))).speedUp(up).fall(0.028, true).drag(0.95).spin(34).live(12, 14); }
    }
    void shards(Vec3d q, int n, int a, int b, double size, double r, double speed) {
        for (int i = 0; i < n; i++) { Vec3d d = Motes.ball(1); mote(Motes.SHARD, 0, q.add(d.scale(r * Motes.R.nextDouble()))).color(i % 2 == 0 ? a : b, -1).size(size * (0.5 + Motes.R.nextDouble()), -1).speed(d.scale(speed * (0.4 + Motes.R.nextDouble()))).speedUp(speed * 0.4).fall(0.034, true).drag(0.96).spin(34).live(20, 22); }
    }
    void twinkles(Vec3d q, int n, int cell, int a, int b, double size, double r, double up) {
        for (int i = 0; i < n; i++) { mote(Motes.TWINKLE, cell, q.add(Motes.ball(r * Math.sqrt(Motes.R.nextDouble())))).color(a, b).size(size, size * 0.3).speed(0, up * Motes.R.nextDouble(), 0).spread(0.01).drag(0.96).live(12, 14); }
    }
    /** Rises about somebody whom something did good. */
    void mends(Entity e, int a, int b) {
        for (int i = 0; i < 16; i++) { double u = i * 0.785; mote(Motes.TWINKLE, i % 5 == 0 ? Paint.STAR : Paint.SPECK, e.getPositionVector().addVector(Math.cos(u) * (e.width * 0.5 + 0.25), 0.1 + i * e.height * 0.045, Math.sin(u) * (e.width * 0.5 + 0.25))).color(a, b).size(0.11, 0.03).speed(-Math.sin(u) * 0.03, 0.045, Math.cos(u) * 0.03).live(14, 10); }
    }

    // ---- shapes many of them need

    static void shock(Paint p, Vec3d q, double r, int rgb, double alpha) { if (alpha > 0.02) { p.skin(Paint.RING); p.plate(Paint.INK, Frame.at(q.addVector(0, 0.12, 0)), r, rgb, (float) alpha, Paint.FULL); } }
    static void glow(Paint p, Vec3d q, double r, int rgb, double alpha) { if (alpha > 0.02) { p.skin(Paint.SOFT); p.sprite(Paint.GLOW, q, r, 0, rgb, (float) alpha, Paint.FULL); } }
    static void star(Paint p, Vec3d q, double r, double roll, int rgb, double alpha) { if (alpha > 0.02) { p.skin(Paint.STAR); p.sprite(Paint.INK, q, r, roll, rgb, (float) alpha, Paint.FULL); } }
    /** The dark a thing throws under itself before it is there. */
    static void shadow(Paint p, Vec3d q, double r, double alpha) { p.skin(Paint.SOFT); p.plate(Paint.INK, Frame.at(q.addVector(0, 0.06, 0)), r * 1.3, 0x000000, (float) alpha, Paint.FULL); }
    /** Links of a chain, one after the other turned a quarter. */
    static void chain(Paint p, Vec3d a, Vec3d b, double s, double sag, int rgb, int light) {
        double l = a.distanceTo(b);
        int n = (int) Math.max(1, Math.min(70, l / (s * 1.55)));
        p.skin(Paint.WHITE); p.relief = 0.8F;
        for (int i = 0; i < n; i++) {
            double k = (i + 0.5) / n, k0 = k - 0.5 / n, k1 = k + 0.5 / n;
            Vec3d q = mix(a, b, k).addVector(0, -Math.sin(k * Math.PI) * sag, 0), d = mix(a, b, k1).addVector(0, -Math.sin(k1 * Math.PI) * sag, 0).subtract(mix(a, b, k0).addVector(0, -Math.sin(k0 * Math.PI) * sag, 0));
            Frame f = Frame.along(q, d, i % 2 * 90 + 45);
            double h = s * 1.1, u = s * 0.55, t = s * 0.17;
            p.box(Paint.BODY, f, -u - t, -h, -t, -u + t, h, t, rgb, 1, light); p.box(Paint.BODY, f, u - t, -h, -t, u + t, h, t, rgb, 1, light);
            p.box(Paint.BODY, f, -u + t, h - 2 * t, -t, u - t, h, t, rgb, 1, light); p.box(Paint.BODY, f, -u + t, -h, -t, u - t, -h + 2 * t, t, rgb, 1, light);
        }
        p.relief = 1;
    }
    /** A pillar of light. */
    static void pillar(Paint p, Vec3d q, double high, double r, double turn, int core, int rim, double alpha) {
        p.skin(Paint.WHITE); p.relief = 0;
        Frame f = Frame.at(q).turn(turn, 1);
        p.box(Paint.INK, f, -r * 0.45, 0, -r * 0.45, r * 0.45, high, r * 0.45, core, (float) (0.6 * alpha), Paint.FULL);
        p.box(Paint.INK, f.copy().turn(45, 1), -r * 0.7, 0, -r * 0.7, r * 0.7, high, r * 0.7, rim, (float) (0.28 * alpha), Paint.FULL);
        p.relief = 1;
        p.skin(Paint.BEAM); p.band(Paint.GLOW, q, q.addVector(0, high, 0), r * 1.7, r * 1.7, rim, rim, (float) (0.7 * alpha), (float) (0.7 * alpha), Paint.FULL);
    }

    // ---- what flies

    /** Anything that flies. The server says when it starts and when it strikes; its way is reckoned here just as there. */
    abstract static class Flight extends Play {
        static final class Shot { Vec3d at, was, v, shown = Vec3d.ZERO, off; Entity goal, in; int no, age, stuck = -1, seed = Motes.R.nextInt(9999); boolean gone; final List<Vec3d> trail = new ArrayList<Vec3d>(); }
        final List<Shot> all = new ArrayList<Shot>();
        double fall, bend;
        /** How long it stays where it struck; how long there may be none of them yet. */
        int stays, wait = 4;
        /** Whether they come out of the head of the staff. */
        boolean ownHand = true;

        Flight(int id, Spell k, Entity by, PacketBuffer b) { super(id, k, by, b); }
        @Override void happens(int kind, Vec3d q, Vec3d v, Entity e, int n) {
            if (kind == Act.LAUNCH) {
                Shot s = new Shot();
                s.at = s.was = q; s.v = v; s.goal = e; s.no = n;
                if (ownHand && by != null) { Vec3d g = StaffClient.gem(by, 1).subtract(q); if (g.lengthVector() < 3) { s.shown = g; } }
                all.add(s);
                born(s);
            } else if (kind == Act.STRUCK) {
                Shot s = shot(n >> 1);
                if (s == null) { return; }
                s.was = s.at; s.at = q; s.v = v; s.shown = Vec3d.ZERO;
                boolean over = (n & 1) == 1;
                if (over) { s.stuck = 0; s.was = q; s.in = e; if (e != null) { s.off = q.subtract(e.getPositionVector()); } if (stays == 0) { s.gone = true; } }
                hit(s, q, e, over);
            } else if (kind == Act.END) { Shot s = shot(n); if (s != null) { s.gone = true; faded(s); } }
        }
        Shot shot(int no) { for (Shot s : all) { if (s.no == no && !s.gone) { return s; } } return null; }
        void born(Shot s) { }
        void hit(Shot s, Vec3d q, Entity e, boolean over) { }
        void faded(Shot s) { }
        void flies(Shot s) { }
        abstract void draw(Paint p, Shot s, Vec3d q, Vec3d n, double a);

        boolean fly() {
            boolean any = age < wait;
            for (Iterator<Shot> i = all.iterator(); i.hasNext(); ) {
                Shot s = i.next();
                if (s.gone) { i.remove(); continue; }
                any = true;
                s.age++;
                if (s.stuck >= 0) { if (++s.stuck > stays || s.in != null && s.in.isDead) { s.gone = true; } continue; }
                s.was = s.at;
                s.v = Casts.bend(s.at, s.v, s.goal != null && s.goal.isEntityAlive() ? Staffs.middle(s.goal) : null, bend).addVector(0, -fall, 0);
                s.at = s.at.add(s.v);
                s.trail.add(0, s.was); if (s.trail.size() > 9) { s.trail.remove(9); }
                if (s.age > 90) { s.gone = true; }
                flies(s);
            }
            return any;
        }
        @Override boolean tick() { return fly(); }
        @Override void draw(Paint p) {
            for (Shot s : all) {
                if (s.gone) { continue; }
                double a = s.age + p.t;
                Vec3d q = s.stuck >= 0 ? s.in != null ? pos(s.in, p.t).add(s.off) : s.at : mix(s.was, s.at, p.t).add(s.shown.scale(1 - soft(a / 5)));
                draw(p, s, q, s.v.normalize(), a);
            }
        }
        /** A band along the way it came. */
        void trail(Paint p, Shot s, Vec3d q, double wide, int a, int b, double alpha) {
            if (s.stuck >= 0) { return; }
            Vec3d last = q;
            int n = s.trail.size();
            p.skin(Paint.BEAM);
            for (int i = 0; i < n; i++) {
                Vec3d o = mix(s.trail.get(i), i == 0 ? s.at : s.trail.get(i - 1), p.t).add(s.shown.scale(1 - soft((s.age - i + p.t) / 5)));
                double k0 = (double) i / n, k1 = (i + 1.0) / n;
                p.band(Paint.INK, last, o, wide * (1 - k0), wide * (1 - k1), Motes.mix(a, b, k0), Motes.mix(a, b, k1), (float) (alpha * (1 - k0)), (float) (alpha * (1 - k1)), Paint.FULL);
                last = o;
            }
        }
    }
}
