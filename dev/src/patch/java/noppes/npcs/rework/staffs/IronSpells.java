package noppes.npcs.rework.staffs;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;

/** M44: swords, chains and the stone that pulls. */
public final class IronSpells {
    private IronSpells() { }

    public static final class Return extends Act.Shots {
        private boolean back;
        Return(EntityLivingBase by, ItemStack s, Staffs.Aim a) {
            super(by, Spell.RETURN, s, a);
            through = 99; thick = 0.45; push = 0.1; life = 200;
            open(hand(by), a.at, 1, null);
            shoot(1.45, 0, 0);
            all.get(0).goal = null;
            sound(hand(by), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.7, 1.5);
        }
        @Override boolean tick() {
            Shot s = all.get(0);
            if (!back && (age >= 10 || s.over)) {
                back = true; s.over = false; s.cut.clear(); s.left = 99; s.age = 0;
                s.v = Staffs.middle(by).subtract(s.at).normalize().scale(1.35);
                say(MORE, s.at, s.v, by, 0);
            }
            if (back) {
                Vec3d d = Staffs.middle(by).subtract(s.at);
                if (!by.isEntityAlive() || age > 60) { say(END, s.at, s.v, null, 0); return false; }
                if (d.lengthVector() < 1.6) { say(END, s.at, s.v, by, 1); sound(s.at, SoundEvents.ITEM_ARMOR_EQUIP_IRON, 0.7, 1.4); return false; }
                // It finds the hand again, through walls as well.
                s.v = d.normalize().scale(1.35);
                Vec3d to = s.at.add(s.v);
                EntityLivingBase e = Casts.first(this, s.at, to, thick, s.cut, false);
                if (e != null) { s.cut.add(e); hits(s, e, to); say(STRUCK, Casts.near(e, s.at, to), s.v, e, 0); }
                s.at = to;
                return true;
            }
            fly();
            return true;
        }
        @Override void hits(Shot s, EntityLivingBase e, Vec3d at) { super.hits(s, e, at); sound(at, SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, 0.6, 1.5); }
    }

    public static final class Lodestone extends Act {
        public static final int LIFE = 34;
        private final Vec3d at;
        private final List<Entity> loot = new ArrayList<Entity>();

        Lodestone(EntityLivingBase by, ItemStack s, Staffs.Aim a) {
            super(by, Spell.LODESTONE, s, a);
            Vec3d q = floor(by, a, 18);
            at = q.addVector(0, Math.min(1.6, room(q, 1.6)), 0);
            open(at, hand(by), LIFE, null);
            sound(at, SoundEvents.BLOCK_END_PORTAL_FRAME_FILL, 0.8, 0.6); sound(at, SoundEvents.BLOCK_ANVIL_PLACE, 0.25, 0.6);
        }
        @Override boolean tick() {
            if (age < LIFE - 6) {
                for (EntityLivingBase e : foes(at, 7)) {
                    Vec3d d = at.subtract(Staffs.middle(e));
                    double l = d.lengthVector(), k = Math.min(0.5, 0.16 + l * 0.05);
                    if (l > 1) { move(e, d.x / l * k, Math.max(-0.2, Math.min(0.28, d.y / l * k + (e.onGround ? 0.12 : 0.03))), d.z / l * k); }
                }
            }
            if (age == 18) { for (EntityLivingBase e : foes(at, 3)) { hurt(e, spell.harm, null, 0, 0); say(HIT, Staffs.middle(e), null, e, 0); } sound(at, SoundEvents.BLOCK_ANVIL_LAND, 0.5, 1.5); }
            if (age % 3 == 0) {
                for (Entity e : w.getEntitiesWithinAABB(Entity.class, new AxisAlignedBB(at.x, at.y, at.z, at.x, at.y, at.z).grow(11))) {
                    if (!(e instanceof EntityItem) && !(e instanceof EntityXPOrb) || e.isDead) { continue; }
                    if (!loot.contains(e)) { loot.add(e); }
                }
            }
            for (Entity e : loot) {
                Vec3d to = age < LIFE - 8 ? at : Staffs.middle(by), d = to.subtract(e.getPositionVector());
                double l = Math.max(0.1, d.lengthVector()), k = age < LIFE - 8 ? Math.min(0.55, l * 0.3) : Math.min(1.1, 0.35 + l * 0.09);
                e.motionX = d.x / l * k; e.motionY = d.y / l * k + 0.06; e.motionZ = d.z / l * k; e.velocityChanged = true;
                if (age == LIFE - 8 && e instanceof EntityItem) { ((EntityItem) e).setNoPickupDelay(); }
            }
            if (age == LIFE - 6) { sound(at, SoundEvents.BLOCK_GLASS_BREAK, 0.4, 0.6); }
            return age < LIFE + 8 && (age < LIFE || !loot.isEmpty());
        }
    }

