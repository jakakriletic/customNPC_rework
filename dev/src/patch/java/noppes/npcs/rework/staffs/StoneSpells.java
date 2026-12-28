package noppes.npcs.rework.staffs;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;

/** M44: old stone. */
public final class StoneSpells {
    private StoneSpells() { }

    public static final class Skip extends Act.Shots {
        Skip(EntityLivingBase by, ItemStack s, Staffs.Aim a) {
            super(by, Spell.SKIP, s, a);
            fall = 0.05; thick = 0.28; push = 0.3; lift = 0.1; leaps = 4; through = 2; life = 70;
            open(hand(by), a.at, 1, null);
            shoot(1.45, 0, 0);
            sound(hand(by), SoundEvents.ENTITY_SNOWBALL_THROW, 0.8, 0.6);
        }
        @Override void hits(Shot s, EntityLivingBase e, Vec3d at) { super.hits(s, e, at); s.v = new Vec3d(s.v.x * 0.8, 0.32, s.v.z * 0.8); sound(at, SoundEvents.BLOCK_STONE_HIT, 1, 0.7); }
        @Override void leapt(Shot s) { sound(s.at, SoundEvents.BLOCK_STONE_HIT, 0.9, 1.1 + (4 - s.leaps) * 0.1); }
        @Override void lands(Shot s, net.minecraft.util.math.RayTraceResult r) { sound(s.at, SoundEvents.BLOCK_STONE_BREAK, 0.8, 1.1); }
    }

    public static final class Fangs extends Act {
        private double x, y, z;
        private final Vec3d d;
        private final Set<EntityLivingBase> bitten = new HashSet<EntityLivingBase>();

        Fangs(EntityLivingBase by, ItemStack s, Staffs.Aim a) {
            super(by, Spell.FANGS, s, a);
            Vec3d v = new Vec3d(a.at.x - by.posX, 0, a.at.z - by.posZ);
            d = v.lengthVector() < 0.5 ? ahead(by) : v.normalize();
            x = by.posX + d.x * 0.6; z = by.posZ + d.z * 0.6; y = by.posY;
            open(new Vec3d(x, y, z), d, 0, null);
        }
        @Override boolean tick() {
            if (age >= 11) { return false; }
            x += d.x * 1.05; z += d.z * 1.05;
            double g = floorAt(x, y + 1.6, z, 4.6);
            if (Double.isNaN(g)) { return false; }
            y = g;
            Vec3d at = new Vec3d(x, y, z);
            say(MOVE, at, d, null, age);
            sound(at, SoundEvents.BLOCK_STONE_BREAK, 0.9, 0.55 + age * 0.03);
            for (EntityLivingBase e : w.getEntitiesWithinAABB(EntityLivingBase.class, new AxisAlignedBB(x - 0.9, y - 0.5, z - 0.9, x + 0.9, y + 2, z + 0.9))) { if (!spares(e) && e.isEntityAlive() && e.canBeCollidedWith() && bitten.add(e)) { hurt(e, spell.harm, d, 0.1, 0.42); } }
            return true;
        }
    }

    /** Nobody hostile comes through it; what flies at him stops there. In the end it falls forward. */
    public static final class Bastion extends Act {
        public static final int LIFE = 170, FALLS = 11;
        public static final double HALF = 4.2, HIGH = 2.5;
        private final Vec3d at, d, s;

        Bastion(EntityLivingBase by, ItemStack st, Staffs.Aim a) {
            super(by, Spell.BASTION, st, a);
            d = ahead(by); s = side(d);
            Vec3d q = by.getPositionVector().add(d.scale(4.6));
            double g = floorAt(q.x, by.posY + 1.8, q.z, 5);
            at = new Vec3d(q.x, Double.isNaN(g) ? by.posY : g, q.z);
            open(at, d, LIFE, null);
            sound(at, SoundEvents.BLOCK_STONE_PLACE, 1.4, 0.5); sound(at, SoundEvents.ENTITY_IRONGOLEM_ATTACK, 0.8, 0.5);
        }
        /** How far before the wall; the wall bends a little round him. */
        private double before(Vec3d p) { double u = p.subtract(at).dotProduct(s); return p.subtract(at).dotProduct(d) + u * u * 0.07; }

