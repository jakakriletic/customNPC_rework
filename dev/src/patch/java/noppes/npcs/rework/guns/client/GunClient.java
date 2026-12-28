package noppes.npcs.rework.guns.client;

import java.util.Random;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.EnumHand;
import net.minecraft.util.MouseHelper;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.InputUpdateEvent;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderSpecificHandEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.client.model.ModelLoaderRegistry;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import net.minecraftforge.fml.common.network.internal.FMLProxyPacket;
import noppes.npcs.rework.guns.EntityGunShot;
import noppes.npcs.rework.guns.GunItem;
import noppes.npcs.rework.guns.GunItems;
import noppes.npcs.rework.guns.GunMath;
import noppes.npcs.rework.guns.GunSpec;
import noppes.npcs.rework.guns.Guns;
import org.lwjgl.input.Keyboard;

/** M24, the player's side: his keys, his recoil, his view, and what he sees and hears of a gun before the server has answered. */
public final class GunClient {
    private static final KeyBinding RELOAD_KEY = new KeyBinding("Reload gun", KeyConflictContext.IN_GAME, Keyboard.KEY_R, "Varied Commodities: Guns");
    /** A value on a spring. */
    private static final class Spring {
        float x, v; final float stiff, damp;
        Spring(float stiff, float damp) { this.stiff = stiff; this.damp = damp; }
        void step(float to, float dt) { for (float left = dt; left > 0; left -= 0.008F) { float h = Math.min(0.008F, left); v += ((to - x) * stiff - v * damp) * h; x += v * h; } }
    }

    static GunClient it;
    private final Minecraft mc = Minecraft.getMinecraft();
    private final Random rand = new Random();
    final GunFx fx = new GunFx();
    private final GunPose pose = new GunPose();

    private GunSpec gun;
    private int slot = -1;
    private boolean mouse, wasDown, fresh, aimSent, inHand;
    private double last = -1, nextShot;
    private float dt, equip, ads, run, spin, barrels, turn, turnTo, bloom, flash, shotAge = 9, hit, bump, scopeX, scopeY;
    private int rounds, hitKind, flashLook, shots;
    private double roundsAt;
    private final Spring back = new Spring(260, 22), pitch = new Spring(240, 19), yaw = new Spring(220, 18), roll = new Spring(200, 17), lagYaw = new Spring(120, 17), lagPitch = new Spring(120, 17), dip = new Spring(140, 15), lean = new Spring(90, 14), rise = new Spring(110, 15);
    private float kickUp, kickSide, owed, lookYaw, lookPitch, bob, walk, fov = 70;
    private boolean ground = true;
    private double fall;
    // reload and pump
    private GunSpec.Anim reload;
    private boolean empty, leaving;
    private float at, open, before;
    private int put;
    private float cycle = -1;
    private GunSound.Loop spinning, burning;

    public static void install() {
        it = new GunClient();
        MinecraftForge.EVENT_BUS.register(it);
        Guns.channel.register(it);
        ModelLoaderRegistry.registerLoader(new GunModel.Loader());
        RenderingRegistry.registerEntityRenderingHandler(EntityGunShot.class, GunShotRender::new);
        ClientRegistry.registerKeyBinding(RELOAD_KEY);
    }

    @SubscribeEvent public void models(ModelRegistryEvent e) {
        for (GunItem i : GunItems.guns()) { ModelLoader.setCustomModelResourceLocation(i, 0, new ModelResourceLocation("rwguns:" + i.spec.id, "inventory")); }
        for (java.util.Map.Entry<String, Item> a : GunItems.ownAmmo().entrySet()) { ModelLoader.setCustomModelResourceLocation(a.getValue(), 0, new ModelResourceLocation("rwguns:" + a.getKey(), "inventory")); }
    }

    /** The atlas gets the textures from us as well: VintageFix looks for them only where the vanilla ones lie. */
    @SubscribeEvent public void textures(net.minecraftforge.client.event.TextureStitchEvent.Pre e) {
        if (!"textures".equals(e.getMap().getBasePath())) { return; }
        for (GunItem i : GunItems.guns()) { e.getMap().registerSprite(new ResourceLocation("rwguns", "guns/" + i.spec.id)); }
        for (String a : GunItems.ownAmmo().keySet()) { e.getMap().registerSprite(new ResourceLocation("rwguns", "guns/" + a)); }
    }

