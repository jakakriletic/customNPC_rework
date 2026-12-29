package noppes.npcs.rework.smart;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.block.BlockHay;
import net.minecraft.block.BlockPumpkin;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import noppes.npcs.entity.EntityNPCInterface;

/**
 * M30: what one with a soul does when nobody wants anything from him. He strolls about his place at an easy pace, looks at the land from the highest spot,
 * walks along his men and looks them over, practises with his weapon, whets it, and sits down at a fire. No thought of Claude is spent on any of it.
 */
final class Leisure {
    enum Does { LOOK, STROLL, VIEW, FIRE, INSPECT, DRILL, WHET, CHAT, STUDY, EAT, REST, SLEEP }
    /** How often he does each of these, as long as his character says nothing else; those of the night come on top. */
    private static final int[] USUAL = {12, 26, 9, 16, 14, 6, 5, 16, 5, 5, 8, 0};

    private final Puppet p;
    private Does does = Does.LOOK, was = Does.LOOK;
    private BlockPos to, face;
    private int left = 60, step, phase, looked = -9999;
    private boolean there, sits;
    /** His body sits or lies because of us, whatever else has happened meanwhile. */
    private boolean posed;
    /** Sent to bed by day he sleeps a while all the same. */
    private int nap;
    private final List<EntityNPCInterface> men = new ArrayList<EntityNPCInterface>();
    private BlockPos fire, dummy;
    private double lx, ly, lz;

    Leisure(Puppet p) { this.p = p; }

    String text() {
        switch (does) {
            case STROLL: return "se sprehajam";
            case VIEW: return "gledam po deželi";
            case FIRE: return "sem ob ognju";
            case INSPECT: return "pregledujem svoje može";
            case DRILL: return "vadim z orožjem";
            case WHET: return "brusim orožje";
            case CHAT: return mate == null ? "kramljam" : "kramljam z " + mate.getName();
            case STUDY: return "ogledujem si zidovje";
            case EAT: return "jem";
            case REST: return "počivam";
            case SLEEP: return "spim";
            default: return "imam mir";
        }
    }

    /** Somebody wants him: on his feet. */
    void end(Mind m) {
        clear(m);
        up(m);
        nap = 0;
        if (does != Does.LOOK) { does = Does.LOOK; m.body.halt(); }
        to = face = null;
        men.clear();
        mate = null;
        left = 40 + m.npc.getRNG().nextInt(60);
    }
    /** Whether his hands are busy with something else than his weapon. */
    boolean hands() { return there && (does == Does.STUDY || does == Does.EAT || does == Does.SLEEP || does == Does.CHAT && bare); }
    boolean asleep() { return does == Does.SLEEP && there; }
    private boolean bare;
    /** Whom he stands with. */
    private EntityLivingBase mate;
    private final int[] last = new int[Does.values().length];
    /** The food goes away before he does anything else. */
    private void clear(Mind m) { if (does == Does.EAT && there && m.npc.getHeldItemMainhand().getItem() instanceof net.minecraft.item.ItemFood) { m.hands.hold(ItemStack.EMPTY); } }
    void up(Mind m) { if (sits || posed) { sits = false; pose(m, 0); } }
    private void pose(Mind m, int n) { posed = n != 0; m.npc.ais.animationType = n; if (m.npc.currentAnimation != n) { m.npc.setCurrentAnimation(n); m.npc.updateHitbox(); } }

