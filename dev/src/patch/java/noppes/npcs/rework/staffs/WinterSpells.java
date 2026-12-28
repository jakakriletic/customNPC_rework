package noppes.npcs.rework.staffs;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import noppes.npcs.rework.dragon.Frost;

/** M44: winter. */
public final class WinterSpells {
    private WinterSpells() { }

    public static final class Icicles extends Act.Shots {
        Icicles(EntityLivingBase by, ItemStack s, Staffs.Aim a) {
            super(by, Spell.ICICLES, s, a);
            fall = 0.018; life = 22; thick = 0.15; push = 0.05;
            open(hand(by), a.at, 5, null);
            Vec3d from = safeHand(by), d = a.at.subtract(from).normalize(), r = new Vec3d(-d.z, 0, d.x), u = r.crossProduct(d);
            for (int i = 0; i < 5; i++) { double k = (i - 2) * 0.10, l = i % 2 == 0 ? 0.03 : -0.02; shoot(from.add(r.scale((i - 2) * 0.12)), d.add(r.scale(k)).add(u.scale(l)).normalize().scale(1.75), null); }
            sound(from, SoundEvents.ENTITY_SNOWBALL_THROW, 0.8, 1.3); sound(from, SoundEvents.BLOCK_GLASS_PLACE, 0.6, 1.8);
        }
        @Override void hits(Shot s, EntityLivingBase e, Vec3d at) { super.hits(s, e, at); slow(e, 40, 1); sound(at, SoundEvents.BLOCK_GLASS_BREAK, 0.3, 1.9); }
    }

    public static final class Road extends Act {
        public static final int LIFE = 180, LIES = 110;
        private Vec3d last;
        private final List<Vec3d> way = new ArrayList<Vec3d>();
        private final List<Integer> laid = new ArrayList<Integer>();
        Road(EntityLivingBase by, ItemStack s, Staffs.Aim a) {
            super(by, Spell.ROAD, s, null);
            open(by.getPositionVector(), ahead(by), LIFE, null);
            effect(by, MobEffects.SPEED, LIFE, 2);
            sound(by.getPositionVector(), SoundEvents.BLOCK_SNOW_BREAK, 1, 0.8); sound(by.getPositionVector(), SoundEvents.BLOCK_GLASS_PLACE, 0.7, 1.5);
        }
        @Override boolean tick() {
            if (age < LIFE && by.isEntityAlive()) {
                Vec3d at = by.getPositionVector();
                if (!(by instanceof EntityPlayer) || ((EntityPlayer) by).canPlayerEdit(new BlockPos(at), EnumFacing.UP, stack)) {
                    // Water ahead of him is ice before he is there.
                    if (age % 2 == 0) { Frost.freezeWater(w, at.addVector(by.motionX * 3, -0.3, by.motionZ * 3), 2); }
                }
                if (by.isInWater() && !by.isSneaking()) { by.motionY = Math.max(by.motionY, 0.3); by.velocityChanged = true; }
                double g = floorAt(at.x, at.y + 0.4, at.z, 1.2);
                if (!Double.isNaN(g) && (last == null || last.distanceTo(at) > 0.7)) {
                    Vec3d q = new Vec3d(at.x, g, at.z);
                    say(MOVE, q, last == null ? ahead(by) : at.subtract(last), null, LIES);
                    last = at; way.add(q); laid.add(age);
                    if (way.size() % 2 == 0) { sound(q, SoundEvents.BLOCK_SNOW_STEP, 0.6, 1.5); sound(q, SoundEvents.BLOCK_GLASS_STEP, 0.4, 1.7); }
                }
            }
            if (age % 5 == 0) {
                for (int i = 0; i < way.size(); i++) {
                    if (age - laid.get(i) > LIES) { continue; }
                    for (EntityLivingBase e : foes(way.get(i).addVector(0, 0.8, 0), 1.7)) { if (flat(e, way.get(i)) < 1.1) { slow(e, 30, 3); double u = w.rand.nextDouble() * 6.283; if (e.onGround && w.rand.nextInt(3) == 0) { move(e, Math.cos(u) * 0.25, e.motionY, Math.sin(u) * 0.25); } } }
                }
            }
            return age < LIFE + LIES;
        }
    }