    /**
     * MorePlayerModels hangs the item of the first slot on the back unless it equals the one in the hand. Every shot changes the rounds in the gun, so it
     * would hang the gun in the hand there too: it is told that they are the same.
     */
    private static java.lang.reflect.Method mpmData;
    private static java.lang.reflect.Field mpmBack;
    private static boolean mpm = net.minecraftforge.fml.common.Loader.isModLoaded("moreplayermodels");
    @SubscribeEvent public void back(net.minecraftforge.client.event.RenderPlayerEvent.Pre e) {
        ItemStack hand = e.getEntityPlayer().getHeldItemMainhand();
        if (!mpm || GunItem.of(hand) == null) { return; }
        try {
            if (mpmData == null) {
                Class<?> c = Class.forName("noppes.mpm.ModelData");
                mpmBack = c.getField("backItem");
                mpmData = c.getMethod("get", net.minecraft.entity.player.EntityPlayer.class);
            }
            Object data = mpmData.invoke(null, e.getEntityPlayer());
            ItemStack back = data == null ? null : (ItemStack) mpmBack.get(data);
            if (back != null && back != hand && back.getItem() == hand.getItem()) { mpmBack.set(data, hand); }
        } catch (ReflectiveOperationException x) { mpm = false; }
    }

    private GunSpec held() { return mc.player == null || mc.player.isSpectator() ? null : GunItem.in(mc.player); }
    private boolean playing() { return mc.currentScreen == null && mc.player != null && mc.player.isEntityAlive(); }

    // ---- keys

    @SubscribeEvent(priority = EventPriority.HIGH) public void mouse(MouseEvent e) {
        if (e.getButton() < 0 || e.getButton() - 100 != mc.gameSettings.keyBindAttack.getKeyCode()) { return; }
        if (!e.isButtonstate()) { mouse = false; return; }
        if (held() == null) { return; }
        mouse = true;
        e.setCanceled(true);
    }

    @SubscribeEvent public void slower(InputUpdateEvent e) {
        GunSpec g = held();
        if (g == null || e.getEntityPlayer() != mc.player) { return; }
        float k = g.move * (1 - 0.4F * ads);
        e.getMovementInput().moveForward *= k; e.getMovementInput().moveStrafe *= k;
    }

    private boolean trigger() { return playing() && (mouse || mc.gameSettings.keyBindAttack.isKeyDown()); }
    private boolean aims() { return playing() && mc.gameSettings.keyBindUseItem.isKeyDown(); }

    // ---- every frame

    @SubscribeEvent public void frame(TickEvent.RenderTickEvent ev) {
        if (ev.phase != TickEvent.Phase.START) { return; }
        inHand = false;
        double now = System.nanoTime() * 1e-9;
        dt = last < 0 ? 0 : (float) Math.min(0.1, now - last);
        last = now;
        EntityPlayerSP p = mc.player;
        if (p == null) { gun = null; return; }
        if (mc.isGamePaused()) { nextShot += dt; return; }
        GunSpec g = held();
        if (g != gun || p.inventory.currentItem != slot) { take(g, p, now); }
        hit = Math.max(0, hit - dt * 3.2F);
        if (g == null) { ads = 0; return; }
        ItemStack stack = p.getHeldItemMainhand();
        if (now - roundsAt > 0.6 && reload == null) { rounds = GunItem.rounds(stack); }

        boolean down = trigger(), pressed = down && !wasDown;
        wasDown = down;
        if (pressed) { fresh = true; }
        if (!down) { fresh = false; }
        boolean wantAim = aims() && (reload == null || g.single() && false) && equip > 0.6F;
        if (reload != null && g.single() && aims() && !leaving) { leaving = true; }
        if (wantAim || down || reload != null) { if (p.isSprinting() && (wantAim || down)) { p.setSprinting(false); } }
        equip = Math.min(1, equip + dt / 0.42F);
        float a = ads;
        ads = clamp(ads + (wantAim ? dt : -dt * 1.15F) / g.aimTime);
        if (a == 0 && ads > 0) { GunSound.own("aim", 0.22F, 1.05F); } else if (a == 1 && ads < 1) { GunSound.own("aim", 0.16F, 0.9F); }
        if ((ads > 0.4F) != aimSent) { aimSent = ads > 0.4F; PacketBuffer b = Guns.packet(Guns.AIM); b.writeBoolean(aimSent); send(b); GunThird.aims(p, aimSent); }
        boolean runs = p.isSprinting() && !down && ads == 0 && reload == null && shotAge > 0.3F;
        run = clamp(run + (runs ? dt / 0.24F : -dt / 0.15F));

        shotAge += dt;
        flash = Math.max(0, flash - dt / (g.beam != null ? 0.07F : 0.045F));
        bloom = Math.max(0, bloom - dt * (0.6F + bloom) * 2.4F);
        bump = Math.max(0, bump - dt * 6);
        if (g.spin > 0 || g.turn) {
            spin = clamp(spin + (down && rounds > 0 && reload == null ? dt / Math.max(0.12F, g.spin) : -dt / 0.9F));
            barrels += spin * dt * (g.pixel ? 720 : 1250);
            if (spin > 0.05F && (spinning == null || spinning.isDonePlaying())) { (spinning = new GunSound.Loop(g.loop, p, 0.55F, g.pixel && g.spin > 0 ? 0.95F : 1.05F, () -> gun != null && (gun.spin > 0 || gun.turn) ? spin * 0.45F : 0)).start(); }
        } else { spin = 0; }
        reloading(g, p, stack, now);
        cycling(g);
        shooting(g, p, stack, down, now);
        recoil(p);
        moving(g, p, ev.renderTickTime);
        if (g.ray && down && shotAge < 0.2F && (burning == null || burning.isDonePlaying())) { (burning = new GunSound.Loop("dragon_breath_loop", p, 0.95F, 1.05F, () -> shotAge < 0.16F && gun != null && gun.ray ? 0.7F : 0)).start(); }
    }

