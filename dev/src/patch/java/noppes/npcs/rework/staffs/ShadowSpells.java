package noppes.npcs.rework.staffs;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Vec3d;

/** M44: shadows, souls, and who owns them. */
public final class ShadowSpells {
    private ShadowSpells() { }

    public static final class Skull extends Act.Shots {
        Skull(EntityLivingBase by, ItemStack s, Staffs.Aim a) { super(by, Spell.SKULL, s, a); bend = 0.16; life = 70; thick = 0.3; push = 0.15; open(hand(by), a.at, 1, null); shoot(0.8, 0, 0.15); sound(hand(by), SoundEvents.ENTITY_WITHER_SHOOT, 0.3, 1.5); sound(hand(by), SoundEvents.ENTITY_SKELETON_AMBIENT, 0.6, 0.6); }
        @Override boolean fly() {
            // One who had nobody before him looks for somebody on the way.
            for (Shot s : all) { if (!s.over && (s.goal == null || !s.goal.isEntityAlive()) && age % 4 == 3) { for (EntityLivingBase e : Staffs.foes(this, s.at, 7, 1)) { s.goal = e; say(MORE, s.at, s.v, e, s.no); break; } } }
            return super.fly();
        }
        @Override void hits(Shot s, EntityLivingBase e, Vec3d at) { super.hits(s, e, at); effect(e, MobEffects.WITHER, 50, 0); sound(at, SoundEvents.ENTITY_SKELETON_HURT, 0.8, 0.6); }
        @Override void lands(Shot s, net.minecraft.util.math.RayTraceResult r) { sound(s.at, SoundEvents.ENTITY_SKELETON_HURT, 0.6, 0.7); }
    }

    public static final class Hands extends Act {
        public static final int HOLD = 48;
        public static final double R = 3.4;
        private final Vec3d at;
        Hands(EntityLivingBase by, ItemStack s, Staffs.Aim a) {
            super(by, Spell.HANDS, s, a);
            at = floor(by, a, 22);
            List<EntityLivingBase> l = new ArrayList<EntityLivingBase>();
            for (EntityLivingBase e : foes(at.addVector(0, 0.8, 0), R)) { if (l.size() < 7) { l.add(e); } }
            open(at, at, HOLD, l);
            for (EntityLivingBase e : l) { if (hurt(e, spell.harm, null, 0, 0) && e.isEntityAlive()) { grip(e, HOLD); } }
            sound(at, SoundEvents.ENTITY_ZOMBIE_AMBIENT, 0.8, 0.5); sound(at, SoundEvents.BLOCK_GRAVEL_BREAK, 1, 0.5); sound(at, SoundEvents.ENTITY_VEX_AMBIENT, 0.7, 0.5);
        }
        @Override boolean tick() { return age < HOLD; }
    }

    public static final class Leash extends Act {
        public static final int LIFE = 80;
        private static final double FAR = 11;
        private final List<EntityLivingBase> on = new ArrayList<EntityLivingBase>();
        private float drunk;
        Leash(EntityLivingBase by, ItemStack s, Staffs.Aim a) {
            super(by, Spell.LEASH, s, a);
            if (meant != null && meant.getDistance(by) < FAR + 4) { on.add(meant); }
            for (EntityLivingBase e : Staffs.foes(this, by.getPositionEyes(1).add(a.dir.scale(4)), FAR - 3, 1)) { if (on.size() < 4 && !on.contains(e)) { on.add(e); } }
            open(by.getPositionVector(), a.at, LIFE, on);
            sound(by.getPositionVector(), SoundEvents.ENTITY_WITHER_SHOOT, 0.4, 0.6); sound(by.getPositionVector(), SoundEvents.ITEM_ARMOR_EQUIP_CHAIN, 1, 0.5);
        }
        @Override boolean tick() {
            if (!by.isEntityAlive() || age >= LIFE) { return false; }
            for (Iterator<EntityLivingBase> i = on.iterator(); i.hasNext(); ) {
                EntityLivingBase e = i.next();
                Vec3d d = by.getPositionVector().subtract(e.getPositionVector());
                double l = d.lengthVector();
                if (!e.isEntityAlive() || l > FAR + 6) { i.remove(); say(END, Staffs.middle(e), null, e, 0); continue; }
                if (l > 6.5) { move(e, d.x / l * 0.26, e.onGround ? 0.05 : e.motionY, d.z / l * 0.26); }
                if (age % 8 == 4) { if (hurt(e, spell.harm, null, 0, 0)) { drunk += spell.harm * 0.26F; } slow(e, 12, 1); }
            }
            if (age % 16 == 4 && drunk >= 0.5F) { by.heal(drunk); drunk = 0; say(MORE, Staffs.middle(by), null, by, 0); sound(Staffs.middle(by), SoundEvents.ENTITY_GENERIC_DRINK, 0.3, 0.6); }
            if (age % 20 == 0) { sound(by.getPositionVector(), SoundEvents.ENTITY_WITHER_AMBIENT, 0.12, 0.6); }
            return !on.isEmpty();
        }
    }