    public static final class Avalanche extends Act {
        public static final int LIFE = 26;
        public static final double SPEED = 0.85, HALF = 2.8;
        private Vec3d at;
        private final Vec3d d;
        private final Set<EntityLivingBase> under = new HashSet<EntityLivingBase>();
        Avalanche(EntityLivingBase by, ItemStack s, Staffs.Aim a) {
            super(by, Spell.AVALANCHE, s, a);
            Vec3d v = new Vec3d(a.at.x - by.posX, 0, a.at.z - by.posZ);
            d = v.lengthVector() < 0.5 ? ahead(by) : v.normalize();
            at = by.getPositionVector().add(d.scale(1.4));
            open(at, d, LIFE, null);
            sound(at, SoundEvents.BLOCK_SNOW_BREAK, 2, 0.5); sound(at, SoundEvents.ENTITY_GENERIC_EXPLODE, 0.6, 0.5);
        }
        @Override boolean tick() {
            Vec3d q = at.add(d.scale(SPEED));
            double g = floorAt(q.x, at.y + 2.2, q.z, 7);
            if (Double.isNaN(g)) { say(END, at, d, null, 0); return false; }
            at = new Vec3d(q.x, g, q.z);
            say(MOVE, at, d, null, 0);
            if (age % 3 == 0) { sound(at, SoundEvents.BLOCK_SNOW_BREAK, 1.8, 0.5); sound(at, SoundEvents.BLOCK_SNOW_STEP, 1.8, 0.5); }
            for (EntityLivingBase e : foes(at.addVector(0, 0.8, 0), HALF + 1.2)) {
                Vec3d p = e.getPositionVector().subtract(at);
                double f = p.dotProduct(d);
                if (Math.abs(p.dotProduct(side(d))) > HALF + e.width / 2 || f < -1.3 || f > 1.6) { continue; }
                if (under.add(e)) { hurt(e, spell.harm, d, 0, 0); effect(e, MobEffects.BLINDNESS, 30, 0); }
                move(e, d.x * SPEED * 0.95, 0.12, d.z * SPEED * 0.95);
                slow(e, 70, 2);
            }
            if (age < LIFE) { return true; }
            say(END, at, d, null, 0);
            return false;
        }
    }

    public static final class Crown extends Act {
        public static final double[] RINGS = {6.2, 4.6, 3};
        public static final int STEP = 6;
        private final Vec3d at;
        private final Set<EntityLivingBase> in = new HashSet<EntityLivingBase>();
        Crown(EntityLivingBase by, ItemStack s, Staffs.Aim a) { super(by, Spell.CROWN, s, a); at = floor(by, a, 28); open(at, at, STEP, null); }
        @Override boolean tick() {
            if (age % STEP != 0) { return true; }
            int k = age / STEP;
            if (k < RINGS.length) {
                sound(at, SoundEvents.BLOCK_GLASS_PLACE, 1.4, 0.5 + k * 0.15); sound(at, SoundEvents.BLOCK_GLASS_BREAK, 0.8, 0.6 + k * 0.15);
                for (EntityLivingBase e : foes(at.addVector(0, 0.8, 0), RINGS[0] + 0.8)) {
                    double f = flat(e, at);
                    if (Math.abs(f - RINGS[k]) < 1.1) { hurt(e, spell.harm, at.subtract(e.getPositionVector()), 0.42, 0.18); }
                }
                return true;
            }
            for (EntityLivingBase e : foes(at.addVector(0, 0.8, 0), 3.4)) { if (hurt(e, spell.harm * 3, null, 0, 0.1) && e.isEntityAlive() && !Frost.seize(by, e, 60)) { slow(e, 80, 2); } }
            sound(at, SoundEvents.BLOCK_GLASS_BREAK, 2, 0.5); sound(at, SoundEvents.ENTITY_ILLAGER_CAST_SPELL, 0.8, 1.6); sound(at, SoundEvents.ENTITY_GENERIC_EXPLODE, 0.6, 1.4);
            return false;
        }
    }

    public static final class Zero extends Act {
        public static final double R = 12;
        public static final int BREAKS = 74;
        private final Vec3d at;
        private final List<EntityLivingBase> still = new ArrayList<EntityLivingBase>();
        Zero(EntityLivingBase by, ItemStack s, Staffs.Aim a) {
            super(by, Spell.ZERO, s, null);
            at = by.getPositionVector();
            open(at, at, BREAKS, null);
            if (!(by instanceof EntityPlayer) || ((EntityPlayer) by).canPlayerEdit(new BlockPos(at), EnumFacing.UP, stack)) { Frost.freezeWater(w, at, 7); }
            sound(at, SoundEvents.ENTITY_ILLAGER_PREPARE_BLINDNESS, 1.4, 0.6); sound(at, SoundEvents.BLOCK_GLASS_PLACE, 2, 0.5);
        }
        @Override boolean tick() {
            if (age <= 14) {
                double r = Math.min(R, 1.5 + age * 0.75);
                for (EntityLivingBase e : foes(at.addVector(0, 1, 0), r)) {
                    if (still.contains(e)) { continue; }
                    still.add(e);
                    if (!hurt(e, 6, null, 0, 0) || !e.isEntityAlive()) { continue; }
                    if (!Frost.seize(by, e, BREAKS - age + 4)) { slow(e, BREAKS - age, 4); }
                    grip(e, BREAKS - age);
                }
                if (age % 3 == 0) { sound(at, SoundEvents.BLOCK_GLASS_PLACE, 1.2, 0.6 + age * 0.05); }
            }
            if (age == BREAKS - 16) { sound(at, SoundEvents.BLOCK_GLASS_HIT, 2, 0.5); }
            if (age < BREAKS) { return true; }
            loosen();
            say(END, at, null, null, still.size());
            for (EntityLivingBase e : still) { if (e.isEntityAlive() && e.getDistanceSq(at.x, at.y, at.z) < 400) { say(HIT, e.getPositionVector(), null, e, 0); hurt(e, spell.harm, Staffs.middle(e).subtract(at), 0.3, 0.2); } }
            sound(at, SoundEvents.BLOCK_GLASS_BREAK, 2.4, 0.5); sound(at, SoundEvents.BLOCK_GLASS_BREAK, 2, 0.9); sound(at, SoundEvents.ENTITY_LIGHTNING_IMPACT, 0.8, 1.8);
            return false;
        }
    }
}