    public static final class Shackles extends Act {
        public static final int HOLD = 70;
        public static final double R = 5;
        private final Vec3d at;
        private final List<EntityLivingBase> bound = new ArrayList<EntityLivingBase>();

        Shackles(EntityLivingBase by, ItemStack s, Staffs.Aim a) {
            super(by, Spell.SHACKLES, s, a);
            at = floor(by, a, 24);
            for (EntityLivingBase e : foes(at.addVector(0, 0.8, 0), R)) { if (bound.size() < 6) { bound.add(e); } }
            open(at, at, HOLD, bound);
            for (EntityLivingBase e : bound) { if (hurt(e, 5, null, 0, 0)) { grip(e, HOLD); } }
            sound(at, SoundEvents.BLOCK_ANVIL_LAND, 0.7, 0.6); sound(at, SoundEvents.ENTITY_IRONGOLEM_HURT, 0.6, 1.4);
        }
        @Override boolean tick() {
            if (age % 12 == 5 && age < HOLD) { sound(at, SoundEvents.BLOCK_TRIPWIRE_CLICK_ON, 0.6, 0.6); sound(at, SoundEvents.ITEM_ARMOR_EQUIP_CHAIN, 0.8, 0.7); }
            if (age < HOLD) { return true; }
            loosen();
            say(END, at, null, null, 0);
            for (EntityLivingBase e : bound) {
                if (!e.isEntityAlive() || e.getDistanceSq(at.x, at.y, at.z) > 200) { continue; }
                hurt(e, spell.harm, null, 0, 0);
                Vec3d d = at.subtract(e.getPositionVector());
                double l = d.lengthVector();
                if (l > 0.6) { move(e, d.x / l * Math.min(0.9, l * 0.24), 0.3, d.z / l * Math.min(0.9, l * 0.24)); }
            }
            sound(at, SoundEvents.BLOCK_ANVIL_DESTROY, 0.6, 1.3);
            return false;
        }
    }

    public static final class Wheel extends Act {
        public static final int LIFE = 130;
        public static final double R = 3.1;

        Wheel(EntityLivingBase by, ItemStack s, Staffs.Aim a) { super(by, Spell.WHEEL, s, null); open(by.getPositionVector(), by.getPositionVector(), LIFE, null); sound(by.getPositionVector(), SoundEvents.BLOCK_ANVIL_PLACE, 0.4, 1.3); }
        @Override boolean tick() {
            if (!by.isEntityAlive()) { return false; }
            Vec3d at = by.getPositionVector();
            if (age % 5 == 0) { sound(at, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.35, 1.1 + age % 3 * 0.12); }
            if (age > 5) {
                for (Entity e : w.getEntitiesWithinAABBExcludingEntity(by, by.getEntityBoundingBox().grow(R + 0.9))) {
                    if (!Casts.shot(e) || Casts.owner(e) == by || Casts.owner(e) != null && Staffs.friend(by, Casts.owner(e))) { continue; }
                    say(MORE, e.getPositionVector(), null, null, 0);
                    e.setDead();
                    sound(e.getPositionVector(), SoundEvents.ITEM_SHIELD_BLOCK, 0.6, 1.7);
                }
                if (age % 10 == 0) {
                    for (EntityLivingBase e : foes(at.addVector(0, 0.9, 0), R + 0.7)) { say(HIT, Staffs.middle(e), null, e, 0); hurt(e, spell.harm, Staffs.middle(e).subtract(at), 0.32, 0.06); sound(Staffs.middle(e), SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, 0.4, 1.4); }
                }
            }
            return age < LIFE;
        }
    }

    public static final class Giant extends Act {
        public static final int FALL = 26;
        public static final double R = 7.5;
        private final Vec3d at;

        Giant(EntityLivingBase by, ItemStack s, Staffs.Aim a) { super(by, Spell.GIANT, s, a); at = floor(by, a, 36); open(at, by.getPositionVector(), FALL, null); sound(at.addVector(0, 10, 0), SoundEvents.ENTITY_ENDERDRAGON_FLAP, 2, 0.5); }
        @Override boolean tick() {
            if (age == 8) { sound(at.addVector(0, 6, 0), SoundEvents.BLOCK_ANVIL_PLACE, 1, 0.5); }
            if (age < FALL) { return true; }
            say(END, at, null, null, 0);
            for (EntityLivingBase e : foes(at.addVector(0, 0.8, 0), R + 0.6)) { double d = flat(e, at); hurt(e, d < 2.8 ? spell.harm : 12 - Math.max(0, d - 2.8) * 1.3, Staffs.middle(e).subtract(at), 0.85, 0.5); }
            sound(at, SoundEvents.BLOCK_ANVIL_LAND, 2, 0.5); sound(at, SoundEvents.ENTITY_GENERIC_EXPLODE, 1.4, 0.6); sound(at, SoundEvents.ENTITY_IRONGOLEM_DEATH, 1, 0.6);
            return false;
        }
    }
}