    private static float clamp(float f) { return f < 0 ? 0 : f > 1 ? 1 : f; }
    private void send(PacketBuffer b) { Guns.channel.sendToServer(new FMLProxyPacket(b, Guns.CHANNEL)); }

    private void take(GunSpec g, EntityPlayerSP p, double now) {
        gun = g; slot = p.inventory.currentItem;
        equip = 0; ads = 0; run = 0; spin = 0; reload = null; cycle = -1; bloom = 0; flash = 0; shotAge = 9; kickUp = kickSide = owed = 0; wasDown = trigger(); fresh = false;
        if (aimSent) { aimSent = false; PacketBuffer b = Guns.packet(Guns.AIM); b.writeBoolean(false); send(b); GunThird.aims(p, false); }
        if (g == null) { return; }
        rounds = GunItem.rounds(p.getHeldItemMainhand());
        nextShot = now + 0.3;
        turn = turnTo = 0;
        GunSound.own("draw", 0.5F, g.type.equals("pistol") ? 1.15F : g.type.equals("heavy") || g.type.equals("lmg") ? 0.85F : 1);
    }

    // ---- shooting

    private void shooting(GunSpec g, EntityPlayerSP p, ItemStack s, boolean down, double now) {
        if (!down) { return; }
        if (reload != null) { if (g.single() && rounds > 0 && fresh) { leaving = true; } return; }
        if (equip < 0.75F || run > 0.35F || g.spin > 0 && spin < 1 || !g.auto && !fresh) { return; }
        if (rounds <= 0) {
            if (fresh) { fresh = false; GunSound.own("empty", 0.5F, 1); if (Guns.carried(p, g, s) > 0) { startReload(g, p, s); } }
            return;
        }
        if (now < nextShot) { return; }
        if (now - nextShot > 0.1) { nextShot = now; }
        for (int i = 0; i < 4 && nextShot <= now && rounds > 0; i++) { nextShot += g.gap() / 1000; shot(g, p); if (!g.auto) { break; } }
        fresh = false;
    }

    /** Degrees the shot may go astray now: standing, walking, in the air, after many shots. */
    private float spread(GunSpec g) {
        EntityPlayerSP p = mc.player;
        double v = Math.hypot(p.motionX, p.motionZ);
        float hip = g.spreadHip * (1 + (float) Math.min(1, v * 4.5) * 0.55F + (p.onGround ? 0 : 0.8F) + bloom) * (p.isSneaking() ? 0.75F : 1), aim = g.spreadAim * (1 + (float) Math.min(1, v * 4.5) * 0.5F + (p.onGround ? 0 : 1.5F)) + (g.pellets > 1 ? 0 : bloom * 0.12F);
        return hip + (aim - hip) * Mat.smooth(ads);
    }

