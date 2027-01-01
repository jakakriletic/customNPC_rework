package noppes.npcs.rework.general.client;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.network.play.client.CPacketPlayer;
import noppes.npcs.rework.army.ArmyOrder;
import noppes.npcs.rework.battle.Duty;
import noppes.npcs.rework.battle.PikeStyle;
import noppes.npcs.rework.battle.client.PikeSprite;
import noppes.npcs.rework.formation.FormationMath;
import noppes.npcs.rework.formation.Slot;
import noppes.npcs.rework.general.Deploy;
import noppes.npcs.rework.general.Formation;
import noppes.npcs.rework.general.GeneralNet;
import noppes.npcs.rework.general.Order;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/**
 * M29: the view of the general. The body stays where it is, the eye is with the eagle. Left: whom; right: where to; below: how. Everything on the
 * screen is measured in points of its own (whole pixels, at least 360 high), whatever the scale of the other screens is.
 */
public final class GuiGeneral extends GuiScreen {
    final War war = new War();
    final Eye eye;
    private final View view = new View();
    private final Marks marks = new Marks();
    private final MapPane map = new MapPane();
    private static boolean planFirst = true, help = true;
    private static int seen;
    private static Formation formation = Formation.LINE;
    private boolean quiet, follow, left, classes;
    private int person, ticks, scroll, asked;
    private long lastFrame, opened = System.currentTimeMillis();
    private double dt;
    /** Size of the screen in points and where the mouse is. */
    private double w, h, k = 1, mx, my;
    private Plan plan;
    // Like a formation choice, but the ranks to preserve belong to this selection only.
    private java.util.Set<Integer> marchRanks;
    private void checkMarchSelection() {
        if (marchRanks != null && !marchRanks.equals(war.chosen)) {
            marchRanks = null;
            if (plan != null && plan.translate) { plan = null; }
        }
    }

    private void chooseMarch() {
        if (war.chosen.isEmpty()) { war.say("Choose your men first", Art.GREY); return; }
        checkMarchSelection();
        marchRanks = war.copy();
        if (plan != null) {
            plan.translate = true;
            plan.as(formation);
        } else { war.say("Straight march: right-click the destination", Art.GOLD); }
    }
    private War.Troop hover;
    private War.Soldier under;
    private String tip;

    /** Something on the screen that can be clicked. */
    private static final class Spot { double x, y, w, h; Runnable left, right; }
    private final List<Spot> spots = new ArrayList<Spot>();
    private List<Spot> next = new ArrayList<Spot>();

    /** What a pressed button is doing. */
    private static final int NOTHING = 0, BOX = 1, AIM = 2, TURN = 3, MAP = 4, CARRY = 5;
    private int doing;
    /** M31: the unit taken by its standard; the wheel has turned it. */
    private War.Troop carried;
    private boolean turned;
    private double px, py;
    private double[] from, to;
    private boolean far;
    private long clicked, ordered;
    private double cx, cy;
    private List<double[]> undo;
    private boolean undoMarch;
    private double px0, py0, pz0;

    GuiGeneral() {
        mc = Minecraft.getMinecraft();
        eye = new Eye(mc.world); seen++;
        person = mc.gameSettings.thirdPersonView;
        mc.gameSettings.thirdPersonView = 0;
        mc.setRenderViewEntity(eye);
        GeneralClient.up = this;
        mc.player.playSound(SoundEvents.ENTITY_BAT_TAKEOFF, .8F, .6F);
    }

    @Override public boolean doesGuiPauseGame() { return false; }
    @Override public void initGui() { Keyboard.enableRepeatEvents(false); }
    @Override public void onGuiClosed() { leave(); }

    /** Back into his own eyes; safe to call twice. */
    void leave() {
        if (left) { return; }
        left = true;
        GeneralClient.up = null;
        mc.gameSettings.thirdPersonView = person;
        if (mc.player != null) { mc.setRenderViewEntity(mc.player); if (mc.getConnection() != null) { GeneralClient.send(GeneralNet.CLOSE, new byte[0]); } }
    }

    // ---- time

    void tick() {
        ticks++;
        if (ticks % 10 == 1) { GeneralClient.send(GeneralNet.LOOK, new byte[0]); asked++; }
        // Vanilla tells the server where the body is only while one looks through its eyes.
        EntityPlayer p = mc.player;
        if (!p.isRiding() && (ticks % 20 == 0 || Math.abs(p.posX - px0) + Math.abs(p.posY - py0) + Math.abs(p.posZ - pz0) > .003)) {
            px0 = p.posX; py0 = p.posY; pz0 = p.posZ;
            mc.getConnection().sendPacket(new CPacketPlayer.PositionRotation(p.posX, p.getEntityBoundingBox().minY, p.posZ, p.rotationYaw, p.rotationPitch, p.onGround));
        }
        if (p.hurtTime == 9) { war.say("You are being attacked! X brings you back", Art.RED); }
        if (!p.isEntityAlive()) { mc.displayGuiScreen(null); }
    }

    /** Before the world is drawn. */
    void before(float partial) {
        long now = System.nanoTime();
        dt = lastFrame == 0 ? 0 : Math.min(.1, (now - lastFrame) * 1e-9);
        lastFrame = now;
        if (mc.world == null) { return; }
        war.frame(partial, dt);
        if (follow && !war.chosen.isEmpty()) { double[] c = middle(); if (c != null) { eye.go(c[0], c[2]); } }
        if (!eye.frame()) { mc.displayGuiScreen(null); return; }
        if (view.ready) { point(); }
        map.frame();
    }

    void world(float partial) {
        view.take(eye);
        float time = mc.world.getTotalWorldTime() % 24000 + partial;
        GlStateManager.pushMatrix();
        bird(time);
        body(partial);
        GlStateManager.popMatrix();
        marks.draw(war, plan, view, hover, time);
    }