    void tick(Mind m) {
        World w = m.npc.world;
        if (p.bed != null) {
            BlockPos b = p.bed;
            p.bed = null;
            clear(m);
            m.body.halt();
            double a = Math.toRadians(p.bedYaw + 90);
            m.npc.setPositionAndUpdate(b.getX() + 0.5 - Math.cos(a) * 0.35, b.getY() + 0.5625, b.getZ() + 0.5 - Math.sin(a) * 0.35);
            // The same angles as for a player in a bed: south 90, west 0, north 270, east 180.
            m.npc.ais.orientation = (int) (450 - p.bedYaw) % 360;
            m.npc.updateClient = true;
            does = Does.SLEEP; to = face = null; there = sits = true; step = 0; nap = m.npc.ticksExisted + 3600; left = 200;
        }
        if (to != null && !there) {
            up(m);
            m.body.easy();
            Body.Way r = m.body.near(to, does == Does.INSPECT || does == Does.FIRE ? 1 : 0);
            if (r == Body.Way.MOVING) { return; }
            if (r == Body.Way.FAILED && m.npc.getDistanceSqToCenter(to) > 9) { choose(m); return; }
            there = true;
            step = 0;
        }
        if (left-- <= 0) { if (does == Does.INSPECT && next(m)) { return; } choose(m); return; }
        step++;
        switch (does) {
            case INSPECT: inspect(m); break;
            case DRILL: drill(m); break;
            case WHET: whet(m, w); break;
            case CHAT: chat(m); break;
            case STUDY: study(m); break;
            case EAT: eat(m, w); break;
            case REST: if (step == 1) { pose(m, 1); } about(m); break;
            case SLEEP: if (step == 1) { m.hands.hold(ItemStack.EMPTY); pose(m, 2); } if (w.isDaytime() && w.getWorldTime() % 24000 < 12000 && m.npc.ticksExisted > nap) { left = 0; } else if (left < 20) { left = 200; } break;
            case FIRE:
                if (sits && step == 1) { pose(m, 1); }
                if (face != null && step % 160 < 110) { m.hands.look(face); } else { about(m); }
                break;
            case VIEW:
                if (step % 50 == 1) { double a = phase++ * 0.7 + m.npc.getEntityId(); lx = m.npc.posX + Math.cos(a) * 30; lz = m.npc.posZ + Math.sin(a) * 30; ly = m.npc.posY - 3; }
                m.hands.look(lx, ly, lz);
                break;
            default: about(m);
        }
    }

    // ---- what next

    private void choose(Mind m) {
        clear(m);
        up(m);
        m.body.halt();
        was = does;
        to = face = null;
        there = false;
        step = 0;
        men.clear();
        java.util.Random r = m.npc.getRNG();
        boolean night = m.night(), armed = m.pack.weapon() >= 0;
        if (m.npc.ticksExisted - looked > 1200) { looked = m.npc.ticksExisted; around(m); }
        mate = null;
        bare = false;
        // Nobody stands about in the rain for his pleasure.
        if (m.npc.world.isRainingAt(m.feet().up()) && r.nextInt(5) > 0) { BlockPos q = roof(m); if (q != null) { to = q; does = Does.LOOK; left = 300 + r.nextInt(300); return; } }
        // One thing after another, with a rest between.
        if (calm(m) && was != Does.LOOK && r.nextInt(4) > 0) { does = Does.LOOK; there = true; left = 160 + r.nextInt(260); return; }
        int[] often = often(m, night);
        for (int i = 0; i < 9; i++) {
            int sum = 0;
            for (int k : often) { sum += k; }
            if (sum == 0) { break; }
            int k = r.nextInt(sum), n = 0;
            while (k >= often[n]) { k -= often[n++]; }
            Does d = Does.values()[n];
            if (d == was && d != Does.STROLL || !begin(m, d, r, night, armed)) { often[n] = 0; continue; }
            does = d;
            if (calm(m) && (d == Does.LOOK || d == Does.STROLL || d == Does.VIEW || d == Does.FIRE || d == Does.REST)) { left = left * 5 / 2; }
            last[n] = m.npc.ticksExisted;
            return;
        }
        does = Does.LOOK;
        there = true;
        left = 80 + r.nextInt(120);
    }

    private static boolean calm(Mind m) { return m.role().temper == 0; }

