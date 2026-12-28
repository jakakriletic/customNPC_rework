package noppes.npcs.rework.staffs.client;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextFormatting;
import noppes.npcs.rework.staffs.Spell;
import noppes.npcs.rework.staffs.Staff;
import noppes.npcs.rework.staffs.Staffs;
import noppes.npcs.rework.staffs.Wizard;

/** A heart begins to beat in somebody, grows, or leaves him: everybody near sees it. */
final class News extends Show {
    private static final int ROSE = 0xFF7AD0, VIOLET = 0xB06CFF, BLUE = 0x7FC4FF, WHITE = 0xFFF2FF;
    private final int what, level;
    private final Mark mark;

    static void tell(EntityLivingBase e, int what, int level) {
        StaffClient.it.add(new News(e, what, level));
        Minecraft mc = Minecraft.getMinecraft();
        if (e != mc.player || what == Staffs.NO_HEART) { return; }
        mc.ingameGUI.displayTitle(null, null, 8, 52, 16);
        String more = what == Staffs.NEW_HEART ? "A new heart beats in your breast" : level <= Spell.TIERS ? "Level " + level + ": ten new spells, one for each staff" : "Level " + level + ": your magic strikes harder";
        mc.ingameGUI.displayTitle(null, TextFormatting.LIGHT_PURPLE + more, -1, -1, -1);
        mc.ingameGUI.displayTitle(TextFormatting.WHITE + Wizard.rank(level), null, -1, -1, -1);
        WizardHud.show();
    }

    private News(EntityLivingBase e, int what, int level) {
        super(0, Staff.MITHRIL.spell(3), e);
        this.what = what; this.level = level;
        Vec3d q = e.getPositionVector();
        double g = Staffs.ground(w, q.x, q.y + 0.6, q.z, 3);
        mark = new Mark(w, "circle", q.x, Double.isNaN(g) ? q.y : g, q.z, 2.1);
        mark.tint = what == Staffs.LEVEL ? BLUE : ROSE;
        if (what == Staffs.NO_HEART) { for (int i = 0; i < 40; i++) { mote(Motes.TWINKLE, Paint.SPECK, mid(e, 1).add(Motes.ball(0.35))).color(WHITE, ROSE).size(0.13, 0.03).speed(Motes.ball(0.09)).speedUp(0.03).drag(0.94).live(18, 16); } }
    }
    @Override boolean tick() {
        if (what == Staffs.NO_HEART) { return age < 20; }
        for (int i = 0; i < 5 && age < 44; i++) {
            double u = age * 0.42 + i * 1.2566, y = (age % 22) * 0.1;
            mote(Motes.TWINKLE, i == 0 ? Paint.STAR : Paint.SPECK, by.getPositionVector().addVector(Math.cos(u) * 0.95, y, Math.sin(u) * 0.95)).color(WHITE, i % 2 == 0 ? ROSE : what == Staffs.LEVEL ? BLUE : VIOLET).size(i == 0 ? 0.2 : 0.13, 0.03).speed(0, 0.02, 0).live(16, 12);
        }
        if (age == 20) { for (int i = 0; i < 46; i++) { double u = i * 0.1366; mote(Motes.CUBE, 0, mid(by, 1)).color(WHITE, i % 2 == 0 ? VIOLET : ROSE).size(0.035, 0.015).speed(Math.cos(u) * 0.3, 0.06 + Motes.rnd(0.05), Math.sin(u) * 0.3).drag(0.9).spin(22).live(16, 12); } }
        return age < 56;
    }
    @Override void draw(Paint p) {
        double a = age + p.t;
        Vec3d c = mid(by, p.t);
        if (what == Staffs.NO_HEART) { heart(p, c.addVector(0, 0.3 + a * 0.05, 0), 0.32, 1 - a / 20, a); return; }
        double k = clamp(a / 14) * (1 - clamp((a - 44) / 12));
        mark.turn = a * 1.6;
        p.mark(mark, (float) k, 1, Paint.FULL);
        Vec3d q = pos(by, p.t);
        if (what == Staffs.LEVEL) { Play.pillar(p, q, 7, 0.8 * out(a / 10) * (1 - clamp((a - 30) / 20)), a * 5, WHITE, VIOLET, 0.75 * (1 - clamp((a - 30) / 20))); }
        for (int i = 0; i < 3; i++) { double s = clamp((a - 20 - i * 4) / 14); if (s > 0) { Play.shock(p, q.addVector(0, i * 0.3, 0), 0.5 + out(s) * (4 - i), i == 1 ? ROSE : VIOLET, 1 - s); } }
        if (!StaffClient.own(by)) { double sink = what == Staffs.NEW_HEART ? 1.5 * (1 - soft(a / 20)) : 0.9 + 0.1 * Math.sin(a * 0.2); if (a < 44) { heart(p, c.addVector(0, 0.25 + sink, 0), what == Staffs.LEVEL ? 0.4 : 0.34, Math.min(1, (44 - a) / 8), a); } }
    }
    /** A heart of small blocks, and it beats. */
    private static final String[] SHAPE = {".##.##.", "#######", "#######", ".#####.", "..###..", "...#..."};
    static void heart(Paint p, Vec3d q, double r, double alpha, double a) {
        if (alpha <= 0.02) { return; }
        double beat = 1 + 0.16 * Math.pow(Math.max(0, Math.sin(a * 0.42)), 6) + 0.1 * Math.pow(Math.max(0, Math.sin(a * 0.42 - 0.9)), 6), s = r * beat / 3.5;
        Frame f = Frame.at(q).turn(a * 5, 1).size(s);
        p.skin(Paint.WHITE); p.relief = 0.6F;
        for (int y = 0; y < SHAPE.length; y++) { for (int x = 0; x < 7; x++) { if (SHAPE[y].charAt(x) == '#') { boolean edge = y == 0 || x == 0 || x == 6 || y > 3; p.box(alpha < 1 ? Paint.INK : Paint.BODY, f, x - 3.5, 2.5 - y, edge ? -0.7 : -1.2, x - 2.5, 3.5 - y, edge ? 0.7 : 1.2, x < 3 && y < 3 ? 0xFFB0E4 : y > 3 ? VIOLET : ROSE, (float) alpha, Paint.FULL); } } }
        p.relief = 1;
        Play.glow(p, q, r * 3 * beat, 0xD05CFF, 0.7 * alpha);
    }
}