    /** The general himself, standing where he stands. */
    private void body(float partial) {
        if (eye.up < .12) { return; }
        net.minecraft.client.renderer.entity.RenderManager r = mc.getRenderManager();
        Entity was = r.renderViewEntity;
        try {
            r.renderViewEntity = mc.player;
            RenderHelper.enableStandardItemLighting(); mc.entityRenderer.enableLightmap(); GlStateManager.color(1, 1, 1, 1);
            r.renderEntityStatic(mc.player, partial, false);
        } finally { r.renderViewEntity = was; RenderHelper.disableStandardItemLighting(); GlStateManager.disableRescaleNormal(); OpenGlHelper.setActiveTexture(OpenGlHelper.lightmapTexUnit); GlStateManager.disableTexture2D(); OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit); }
    }

    /** He leads the way up, then he circles between the eye and the field. */
    private void bird(float time) {
        double u = Math.min(1, eye.up), a = Math.toRadians(eye.rotationYaw), pr = Math.toRadians(eye.rotationPitch), c = time * .045;
        double lx = -Math.sin(a) * Math.cos(pr), ly = -Math.sin(pr), lz = Math.cos(a) * Math.cos(pr);
        // a circle in front of the eye, a little above the middle of the picture
        double d = Math.max(9, Math.min(26, eye.dist * .36)), r = d * .52;
        double x = eye.posX + lx * d + Math.cos(c) * r, y = eye.posY + ly * d + d * .1 + Math.sin(c * 1.7) * .5, z = eye.posZ + lz * d + Math.sin(c) * r;
        double yaw = Math.toDegrees(c);
        float flap = (float) Math.max(0, Math.sin(time * .02)) * .5F, bank = -24, up = 0;
        if (u < 1) {
            // From the hand of the general, then before the eye all the way up.
            double t = Math.max(0, Math.min(1, u / .3)), q = Math.max(0, Math.min(1, (u - .6) / .4)); t = t * t * (3 - 2 * t); q = q * q * (3 - 2 * q);
            EntityPlayer p = mc.player;
            double b = Math.toRadians(p.rotationYaw), hx = p.posX - Math.sin(b) * 1.4 - Math.cos(b) * .5, hy = p.posY + 2.1, hz = p.posZ + Math.cos(b) * 1.4 - Math.sin(b) * .5;
            double ax = eye.posX + lx * 6 - Math.cos(a) * Math.sin(u * 7) * 1.2, ay = eye.posY + ly * 6 + .7, az = eye.posZ + lz * 6 - Math.sin(a) * Math.sin(u * 7) * 1.2;
            double gx = hx + (ax - hx) * t, gy = hy + (ay - hy) * t, gz = hz + (az - hz) * t, ahead = 180 - eye.rotationYaw;
            x = gx + (x - gx) * q; y = gy + (y - gy) * q; z = gz + (z - gz) * q;
            yaw = -ahead + 180 + net.minecraft.util.math.MathHelper.wrapDegrees(yaw + ahead - 180) * q; flap = (float) (1 - .5 * q); up = (float) (28 * (1 - q)); bank *= q;
        }
        mc.entityRenderer.disableLightmap();
        GlStateManager.pushMatrix();
        GlStateManager.translate(x - eye.posX, y - eye.posY, z - eye.posZ);
        // along the circle: the nose is at -z
        GlStateManager.rotate((float) (180 - yaw), 0, 1, 0);
        double size = u < 1 ? .72 + .28 * (1 - u) : .72; GlStateManager.scale(size, size, size);
        Eagle.draw(time * (.35 + flap * .4), flap, -bank, up, Math.max(.45F, mc.world.getSunBrightness(1)));
        GlStateManager.popMatrix();
    }

    private double[] middle() {
        double x = 0, y = 0, z = 0; int n = 0;
        for (int id : war.chosen) { War.Soldier s = war.men.get(id); if (s != null) { x += s.x; y += s.y; z += s.z; n++; } }
        return n == 0 ? null : new double[] {x / n, y / n, z / n};
    }

    // ---- hands

    private boolean in(double x, double y, double ww, double hh) { return mx >= x && my >= y && mx < x + ww && my < y + hh; }
    private boolean flying() { return eye.up < 1 || eye.lands; }

    /** Keys held down and the edge of the screen. */
    private void point() {
        if (flying() || !org.lwjgl.opengl.Display.isActive()) { return; }
        double v = eye.wdist * 1.05 * dt * (isShiftKeyDown() ? 2 : 1), x = 0, y = 0;
        if (!isCtrlKeyDown()) {
            if (Keyboard.isKeyDown(Keyboard.KEY_W) || Keyboard.isKeyDown(Keyboard.KEY_UP)) { y++; }
            if (Keyboard.isKeyDown(Keyboard.KEY_S) || Keyboard.isKeyDown(Keyboard.KEY_DOWN)) { y--; }
            if (Keyboard.isKeyDown(Keyboard.KEY_D) || Keyboard.isKeyDown(Keyboard.KEY_RIGHT)) { x++; }
            if (Keyboard.isKeyDown(Keyboard.KEY_A) || Keyboard.isKeyDown(Keyboard.KEY_LEFT)) { x--; }
            if (Keyboard.isKeyDown(Keyboard.KEY_Q)) { eye.wyaw -= 95 * dt; }
            if (Keyboard.isKeyDown(Keyboard.KEY_E)) { eye.wyaw += 95 * dt; }
        }
        if (doing == NOTHING && Mouse.isInsideWindow() && mc.isFullScreen()) {
            int ax = Mouse.getX(), ay = Mouse.getY();
            if (ax <= 1) { x--; } else if (ax >= mc.displayWidth - 2) { x++; }
            if (ay <= 1) { y--; } else if (ay >= mc.displayHeight - 2) { y++; }
        }
        if (x != 0 || y != 0) { follow = false; double l = Math.hypot(x, y); eye.pan(x / l * v, y / l * v); }
    }

    @Override public void handleMouseInput() throws IOException {
        int d = Mouse.getEventDWheel();
        if (d != 0 && !flying()) {
            if (plan != null && doing == CARRY) { turned = true; plan.turn(d > 0 ? 15 : -15); }
            else if (plan != null && isAltKeyDown()) { plan.turn(d > 0 ? 7.5 : -7.5); }
            else if (mx < 140 && my < 24 + cardRows() * 33 && war.own.size() > shown()) { scroll = Math.max(0, scroll + (d > 0 ? -5 : 5)); }
            else { eye.zoom(d > 0 ? .86 : 1.16); }
        }
        super.handleMouseInput();
    }

    private void mouse(int x, int y) { mx = (x + .5) * w / Math.max(1, width); my = (y + .5) * h / Math.max(1, height); }

    @Override protected void mouseClicked(int x, int y, int button) {
        mouse(x, y);
        if (eye.lands) { return; }
        if (eye.up < 1) { eye.up = 1; return; }
        for (int i = spots.size() - 1; i >= 0; i--) {
            Spot s = spots.get(i);
            if (!in(s.x, s.y, s.w, s.h)) { continue; }
            Runnable r = button == 0 ? s.left : button == 1 ? s.right : null;
            if (r != null) { r.run(); }
            return;
        }
        if (map.over(mx, my)) { if (button == 0) { doing = MAP; mapTo(); } else if (button == 1) { double[] p = map.world(mx, my); aimAt(new double[] {p[0], View.feet(mc.world, p[0], p[1], ground(p)), p[1]}, null, true); } return; }
        px = mx; py = my; far = false;
        if (button == 0) {
            // Pressed on a standard of his own he takes hold of the unit: drag it to its place. Elsewhere, and with Shift, he draws a box.
            hoverNow();
            carried = hover != null && hover.mine && !isShiftKeyDown() && onStandard(hover) ? hover : null;
            doing = carried == null ? BOX : CARRY; turned = false;
        }
        else if (button == 1) { from = view.ground(mx / w, my / h); to = from; doing = AIM; }
        else if (button == 2) { doing = TURN; }
    }
    private double ground(double[] p) { return mc.world.getHeight((int) Math.floor(p[0]), (int) Math.floor(p[1])); }
    private void mapTo() { double[] p = map.world(mx, my); follow = false; eye.go(p[0], p[1]); }

    @Override protected void mouseClickMove(int x, int y, int button, long time) {
        double ox = mx, oy = my;
        mouse(x, y);
        far |= Math.hypot(mx - px, my - py) > 5;
        if (doing == MAP) { mapTo(); }
        else if (doing == TURN) { eye.wyaw += (mx - ox) * .35; eye.tilt = Math.max(-50, Math.min(50, eye.tilt + (my - oy) * .25)); }
        else if (doing == CARRY && far) {
            if (carried.chosen == 0) { war.choose(carried.men, false); }
            carry();
        }
        else if (doing == AIM && far && from != null && !war.picks().isEmpty()) {
            double[] g = view.ground(mx / w, my / h);
            if (g != null) { to = g; aimAt(from, to, false); }
        }
    }

    @Override protected void mouseReleased(int x, int y, int button) {
        mouse(x, y);
        int was = doing;
        doing = NOTHING;
        if (was == CARRY && button == 0) {
            if (!far) { click(); }
            else if (carry()) { give(); } // let go is said: also with Plan first nothing more to confirm
            carried = null;
        }
        else if (was == BOX && button == 0) { if (far) { box(); } else { click(); } }
        else if (was == AIM && button == 1) {
            if (far && from != null && to != null && to != from) { aimAt(from, to, true); }
            else if (!far) {
                hoverNow();
                War.Troop foe = hover != null && hover.foe ? hover : null;
                if (foe != null) { attack(foe); } else if (from != null) { aimAt(from, null, true); }
            }
        }
    }

    private boolean onStandard(War.Troop t) { return t.sx >= 0 && in(t.sx - 13 * t.size, t.sy - 34 * t.size, 26 * t.size, 34 * t.size); }
    /** The chosen under the mouse, in formation, also over the small map; false where there is no ground. */
    private boolean carry() {
        double[] g;
        if (map.over(mx, my)) { double[] p = map.world(mx, my); g = new double[] {p[0], View.feet(mc.world, p[0], p[1], ground(p)), p[1]}; } else { g = view.ground(mx / w, my / h); }
        if (g == null) { return false; }
        if (!turned) { plan = null; } // until he turns them they look where they go
        aimAt(g, null, false);
        return plan != null;
    }

    /** One man, his whole unit, or nobody. */
    private void click() {
        long now = System.currentTimeMillis();
        boolean twice = now - clicked < 320 && Math.hypot(mx - cx, my - cy) < 4;
        clicked = now; cx = mx; cy = my;
        hoverNow();
        if (hover != null && hover.mine) {
            if (twice) { kind(hover.kind); } else if (isShiftKeyDown()) { war.toggle(hover); } else { war.choose(hover.men, false); }
            tap();
        } else if (hover == null && under != null && war.free(under)) { war.choose(java.util.Collections.singleton(under), isShiftKeyDown()); }
        else if (!isShiftKeyDown()) { war.chosen.clear(); }
        plan = null;
    }
    /** All units of the same kind of soldiers. */
    private void kind(int kind) { if (!isShiftKeyDown()) { war.chosen.clear(); } for (War.Troop t : war.own) { if (t.kind == kind) { war.choose(t.men, true); } } }

    private void box() {
        double x0 = Math.min(px, mx) / w, x1 = Math.max(px, mx) / w, y0 = Math.min(py, my) / h, y1 = Math.max(py, my) / h;
        List<War.Soldier> own = new ArrayList<War.Soldier>(), free = new ArrayList<War.Soldier>();
        for (War.Soldier s : war.men.values()) {
            if (!view.project(s.x, s.y + .9, s.z) || view.sx < x0 || view.sx > x1 || view.sy < y0 || view.sy > y1) { continue; }
            if (s.m.unit >= 0 && war.pic.units.get(s.m.unit).mine && !war.hostile(s.m.side)) { own.add(s); } else if (war.free(s)) { free.add(s); }
        }
        war.choose(own.isEmpty() ? free : own, isShiftKeyDown());
        plan = null;
        if (!own.isEmpty()) { tap(); }
    }

    /** Where the chosen shall stand; b is the other end of a line drawn for them. */
    private void aimAt(double[] a, double[] b, boolean done) {
        List<War.Pick> who = war.picks();
        if (who.isEmpty()) { if (done) { war.say(war.chosen.isEmpty() ? "choose your men first" : "they serve in no unit: recruit them first", Art.GREY); } return; }
        checkMarchSelection();
        long now = System.currentTimeMillis();
        if (done && b == null && plan != null && now - plan.made < 450 && Math.hypot(plan.x - a[0], plan.z - a[2]) < 4) { give(); return; }
        Plan p = new Plan();
        double[] m = middle();
        double yaw = plan != null && b == null ? plan.yaw : FormationMath.yawOf(a[0] - m[0], a[2] - m[2]), front = 0, x = a[0], y = a[1], z = a[2];
        if (Double.isNaN(yaw) || Math.hypot(a[0] - m[0], a[2] - m[2]) < 3) { yaw = eye.yaw; }
        if (b != null) { front = Math.hypot(b[0] - a[0], b[2] - a[2]); if (front < 2) { return; } yaw = Deploy.yaw(a[0], a[2], b[0], b[2]); x = (a[0] + b[0]) / 2; y = Math.max(a[1], b[1]); z = (a[2] + b[2]) / 2; }
        boolean straight = marchRanks != null;
        p.translate = straight;
        if (straight && b != null) { x = b[0]; y = b[1]; z = b[2]; }
        p.set(who, formation, x, y, z, yaw, front);
        plan = p;
        if (done && !planFirst) { give(); }
    }

    private void form(Formation f) {
        marchRanks = null;
        if (plan != null) { plan.translate = false; }
        formation = f;
        if (plan != null) { plan.as(f); return; }
        // Where they stand, in the new order, the way they look.
        List<War.Pick> who = war.picks();
        if (who.isEmpty()) { return; }
        double[] m = middle();
        double yaw = who.get(0).t.u.yaw;
        if (Double.isNaN(yaw) || yaw == 0) { yaw = eye.yaw; }
        War.Troop foe = nearest(m);
        if (foe != null) { yaw = FormationMath.yawOf(foe.x - m[0], foe.z - m[2]); }
        plan = new Plan(); plan.set(who, f, m[0], m[1], m[2], yaw, 0);
        if (!planFirst) { give(); }
    }
    private War.Troop nearest(double[] m) { War.Troop best = null; double d = 100; for (War.Troop t : war.foes) { double q = Math.hypot(t.x - m[0], t.z - m[2]); if (q < d) { d = q; best = t; } } return best; }

    private void give() {
        checkMarchSelection();
        if (plan == null || System.currentTimeMillis() - ordered < 120) { return; }
        remember(plan.picks, plan.yaw);
        undoMarch = plan.translate;
        send(plan.order((isShiftKeyDown() ? Order.THEN : 0) | (quiet || isCtrlKeyDown() ? Order.QUIET : 0)));
        plan = null;
    }
    private void send(Order o) { ordered = System.currentTimeMillis(); GeneralClient.send(GeneralNet.ORDER, o.encode()); tap(); }

    /** Where they stand now, for the way back. */
    private void remember(List<War.Pick> who, double yaw) {
        undoMarch = false;
        undo = new ArrayList<double[]>();
        for (War.Pick p : who) { for (War.Soldier s : p.men) { undo.add(new double[] {s.m.id, p.x, p.y, p.z, yaw}); } }
    }

    private void plain(Order.Do what) {
        Order o = new Order(); o.what = what;
        if (what != Order.Do.MERGE && what != Order.Do.FORM && !war.picks().isEmpty()) { remember(war.picks(), eye.rotationYaw); }
        for (War.Pick p : war.picks()) { o.groups.add(War.group(p)); }
        if (o.groups.isEmpty()) { war.say("choose your men first", Art.GREY); return; }
        plan = null; send(o);
    }
    private void attack(War.Troop foe) {
        Order o = new Order(); o.what = Order.Do.ATTACK;
        for (War.Pick p : war.picks()) { o.groups.add(War.group(p)); }
        if (o.groups.isEmpty()) { war.say("choose your men first", Art.GREY); return; }
        remember(war.picks(), eye.rotationYaw);
        War.Soldier best = foe.men.get(0);
        for (War.Soldier s : foe.men) { if (Math.hypot(s.x - foe.x, s.z - foe.z) < Math.hypot(best.x - foe.x, best.z - foe.z)) { best = s; } }
        o.target = best.m.id; plan = null; send(o);
    }
    private void recruit() {
        List<War.Soldier> s = war.strays();
        if (s.isEmpty()) { war.say("choose people who serve in no unit", Art.GREY); return; }
        Order o = new Order(); o.what = Order.Do.RECRUIT;
        Order.Group g = new Order.Group(); g.men = new int[Math.min(2000, s.size())];
        for (int i = 0; i < g.men.length; i++) { g.men[i] = s.get(i).m.id; }
        o.groups.add(g); send(o);
    }
    /** Back to where they stood before the last order. */
    private void undo() {
        if (undo == null) { war.say("nothing to take back", Art.GREY); return; }
        java.util.Set<Integer> was = war.copy();
        java.util.Map<String, List<double[]>> by = new java.util.LinkedHashMap<String, List<double[]>>();
        for (double[] u : undo) { by.computeIfAbsent((int) u[1] + "/" + (int) u[3], q -> new ArrayList<double[]>()).add(u); }
        for (List<double[]> l : by.values()) {
            war.chosen.clear();
            for (double[] u : l) { if (war.men.containsKey((int) u[0])) { war.chosen.add((int) u[0]); } }
            List<War.Pick> who = war.picks();
            if (!who.isEmpty()) { Plan p = new Plan(); p.translate = undoMarch; double[] u = l.get(0); p.set(who, formation, u[1], u[2], u[3], u[4], 0); GeneralClient.send(GeneralNet.ORDER, p.order(Order.QUIET).encode()); }
        }
        war.chosen.clear(); war.chosen.addAll(was); undo = null; plan = null; tap();
    }
    private void tap() { mc.player.playSound(SoundEvents.UI_BUTTON_CLICK, .25F, 1.25F); }
    private void close() { eye.lands = true; plan = null; }

    @Override protected void keyTyped(char c, int code) {
        if (code == 0) { code = Keyboard.getKeyIndex(String.valueOf(Character.toUpperCase(c))); }
        if (eye.lands) { return; }
        if (code == Keyboard.KEY_ESCAPE) { if (plan != null) { plan = null; } else { close(); } return; }
        if (eye.up < 1) { eye.up = 1; return; }
        if (code >= Keyboard.KEY_1 && code <= Keyboard.KEY_9) {
            int n = code - Keyboard.KEY_1 + 1;
            if (isCtrlKeyDown()) { war.groups.put(n, war.copy()); war.say("group " + n + ": " + war.chosen.size() + " men", Art.CREAM); }
            else {
                java.util.Set<Integer> g = war.groups.get(n);
                if (g == null || g.isEmpty()) { if (n <= war.own.size()) { g = new HashSet<Integer>(); for (War.Soldier s : war.own.get(n - 1).men) { g.add(s.m.id); } } else { return; } }
                if (g.equals(war.chosen)) { focus(); }
                if (!isShiftKeyDown()) { war.chosen.clear(); }
                war.chosen.addAll(g); plan = null;
            }
            return;
        }
        switch (code) {
            case Keyboard.KEY_X: close(); break;
            case Keyboard.KEY_RETURN: case Keyboard.KEY_NUMPADENTER: case Keyboard.KEY_SPACE: if (plan != null) { give(); } else { focus(); } break;
            case Keyboard.KEY_A: if (isCtrlKeyDown()) { everybody(); } break;
            case Keyboard.KEY_Z: undo(); break;
            case Keyboard.KEY_C: plain(Order.Do.CHARGE); break;
            case Keyboard.KEY_H: plain(Order.Do.HOLD); break;
            case Keyboard.KEY_B: plain(Order.Do.RETREAT); break;
            case Keyboard.KEY_G: plain(Order.Do.MERGE); break;
            case Keyboard.KEY_N: plain(Order.Do.FORM); break;
            case Keyboard.KEY_U: recruit(); break;
            case Keyboard.KEY_P: planFirst = !planFirst; break;
            case Keyboard.KEY_K: classes = !classes; break;
            case Keyboard.KEY_M: chooseMarch(); break;
            case Keyboard.KEY_V: quiet = !quiet; break;
            case Keyboard.KEY_T: follow = !follow; break;
            case Keyboard.KEY_F: focus(); break;
            case Keyboard.KEY_R: if (plan != null) { plan.turn(isShiftKeyDown() ? -22.5 : 22.5); } break;
            case Keyboard.KEY_TAB: { War.Troop t = null; for (int i = 0; i < war.own.size(); i++) { if (war.own.get(i).chosen > 0) { t = war.own.get((i + 1) % war.own.size()); } } if (t == null && !war.own.isEmpty()) { t = war.own.get(0); } if (t != null) { war.choose(t.men, false); focus(); plan = null; } break; }
            case Keyboard.KEY_F1: help = !help; if (help) { opened = System.currentTimeMillis(); } break;
            default:
        }
    }
    private void everybody() { war.chosen.clear(); for (War.Troop t : war.own) { war.choose(t.men, true); } plan = null; }
    private void focus() { double[] c = middle(); if (c != null) { eye.go(c[0], c[2]); } }

    // ---- the screen

    private void hoverNow() {
        hover = null; under = null;
        if (doing == TURN || map.over(mx, my)) { return; }
        for (Spot s : spots) { if (in(s.x, s.y, s.w, s.h)) { return; } }
        for (List<War.Troop> l : java.util.Arrays.asList(war.foes, war.own)) { for (War.Troop t : l) { if (t.sx >= 0 && in(t.sx - 13 * t.size, t.sy - 34 * t.size, 26 * t.size, 34 * t.size)) { hover = t; } } }
        if (hover != null) { return; }
        double best = 9;
        for (War.Soldier s : war.men.values()) {
            if (!view.project(s.x, s.y + .9, s.z)) { continue; }
            double d = Math.hypot(view.sx * w - mx, view.sy * h - my), near = Math.max(6, 260 / view.depth);
            if (d < near && d < best) { best = d; under = s; }
        }
        if (under != null) { for (List<War.Troop> l : java.util.Arrays.asList(war.own, war.foes)) { for (War.Troop t : l) { if (t.men.contains(under)) { hover = t; } } } }
    }

    private Spot spot(double x, double y, double ww, double hh, String text, Runnable l) {
        Spot s = new Spot(); s.x = x; s.y = y; s.w = ww; s.h = hh; s.left = l; next.add(s);
        if (text != null && in(x, y, ww, hh)) { tip = text; }
        return s;
    }
    private boolean button(int icon, double x, double y, double size, boolean on, boolean live, String text, Runnable r) {
        boolean o = in(x, y, size, size);
        Art.frame(on ? Art.ON : !live ? Art.DULL : o ? Art.LIT : Art.BUTTON, x, y, size, size);
        if (icon >= 0) { Art.icon(icon, x + (size - 18) / 2, y + (size - 18) / 2, 18, live ? 0xffffffff : 0x70ffffff); }
        spot(x, y, size, size, text, r);
        return o;
    }

    private int cardRows() { return Math.max(1, Math.min((int) ((h * .46 - 24) / 33), (war.own.size() + 4) / 5)); }
    private int shown() { return cardRows() * 5; }

    @Override public void drawScreen(int x, int y, float partial) {
        checkMarchSelection(); // discard a stale march preview before drawing the marks
        int one = Math.max(1, mc.displayHeight / 360);
        Art.small = Math.max(1, (int) (one * .67)) / (double) one;
        w = mc.displayWidth / (double) one; h = mc.displayHeight / (double) one; k = width / w;
        mouse(x, y);
        tip = null; next = new ArrayList<Spot>();
        GlStateManager.pushMatrix(); GlStateManager.scale(k, k, 1);
        GlStateManager.disableDepth(); GlStateManager.disableLighting();
        float a = (float) Math.max(0, Math.min(1, (eye.up - .55) / .4));
        if (a > 0 && !eye.lands) {
            hoverNow();
            standards();
            if (doing == BOX && far) { double x0 = Math.min(px, mx), y0 = Math.min(py, my), ww = Math.abs(mx - px), hh = Math.abs(my - py); Art.fill(x0, y0, ww, hh, 0x28f7d774); Art.fill(x0, y0, ww, 1, 0xfff7d774); Art.fill(x0, y0 + hh - 1, ww, 1, 0xfff7d774); Art.fill(x0, y0, 1, hh, 0xfff7d774); Art.fill(x0 + ww - 1, y0, 1, hh, 0xfff7d774); }
            planButtons();
            // everything slides in from its edge
            double s = (1 - a) * (1 - a) * 90;
            GlStateManager.pushMatrix(); GlStateManager.translate(-s, 0, 0); cards(); GlStateManager.popMatrix();
            GlStateManager.pushMatrix(); GlStateManager.translate(0, -s, 0); title(); GlStateManager.popMatrix();
            GlStateManager.pushMatrix(); GlStateManager.translate(s, 0, 0); news(); tools(); classes(); GlStateManager.popMatrix();
            GlStateManager.pushMatrix(); GlStateManager.translate(0, s, 0); bar(); map.draw(8, h - 104, 96, war, eye); keys(); GlStateManager.popMatrix();
            if (war.pic == null && System.currentTimeMillis() - opened > 4500) { Art.text("No word from the server: it needs the same mod with RwArmies=1", w / 2, h / 2, 1, .5, Art.RED); }
            else if (war.pic != null && war.own.isEmpty()) { Art.text("No army here listens to you.", w / 2, h / 2 - 22, 1, .5, Art.CREAM); if (war.pic.operator) { Art.text("Draw a box round your NPCs and press U to make a unit of them.", w / 2, h / 2 - 9, 1, .5, Art.GOLD); } }
            if (tip != null) { tip(tip); } else if (hover != null && doing == NOTHING) { tip(describe(hover)); }
        }
        spots.clear(); spots.addAll(next);
        GlStateManager.popMatrix(); GlStateManager.enableDepth(); GlStateManager.color(1, 1, 1, 1);
    }

    private static final String[] KIND = {"swordsmen", "shield bearers", "pikemen", "archers", "riders", "flyers", "beasts"};
    private String describe(War.Troop t) {
        String s = (t.name.isEmpty() ? war.pic.sides.get(t.side).name : t.name) + "\n" + t.men.size() + (t.u != null && t.u.total > t.men.size() ? " of " + t.u.total : "") + " " + KIND[t.kind] + ", " + (int) (100 * t.health / t.men.size()) + " % strong";
        if (t.fighting > 0) { s += "\n" + t.fighting + " in the fight"; } else if (t.mine && t.u.state >= 0) { s += "\n" + state(t); }
        return s + (t.foe && !war.chosen.isEmpty() ? "\nright-click: attack" : "");
    }
    private static String state(War.Troop t) {
        ArmyOrder.State s = ArmyOrder.State.values()[t.u.state];
        String f = t.u.formation == -1 ? "straight march" : Formation.of(t.u.formation) == null ? "" : Formation.of(t.u.formation).title.toLowerCase(java.util.Locale.ROOT);
        return t.u.hunts ? "after the enemy" : s == ArmyOrder.State.ARRIVED ? "stand, " + f : s == ArmyOrder.State.BLOCKED ? "find no way" : s == ArmyOrder.State.CANCELLED ? "wait for orders" : "on the march, " + f;
    }

    private void tip(String s) {
        String[] l = s.split("\n");
        double ww = 0;
        for (String q : l) { ww = Math.max(ww, Art.width(q, 1)); }
        double hh = l.length * 10 + 8, x = Math.min(w - ww - 14, mx + 10), y = Math.max(2, Math.min(h - hh - 4, my - hh - 4));
        Art.frame(Art.PANEL, x, y, ww + 12, hh);
        for (int i = 0; i < l.length; i++) { Art.text(l[i], x + 6, y + 5 + i * 10, 1, 0, i == 0 ? Art.GOLD : Art.CREAM); }
    }

    /** Standards over the units. */
    private void standards() {
        List<War.Troop> all = new ArrayList<War.Troop>(war.foes); all.addAll(war.own);
        final java.util.Map<War.Troop, Double> deep = new java.util.IdentityHashMap<War.Troop, Double>();
        for (War.Troop t : all) {
            t.sx = -1;
            if (!view.project(t.x, t.y + 3.4 + (t.kind == 6 ? 3 : t.kind == 4 ? 1 : 0), t.z) || view.sx < -.02 || view.sx > 1.02 || view.sy < 0 || view.sy > 1.1) { continue; }
            t.sx = view.sx * w; t.sy = view.sy * h; t.size = Math.max(.62, Math.min(1.15, 46 / view.depth)); deep.put(t, view.depth);
        }
        all.removeIf(t -> t.sx < 0);
        all.sort((p, q) -> Double.compare(deep.get(q), deep.get(p)));
        boolean blink = System.currentTimeMillis() / 260 % 2 == 0;
        for (War.Troop t : all) {
            double z = t.size, x = t.sx - 13 * z, y = t.sy - 34 * z;
            if (t.chosen > 0) { Art.fill(x + 1 * z, y + 2 * z, 24 * z, 27.5 * z, t.chosen == t.men.size() ? 0xffffe27a : 0xffc79a50); Art.fill(x - 1 * z, y, 28 * z, 5 * z, 0xffffe27a); }
            Art.flag(t.foe ? 1 : 0, x, y, z);
            Art.icon(t.kind, x + 4 * z, y + 4 * z, 18 * z, 0xffffffff);
            Art.text((t.mine ? Art.roman(t.number) + " " : "") + t.men.size(), t.sx, y + (22 - 3 * Art.small) * z, Art.small, .5, 0xffffffff);
            if (t.fighting > 0 && blink) { Art.icon(Art.FIGHT, x + 4 * z, y - 15 * z, 18 * z, 0xffffffff); }
        }
    }

    private void cards() {
        double x0 = 6, y0 = 6;
        Art.text("UNITS", x0 + 2, y0 + 1, 1, 0, Art.GOLD);
        Art.text(war.soldiers + " men", x0 + 128, y0 + 1, 1, 1, Art.CREAM);
        y0 += 12;
        int rows = cardRows(), n = war.own.size();
        scroll = Math.max(0, Math.min(scroll, Math.max(0, (n - rows * 5 + 4) / 5 * 5)));
        boolean blink = System.currentTimeMillis() / 260 % 2 == 0;
        for (int i = scroll; i < Math.min(n, scroll + rows * 5); i++) {
            final War.Troop t = war.own.get(i);
            double x = x0 + (i - scroll) % 5 * 26, y = y0 + (i - scroll) / 5 * 33;
            boolean all = t.chosen == t.men.size(), over = in(x, y, 25, 32);
            Art.frame(all ? Art.CHOSEN : t.chosen > 0 ? Art.PART : Art.CARD, x, y, 25, 32);
            if (t.fighting > 0 && blink) { Art.fill(x + 2, y + 2, 21, 28, 0x50ff9040); }
            Art.icon(t.kind, x + 3.5, y + 5.5, 18, over ? 0xffffffff : 0xf0ffffff);
            Art.text(Art.roman(t.number), x + 3, y + 3, Art.small, 0, Art.GOLD);
            Art.text("" + t.men.size(), x + 22.5, y + 27 - 8 * Art.small, Art.small, 1, 0xffffffff);
            double q = t.health / t.men.size();
            Art.fill(x + 3, y + 27.5, 19, 1.5, 0xff20100c); Art.fill(x + 3, y + 27.5, 19 * q, 1.5, q > .6 ? 0xff8fd05a : q > .3 ? 0xfff0b840 : 0xfff0503c);
            spot(x, y, 25, 32, describe(t), () -> { boolean twice = System.currentTimeMillis() - clicked < 320; clicked = System.currentTimeMillis(); if (isShiftKeyDown()) { war.toggle(t); } else { war.choose(t.men, false); } if (twice) { focus(); } plan = null; tap(); }).right = () -> { eye.go(t.x, t.z); };
        }
        if (n > rows * 5) { Art.text((scroll / 5 + 1) + "/" + ((n + 4) / 5 - rows + 1), x0 + 128, y0 + rows * 33, Art.small, 1, Art.GREY); }
        double y = y0 + rows * 33 + 5;
        int[] kinds = war.kinds();
        if (war.chosen.isEmpty()) { return; }
        int at = 0;
        for (int i = 0; i < kinds.length; i++) {
            if (kinds[i] == 0) { continue; }
            final int kind = i;
            double x = x0 + at % 5 * 26; at++;
            Art.frame(in(x, y, 25, 25) ? Art.LIT : Art.PANEL, x, y, 25, 25);
            Art.icon(i, x + 3.5, y + 1.5, 18, 0xffffffff);
            Art.text("" + kinds[i], x + 22.5, y + 23 - 8 * Art.small, Art.small, 1, 0xffffffff);
            spot(x, y, 25, 25, "only the " + KIND[i], () -> { war.chosen.removeIf(id -> war.men.get(id) == null || war.men.get(id).m.kind != kind); plan = null; tap(); });
        }
        Art.text(war.chosen.size() + " selected", x0 + 2, y + 28 + (at > 5 ? 26 : 0), 1, 0, Art.GOLD);
    }

    private void title() {
        String s = war.sideName(), all = s.isEmpty() ? "GENERAL STAFF" : s.toUpperCase(java.util.Locale.ROOT);
        double ww = Math.max(110, Art.width(all, 1) + 40), x = (w - ww) / 2;
        Art.frame(Art.TITLE, x, 5, ww, 18);
        FontText(all, w / 2, 10);
        double sw = Art.width(war.soldiers + " against " + war.enemies, 1) + 12;
        Art.fill(w / 2 - sw / 2, 24, sw, 12, 0x80140c08);
        Art.text(war.soldiers + " against " + war.enemies, w / 2, 26, 1, .5, war.enemies > 0 ? Art.CREAM : Art.GREY);
        if (war.pic != null) { button(Art.FLAG, x + ww + 3, 4, 20, false, true, "Lead another army\nof this field", () -> war.turnCoat()); }
    }
    private void FontText(String s, double x, double y) { GlStateManager.enableBlend(); mc.fontRenderer.drawString(s, (float) (x - mc.fontRenderer.getStringWidth(s) / 2.0), (float) y, 0xff3a1c0c, false); GlStateManager.color(1, 1, 1, 1); }

    private void news() {
        double y = 6; long now = System.currentTimeMillis();
        for (War.News n : war.news) {
            double age = (now - n.at) / 1000.0;
            if (age > 9) { continue; }
            double ww = Art.width(n.text, 1) + 14, in = Math.max(0, 1 - age * 5) * 60;
            Art.frame(n.color == Art.RED ? Art.CARD : Art.PANEL, w - ww - 6 + in, y, ww, 16);
            Art.text(n.text, w - ww + 1 + in, y + 4, 1, 0, n.color);
            y += 18;
        }
    }

    // ---- M31: what the chosen men are

    private static noppes.npcs.entity.EntityNPCInterface npc(int id) { Entity e = Minecraft.getMinecraft().world.getEntityByID(id); return e instanceof noppes.npcs.entity.EntityNPCInterface ? (noppes.npcs.entity.EntityNPCInterface) e : null; }
    /** @param few only ten more, of those who are nothing yet */
    private void become(Duty d, String look, boolean few) {
        Order o = new Order(); o.what = Order.Do.DUTY; o.target = d.ordinal(); o.look = look;
        int most = 10;
        for (War.Pick p : war.picks()) {
            Order.Group g = War.group(p);
            if (few) {
                List<Integer> ids = new ArrayList<Integer>();
                for (War.Soldier s : p.men) { noppes.npcs.entity.EntityNPCInterface n = npc(s.m.id); if (n != null && n.rwDuty == Duty.AUTO && most > 0) { ids.add(s.m.id); most--; } }
                if (ids.isEmpty()) { continue; }
                g.men = new int[ids.size()]; for (int i = 0; i < g.men.length; i++) { g.men[i] = ids.get(i); }
            }
            o.groups.add(g);
        }
        if (o.groups.isEmpty()) { war.say(few ? "all of them have a class already" : "choose your men first", Art.GREY); return; }
        send(o);
    }
    private void classes() {
        if (!classes || war.chosen.isEmpty()) { return; }
        int[] n = new int[Duty.values().length];
        for (int id : war.chosen) { noppes.npcs.entity.EntityNPCInterface e = npc(id); if (e != null) { n[e.rwDuty.ordinal()]++; } }
        double ww = 112, row = 14, y = 128, x = w - 36 - ww;
        Art.frame(Art.PANEL, x - 5, y - 17, ww + 10, 21 + n.length * row);
        Art.text("CLASS OF THE CHOSEN", x + ww / 2, y - 11, Art.small, .5, Art.GOLD);
        for (final Duty d : Duty.values()) {
            double at = y + d.ordinal() * row;
            boolean o = in(x, at, ww, row - 1);
            Art.fill(x, at, ww, row - 1, o ? 0x60f7d774 : n[d.ordinal()] > 0 ? 0x40f4e6c4 : 0x30000000);
            Art.text(d.title, x + 3, at + 3, 1, 0, o ? 0xffffffff : Art.CREAM);
            if (n[d.ordinal()] > 0) { Art.text("" + n[d.ordinal()], x + ww - 3, at + 3, 1, 1, Art.GOLD); }
            spot(x, at, ww, row - 1, d.title + "\n" + d.about + "\nLeft: all chosen men" + (d == Duty.AUTO ? "" : "    Right: ten more of the automatic ones"), () -> become(d, "-", false)).right = () -> become(d, "-", d != Duty.AUTO);
        }
        if (n[Duty.PIKE.ordinal()] == 0) { return; }
        // Pikes: those of the armies, and the pictures of the items of all mods.
        List<net.minecraft.item.ItemStack> items = PikeSprite.looks();
        int across = 6, rows = Math.min(8, (items.size() + across - 1) / across);
        PikeStyle[] all = PikeStyle.values();
        x -= ww + 12;
        Art.frame(Art.PANEL, x - 5, y - 17, ww + 10, 24 + (all.length + 1) * 12 + rows * 18);
        Art.text("THEIR PIKES", x + ww / 2, y - 11, Art.small, .5, Art.GOLD);
        for (int i = 0; i <= all.length; i++) {
            final String look = i == 0 ? "" : all[i - 1].look();
            double at = y + i * 12;
            boolean o = in(x, at, ww, 11);
            Art.fill(x, at, ww, 11, o ? 0x60f7d774 : 0x30000000);
            Art.text(i == 0 ? "As their army" : all[i - 1].title, x + 3, at + 2, 1, 0, o ? 0xffffffff : Art.CREAM);
            spot(x, at, ww, 11, null, () -> pikes(look));
        }
        y += (all.length + 1) * 12 + 3;
        for (int i = 0; i < Math.min(items.size(), rows * across); i++) {
            final net.minecraft.item.ItemStack s = items.get(i);
            double a = x + 2 + i % across * 18, q = y + i / across * 18;
            Art.fill(a, q, 17, 17, in(a, q, 17, 17) ? 0x80f7d774 : 0x40000000);
            GlStateManager.pushMatrix(); GlStateManager.translate(a + .5, q + .5, 0); RenderHelper.enableGUIStandardItemLighting(); GlStateManager.enableDepth();
            mc.getRenderItem().renderItemAndEffectIntoGUI(s, 0, 0);
            RenderHelper.disableStandardItemLighting(); GlStateManager.disableDepth(); GlStateManager.disableLighting(); GlStateManager.popMatrix(); GlStateManager.color(1, 1, 1, 1);
            spot(a, q, 17, 17, s.getDisplayName(), () -> pikes(s.getItem().getRegistryName().toString()));
        }
    }
    /** Another pike for the pikemen among the chosen; nobody else becomes one. */
    private void pikes(String look) {
        Order o = new Order(); o.what = Order.Do.DUTY; o.target = Duty.PIKE.ordinal(); o.look = look;
        for (War.Pick p : war.picks()) {
            Order.Group g = War.group(p);
            List<Integer> ids = new ArrayList<Integer>();
            for (War.Soldier s : p.men) { noppes.npcs.entity.EntityNPCInterface n = npc(s.m.id); if (n != null && n.rwDuty == Duty.PIKE) { ids.add(s.m.id); } }
            if (ids.isEmpty()) { continue; }
            g.men = new int[ids.size()]; for (int i = 0; i < g.men.length; i++) { g.men[i] = ids.get(i); }
            o.groups.add(g);
        }
        if (!o.groups.isEmpty()) { send(o); }
    }

    /** Orders at the right edge. */
    private void tools() {
        double x = w - 28, y = h - 34 - 9 * 23;
        boolean any = !war.chosen.isEmpty();
        button(Art.ALL, x, y, 22, false, true, "Everybody  [Ctrl+A]", () -> everybody());
        button(Art.EYE, x, y += 23, 22, follow, any, "Follow them with the eye  [T]", () -> follow = !follow);
        button(Art.PLAN, x, y += 23, 22, planFirst, true, planFirst ? "Plan first: confirm every place  [P]\nnow ON (a unit dragged by its standard goes at once)" : "Plan first: confirm every place  [P]\nnow OFF, a right-click sends them at once", () -> planFirst = !planFirst);
        button(Art.QUIET, x, y += 23, 22, quiet, true, "March without fighting on the way  [V]\nand hold the ground there", () -> quiet = !quiet);
        button(Art.MERGE, x, y += 23, 22, false, any, "Make one unit of them  [G]", () -> plain(Order.Do.MERGE));
        button(Art.SPLIT, x, y += 23, 22, false, any, "The chosen men become a unit of their own  [N]", () -> plain(Order.Do.FORM));
        button(Art.RECRUIT, x, y += 23, 22, false, war.pic != null && war.pic.operator, "Take people without a unit into your army  [U]", () -> recruit());
        button(2, x, y += 23, 22, classes, any, "Class: pikemen, archers, banners...  [K]", () -> classes = !classes);
        button(Art.UNDO, x, y += 23, 22, false, undo != null, "Take the last order back  [Z]", () -> undo());
        button(Art.NO, w - 28, h - 28, 24, false, true, "Back to your own eyes  [X]", () -> close());
    }

    /** Formations and the three ways to fight. */
    private void bar() {
        Formation[] all = Formation.values();
        double size = Math.min(24, Math.max(19, (w - 150 - 88) / (all.length + 1)));
        double ww = (all.length + 1) * size + 10 + 3 * 26, x = Math.max(116, (w - ww) / 2 + 20), y = h - 30;
        if (x + ww > w - 34) { x = w - 34 - ww; }
        Art.frame(Art.PANEL, x - 6, y - 5, ww + 12, 34);
        boolean any = !war.chosen.isEmpty();
        boolean straight = marchRanks != null;
        button(Art.FRONT, x, y, size - 1, straight, any, "Straight march  [M]\nMove the selected ranks together without reforming", () -> { chooseMarch(); tap(); });
        x += size;
        for (final Formation f : all) {
            boolean on = !straight && (plan == null ? formation : plan.formation) == f;
            button(-1, x, y, size - 1, on, true, f.title + "\n" + f.about, () -> { form(f); tap(); });
            icon(f, x + (size - 1) / 2, y + (size - 1) / 2);
            x += size;
        }
        x += 10;
        button(Art.CHARGE, x, y, 24, false, any, "Charge: after the enemy until none is left  [C]", () -> plain(Order.Do.CHARGE));
        button(Art.HOLD, x += 26, y, 24, false, any, "Hold this ground  [H]", () -> plain(Order.Do.HOLD));
        button(Art.RETREAT, x += 26, y, 24, false, any, "Fall back  [B]", () -> plain(Order.Do.RETREAT));
    }

    /** The picture of a formation is the formation: 15 men in it. */
    private static final java.util.Map<Formation, Slot[]> ICONS = new java.util.EnumMap<Formation, Slot[]>(Formation.class);
    private static void icon(Formation f, double cx, double cy) {
        Slot[] s = ICONS.get(f);
        int n = f == Formation.FILE ? 10 : f == Formation.WEDGE || f == Formation.BLOCK ? 16 : f == Formation.SQUARE ? 20 : f == Formation.COLUMN ? 20 : f == Formation.WALL ? 21 : f == Formation.DEEP ? 24 : f == Formation.OPEN ? 12 : 16;
        if (s == null) { ICONS.put(f, s = f.slots(n, f == Formation.WALL ? 7 : f == Formation.OPEN ? 4 : f == Formation.HORNS ? 8 : f.files(n))); }
        double r = 1, lo = 1e9, hi = -1e9;
        for (Slot q : s) { r = Math.max(r, Math.abs(q.side)); lo = Math.min(lo, q.back); hi = Math.max(hi, q.back); }
        double k = Math.min(7.6 / r, 15.2 / Math.max(1, hi - lo)), m = (lo + hi) / 2, d = f == Formation.WALL || f == Formation.WEDGE || f == Formation.DEEP ? 1.7 : 1.8;
        k = Math.min(k, f == Formation.FILE ? 1.7 : 9);
        for (Slot q : s) { double x = cx + q.side * k, y = cy + (q.back - m) * k; Art.fill(x - d / 2 + .4, y - d / 2 + .5, d, d, 0xb0180b06); Art.fill(x - d / 2, y - d / 2, d, d, 0xfff4e6c4); }
    }

    /** Yes and no next to the plan. */
    private void planButtons() {
        if (plan == null || doing == AIM || doing == CARRY || !view.project(plan.x, plan.y + 1, plan.z)) { return; }
        double x = Math.max(150, Math.min(w - 90, view.sx * w)), y = Math.max(50, Math.min(h - 70, view.sy * h + 18));
        int n = plan.dots.length / 3;
        button(Art.YES, x - 25, y, 24, true, true, "Go!  [Enter]\nShift: afterwards, Ctrl: without fighting", () -> give());
        button(Art.NO, x + 1, y, 24, false, true, "No  [Esc]", () -> plan = null);
        String s = n + " men, " + (plan.translate ? "straight march" : plan.formation.title.toLowerCase(java.util.Locale.ROOT) + "   [R] turns");
        double ww = Art.width(s, Art.small) + 8;
        Art.fill(x - ww / 2, y + 26, ww, 5 + 8 * Art.small, 0xa0180b06); Art.text(s, x, y + 28.5, Art.small, .5, Art.CREAM);
    }

    private static final String[] KEYS = {"Left: choose, draw a box, double-click = all of that kind", "Left on a standard and drag: carry them to their place, wheel turns them", "Right: place them; drag = line of battle and its width", "Right on an enemy: attack    Enter: go!    Shift: afterwards",
            "WASD move, Q E turn, wheel nearer or farther, middle button tilts", "Ctrl+1..9 keeps a group, 1..9 calls it, F to them    F1 hides this"};
    private void keys() {
        // New to it he reads what the hands do; later one line is enough.
        if (!help || System.currentTimeMillis() - opened > 60000 && seen > 1) { Art.text("F1 help", 114, h - 38 - 9 * Art.small, Art.small, 0, 0x90f4e6c4); return; }
        double k = w >= 560 ? 1 : Art.small, one = 1.5 + 8.5 * k, x = 116, y = h - 44 - KEYS.length * one, wide = 0;
        for (String s : KEYS) { wide = Math.max(wide, Art.width(s, k)); }
        Art.fill(x - 4, y - 4, wide + 8, KEYS.length * one + 6, 0xa0140c08);
        for (int i = 0; i < KEYS.length; i++) { Art.text(KEYS[i], x, y + i * one, k, 0, 0xfff4e6c4); }
    }
}
