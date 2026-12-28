package noppes.npcs.rework.staffs;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.EnderTeleportEvent;

/** M44: the storm in the bronze staff. */
public final class StormSpells {
    private StormSpells() { }
    private static double soaked(EntityLivingBase e) { return e.isWet() ? 1.25 : 1; }

    public static final class Spark extends Act {
        Spark(EntityLivingBase by, ItemStack s, Staffs.Aim a) {
            super(by, Spell.SPARK, s, a);
            if (meant != null && a.at.distanceTo(a.eye) > 19) { meant = null; }
            Vec3d end = meant != null ? a.at : a.eye.distanceTo(a.at) < 18 ? a.at : a.eye.add(a.dir.scale(18));
            open(hand(by), end, 0, meant == null ? null : Collections.singletonList(meant));
            if (meant != null) { hurt(meant, spell.harm * soaked(meant), a.dir, 0.15, 0.05); slow(meant, 8, 3); }
            sound(a.eye, SoundEvents.ENTITY_LIGHTNING_IMPACT, 0.35, 2); sound(a.eye, SoundEvents.ENTITY_FIREWORK_TWINKLE, 0.6, 1.8);
        }
        @Override boolean tick() { return false; }
    }

    public static final class Clap extends Act {
        public static final double R = 5.5;
        Clap(EntityLivingBase by, ItemStack s, Staffs.Aim a) {
            super(by, Spell.CLAP, s, null);
            Vec3d at = by.getPositionVector();
            open(at, at, 0, null);
            blast(at, R, spell.harm, spell.harm * 0.8, 1.35, 0.42);
            for (EntityLivingBase e : foes(at.addVector(0, 0.8, 0), R)) { slow(e, 30, 1); }
            for (Entity e : w.getEntitiesWithinAABBExcludingEntity(by, by.getEntityBoundingBox().grow(R))) {
                if (!Casts.shot(e) || Casts.owner(e) == by) { continue; }
                Vec3d v = e.getPositionVector().subtract(Staffs.middle(by)).normalize();
                e.motionX = v.x * 1.4; e.motionY = v.y * 0.6 + 0.2; e.motionZ = v.z * 1.4; e.velocityChanged = true;
                if (e instanceof EntityArrow) { ((EntityArrow) e).shootingEntity = by; }
            }
            sound(at, SoundEvents.ENTITY_LIGHTNING_THUNDER, 0.8, 1.5); sound(at, SoundEvents.ENTITY_GENERIC_EXPLODE, 0.6, 1.5);
        }
        @Override boolean tick() { return false; }
    }

    public static final class Rod extends Act {
        public static final int LIFE = 210;
        public static final double R = 8.5, HIGH = 2.55;
        private final Vec3d at, tip;

        Rod(EntityLivingBase by, ItemStack s, Staffs.Aim a) {
            super(by, Spell.ROD, s, a);
            at = floor(by, a, 18); tip = at.addVector(0, HIGH, 0);
            meant = null;
            for (Cast c : Staffs.casts()) { if (c.by == by && c instanceof Rod) { c.age = 100000; ((Rod) c).say(END, at, null, null, 0); } }
            open(at, at, LIFE, null);
            sound(at, SoundEvents.BLOCK_ANVIL_LAND, 0.5, 1.3);
        }
        @Override boolean tick() {
            if (age >= 12 && age % 16 == 0) {
                int n = 0;
                for (EntityLivingBase e : Staffs.foes(this, tip, R, 1)) {
                    say(HIT, Staffs.middle(e), null, e, n);
                    hurt(e, spell.harm * soaked(e), Staffs.middle(e).subtract(tip), 0.08, 0.04); slow(e, 10, 2);
                    if (++n >= 2) { break; }
                }
                if (n > 0) { sound(tip, SoundEvents.ENTITY_LIGHTNING_IMPACT, 0.45, 1.8); } else if (age % 48 == 0) { sound(tip, SoundEvents.ENTITY_FIREWORK_TWINKLE, 0.25, 1.4); }
            }
            return age < LIFE;
        }
    }

