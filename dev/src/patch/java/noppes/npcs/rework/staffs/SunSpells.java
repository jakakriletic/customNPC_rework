package noppes.npcs.rework.staffs;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.Vec3d;

/** M44: the sun in the golden staff. */
public final class SunSpells {
    private SunSpells() { }
    private static double dark(EntityLivingBase e) { return e.isEntityUndead() ? 1.4 : 1; }

    public static final class Sunburst extends Act {
        public static final double FAR = 7;
        Sunburst(EntityLivingBase by, ItemStack s, Staffs.Aim a) {
            super(by, Spell.SUNBURST, s, a);
            Vec3d from = a.eye;
            open(hand(by), a.dir, 0, null);
            for (EntityLivingBase e : foes(from.add(a.dir.scale(FAR / 2)), FAR / 2 + 1.5)) {
                Vec3d m = Staffs.middle(e).subtract(from);
                double l = m.lengthVector();
                if (l > FAR + e.width || l > 1.6 && m.dotProduct(a.dir) / l < 0.80 || Staffs.wall(w, from, Staffs.middle(e)) != null) { continue; }
                if (hurt(e, spell.harm * dark(e), a.dir, 0.3, 0.1)) { e.setFire(3); }
            }
            sound(from, SoundEvents.ENTITY_BLAZE_SHOOT, 0.5, 1.5); sound(from, SoundEvents.ITEM_FIRECHARGE_USE, 0.6, 1.5);
        }
        @Override boolean tick() { return false; }
    }

    public static final class Halo extends Act {
        public static final int LIFE = 260;
        private boolean busy;
        Halo(EntityLivingBase by, ItemStack s, Staffs.Aim a) {
            super(by, Spell.HALO, s, null);
            for (Cast c : Staffs.casts()) { if (c.by == by && c instanceof Halo) { c.age = 100000; } }
            open(by.getPositionVector(), by.getPositionVector(), LIFE, null);
            by.extinguish();
            effect(by, MobEffects.FIRE_RESISTANCE, LIFE, 0); effect(by, MobEffects.REGENERATION, LIFE, 0);
            sound(by.getPositionVector(), SoundEvents.ITEM_TOTEM_USE, 0.25, 1.8); sound(by.getPositionVector(), SoundEvents.BLOCK_NOTE_CHIME, 0.6, 1.2);
        }
        @Override boolean tick() { return by.isEntityAlive() && age < LIFE; }
        @Override float suffers(DamageSource s, float much) {
            Entity e = s.getImmediateSource();
            if (busy || !(e instanceof EntityLivingBase) || e == by || e.getDistanceSq(by) > 25) { return much; }
            busy = true;
            try { say(HIT, Staffs.middle(e), null, e, 0); if (hurt((EntityLivingBase) e, spell.harm * dark((EntityLivingBase) e), Staffs.middle(e).subtract(Staffs.middle(by)), 0.4, 0.15)) { e.setFire(3); } sound(Staffs.middle(e), SoundEvents.ENTITY_BLAZE_HURT, 0.4, 1.6); } finally { busy = false; }
            return much * 0.85F;
        }
    }

    public static final class Midas extends Act {
        public static final int GOLD = 60;
        private final List<EntityLivingBase> statues = new ArrayList<EntityLivingBase>();
        private final Vec3d at;
        Midas(EntityLivingBase by, ItemStack s, Staffs.Aim a) {
            super(by, Spell.MIDAS, s, a);
            at = floor(by, a, 22);
            for (EntityLivingBase e : foes(at.addVector(0, 0.8, 0), 3)) { if (statues.size() < 6) { statues.add(e); } }
            open(at, hand(by), GOLD, statues);
            for (EntityLivingBase e : statues) { Staffs.petrify(e, GOLD); grip(e, GOLD); }
            sound(at, SoundEvents.BLOCK_ANVIL_LAND, 0.4, 1.8); sound(at, SoundEvents.ENTITY_PLAYER_LEVELUP, 0.5, 0.6); sound(at, SoundEvents.ITEM_ARMOR_EQUIP_GOLD, 1.4, 0.7);
        }
        @Override boolean tick() {
            if (age == GOLD - 14) { sound(at, SoundEvents.BLOCK_STONE_HIT, 1, 1.6); }
            if (age < GOLD) { return !statues.isEmpty(); }
            loosen();
            for (EntityLivingBase e : statues) { if (e.isEntityAlive()) { say(END, e.getPositionVector(), null, e, 0); hurt(e, spell.harm, null, 0, 0); } }
            sound(at, SoundEvents.BLOCK_GLASS_BREAK, 1, 0.6); sound(at, SoundEvents.BLOCK_METAL_BREAK, 1.2, 1.2); sound(at, SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8, 0.7);
            return false;
        }
    }