    public static final class Maw extends Act {
        public static final int BITES = 24;
        public static final double R = 3.3;
        private Vec3d at;
        Maw(EntityLivingBase by, ItemStack s, Staffs.Aim a) { super(by, Spell.MAW, s, a); at = floor(by, a, 26); open(at, by.getPositionVector(), BITES, null); sound(at, SoundEvents.ENTITY_WITHER_AMBIENT, 0.7, 0.5); }
        @Override boolean tick() {
            if (age < BITES) {
                for (EntityLivingBase e : foes(at.addVector(0, 0.8, 0), R + 1)) { double x = at.x - e.posX, z = at.z - e.posZ, l = Math.max(0.2, Math.sqrt(x * x + z * z)); if (l > 0.5) { move(e, x / l * 0.14, Math.min(0, e.motionY), z / l * 0.14); } slow(e, 8, 3); }
                if (age == 10) { sound(at, SoundEvents.ENTITY_ENDERDRAGON_GROWL, 0.6, 0.5); }
                return true;
            }
            say(END, at, null, null, 0);
            for (EntityLivingBase e : foes(at.addVector(0, 0.8, 0), R + 0.4)) {
                boolean weak = e.isNonBoss() && e.getHealth() < e.getMaxHealth() * 0.35F;
                hurt(e, spell.harm * (weak ? 1.6 : 1), null, 0, 0.12);
                if (!e.isEntityAlive()) { by.heal(1.5F); }
            }
            sound(at, SoundEvents.EVOCATION_FANGS_ATTACK, 2, 0.5); sound(at, SoundEvents.ENTITY_ZOMBIE_BREAK_DOOR_WOOD, 0.8, 0.5); sound(at, SoundEvents.ENTITY_GENERIC_EXPLODE, 0.6, 0.5);
            return false;
        }
    }

    public static final class Horned extends Act {
        public static final int SWEEP = 32, SLAM = 58, LIFE = 84;
        public static final double FAR = 9, SLAM_R = 4.6;
        private Vec3d spot;
        private final Vec3d feet, d;
        Horned(EntityLivingBase by, ItemStack s, Staffs.Aim a) {
            super(by, Spell.HORNED, s, a);
            d = ahead(by); feet = by.getPositionVector().subtract(d.scale(2.6));
            open(feet, d, LIFE, null);
            sound(feet, SoundEvents.ENTITY_WITHER_SPAWN, 0.5, 0.6); sound(feet, SoundEvents.ENTITY_ENDERDRAGON_GROWL, 0.8, 0.5);
        }
        @Override boolean tick() {
            if (age == SWEEP - 6) { sound(feet, SoundEvents.ENTITY_ENDERDRAGON_FLAP, 1.6, 0.5); }
            if (age == SWEEP) {
                Vec3d c = by.getPositionVector(), s = side(d);
                for (EntityLivingBase e : foes(c.add(d.scale(FAR / 2)).addVector(0, 1, 0), FAR)) {
                    Vec3d p = e.getPositionVector().subtract(c);
                    double f = p.dotProduct(d), l = Math.sqrt(p.x * p.x + p.z * p.z);
                    if (l > FAR + 0.5 || f < l * 0.25 - 0.8) { continue; }
                    hurt(e, spell.harm, d.scale(0.5).add(s.scale(-1)), 0.95, 0.4);
                    say(HIT, Staffs.middle(e), d, e, 0);
                }
                sound(c, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.8, 0.5); sound(c, SoundEvents.ENTITY_WITHER_SHOOT, 0.5, 0.5);
            }
            if (age == SLAM - 14) { Staffs.Aim a = Staffs.look(by, 22, 3); spot = floor(by, a, 15); say(MOVE, spot, null, null, 0); }
            if (age == SLAM) {
                say(END, spot, null, null, 0);
                blast(spot, SLAM_R, 16, 9, 0.6, 0.75);
                sound(spot, SoundEvents.ENTITY_GENERIC_EXPLODE, 1.8, 0.5); sound(spot, SoundEvents.ENTITY_IRONGOLEM_ATTACK, 1.6, 0.5); sound(spot, SoundEvents.ENTITY_LIGHTNING_IMPACT, 0.8, 0.5);
            }
            return age < LIFE;
        }
    }
}