    private void shot(GunSpec g, EntityPlayerSP p) {
        int seed = rand.nextInt();
        float s = spread(g);
        PacketBuffer b = Guns.packet(Guns.SHOOT);
        b.writeInt(seed); b.writeFloat(p.rotationYaw); b.writeFloat(p.rotationPitch); b.writeFloat(s); b.writeBoolean(ads > 0.5F);
        send(b);
        rounds--;
        shots++;
        roundsAt = last;
        Vec3d eye = p.getPositionEyes(mc.getRenderPartialTicks()), look = GunMath.look(p.rotationYaw, p.rotationPitch), muzzle = seen(g, "muzzle", p, eye, look);
        boolean first = mc.gameSettings.thirdPersonView == 0;
        if (g.shot == null || g.shot.blast <= 0) {
            for (Vec3d d : GunMath.spread(look, s, seed, g.pellets)) {
                double far = Math.min(300, g.rangeEnd * 1.6);
                Vec3d end = eye.add(d.scale(far));
                int what = 0;
                RayTraceResult r = Guns.block(mc.world, eye, end);
                if (r != null) { if (g.through) { fx.struck(g, eye, r.hitVec, 1); } else { end = r.hitVec; what = 1; } }
                for (Entity e : mc.world.getEntitiesWithinAABBExcludingEntity(p, new AxisAlignedBB(eye.x, eye.y, eye.z, end.x, end.y, end.z).grow(1))) {
                    if (!(e instanceof EntityLivingBase) || !e.isEntityAlive() || !e.canBeCollidedWith() || e.isRidingSameEntity(p)) { continue; }
                    RayTraceResult h = e.getEntityBoundingBox().grow(0.08).calculateIntercept(eye, end);
                    if (h != null) { if (g.pierce == 0) { end = h.hitVec; what = 2; } else { fx.struck(g, eye, h.hitVec, 2); } }
                }
                fx.way(g, muzzle, end, true);
                fx.struck(g, eye, end, what);
            }
        }
        if (!g.ray) { GunSound.shot(g, eye, true); }
        flash = 1; flashLook = rand.nextInt(1000); shotAge = 0; bump = 1;
        fx.muzzle(g, muzzle, look, !first);
        GunThird.shot(p);
        if (g.cycle == null) { eject(g); }
        turnTo += 60;
        float k = 1 - 0.3F * Mat.smooth(ads), way = rand.nextFloat() * 2 - 1;
        kickUp += g.kickUp * k * (0.85F + rand.nextFloat() * 0.3F) * (p.isSneaking() ? 0.8F : 1);
        kickSide += g.kickSide * k * way;
        bloom = Math.min(1.2F, bloom + (g.auto ? 0.16F : 0.4F));
        float punch = 1 - 0.55F * Mat.smooth(ads);
        back.v += g.kickBack * 1.05F * (1 - 0.35F * Mat.smooth(ads)); pitch.v += g.kickUp * 34 * punch / (1 + g.kickUp * 0.12F); yaw.v += way * g.kickSide * 40 * punch; roll.v += (rand.nextFloat() * 2 - 1) * 45 * Math.min(1.5F, g.kickBack) * punch;
        fx.shake = Math.max(fx.shake, g.kickBack * 0.10F);
        if (g.cycleAnim != null && rounds >= 0) { cycle = 0; }
        if (rounds == 0 && g.type.equals("pistol") && g.cycle == null) { GunSound.own("empty", 0.3F, 0.9F); }
    }

    /** Where a point of the gun in his hands is in the world; the hands are drawn with another angle of view than the world. */
    private Vec3d seen(GunSpec g, String point, EntityPlayerSP p, Vec3d eye, Vec3d look) {
        Vec3d right = look.crossProduct(new Vec3d(0, 1, 0));
        right = right.lengthVector() < 0.01 ? new Vec3d(1, 0, 0) : right.normalize();
        Vec3d up = right.crossProduct(look);
        if (mc.gameSettings.thirdPersonView != 0 || pose.gun == null) { return hand(p, look); }
        float[] v = Mat.of(pose.gun, GunPose.of(g.id).point(point));
        double k = Math.tan(Math.toRadians(fov / 2)) / Math.tan(Math.toRadians(35)) * GunPose.zoom * -v[2] / (GunPose.back - v[2]);
        return eye.add(right.scale(v[0] * k)).add(up.scale(v[1] * k)).add(look.scale(-v[2]));
    }
    /** About where the muzzle of somebody else's gun is. */
    private static Vec3d hand(EntityLivingBase e, Vec3d look) {
        double y = Math.toRadians(e.rotationYaw);
        GunSpec g = GunItem.in(e);
        float[] m = g == null ? null : GunPose.of(g.id).point("muzzle"), q = g == null ? null : GunPose.of(g.id).point("grip");
        if (g != null && g.type.equals("heavy")) {
            // At the hip, see GunThird: the gun points where he looks, also when the shot goes to the feet of somebody near.
            look = GunMath.look((float) Math.toDegrees(Math.atan2(-look.x, look.z)), Math.max(-52, Math.min(40, e.rotationPitch)));
            Vec3d side = new Vec3d(-Math.cos(y), 0, -Math.sin(y));
            return new Vec3d(e.posX, e.posY + e.height * 0.47 + (m[1] - q[1]) * GunModel.THIRD, e.posZ).add(side.scale(0.36)).add(look.scale(0.3 + (m[2] - q[2]) * GunModel.THIRD));
        }
        double l = 0.62 + (m == null ? 0.5 : (m[2] - q[2]) * GunModel.THIRD);
        return new Vec3d(e.posX - Math.cos(y) * 0.31, e.posY + e.height * 0.76 + (e.isSneaking() ? -0.2 : 0), e.posZ - Math.sin(y) * 0.31).add(look.scale(l));
    }