        @Override boolean tick() {
            if (age < 4) { return true; }
            if (age >= LIFE) {
                if (age == LIFE) { say(END, at, d, null, 0); sound(at, SoundEvents.BLOCK_GRAVEL_BREAK, 1.4, 0.5); }
                if (age < LIFE + FALLS - 1) { return true; }
                Vec3d m = at.add(d.scale(2.2));
                for (EntityLivingBase e : foes(m, 5.5)) { Vec3d p = e.getPositionVector(); double f = p.subtract(at).dotProduct(d); if (f > -0.8 && f < HIGH + 1.4 && Math.abs(p.subtract(at).dotProduct(s)) < HALF + 0.6) { hurt(e, spell.harm, d, 0.5, 0.25); } }
                sound(m, SoundEvents.ENTITY_GENERIC_EXPLODE, 0.7, 0.7); sound(m, SoundEvents.BLOCK_STONE_BREAK, 1.6, 0.5);
                return false;
            }
            for (Entity e : w.getEntitiesWithinAABB(Entity.class, new AxisAlignedBB(at.x, at.y - 0.5, at.z, at.x, at.y + HIGH, at.z).grow(HALF + 2, 0, HALF + 2))) {
                Vec3d p = e.getPositionVector();
                if (Math.abs(p.subtract(at).dotProduct(s)) > HALF || p.y > at.y + HIGH) { continue; }
                double f = before(p);
                if (Casts.shot(e)) {
                    double n = before(p.addVector(e.motionX, e.motionY, e.motionZ));
                    Entity o = Casts.owner(e);
                    if (n > f || f < -0.3 || n > 0.4 || o != null && Staffs.friend(by, o)) { continue; }
                    say(HIT, p.add(d.scale(0.25 - f)), d, null, 0);
                    e.setDead();
                    sound(p, SoundEvents.BLOCK_STONE_HIT, 0.9, 0.8);
                } else if (e instanceof EntityLivingBase && Math.abs(f) < 0.75 && Staffs.foe(by, e)) {
                    double k = f >= 0 ? 0.24 : -0.24;
                    move((EntityLivingBase) e, d.x * k, Math.min(e.motionY, 0), d.z * k);
                }
            }
            return true;
        }
    }

    public static final class Fault extends Act {
        public static final int SHUTS = 46;
        public static final double LONG = 19, WIDE = 1.5;
        private final Vec3d at, d;
        private final List<EntityLivingBase> caught = new ArrayList<EntityLivingBase>();

        Fault(EntityLivingBase by, ItemStack s, Staffs.Aim a) {
            super(by, Spell.FAULT, s, a);
            Vec3d v = new Vec3d(a.at.x - by.posX, 0, a.at.z - by.posZ);
            d = v.lengthVector() < 0.5 ? ahead(by) : v.normalize();
            at = by.getPositionVector().add(d.scale(1.6));
            open(at, d, SHUTS, null);
            sound(at, SoundEvents.ENTITY_GENERIC_EXPLODE, 0.8, 0.5); sound(at, SoundEvents.BLOCK_GRAVEL_BREAK, 1.6, 0.5);
        }
        private boolean over(EntityLivingBase e) { Vec3d p = e.getPositionVector().subtract(at); double f = p.dotProduct(d), far = Math.min(LONG, (age + 1) * 2.1); return f > -0.6 && f < far && Math.abs(p.dotProduct(side(d))) < WIDE + e.width / 2; }
        @Override boolean tick() {
            Vec3d m = at.add(d.scale(LONG / 2));
            if (age < 10) {
                sound(at.add(d.scale(age * 2.1)), SoundEvents.BLOCK_STONE_BREAK, 1.3, 0.5);
                for (EntityLivingBase e : foes(m, LONG / 2 + 2)) {
                    if (caught.contains(e) || !over(e) || Math.abs(e.posY - at.y) > 4) { continue; }
                    caught.add(e);
                    if (hurt(e, spell.harm, null, 0, 0) && e.isEntityAlive()) { e.setFire(3); say(HIT, e.getPositionVector(), null, e, grip(e, SHUTS - age)); }
                }
            }
            if (age % 9 == 4 && age < SHUTS) { sound(m, SoundEvents.BLOCK_LAVA_POP, 1.2, 0.7); }
            if (age < SHUTS) { return true; }
            for (EntityLivingBase e : caught) { if (e.isEntityAlive() && e.getDistanceSq(m.x, m.y, m.z) < 200) { hurt(e, 10, Staffs.middle(e).subtract(at.add(d.scale(e.getPositionVector().subtract(at).dotProduct(d)))), 0.2, 0.62); } }
            sound(m, SoundEvents.ENTITY_GENERIC_EXPLODE, 1, 0.6); sound(m, SoundEvents.BLOCK_ANVIL_LAND, 0.4, 0.5);
            return false;
        }
    }

    public static final class Mountain extends Act {
        public static final int FALL = 40;
        public static final double R = 8;
        private final Vec3d at;

        Mountain(EntityLivingBase by, ItemStack s, Staffs.Aim a) {
            super(by, Spell.MOUNTAIN, s, a);
            at = floor(by, a, 40);
            int[] stuff = Casts.stuff(w, at);
            open(at, new Vec3d(stuff[0], stuff[1], stuff[2]), FALL, null);
            sound(at.addVector(0, 8, 0), SoundEvents.ENTITY_LIGHTNING_THUNDER, 1.2, 0.5);
        }
        @Override boolean tick() {
            if (age < FALL) { if (age % 8 == 0) { sound(at, SoundEvents.ENTITY_FIREWORK_LAUNCH, 0.8, 0.5 + age * 0.004); } return true; }
            say(END, at, null, null, 0);
            blast(at, R, spell.harm, 8, 1.0, 0.8);
            sound(at, SoundEvents.ENTITY_GENERIC_EXPLODE, 2.2, 0.5); sound(at, SoundEvents.ENTITY_LIGHTNING_IMPACT, 1.2, 0.5); sound(at, SoundEvents.BLOCK_STONE_BREAK, 2, 0.5);
            return false;
        }
    }
}