    static Cast stride(EntityLivingBase by, ItemStack s, Staffs.Aim a) { Vec3d to = Casts.step(by, Stride.FAR); return to == null ? null : new Stride(by, s, to); }
    public static final class Stride extends Act {
        public static final double FAR = 20;
        Stride(EntityLivingBase by, ItemStack s, Vec3d to) {
            super(by, Spell.STRIDE, s, null);
            Vec3d from = by.getPositionVector(), up = new Vec3d(0, by.height * 0.5, 0);
            EnderTeleportEvent ev = new EnderTeleportEvent(by, to.x, to.y, to.z, 0);
            if (MinecraftForge.EVENT_BUS.post(ev)) { return; }
            to = new Vec3d(ev.getTargetX(), ev.getTargetY(), ev.getTargetZ());
            List<EntityLivingBase> l = along(from.add(up), to.add(up), 1.9);
            open(from, to, 0, l.size() > 12 ? new ArrayList<EntityLivingBase>(l.subList(0, 12)) : l);
            if (by.isRiding()) { by.dismountRidingEntity(); }
            by.setPositionAndUpdate(to.x, to.y, to.z);
            by.fallDistance = 0;
            for (EntityLivingBase e : l) { hurt(e, spell.harm * soaked(e), to.subtract(from), 0.2, 0.3); slow(e, 25, 3); }
            sound(from, SoundEvents.ENTITY_LIGHTNING_IMPACT, 0.9, 1.3); sound(to, SoundEvents.ENTITY_LIGHTNING_THUNDER, 0.9, 1.6); sound(to, SoundEvents.ENTITY_LIGHTNING_IMPACT, 0.9, 1);
        }
        @Override boolean tick() { return false; }
    }

    public static final class Cloud extends Act {
        public static final int GATHERS = 26, LIFE = 186;
        public static final double R = 9;
        private final Vec3d at;
        private final double high;

        Cloud(EntityLivingBase by, ItemStack s, Staffs.Aim a) {
            super(by, Spell.CLOUD, s, a);
            at = floor(by, a, 36);
            high = room(at, 10);
            open(at, at.addVector(0, high, 0), LIFE, null);
            sound(at.addVector(0, high, 0), SoundEvents.ENTITY_LIGHTNING_THUNDER, 1.6, 0.6);
        }
        private void bolt(Vec3d q, double r, double much, int great) {
            say(HIT, q, null, null, great);
            for (EntityLivingBase e : foes(q.addVector(0, 0.8, 0), r)) { if (hurt(e, much * soaked(e), Staffs.middle(e).subtract(q), 0.15 + great * 0.3, 0.15 + great * 0.3)) { slow(e, 14, 3); } }
            sound(q, SoundEvents.ENTITY_LIGHTNING_IMPACT, great > 0 ? 1.8 : 0.9, great > 0 ? 0.7 : 1.2); if (great > 0 || w.rand.nextInt(3) == 0) { sound(q, SoundEvents.ENTITY_LIGHTNING_THUNDER, 1, great > 0 ? 0.7 : 1.1); }
        }
        @Override boolean tick() {
            if (age < GATHERS) { return true; }
            List<EntityLivingBase> l = foes(at.addVector(0, 1, 0), R);
            if (age == LIFE - 14) { bolt(l.isEmpty() ? at : l.get(0).getPositionVector(), 4.2, 14, 1); return true; }
            if (age < LIFE - 24 && (age - GATHERS) % 11 == 0) {
                Vec3d q;
                if (l.isEmpty()) { double u = w.rand.nextDouble() * 6.283, r = Math.sqrt(w.rand.nextDouble()) * R * 0.8, g = floorAt(at.x + Math.cos(u) * r, at.y + 2.5, at.z + Math.sin(u) * r, 7); q = new Vec3d(at.x + Math.cos(u) * r, Double.isNaN(g) ? at.y : g, at.z + Math.sin(u) * r); }
                else { q = l.get(w.rand.nextInt(l.size())).getPositionVector(); }
                bolt(q, 1.9, spell.harm, 0);
            }
            return age < LIFE;
        }
    }
}