    private void eject(GunSpec g) {
        EntityPlayerSP p = mc.player;
        Vec3d eye = p.getPositionEyes(mc.getRenderPartialTicks()), look = GunMath.look(p.rotationYaw, p.rotationPitch), right = look.crossProduct(new Vec3d(0, 1, 0));
        right = right.lengthVector() < 0.01 ? new Vec3d(1, 0, 0) : right.normalize();
        fx.casing(g, seen(g, "eject", p, eye, look), right, right.crossProduct(look), new Vec3d(p.motionX, 0, p.motionZ));
    }

    private void recoil(EntityPlayerSP p) {
        float k = 1 - (float) Math.exp(-dt * 26), u = kickUp * k, s = kickSide * k;
        kickUp -= u; kickSide -= s;
        turn(p, s, -u);
        owed += u * 0.6F;
        if (shotAge > 0.11F && owed > 0) { float r = owed * (1 - (float) Math.exp(-dt * 7)); owed -= r; turn(p, 0, r); }
    }
    private static void turn(EntityPlayerSP p, float yaw, float pitch) {
        float a = p.rotationPitch;
        p.rotationYaw += yaw; p.prevRotationYaw += yaw;
        p.rotationPitch = Math.max(-90, Math.min(90, a + pitch)); p.prevRotationPitch += p.rotationPitch - a;
    }

    // ---- reloading

    private void startReload(GunSpec g, EntityPlayerSP p, ItemStack s) {
        if (reload != null || rounds >= g.magazine || Guns.carried(p, g, s) <= 0 || equip < 0.6F || cycle >= 0) { return; }
        send(Guns.packet(Guns.RELOAD));
        reload = g.reloadAnim; empty = rounds == 0; at = 0; before = 0; put = 0; leaving = false; open = 0;
        GunThird.reloads(p, g.single() ? 30 : reload.length(g.reload, empty));
        GunSound.own("draw", 0.3F, 1.2F);
    }

    private void reloading(GunSpec g, EntityPlayerSP p, ItemStack s, double now) {
        if (reload == null) { open = 0; return; }
        GunSpec.Anim a = reload;
        at += dt;
        roundsAt = now;
        if (!g.single()) {
            float u = at / g.reload;
            // A round is still in the chamber: the hands go straight back.
            pose.blend = 1;
            if (!empty && a.cut < 1 && u > a.cut) { pose.blend = 1 - Mat.smooth((u - a.cut) / 0.13F); u = a.cut; }
            sounds(a, before, u);
            if (before < a.fill && u >= a.fill) { rounds += p.capabilities.isCreativeMode ? g.magazine - rounds : Math.min(g.magazine - rounds, Guns.carried(p, g, s)); }
            before = u;
            if (at >= a.length(g.reload, empty)) { reload = null; pose.blend = 1; GunThird.reloads(p, 0); }
            return;
        }
        if (at < a.in) { open = Mat.smooth(at / a.in); before = 0; return; }
        if (leaving && before == 0 || open < 1 && leaving) {
            open = Math.max(0, open - dt / a.out);
            if (open <= 0) { reload = null; GunThird.reloads(p, 0); if (empty && g.cycleAnim != null) { cycle = g.cycleAnim.wait; } nextShot = Math.max(nextShot, now + 0.05); }
            return;
        }
        open = 1;
        float all = (at - a.in) / g.reload, u = all - put;
        if (u >= 1) { sounds(a, before, 1); put++; before = 0; if (leaving || rounds >= g.magazine || Guns.carried(p, g, s) <= 0) { leaving = true; } return; }
        sounds(a, before, u);
        if (before < a.fill && u >= a.fill) { rounds = Math.min(g.magazine, rounds + 1); bump = 0.6F; }
        before = Math.max(u, 1e-4F);
    }
    private static void sounds(GunSpec.Anim a, float from, float to) { for (int i = 0; i < a.sound.length; i++) { if (a.soundAt[i] >= from && a.soundAt[i] < to) { GunSound.own(a.sound[i], 0.62F, 0.97F + (float) Math.random() * 0.06F); } } }

