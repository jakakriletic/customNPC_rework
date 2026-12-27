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
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import noppes.npcs.entity.EntityNPCInterface;

/**
 * M30: what one with a soul does when nobody wants anything from him. He strolls about his place at an easy pace, looks at the land from the highest spot,
 * walks along his men and looks them over, practises with his weapon, whets it, and sits down at a fire. No thought of Claude is spent on any of it.
 */
final class Leisure {
    enum Does { LOOK, STROLL, VIEW, FIRE, INSPECT, DRILL, WHET }

    private final Puppet p;
    private Does does = Does.LOOK, was = Does.LOOK;
    private BlockPos to, face;
    private int left = 60, step, phase, looked = -9999;
    private boolean there, sits;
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
            default: return "imam mir";
        }
    }

    /** Somebody wants him: on his feet. */
    void end(Mind m) {
        up(m);
        if (does != Does.LOOK) { does = Does.LOOK; m.body.halt(); }
        to = face = null;
        men.clear();
        left = 40 + m.npc.getRNG().nextInt(60);
    }
    void up(Mind m) { if (sits) { sits = false; pose(m, 0); } }
    private static void pose(Mind m, int n) { m.npc.ais.animationType = n; if (m.npc.currentAnimation != n) { m.npc.setCurrentAnimation(n); m.npc.updateHitbox(); } }

    void tick(Mind m) {
        World w = m.npc.world;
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
        for (int i = 0; i < 8; i++) {
            int k = r.nextInt(100);
            Does d = k < 34 ? Does.STROLL : k < 48 ? Does.LOOK : k < (night ? 80 : 60) ? Does.FIRE : k < (night ? 88 : 76) ? Does.INSPECT : k < 88 ? Does.DRILL : k < 95 ? Does.WHET : Does.VIEW;
            if (d == was && d != Does.STROLL || !begin(m, d, r, night, armed)) { continue; }
            does = d;
            return;
        }
        does = Does.LOOK;
        there = true;
        left = 80 + r.nextInt(120);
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
        if (step % 45 == 1) {
            java.util.Random r = m.npc.getRNG();
            Entity e = null;
            if (r.nextInt(3) > 0) {
                List<EntityLivingBase> l = m.npc.world.getEntitiesWithinAABB(EntityLivingBase.class, m.npc.getEntityBoundingBox().grow(10, 4, 10), x -> x != m.npc && (x instanceof EntityPlayer && !((EntityPlayer) x).isSpectator() || x instanceof EntityNPCInterface || x instanceof EntityAnimal));
                for (EntityLivingBase x : l) { if (x instanceof EntityPlayer && r.nextInt(2) == 0) { e = x; } }
                if (e == null && !l.isEmpty()) { e = l.get(r.nextInt(l.size())); }
            }
            eyes = e;
            double a = r.nextDouble() * Math.PI * 2;
            lx = m.npc.posX + Math.cos(a) * 9; lz = m.npc.posZ + Math.sin(a) * 9; ly = m.npc.posY + 0.8 + r.nextDouble() * 1.4;
        }
        if (eyes != null && eyes.isEntityAlive()) { m.hands.look(eyes.posX, eyes.posY + eyes.getEyeHeight(), eyes.posZ); } else { m.hands.look(lx, ly, lz); }
    }
    private Entity eyes;
}
