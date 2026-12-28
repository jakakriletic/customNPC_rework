package noppes.npcs.rework.staffs;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;

/** M44: moon and stars in the mithril staff. */
public final class MoonSpells {
    private MoonSpells() { }
    private static boolean night(Cast c) { return !c.w.isDaytime(); }

    public static final class Arrow extends Act.Shots {
        Arrow(EntityLivingBase by, ItemStack s, Staffs.Aim a) { super(by, Spell.ARROW, s, a); life = 18; thick = 0.22; push = 0.2; open(hand(by), a.at, 1, null); shoot(4, 0, 0).goal = null; sound(hand(by), SoundEvents.ENTITY_ARROW_SHOOT, 0.7, 1.8); sound(hand(by), SoundEvents.BLOCK_NOTE_HARP, 0.7, 1.6); }
        @Override void hits(Shot s, EntityLivingBase e, Vec3d at) { hurt(e, spell.harm + (night(this) ? 1.5 : 0), s.v, push, 0); effect(e, MobEffects.GLOWING, 120, 0); sound(at, SoundEvents.BLOCK_NOTE_BELL, 0.6, 1.8); }
    }

    public static final class Veil extends Act {
        public static final int LIFE = 220;
        private boolean struck;
        Veil(EntityLivingBase by, ItemStack s, Staffs.Aim a) {
            super(by, Spell.VEIL, s, null);
            open(by.getPositionVector(), by.getPositionVector(), LIFE, null);
            effect(by, MobEffects.INVISIBILITY, LIFE, 0); effect(by, MobEffects.SPEED, LIFE, 0);
            forget();
            sound(by.getPositionVector(), SoundEvents.ENTITY_ILLAGER_PREPARE_BLINDNESS, 0.6, 1.8); sound(by.getPositionVector(), SoundEvents.BLOCK_NOTE_CHIME, 0.5, 0.8);
        }
        private void forget() { for (EntityLiving e : w.getEntitiesWithinAABB(EntityLiving.class, by.getEntityBoundingBox().grow(28, 10, 28))) { if (e.getAttackTarget() == by && e.isNonBoss()) { e.setAttackTarget(null); e.setRevengeTarget(null); e.getNavigator().clearPath(); } } }
        @Override boolean tick() {
            if (struck || !by.isEntityAlive() || age >= LIFE) {
                by.removePotionEffect(MobEffects.INVISIBILITY);
                say(END, by.getPositionVector(), null, by, struck ? 1 : 0);
                sound(by.getPositionVector(), SoundEvents.BLOCK_NOTE_CHIME, 0.5, 1.6);
                return false;
            }
            if (age % 5 == 0) { forget(); }
            return true;
        }
        @Override float strikes(EntityLivingBase e, float much) { if (struck) { return much; } struck = true; sound(Staffs.middle(e), SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, 1, 0.8); return much * 1.5F; }
    }

    public static final class Stars extends Act {
        public static final int FALLS = 9, MANY = 15;
        public static final double R = 5.5;
        private final Vec3d at;
        private final List<Vec3d> on = new ArrayList<Vec3d>();
        Stars(EntityLivingBase by, ItemStack s, Staffs.Aim a) { super(by, Spell.STARS, s, a); at = floor(by, a, 32); open(at, at, MANY, null); sound(at, SoundEvents.BLOCK_NOTE_CHIME, 1, 1.6); }
        @Override boolean tick() {
            if (age >= 10 && (age - 10) % 4 == 0 && on.size() < MANY) {
                List<EntityLivingBase> l = foes(at.addVector(0, 0.8, 0), R);
                Vec3d q;
                if (!l.isEmpty() && on.size() % 4 != 3) { q = l.get(w.rand.nextInt(l.size())).getPositionVector(); }
                else { double u = w.rand.nextDouble() * 6.283, r = Math.sqrt(w.rand.nextDouble()) * R, x = at.x + Math.cos(u) * r, z = at.z + Math.sin(u) * r, g = floorAt(x, at.y + 2.4, z, 6); q = new Vec3d(x, Double.isNaN(g) ? at.y : g, z); }
                on.add(q);
                say(LAUNCH, q, null, null, on.size() - 1);
                sound(q.addVector(0, 5, 0), SoundEvents.ENTITY_FIREWORK_LAUNCH, 0.3, 1.8);
            }
            int k = (age - 10 - FALLS) / 4;
            if (age >= 10 + FALLS && (age - 10 - FALLS) % 4 == 0 && k < MANY) {
                Vec3d q = on.get(k);
                for (EntityLivingBase e : foes(q.addVector(0, 0.8, 0), 1.8)) { hurt(e, spell.harm, null, 0, 0.06); }
                sound(q, SoundEvents.ENTITY_FIREWORK_BLAST, 0.5, 1.5); sound(q, SoundEvents.BLOCK_NOTE_BELL, 0.5, 1 + k % 5 * 0.18);
            }
            return k < MANY - 1 || age < 12;
        }
    }