    private void cycling(GunSpec g) {
        if (cycle < 0 || g.cycleAnim == null) { return; }
        GunSpec.Anim a = g.cycleAnim;
        float u = (cycle - a.wait) / a.time;
        cycle += dt;
        float v = (cycle - a.wait) / a.time;
        if (v > 0) { sounds(a, Math.max(0, u), v); }
        if (u < 0.36F && v >= 0.36F && shotAge < 3) { eject(g); }
        if (v >= 1) { cycle = -1; }
    }

    // ---- how it hangs in the hands

    private void moving(GunSpec g, EntityPlayerSP p, float t) {
        float y = p.rotationYaw, x = p.rotationPitch, h = Math.max(dt, 0.001F), w = GunPose.of(g.id).hold.sway;
        float vy = Math.max(-500, Math.min(500, (y - lookYaw) / h)), vx = Math.max(-500, Math.min(500, (x - lookPitch) / h));
        lookYaw = y; lookPitch = x;
        lagYaw.step(vy * 0.018F * w, dt); lagPitch.step(vx * 0.016F * w, dt);
        back.step(0, dt); pitch.step(0, dt); yaw.step(0, dt); roll.step(0, dt);
        double r = Math.toRadians(p.rotationYaw), side = p.motionX * Math.cos(r) + p.motionZ * Math.sin(r), v = Math.hypot(p.motionX, p.motionZ);
        lean.step((float) (side * 26), dt);
        rise.step(p.onGround ? 0 : (float) Math.max(-0.045, Math.min(0.04, -p.motionY * 0.07)), dt);
        if (p.onGround && !ground) { dip.v -= (float) Math.min(1.1, 0.25 + Math.abs(fall) * 0.9); }
        ground = p.onGround; if (!ground) { fall = p.motionY; }
        dip.step(0, dt);
        float go = p.onGround ? (float) Math.min(1, v * 5.2) : 0;
        walk += (go - walk) * Math.min(1, dt * 9);
        bob += dt * (p.isSprinting() ? 11.5F : 8.6F) * (0.35F + 0.65F * (float) Math.min(1.2, v * 5));
        turn += (turnTo - turn) * Math.min(1, dt * 22);
        if (g.ray && shotAge < 0.1F) { pitch.v += (rand.nextFloat() - 0.5F) * 40 * dt * 10; yaw.v += (rand.nextFloat() - 0.5F) * 40 * dt * 10; }

        float still = Mat.smooth(ads), b = walk * (1 - 0.86F * still) * w, breath = (float) Math.sin(last * 1.7) * (1 - 0.8F * still), k = 1 - 0.8F * still, e = 1 - Mat.smooth(equip), pace = 1 + run * 1.3F;
        float[] o = pose.extra;
        o[0] = (float) Math.sin(bob) * 0.0105F * b * pace + lagYaw.x * 0.0016F * k + 0.02F * e;
        o[1] = -(float) Math.abs(Math.cos(bob)) * 0.0125F * b * pace + 0.006F * b + breath * 0.0022F - lagPitch.x * 0.0014F * k + (dip.x + rise.x) * (1 - 0.6F * still) - 0.34F * e;
        o[2] = Math.min(0.12F, back.x) + 0.04F * e;
        o[3] = Math.max(-6, Math.min(16, pitch.x)) + breath * 0.25F - lagPitch.x * 0.55F * k + (float) Math.cos(bob * 2) * 0.35F * b * pace - 38 * e + dip.x * 30 * k;
        o[4] = yaw.x + lagYaw.x * 0.7F * k + (float) Math.sin(bob) * 0.55F * b * pace + 6 * e;
        o[5] = roll.x - Math.max(-6, Math.min(6, lean.x)) * (0.55F + 0.45F * k) * 0.6F + (float) Math.sin(bob) * 0.9F * b * pace + 8 * e;
        scopeX += ((lagYaw.x * 0.012F + yaw.x * 0.02F + (float) Math.sin(bob) * 0.012F * walk) - scopeX) * Math.min(1, dt * 20);
        scopeY += ((-lagPitch.x * 0.012F - pitch.x * 0.012F + (float) Math.abs(Math.cos(bob)) * 0.012F * walk) - scopeY) * Math.min(1, dt * 20);

        pose.ads = still; pose.run = Mat.smooth(run); pose.empty = rounds <= 0; pose.turn = turn; pose.barrels = barrels; pose.open = open;
        float s = (float) (shotAge / Math.min(0.11, g.gap() * 0.00085));
        pose.bolt = g.cycle != null && !g.cycle.equals("hammer") ? 0 : s < 0.3F ? s / 0.3F : Math.max(0, 1 - (s - 0.3F) / 0.7F);
        if (g.pixel) { pose.bolt = 0; }
        if (rounds <= 0 && reload == null && g.type.equals("pistol") && g.cycle == null) { pose.bolt = Math.max(pose.bolt, 0.85F); }
        if (reload != null) { pose.anim = reload; pose.u = g.single() ? open < 1 ? 0 : before : before; if (g.single()) { pose.blend = open; } }
        else if (cycle >= 0 && g.cycleAnim != null) { pose.anim = g.cycleAnim; pose.u = clamp((cycle - g.cycleAnim.wait) / g.cycleAnim.time); pose.blend = 1; }
        else { pose.anim = null; pose.u = 0; pose.blend = 1; }
        pose.compute(g);
    }