    private int[] often(Mind m, boolean night) {
        java.util.Map<String, Integer> own = Puppet.voices == null ? null : Puppet.voices.pastimes(m.role().soul);
        int[] l = USUAL.clone();
        long hour = m.npc.world.getWorldTime() % 24000;
        for (Does d : Does.values()) {
            int n = d.ordinal();
            Integer k = own == null ? null : own.get(d.name().toLowerCase(java.util.Locale.ROOT));
            if (k != null) { l[n] = k; }
            if (d == Does.DRILL && calm(m)) { l[n] /= 2; }
            if (night) { l[n] = d == Does.FIRE ? l[n] * 3 : d == Does.DRILL || d == Does.STUDY || d == Does.VIEW ? l[n] / 4 : l[n]; if (d == Does.SLEEP && hour > 15000 && hour < 22500 && k == null) { l[n] = 40; } }
            else if (d == Does.SLEEP) { l[n] = 0; }
            // Exercises and meals have their time; and not everybody does the same at once.
            if ((d == Does.DRILL || d == Does.WHET || d == Does.EAT || d == Does.STUDY) && last[n] > 0 && m.npc.ticksExisted - last[n] < 5000) { l[n] = 0; }
            if (d != Does.LOOK && d != Does.STROLL && d != Does.FIRE && d != Does.CHAT && d != Does.SLEEP) { for (Puppet q : Puppet.all()) { if (q != p && q.leisure.does == d && q.npc().world == m.npc.world && q.npc().getDistanceSq(m.npc) < 30 * 30) { l[n] = 0; } } }
        }
        return l;
    }

    /** The nearest dry place under a roof. */
    private BlockPos roof(Mind m) {
        World w = m.npc.world;
        java.util.Random r = m.npc.getRNG();
        BlockPos best = null;
        for (int i = 0; i < 60; i++) {
            BlockPos q = Places.stand(w, m.feet().add(r.nextInt(2 * p.range + 1) - p.range, r.nextInt(5) - 2, r.nextInt(2 * p.range + 1) - p.range), 1);
            if (q != null && !w.canSeeSky(q.up()) && w.getBlockState(q).getMaterial() == net.minecraft.block.material.Material.AIR && (best == null || q.distanceSq(m.feet()) < best.distanceSq(m.feet()))) { best = q; }
        }
        return best;
    }

    /** Somebody comes to him for a chat: he stays and turns to him. */
    private boolean joins(Mind m, EntityLivingBase who) {
        if (!p.idle() || p.way != Serve.Way.FREE || does == Does.CHAT || does == Does.SLEEP || !p.errands.isEmpty()) { return false; }
        up(m);
        m.body.halt();
        to = null; there = true; step = 0; left = 1200; does = Does.CHAT; mate = who; bare = false;
        return true;
    }