    public static final class Phoenix extends Act {
        public static final double SPEED = 0.95;
        public static final int OUT = 32;
        private Vec3d at, v;
        private boolean back;
        private final List<EntityLivingBase> burnt = new ArrayList<EntityLivingBase>();
        Phoenix(EntityLivingBase by, ItemStack s, Staffs.Aim a) {
            super(by, Spell.PHOENIX, s, a);
            at = by.getPositionEyes(1).addVector(0, 0.9, 0); v = a.dir.scale(SPEED);
            open(at, v, OUT, null);
            sound(at, SoundEvents.ENTITY_BLAZE_SHOOT, 0.9, 0.7); sound(at, SoundEvents.ENTITY_BLAZE_AMBIENT, 0.9, 1.4);
        }
        @Override boolean tick() {
            if (!by.isEntityAlive()) { say(END, at, v, null, 0); return false; }
            if (!back) {
                Staffs.Aim a = Staffs.look(by, 46, 3);
                Vec3d d = a.at.subtract(at);
                if (d.lengthVector() > 2) { v = Casts.bend(at, v, a.at, 0.16); }
                if (age > OUT) { back = true; burnt.clear(); }
            } else {
                Vec3d d = Staffs.middle(by).subtract(at);
                if (d.lengthVector() < 1.7 || age > OUT * 4) {
                    say(END, at, v, by, 1);
                    Staffs.heal(this, by, 5, 0);
                    sound(at, SoundEvents.ITEM_TOTEM_USE, 0.35, 1.6);
                    return false;
                }
                v = Casts.bend(at, v, Staffs.middle(by), Math.min(1, 0.14 + (age - OUT) * 0.012));
            }
            // Rather over a wall than into it.
            for (int i = 0; i < 4 && Staffs.wall(w, at, at.add(v.scale(1.8))) != null; i++) { v = v.addVector(0, 0.35, 0).normalize().scale(SPEED); if (i == 3) { back = true; v = new Vec3d(-v.x, 0.3, -v.z).normalize().scale(SPEED); } }
            Vec3d was = at;
            at = at.add(v);
            say(MOVE, at, v, null, 0);
            if (age % 9 == 0) { sound(at, SoundEvents.ENTITY_ENDERDRAGON_FLAP, 0.4, 1.5); }
            for (EntityLivingBase e : along(was, at, 2.2)) {
                if (burnt.contains(e)) { continue; }
                burnt.add(e);
                if (hurt(e, (back ? 0.4 : 1) * spell.harm * dark(e), v, 0.35, 0.2)) { e.setFire(5); }
                sound(Staffs.middle(e), SoundEvents.ENTITY_GENERIC_BURN, 0.5, 1.2);
            }
            return true;
        }
    }

    public static final class Noon extends Act {
        public static final int COMES = 26, LIFE = 136;
        public static final double R = 2.7;
        private Vec3d at;
        Noon(EntityLivingBase by, ItemStack s, Staffs.Aim a) { super(by, Spell.NOON, s, a); at = floor(by, a, 36); open(at, at, LIFE, null); sound(at.addVector(0, 8, 0), SoundEvents.BLOCK_PORTAL_TRIGGER, 0.6, 1.7); sound(at, SoundEvents.EVOCATION_ILLAGER_CAST_SPELL, 0.8, 0.7); }
        @Override boolean tick() {
            Vec3d to = floor(by, Staffs.look(by, 40, 0), 36), d = new Vec3d(to.x - at.x, 0, to.z - at.z);
            double l = d.lengthVector(), k = age < COMES ? 0.2 : 0.5;
            if (l > 0.05) { Vec3d q = at.add(d.scale(Math.min(1, k / l))); double g = floorAt(q.x, Math.max(at.y, to.y) + 3, q.z, 14); at = new Vec3d(q.x, Double.isNaN(g) ? at.y : g, q.z); }
            if (age % 2 == 0) { say(MOVE, at, null, null, 0); }
            if (age == COMES) { sound(at, SoundEvents.ENTITY_BLAZE_SHOOT, 1.2, 0.5); sound(at, SoundEvents.ENTITY_GENERIC_EXPLODE, 0.7, 1.2); }
            if (age >= COMES && age % 4 == 0) {
                for (EntityLivingBase e : foes(at.addVector(0, 1.2, 0), R + 1)) { if (flat(e, at) < R + e.width / 2 && hurt(e, spell.harm * dark(e), null, 0, 0)) { e.setFire(3); slow(e, 10, 1); } }
                if (age % 12 == 0) { sound(at, SoundEvents.BLOCK_FIRE_AMBIENT, 1.4, 0.7); sound(at, SoundEvents.ENTITY_GUARDIAN_ATTACK, 0.3, 0.7); }
            }
            return age < LIFE;
        }
    }
}