    // ---- every tick

    @SubscribeEvent public void tick(TickEvent.ClientTickEvent ev) {
        if (ev.phase != TickEvent.Phase.END || mc.isGamePaused()) { return; }
        fx.tick();
        if (mc.world == null) { return; }
        for (Entity e : mc.world.loadedEntityList) { if (e instanceof EntityGunShot && !e.isDead) { GunShotRender.trail((EntityGunShot) e, fx); if (e.ticksExisted == 1 && ((EntityGunShot) e).gun != null && ((EntityGunShot) e).gun.shot.model.equals("rocket")) { final Entity r = e; new GunSound.Loop("rocket_fly", r, 0.9F, 1.1F, () -> r.isDead ? 0 : 2).start(); } } }
        // Once only: the ship mod puts its own round ours, and two that wrap each other every tick end in a stack overflow.
        if (slow == null) { mc.mouseHelper = slow = new Slow(mc.mouseHelper); }
        if (gun == null) { return; }
        while (RELOAD_KEY.isPressed()) { if (playing()) { startReload(gun, mc.player, mc.player.getHeldItemMainhand()); } }
        // The hand itself never swings.
        mc.player.isSwingInProgress = false; mc.player.swingProgressInt = 0; mc.player.swingProgress = 0;
    }

    private Slow slow;

    /** The mouse goes as much slower as the scope brings things nearer. */
    private final class Slow extends MouseHelper {
        private final MouseHelper of;
        private float restX, restY;
        Slow(MouseHelper of) { this.of = of; }
        @Override public void grabMouseCursor() { of.grabMouseCursor(); }
        @Override public void ungrabMouseCursor() { of.ungrabMouseCursor(); }
        @Override public void mouseXYChange() {
            of.mouseXYChange();
            float k = gun == null || ads <= 0 ? 1 : 1 / (1 + (gun.zoom - 1) * Mat.smooth(ads));
            if (k == 1) { deltaX = of.deltaX; deltaY = of.deltaY; return; }
            restX += of.deltaX * k; restY += of.deltaY * k;
            deltaX = (int) restX; deltaY = (int) restY;
            restX -= deltaX; restY -= deltaY;
        }
    }

    // ---- drawing

    @SubscribeEvent public void fov(EntityViewRenderEvent.FOVModifier e) {
        if (inHand) { return; }
        if (gun != null && ads > 0 && mc.gameSettings.thirdPersonView == 0) { e.setFOV((float) Math.toDegrees(2 * Math.atan(Math.tan(Math.toRadians(e.getFOV() / 2)) / (1 + (gun.zoom - 1) * Mat.smooth(ads))))); }
        fov = e.getFOV();
    }
    @SubscribeEvent public void shaken(EntityViewRenderEvent.CameraSetup e) {
        if (fx.shake < 0.01F) { return; }
        double t = System.nanoTime() * 1e-9;
        e.setPitch(e.getPitch() + (float) Math.sin(t * 71) * fx.shake * 1.1F); e.setYaw(e.getYaw() + (float) Math.sin(t * 57 + 2) * fx.shake * 0.8F); e.setRoll(e.getRoll() + (float) Math.sin(t * 43 + 1) * fx.shake * 1.3F);
    }
    @SubscribeEvent public void hands(RenderHandEvent e) { inHand = true; }

    @SubscribeEvent(priority = EventPriority.HIGH) public void hand(RenderSpecificHandEvent e) {
        GunSpec g = held();
        if (g == null) { return; }
        e.setCanceled(true);
        if (e.getHand() != EnumHand.MAIN_HAND || g != gun || pose.gun == null) { return; }
        if (g.scoped() && ads > 0.86F) { return; }
        GunHands.draw(pose, g, Mat.smooth(ads), g.ray ? shotAge < 0.12F ? 0.5F + 0.3F * rand.nextFloat() : 0 : flash, flashLook, ads > 0.35F);
    }

    @SubscribeEvent public void world(RenderWorldLastEvent e) { if (mc.getRenderViewEntity() != null) { fx.draw(e.getPartialTicks()); } }