    public static final class Stag extends Act {
        public static final int LIFE = 34;
        public static final double SPEED = 0.85;
        private Vec3d at;
        private Vec3d d;
        private final Set<Entity> met = new HashSet<Entity>();
        Stag(EntityLivingBase by, ItemStack s, Staffs.Aim a) {
            super(by, Spell.STAG, s, a);
            Vec3d v = new Vec3d(a.at.x - by.posX, 0, a.at.z - by.posZ);
            d = v.lengthVector() < 0.5 ? ahead(by) : v.normalize();
            at = by.getPositionVector().add(d.scale(1.8));
            double g = floorAt(at.x, at.y + 1.6, at.z, 5);
            if (!Double.isNaN(g)) { at = new Vec3d(at.x, g, at.z); }
            open(at, d, LIFE, null);
            met.add(by);
            sound(at, SoundEvents.ENTITY_HORSE_ANGRY, 0.8, 1.4); sound(at, SoundEvents.BLOCK_NOTE_CHIME, 0.8, 0.7);
        }
        @Override boolean tick() {
            if (age < 6) { return true; }
            Vec3d q = at.add(d.scale(SPEED));
            double g = floorAt(q.x, at.y + 2.3, q.z, 8);
            if (Double.isNaN(g)) { g = at.y; if (Staffs.wall(w, at.addVector(0, 1.3, 0), q.addVector(0, 1.3, 0)) != null) { say(END, at, d, null, 0); return false; } }
            at = new Vec3d(q.x, g, q.z);
            say(MOVE, at, d, null, 0);
            if (age % 5 == 0) { sound(at, SoundEvents.ENTITY_HORSE_GALLOP, 0.7, 1.3); }
            for (EntityLivingBase e : w.getEntitiesWithinAABB(EntityLivingBase.class, new AxisAlignedBB(at.x, at.y, at.z, at.x, at.y + 2, at.z).grow(1.7, 0.5, 1.7))) {
                if (met.contains(e) || !e.isEntityAlive()) { continue; }
                if (e == meant || Staffs.foe(by, e)) {
                    met.add(e);
                    // Aside, off its antlers.
                    Vec3d s = side(d), o = d.scale(0.6).add(s.scale(e.getPositionVector().subtract(at).dotProduct(s) >= 0 ? 1 : -1));
                    say(HIT, Staffs.middle(e), o, e, 0);
                    hurt(e, spell.harm, o, 0.8, 0.45);
                    sound(Staffs.middle(e), SoundEvents.ENTITY_PLAYER_ATTACK_KNOCKBACK, 0.9, 0.9);
                } else if (Staffs.kin(by, e)) { met.add(e); if (Staffs.heal(this, e, 5, 0.05F)) { say(MORE, Staffs.middle(e), null, e, 0); sound(Staffs.middle(e), SoundEvents.BLOCK_NOTE_CHIME, 0.5, 1.5); } }
            }
            if (age < LIFE) { return true; }
            say(END, at, d, null, 0);
            return false;
        }
    }

    public static final class Moon extends Act {
        public static final int COMES = 26, LETS = 78;
        public static final double R = 8;
        private final Vec3d at;
        private final double high;
        Moon(EntityLivingBase by, ItemStack s, Staffs.Aim a) {
            super(by, Spell.MOON, s, a);
            at = floor(by, a, 34); high = room(at, 11);
            open(at, at.addVector(0, high, 0), LETS, null);
            sound(at.addVector(0, 8, 0), SoundEvents.BLOCK_PORTAL_TRIGGER, 0.8, 0.8); sound(at, SoundEvents.BLOCK_NOTE_BELL, 1.2, 0.5);
        }
        @Override boolean tick() {
            if (age < COMES) { return true; }
            if (age < LETS) {
                if (age % 10 == 0) { sound(at, SoundEvents.BLOCK_NOTE_CHIME, 0.8, 0.6 + (age - COMES) * 0.012); }
                for (EntityLivingBase e : foes(at.addVector(0, 1.6, 0), R)) {
                    double up = Math.min(high - 3, 3.4 + (e.getEntityId() % 5) * 0.35) * Math.min(1, (age - COMES) / 24.0), y = at.y + up - e.posY;
                    move(e, (at.x - e.posX) * 0.012, Math.max(-0.12, Math.min(0.24, y * 0.16)), (at.z - e.posZ) * 0.012);
                    slow(e, 8, 4);
                }
                return true;
            }
            say(END, at, null, null, 0);
            for (EntityLivingBase e : foes(at.addVector(0, 1.6, 0), R + 0.5)) {
                double d = Math.min(1, flat(e, at) / R);
                hurt(e, spell.harm * (1 - 0.45 * d), null, 0, 0);
                move(e, 0, -1.3, 0);
            }
            sound(at, SoundEvents.ENTITY_GENERIC_EXPLODE, 1.6, 0.6); sound(at, SoundEvents.ENTITY_LIGHTNING_IMPACT, 1, 1.4); sound(at, SoundEvents.BLOCK_GLASS_BREAK, 1.6, 0.6); sound(at, SoundEvents.BLOCK_NOTE_BELL, 1.6, 0.7);
            return false;
        }
    }
}