    private boolean begin(Mind m, Does d, java.util.Random r, boolean night, boolean armed) {
        World w = m.npc.world;
        switch (d) {
            case LOOK: there = true; left = 80 + r.nextInt(160); return true;
            case STROLL: to = spot(m, p.post, 5, p.range); left = 40 + r.nextInt(110); return to != null;
            case VIEW: {
                BlockPos top = null;
                for (int i = 0; i < 24; i++) { BlockPos q = spot(m, p.post, 4, p.range); if (q != null && w.canSeeSky(q.up()) && (top == null || q.getY() > top.getY())) { top = q; } }
                if (top == null || top.getY() < m.npc.posY + 1) { return false; }
                to = top; left = 200 + r.nextInt(200);
                return true;
            }
            case FIRE: {
                if (fire == null || !burns(w, fire)) { return false; }
                BlockPos s = beside(m, fire, 2.2, 3.4);
                if (s == null) { return false; }
                to = s; face = fire; sits = night || r.nextInt(3) > 0;
                left = (night ? 900 : 300) + r.nextInt(600);
                return true;
            }
            case INSPECT: {
                for (EntityNPCInterface n : m.puppet().men(p.range + 14)) { if (!n.isAttacking() && n.getAttackTarget() == null) { men.add(n); } }
                if (men.isEmpty()) { return false; }
                // The first one anywhere, then always the nearest to the last: along the rank.
                EntityNPCInterface one = men.get(r.nextInt(men.size()));
                men.sort(java.util.Comparator.comparingDouble(e -> e.getDistanceSq(one)));
                while (men.size() > 3 + r.nextInt(4)) { men.remove(men.size() - 1); }
                return next(m);
            }
            case CHAT: {
                List<EntityLivingBase> l = new ArrayList<EntityLivingBase>();
                for (EntityNPCInterface n : m.puppet().men(p.range + 8)) { if (!n.isAttacking() && n.getAttackTarget() == null && !n.isRiding()) { l.add(n); } }
                while (l.size() > 3) { l.remove(r.nextInt(l.size())); }
                for (Puppet q : Puppet.all()) { if (q != p && q.npc().world == w && q.npc().getDistanceSq(m.npc) < 30 * 30 && q.idle() && q.way == Serve.Way.FREE && q.leisure.does != Does.CHAT && q.leisure.does != Does.SLEEP) { l.add(q.npc()); l.add(q.npc()); } }
                if (l.isEmpty()) { return false; }
                mate = l.get(r.nextInt(l.size()));
                to = beside(m, new BlockPos(mate), 1.6, 2.7);
                left = 300 + r.nextInt(500); bare = false;
                if (to == null) { return false; }
                // The other one sees him coming and waits.
                Mind o = Teams.mind((EntityNPCInterface) mate);
                return o == null || o.puppet().leisure.joins(o, m.npc);
            }
            case STUDY: {
                Vec3d eye = new Vec3d(m.npc.posX, m.npc.posY + 1.6, m.npc.posZ);
                for (int i = 0; i < 16; i++) {
                    double a = r.nextDouble() * Math.PI * 2;
                    Vec3d dir = new Vec3d(Math.cos(a), 0, Math.sin(a));
                    RayTraceResult h = w.rayTraceBlocks(eye, eye.add(dir.scale(22)), false, true, false);
                    if (h == null || h.typeOfHit != RayTraceResult.Type.BLOCK || h.sideHit.getAxis() == net.minecraft.util.EnumFacing.Axis.Y || !built(w, h.getBlockPos()) || !built(w, h.getBlockPos().up(2))) { continue; }
                    BlockPos q = h.getBlockPos().offset(h.sideHit, 4), s = Places.stand(w, new BlockPos(q.getX(), m.npc.posY, q.getZ()), 2);
                    if (s == null) { continue; }
                    to = s; face = h.getBlockPos(); lx = h.sideHit.getFrontOffsetX(); lz = h.sideHit.getFrontOffsetZ();
                    left = 260 + r.nextInt(300);
                    return true;
                }
                return false;
            }
            case EAT:
                if (m.pack.bestSlot(s -> s.getItem() instanceof net.minecraft.item.ItemFood, s -> 1) < 0) { return false; }
                there = true; sits = m.npc.onGround; left = 170;
                return true;
            case REST: to = spot(m, p.post, 3, Math.min(14, p.range)); sits = true; left = 300 + r.nextInt(500); return to != null;
            case SLEEP: {
                // Not under the eyes of whoever may want him.
                if (w.getClosestPlayerToEntity(m.npc, 12) != null) { return false; }
                BlockPos q = roof(m);
                if (q == null && fire != null && burns(w, fire)) { q = beside(m, fire, 2.2, 3.4); }
                if (q == null) { return false; }
                to = q; sits = true; left = 2400;
                return true;
            }
            case DRILL: {
                if (!armed) { return false; }
                if (dummy != null && target(w, dummy)) { to = beside(m, dummy, 1.6, 2.4); face = dummy; }
                if (to == null) { face = null; to = spot(m, p.post, 4, p.range); lx = r.nextDouble() * 360; }
                left = 160 + r.nextInt(160);
                return to != null;
            }
            default:
                if (!armed) { return false; }
                there = true; sits = m.npc.onGround; left = 200 + r.nextInt(160);
                return true;
        }
    }