    @SubscribeEvent public void overlay(RenderGameOverlayEvent.Pre e) {
        GunSpec g = held();
        if (g == null || g != gun) { return; }
        boolean first = mc.gameSettings.thirdPersonView == 0;
        if (e.getType() == RenderGameOverlayEvent.ElementType.HELMET && first && g.scoped() && ads > 0.72F) { GunHud.scope(e.getResolution(), g, clamp((ads - 0.72F) / 0.16F), scopeX, scopeY); }
        if (e.getType() != RenderGameOverlayEvent.ElementType.CROSSHAIRS) { return; }
        e.setCanceled(true);
        ScaledResolution r = e.getResolution();
        double f = r.getScaledHeight_double() / 2 / Math.tan(Math.toRadians(fov / 2));
        float gap = (float) Math.min(60, 2 + Math.tan(Math.toRadians(spread(g))) * f);
        GunHud.cross(r, g, gap, mc.gameSettings.thirdPersonView > 1 ? 0 : first ? clamp(1 - ads * 2.2F) * (1 - run * 0.8F) * (reload != null ? 0.35F : 1) : 1, hit, hitKind);
    }
    @SubscribeEvent public void rounds(RenderGameOverlayEvent.Post e) {
        if (e.getType() != RenderGameOverlayEvent.ElementType.HOTBAR || gun == null || gun != held()) { return; }
        int more = Guns.carried(mc.player, gun, mc.player.getHeldItemMainhand());
        GunHud.rounds(e.getResolution(), gun, rounds, more, reload != null && before < gun.reloadAnim.fill, bump);
    }

    // ---- the others

    @SubscribeEvent public void packet(FMLNetworkEvent.ClientCustomPacketEvent ev) {
        final PacketBuffer b = new PacketBuffer(ev.getPacket().payload().copy());
        mc.addScheduledTask(new Runnable() { @Override public void run() { try { if (mc.world != null) { read(b); } } finally { b.release(); } } });
    }

    private void read(PacketBuffer b) {
        byte kind = b.readByte();
        if (kind == Guns.HIT) { hitKind = b.readByte(); hit = 1; GunSound.own(hitKind == 2 ? "kill" : hitKind == 1 ? "head" : "hit", hitKind == 0 ? 0.42F : 0.6F, 1); return; }
        if (kind == Guns.BLAST) { fx.blast(new Vec3d(b.readFloat(), b.readFloat(), b.readFloat()), b.readFloat()); return; }
        Entity e = mc.world.getEntityByID(b.readInt());
        if (kind == Guns.AIMS) { boolean on = b.readBoolean(); if (e != null) { GunThird.aims(e, on); } return; }
        GunSpec g = GunSpec.of(b.readByte());
        if (g == null) { return; }
        if (kind == Guns.RELOADS) {
            boolean on = b.readBoolean(), none = b.readBoolean();
            if (e != null) { GunThird.reloads(e, !on ? 0 : g.single() ? 30 : g.reloadAnim.length(g.reload, none)); GunSound.at(on ? "mag_out" : "mag_in", e.getPositionVector(), 0.6F, 1, 0); }
            return;
        }
        if (kind != Guns.FIRED) { return; }
        Vec3d eye = new Vec3d(b.readFloat(), b.readFloat(), b.readFloat()), muzzle = null;
        for (int i = b.readByte(); i > 0; i--) {
            Vec3d end = new Vec3d(b.readFloat(), b.readFloat(), b.readFloat());
            int what = b.readByte();
            if (muzzle == null) { Vec3d d = end.subtract(eye).normalize(); muzzle = e instanceof EntityLivingBase ? hand((EntityLivingBase) e, d) : eye.add(d); fx.muzzle(g, muzzle, d, true); }
            if (g.shot == null || g.shot.blast <= 0) { fx.way(g, muzzle, end, false); fx.struck(g, eye, end, what); if (g.through) { RayTraceResult r = Guns.block(mc.world, eye, end); if (r != null) { fx.struck(g, eye, r.hitVec, 1); } } }
        }
        if (e != null) { GunThird.shot(e); }
        GunSound.shot(g, eye, false);
    }

    /** For the scripted player of the tests. */
    public String state() { return gun == null ? "no gun" : String.format(java.util.Locale.ROOT, "%s rounds %d ads %.2f run %.2f equip %.2f reload %s u %.2f cycle %.2f shots %d fov %.1f", gun.id, rounds, ads, run, equip, reload != null, before, cycle, shots, fov); }
    public static GunClient get() { return it; }
    /** Presses the reload key. */
    public void pressReload() { if (gun != null) { startReload(gun, mc.player, mc.player.getHeldItemMainhand()); } }
}
