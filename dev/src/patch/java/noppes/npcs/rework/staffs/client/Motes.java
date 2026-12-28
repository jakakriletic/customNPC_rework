package noppes.npcs.rework.staffs.client;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import noppes.npcs.rework.staffs.Staffs;

/** Everything small that flies about: leaves, sparks, snow, splinters. */
final class Motes {
    static final Random R = new Random();
    static final int FLAT = 0, CUBE = 1, SHARD = 2, TWINKLE = 3;

    static final class Mote {
        double x, y, z, px, py, pz, mx, my, mz, fall, drag = 0.96;
        int age, life = 20, look, cell = Paint.WHITE, layer = Paint.INK, from = 0xFFFFFF, to = -1;
        /** At birth and at death; in between it goes evenly, and out softly at the end. */
        double size = 0.06, last = -1;
        float alpha = 1, roll, spin, turn, lit = -1;
        boolean lands, sways;
        /** Drawn towards this place, when there is one. */
        Vec3d pull; double tug;
        TextureAtlasSprite skin; float u, v;

        Mote speed(double a, double b, double c) { mx = a; my = b; mz = c; return this; }
        Mote speed(Vec3d v) { return speed(v.x, v.y, v.z); }
        Mote speedUp(double up) { my += up; return this; }
        Mote spread(double k) { mx += R.nextGaussian() * k; my += R.nextGaussian() * k; mz += R.nextGaussian() * k; return this; }
        Mote live(int from, int more) { life = from + (more > 0 ? R.nextInt(more) : 0); return this; }
        Mote size(double a, double b) { size = a; last = b; return this; }
        Mote color(int a, int b) { from = a; to = b; return this; }
        Mote fall(double f, boolean lands) { fall = f; this.lands = lands; return this; }
        Mote drag(double d) { drag = d; return this; }
        Mote spin(double s) { roll = R.nextInt(360); turn = R.nextInt(360); spin = (float) (s * (R.nextFloat() * 2 - 1)); return this; }
        Mote layer(int l) { layer = l; return this; }
        Mote alpha(double a) { alpha = (float) a; return this; }
        /** Lit by the place it is in, not by itself. */
        Mote shaded(double least) { lit = (float) least; return this; }
        Mote sway() { sways = true; return this; }
        Mote to(Vec3d p, double k) { pull = p; tug = k; return this; }
        /** Four pixels of a texture. */
        Mote skin(TextureAtlasSprite s) { skin = s; u = R.nextInt(13); v = R.nextInt(13); layer = Paint.BLOCKS; lit = 0; return this; }
    }

    private final List<Mote> all = new ArrayList<Mote>();

    Mote add(int look, int cell, Vec3d at) {
        Mote m = new Mote();
        m.look = look; m.cell = cell; m.x = m.px = at.x; m.y = m.py = at.y; m.z = m.pz = at.z;
        if (look == CUBE || look == SHARD) { m.layer = Paint.BODY; }
        int most = Minecraft.getMinecraft().gameSettings.particleSetting == 0 ? 2600 : Minecraft.getMinecraft().gameSettings.particleSetting == 1 ? 900 : 260;
        if (all.size() < most) { all.add(m); }
        return m;
    }
    int count() { return all.size(); }
    void clear() { all.clear(); }

    void tick(World w) {
        for (Iterator<Mote> i = all.iterator(); i.hasNext(); ) {
            Mote m = i.next();
            if (++m.age >= m.life) { i.remove(); continue; }
            m.px = m.x; m.py = m.y; m.pz = m.z;
            if (m.pull != null) { m.mx += (m.pull.x - m.x) * m.tug; m.my += (m.pull.y - m.y) * m.tug; m.mz += (m.pull.z - m.z) * m.tug; }
            if (m.sways) { double a = (m.age + m.turn) * 0.23; m.mx += Math.sin(a) * 0.0035; m.mz += Math.cos(a * 0.8) * 0.0035; }
            m.my -= m.fall;
            if (m.lands && m.my < 0) {
                double g = Staffs.ground(w, m.x, m.y + 0.1, m.z, 0.1 - m.my + 0.03);
                if (!Double.isNaN(g)) { m.y = g + 0.02; m.my = m.my < -0.09 ? -m.my * 0.42 : 0; m.mx *= 0.6; m.mz *= 0.6; m.spin *= 0.5F; if (m.my == 0) { m.spin = 0; m.fall = 0; m.lands = false; } }
            }
            m.x += m.mx; m.y += m.my; m.z += m.mz;
            m.mx *= m.drag; m.my *= m.drag; m.mz *= m.drag;
            m.roll += m.spin;
        }
    }

    void draw(Paint p) {
        float t = p.t;
        for (Mote m : all) {
            Vec3d at = new Vec3d(m.px + (m.x - m.px) * t, m.py + (m.y - m.py) * t, m.pz + (m.z - m.pz) * t);
            double k = Math.min(1, (m.age + t) / m.life), s = m.last < 0 ? m.size : m.size + (m.last - m.size) * k;
            float a = m.alpha * (float) Math.min(1, (1 - k) * 3);
            int rgb = m.to < 0 ? m.from : mix(m.from, m.to, k), light = m.lit < 0 ? Paint.FULL : Paint.lift(p.light(at), (int) m.lit);
            if (m.skin != null) { p.skin(m.skin, m.u, m.v, m.u + 3, m.v + 3); } else { p.skin(m.look == CUBE || m.look == SHARD ? Paint.WHITE : m.cell); }
            float roll = m.roll + m.spin * t;
            if (m.look == FLAT) { p.sprite(m.layer, at, s, roll, rgb, a, light); }
            else if (m.look == TWINKLE) { p.sprite(m.layer, at, s * (0.55 + 0.45 * Math.abs(Math.sin((m.age + t) * 0.55 + m.turn))), 0, rgb, a, light); }
            else {
                // What is solid does not fade, it shrinks.
                if (m.layer != Paint.INK && m.layer != Paint.GLOW) { s *= Math.min(1, (1 - k) * 4); a = 1; }
                Frame f = Frame.at(at).turn(m.turn + roll * 0.4, 1).turn(roll, 0);
                if (m.look == CUBE) { p.cube(m.layer, f, s, rgb, a, light); } else { p.box(m.layer, f, -s * 0.8, -s * 1.5, -s * 0.16, s * 0.8, s * 1.5, s * 0.16, rgb, a, light); }
            }
        }
    }

    static int mix(int a, int b, double k) {
        k = Math.max(0, Math.min(1, k));
        return (int) ((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * k) << 16 | (int) ((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * k) << 8 | (int) ((a & 255) + ((b & 255) - (a & 255)) * k);
    }
    static double rnd(double k) { return (R.nextDouble() * 2 - 1) * k; }
    static Vec3d ball(double r) { Vec3d v = new Vec3d(R.nextGaussian(), R.nextGaussian(), R.nextGaussian()); return v.normalize().scale(r); }
    static BlockPos under(Vec3d v) { return new BlockPos(v.x, v.y - 0.1, v.z); }
}