    /** Fire and practice dummies near his place. */
    private void around(Mind m) {
        World w = m.npc.world;
        fire = dummy = null;
        double lowFire = 1e9, lowDummy = 1e9;
        int r = Math.min(24, p.range);
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (int x = -r; x <= r; x++) { for (int z = -r; z <= r; z++) {
            q.setPos(p.post.getX() + x, p.post.getY(), p.post.getZ() + z);
            if (!w.isBlockLoaded(q)) { continue; }
            for (int y = -4; y <= 5; y++) {
                q.setY(p.post.getY() + y);
                Block b = w.getBlockState(q).getBlock();
                if (b == Blocks.AIR) { continue; }
                double d = x * x + z * z;
                if (d < lowFire && burns(w, q)) { lowFire = d; fire = q.toImmutable(); }
                if (d < lowDummy && target(w, q)) { lowDummy = d; dummy = q.toImmutable(); }
            }
        } }
        for (EntityArmorStand a : w.getEntitiesWithinAABB(EntityArmorStand.class, new AxisAlignedBB(p.post).grow(r, 5, r))) { double d = a.getDistanceSq(p.post); if (d < lowDummy) { lowDummy = d; dummy = new BlockPos(a); } }
    }
    private static boolean burns(World w, BlockPos q) { Block b = w.getBlockState(q).getBlock(); return b == Blocks.FIRE || b.getRegistryName() != null && b.getRegistryName().getResourcePath().equals("slave_campfire"); }
    /** Hay or a pumpkin on a post, as people put up to strike at; not a stack in a field. */
    private static boolean target(World w, BlockPos q) {
        Block b = w.getBlockState(q).getBlock();
        if (b instanceof BlockHay || b instanceof BlockPumpkin) { return w.getBlockState(q.down()).getBlock() instanceof net.minecraft.block.BlockFence || w.getBlockState(q.down(2)).getBlock() instanceof net.minecraft.block.BlockFence; }
        return b == Blocks.AIR && !w.getEntitiesWithinAABB(EntityArmorStand.class, new AxisAlignedBB(q)).isEmpty();
    }

    private static BlockPos spot(Mind m, BlockPos c, int near, int far) {
        java.util.Random r = m.npc.getRNG();
        World w = m.npc.world;
        for (int i = 0; i < 12; i++) {
            double a = r.nextDouble() * Math.PI * 2, d = near + r.nextDouble() * Math.max(1, far - near);
            BlockPos q = new BlockPos(c.getX() + Math.cos(a) * d, m.npc.posY, c.getZ() + Math.sin(a) * d);
            if (!w.isBlockLoaded(q) || q.distanceSq(m.npc.posX, m.npc.posY, m.npc.posZ) < 9) { continue; }
            // Under the sky on the ground; in a house on the floor he stands on.
            BlockPos s = w.canSeeSky(m.feet().up()) ? Places.surface(w, q.getX(), q.getZ()) : Places.stand(w, q, 2);
            if (s != null && Places.stands(w, s) && !w.getBlockState(s).getMaterial().isLiquid() && !w.getBlockState(s.down()).getMaterial().isLiquid() && Math.abs(s.getY() - c.getY()) < 10 && w.getBlockState(s.down()).getBlock() != Blocks.FARMLAND) { return s; }
        }
        return null;
    }
    /** A free place this far from something, on the side he comes from. */
    private static BlockPos beside(Mind m, BlockPos c, double near, double far) {
        BlockPos best = null;
        double low = 1e9;
        int r = (int) Math.ceil(far);
        for (BlockPos q : BlockPos.getAllInBox(c.add(-r, -2, -r), c.add(r, 2, r))) {
            double x = q.getX() - c.getX(), z = q.getZ() - c.getZ(), d = Math.sqrt(x * x + z * z), k = q.distanceSq(m.npc.posX, m.npc.posY, m.npc.posZ) + m.npc.getRNG().nextInt(60);
            if (d < near || d > far || k >= low || !Places.stands(m.npc.world, q) || !m.npc.world.getEntitiesWithinAABB(EntityLivingBase.class, new AxisAlignedBB(q).shrink(0.1), e -> e != m.npc).isEmpty()) { continue; }
            low = k; best = q.toImmutable();
        }
        return best;
    }

    // ---- doing it

    /** On to the next man of the rank; he stands before him, not on his feet. */
    private boolean next(Mind m) {
        while (!men.isEmpty()) {
            EntityNPCInterface n = men.get(0);
            if (!n.isEntityAlive() || n.world != m.npc.world || n.getAttackTarget() != null) { men.remove(0); continue; }
            double a = Math.toRadians(n.rotationYawHead);
            to = Places.stand(m.npc.world, new BlockPos(n.posX - Math.sin(a) * 1.9, n.posY, n.posZ + Math.cos(a) * 1.9), 1);
            if (to == null) { men.remove(0); continue; }
            there = false; step = 0;
            left = 50 + m.npc.getRNG().nextInt(70);
            return true;
        }
        return false;
    }
    private void inspect(Mind m) {
        if (men.isEmpty()) { left = 0; return; }
        EntityNPCInterface n = men.get(0);
        // From the helmet down to the boots and up again.
        double h = step < 18 ? n.getEyeHeight() : step < 40 ? 0.9 : step < 55 ? 0.1 : n.getEyeHeight();
        m.hands.look(n.posX, n.posY + h, n.posZ);
        n.getLookHelper().setLookPosition(m.npc.posX, m.npc.posY + m.npc.getEyeHeight(), m.npc.posZ, 30, 30);
        if (step == 42 && m.npc.getRNG().nextInt(3) > 0) { m.npc.swingArm(EnumHand.MAIN_HAND); }
        if (left <= 1) { men.remove(0); }
    }

    /** Three blows, a step back, a breath, and again. */
    private void drill(Mind m) {
        int t = step % 62;
        if (face != null) { m.hands.look(face.getX() + 0.5, face.getY() + 0.4, face.getZ() + 0.5); }
        else { double a = Math.toRadians(lx + (step / 62) * 75); m.hands.look(m.npc.posX + Math.cos(a) * 6, m.npc.posY + 1.5, m.npc.posZ + Math.sin(a) * 6); }
        if (t == 4 || t == 16 || t == 28) {
            m.npc.swingArm(EnumHand.MAIN_HAND);
            m.npc.world.playSound(null, m.npc.posX, m.npc.posY, m.npc.posZ, t == 28 ? SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP : SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, SoundCategory.NEUTRAL, 0.5F, 0.85F + m.npc.getRNG().nextFloat() * 0.25F);
            if (face != null) { chips(m, face); }
        }
        if (t > 34 && t < 41 && safe(m, -1)) { m.body.keys(-1, 0, false); }
        if (t > 52 && t < 59 && safe(m, 1)) { m.body.keys(1, 0, false); }
    }
    private static boolean safe(Mind m, int way) {
        double a = Math.toRadians(m.npc.rotationYaw);
        BlockPos q = new BlockPos(m.npc.posX - Math.sin(a) * way * 1.2, m.npc.posY + 0.1, m.npc.posZ + Math.cos(a) * way * 1.2);
        return Places.stands(m.npc.world, q);
    }
    private static void chips(Mind m, BlockPos f) {
        Block b = m.npc.world.getBlockState(f).getBlock();
        if (b == Blocks.AIR) { b = Blocks.PLANKS; }
        ((WorldServer) m.npc.world).spawnParticle(EnumParticleTypes.BLOCK_CRACK, f.getX() + 0.5, f.getY() + 0.6, f.getZ() + 0.5, 8, 0.25, 0.25, 0.25, 0.02, Block.getStateId(b.getDefaultState()));
        m.npc.world.playSound(null, f, b.getSoundType().getHitSound(), SoundCategory.NEUTRAL, 0.6F, 0.8F);
    }

    private static boolean built(World w, BlockPos q) {
        net.minecraft.block.state.IBlockState s = w.getBlockState(q);
        Block b = s.getBlock();
        if (s.getMaterial() == net.minecraft.block.material.Material.WOOD) { return !b.isWood(w, q); }
        return s.getMaterial() == net.minecraft.block.material.Material.ROCK && b != Blocks.STONE && b != Blocks.BEDROCK && b != Blocks.SANDSTONE && !(b instanceof net.minecraft.block.BlockOre);
    }

    private boolean comes() { Mind o = mate instanceof EntityNPCInterface ? Teams.mind((EntityNPCInterface) mate) : null; return o != null && o.puppet().leisure.does == Does.CHAT && o.puppet().leisure.mate == p.npc() && !o.puppet().leisure.there; }
    /** Two stand together: they look at each other, one speaks with his hands, the other nods, and now and then both look at something. */
    private void chat(Mind m) {
        if (mate == null || !mate.isEntityAlive() || mate.world != m.npc.world || mate.getDistanceSq(m.npc) > 36 && !comes()) { left = 0; return; }
        if (mate.getDistanceSq(m.npc) > 16 && comes()) { m.hands.look(mate.posX, mate.posY + mate.getEyeHeight(), mate.posZ); step = 0; return; }
        Mind o = mate instanceof EntityNPCInterface ? Teams.mind((EntityNPCInterface) mate) : null;
        if (o != null && step > 5 && o.puppet().leisure.mate != m.npc) { left = 0; return; }
        int t = (step + (o != null && m.npc.getEntityId() > mate.getEntityId() ? 90 : 0)) % 180;
        boolean speaks = t < 90;
        if (step % 540 > 480) { double a = m.npc.ticksExisted / 540 * 2.4; m.hands.look(m.npc.posX + Math.cos(a) * 20, m.npc.posY + 1, m.npc.posZ + Math.sin(a) * 20); }
        else { m.hands.look(mate.posX, mate.posY + mate.getEyeHeight() - (!speaks && t % 45 < 7 ? 0.7 : 0), mate.posZ); }
        if (speaks && (calm(m) ? t == 30 && m.npc.getRNG().nextInt(3) == 0 : t == 12 || t == 50 && m.npc.getRNG().nextInt(2) == 0)) { m.npc.swingArm(m.npc.getRNG().nextInt(3) == 0 ? EnumHand.OFF_HAND : EnumHand.MAIN_HAND); }
        if (o == null && mate instanceof EntityNPCInterface) {
            EntityNPCInterface n = (EntityNPCInterface) mate;
            n.getLookHelper().setLookPosition(m.npc.posX, m.npc.posY + m.npc.getEyeHeight() - (speaks && t % 45 < 7 ? 0.7 : 0), m.npc.posZ, 30, 30);
            if (!speaks && t == 110) { n.swingArm(EnumHand.MAIN_HAND); }
        }
    }

    /** Along the wall and up to its top, as builders and commanders look at one; then a step nearer and a knock on it. */
    private void study(Mind m) {
        if (step == 1) { m.hands.hold(ItemStack.EMPTY); }
        int t = step % 240;
        double along = t < 120 ? Math.sin(t / 120.0 * Math.PI * 2) * 5 : 0, up = t < 120 ? 1 : t < 190 ? (t - 120) / 70.0 * 6 : 0.5;
        m.hands.look(face.getX() + 0.5 + lz * along, face.getY() + up, face.getZ() + 0.5 + lx * along);
        if (t > 196 && t < 212 && m.npc.getDistanceSqToCenter(face) > 5) { m.body.keys(1, 0, false); }
        if (t == 220 || t == 230) {
            m.npc.swingArm(EnumHand.MAIN_HAND);
            if (m.npc.getDistanceSqToCenter(face) < 7) { m.npc.world.playSound(null, face, m.npc.world.getBlockState(face).getBlock().getSoundType().getHitSound(), SoundCategory.NEUTRAL, 0.5F, 0.9F); }
        }
    }

    /** A bite, a look round, another bite; it is taken from nothing he has. */
    private void eat(Mind m, World w) {
        if (step == 1) { pose(m, 1); int i = m.pack.bestSlot(s -> s.getItem() instanceof net.minecraft.item.ItemFood, s -> 1); if (i < 0) { left = 0; return; } m.hands.hold(m.pack.getStackInSlot(i)); }
        about(m);
        ItemStack s = m.npc.getHeldItemMainhand();
        if (step % 60 < 32 && step % 4 == 0 && !s.isEmpty()) {
            double a = Math.toRadians(m.npc.rotationYawHead);
            w.playSound(null, m.npc.posX, m.npc.posY, m.npc.posZ, SoundEvents.ENTITY_GENERIC_EAT, SoundCategory.NEUTRAL, 0.45F, 0.9F + m.npc.getRNG().nextFloat() * 0.2F);
            ((WorldServer) w).spawnParticle(EnumParticleTypes.ITEM_CRACK, m.npc.posX - Math.sin(a) * 0.35, m.npc.posY + 0.95, m.npc.posZ + Math.cos(a) * 0.35, 3, 0.05, 0.05, 0.05, 0.03, net.minecraft.item.Item.getIdFromItem(s.getItem()), s.getMetadata());
            if (step % 12 == 0) { m.npc.swingArm(EnumHand.MAIN_HAND); }
        }
        if (left <= 1) { m.hands.hold(ItemStack.EMPTY); }
    }

    /** Sits with the blade over his knees. */
    private void whet(Mind m, World w) {
        if (step == 1 && sits) { pose(m, 1); }
        double a = Math.toRadians(m.npc.rotationYaw), x = m.npc.posX - Math.sin(a) * 0.6, z = m.npc.posZ + Math.cos(a) * 0.6;
        m.hands.look(x, m.npc.posY + 0.3, z);
        if (step > 20 && step % 24 < 16 && step % 8 == 0) {
            m.npc.swingArm(EnumHand.MAIN_HAND);
            w.playSound(null, m.npc.posX, m.npc.posY, m.npc.posZ, SoundEvents.ITEM_FLINTANDSTEEL_USE, SoundCategory.NEUTRAL, 0.35F, 0.55F + m.npc.getRNG().nextFloat() * 0.15F);
            ((WorldServer) w).spawnParticle(EnumParticleTypes.CRIT, x, m.npc.posY + 0.7, z, 3, 0.1, 0.05, 0.1, 0.12);
        }
    }

    /** His eyes go to whoever is near, then over the land. */
    private void about(Mind m) {
        int k = m.role().temper;
        if (--gaze <= 0 || step == 1) {
            java.util.Random r = m.npc.getRNG();
            // At rest the eyes stay on a thing for a while.
            gaze = k == 0 ? 130 + r.nextInt(190) : k == 1 ? 70 + r.nextInt(100) : 45;
            Entity e = null;
            if (r.nextInt(3) > 0) {
                List<EntityLivingBase> l = m.npc.world.getEntitiesWithinAABB(EntityLivingBase.class, m.npc.getEntityBoundingBox().grow(10, 4, 10), x -> x != m.npc && (x instanceof EntityPlayer && !((EntityPlayer) x).isSpectator() && !noppes.npcs.rework.village.Villages.blind(m.npc, x) || x instanceof EntityNPCInterface || x instanceof EntityAnimal));
                for (EntityLivingBase x : l) { if (x instanceof EntityPlayer && r.nextInt(2) == 0) { e = x; } }
                if (e == null && !l.isEmpty()) { e = l.get(r.nextInt(l.size())); }
            }
            eyes = e;
            // Mostly before him and only now and then behind his back.
            double a = k > 1 || r.nextInt(6) == 0 ? r.nextDouble() * Math.PI * 2 : Math.toRadians(m.npc.rotationYaw + 90 + r.nextGaussian() * 35);
            lx = m.npc.posX + Math.cos(a) * 9; lz = m.npc.posZ + Math.sin(a) * 9; ly = m.npc.posY + 0.8 + r.nextDouble() * 1.4;
        }
        if (eyes != null && eyes.isEntityAlive()) { m.hands.look(eyes.posX, eyes.posY + eyes.getEyeHeight(), eyes.posZ); } else { m.hands.look(lx, ly, lz); }
    }
    private Entity eyes;
    private int gaze;
}
