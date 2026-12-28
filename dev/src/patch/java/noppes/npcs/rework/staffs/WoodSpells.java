package noppes.npcs.rework.staffs;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;

/** M44: living wood. */
public final class WoodSpells {
    private WoodSpells() { }

    public static final class Splinters extends Act.Shots {
        Splinters(EntityLivingBase by, ItemStack s, Staffs.Aim a) { super(by, Spell.SPLINTERS, s, a); fall = 0.012; thick = 0.15; push = 0.08; open(hand(by), a.at, 3, null); }
        @Override boolean tick() {
            if (age % 2 == 0 && age < 6) { shoot(1.9, (age / 2 - 1) * 0.22, age == 2 ? 0.12 : 0); sound(by.getPositionEyes(1), SoundEvents.ENTITY_ARROW_SHOOT, 0.5, 1.5 + age * 0.05); }
            return fly() || age < 6;
        }
        @Override void hits(Shot s, EntityLivingBase e, Vec3d at) { super.hits(s, e, at); sound(at, SoundEvents.BLOCK_WOOD_HIT, 0.7, 1.4); }
        @Override void lands(Shot s, net.minecraft.util.math.RayTraceResult r) { sound(s.at, SoundEvents.BLOCK_WOOD_HIT, 0.4, 1.6); }
    }

    public static final class Hornets extends Act {
        public static final int LIFE = 160, MANY = 9;
        private Vec3d at;
        private int next;

        Hornets(EntityLivingBase by, ItemStack s, Staffs.Aim a) {
            super(by, Spell.HORNETS, s, a);
            at = by.getPositionEyes(1).add(a.dir.scale(1.2)).addVector(0, 0.4, 0);
            open(at, a.at, LIFE, null);
            sound(at, SoundEvents.BLOCK_WOOD_BREAK, 0.8, 0.7);
        }
        @Override boolean tick() {
            EntityLivingBase goal = meant != null && meant.isEntityAlive() ? meant : null;
            if (goal == null) { for (EntityLivingBase e : foes(at, 14)) { goal = e; break; } }
            // Without anybody to sting they stay about him who called them.
            Vec3d to = goal != null ? Staffs.middle(goal).addVector(0, goal.height * 0.3, 0) : by.getPositionEyes(1).addVector(0, 0.9, 0), d = to.subtract(at);
            at = at.add(d.lengthVector() < 0.42 ? d : d.normalize().scale(0.42));
            if (age % 3 == 0) { say(MOVE, at, null, goal, 0); }
            if (age % 14 == 0) { sound(at, SoundEvents.ENTITY_BAT_LOOP, 0.10, 1.9); }
            if (age > 8 && age % 10 == 0) {
                for (EntityLivingBase e : foes(at, 2.6)) {
                    if (w.rand.nextInt(3) == 0 && foes(at, 2.6).size() > 1) { continue; }
                    say(HIT, Staffs.middle(e), null, e, next++ % MANY);
                    if (hurt(e, spell.harm, null, 0, 0)) { effect(e, MobEffects.POISON, 50, 0); }
                    sound(Staffs.middle(e), SoundEvents.ENTITY_PLAYER_ATTACK_WEAK, 0.4, 1.9);
                    break;
                }
            }
            return age < LIFE;
        }
    }

    public static final class Blossom extends Act {
        public static final int LIFE = 170;
        public static final double R = 5;
        private final Vec3d at;

        Blossom(EntityLivingBase by, ItemStack s, Staffs.Aim a) {
            super(by, Spell.BLOSSOM, s, a);
            at = floor(by, a, 14);
            open(at, at, LIFE, null);
            sound(at, SoundEvents.BLOCK_CHORUS_FLOWER_GROW, 1.2, 0.5); sound(at, SoundEvents.BLOCK_GRASS_BREAK, 1, 0.6);
        }
        @Override boolean tick() {
            if (age == 18) { sound(at, SoundEvents.BLOCK_CHORUS_FLOWER_DEATH, 0.8, 0.7); sound(at, SoundEvents.BLOCK_NOTE_CHIME, 0.7, 0.9); }
            if (age >= 20 && age % 20 == 0) {
                for (EntityLivingBase e : w.getEntitiesWithinAABB(EntityLivingBase.class, new AxisAlignedBB(at.x, at.y, at.z, at.x, at.y + 2, at.z).grow(R))) {
                    if (flat(e, at) > R || !Staffs.kin(by, e) || !Staffs.heal(this, e, 1.5F, 0.025F)) { continue; }
                    say(HIT, Staffs.middle(e), null, e, 0);
                    sound(Staffs.middle(e), SoundEvents.BLOCK_NOTE_CHIME, 0.25, 1.3 + age / 20 * 0.06);
                }
                for (EntityLivingBase e : foes(at.addVector(0, 0.8, 0), R)) { slow(e, 35, 2); effect(e, MobEffects.WEAKNESS, 35, 0); }
            }
            return age < LIFE;
        }
    }

    public static final class Fist extends Act {
        /** When it breaks out. */
        public static final int UP = 11;
        private Vec3d at;

        Fist(EntityLivingBase by, ItemStack s, Staffs.Aim a) { super(by, Spell.FIST, s, a); at = floor(by, a, 28); open(at, by.getPositionVector(), UP, null); sound(at, SoundEvents.BLOCK_GRAVEL_BREAK, 1, 0.5); }
        @Override boolean tick() {
            if (age < UP) {
                if (meant != null && meant.isEntityAlive() && age < 7) { double g = floorAt(meant.posX, meant.posY + 0.5, meant.posZ, 4); if (!Double.isNaN(g)) { at = new Vec3d(meant.posX, g, meant.posZ); say(MOVE, at, null, null, 0); } }
                if (age % 3 == 0) { sound(at, SoundEvents.BLOCK_WOOD_BREAK, 0.7, 0.5 + age * 0.03); }
                return true;
            }
            say(END, at, null, null, 0);
            blast(at, 2.7, spell.harm, 8, 0.25, 1.05);
            sound(at, SoundEvents.ENTITY_ZOMBIE_BREAK_DOOR_WOOD, 0.8, 0.6); sound(at, SoundEvents.ENTITY_GENERIC_EXPLODE, 0.5, 0.9); sound(at, SoundEvents.BLOCK_WOOD_BREAK, 1.4, 0.5);
            return false;
        }
    }

    public static final class Tree extends Act {
        public static final int GROWN = 24, LIFE = 190;
        public static final double R = 8;
        private final Vec3d at;

        Tree(EntityLivingBase by, ItemStack s, Staffs.Aim a) {
            super(by, Spell.TREE, s, a);
            at = floor(by, a, 28);
            open(at, at, LIFE, null);
            sound(at, SoundEvents.BLOCK_GRAVEL_BREAK, 1.6, 0.5); sound(at, SoundEvents.ENTITY_WITHER_BREAK_BLOCK, 0.35, 0.5);
        }
        @Override boolean tick() {
            if (age < GROWN && age % 3 == 0) { sound(at.addVector(0, age * 0.3, 0), SoundEvents.BLOCK_WOOD_PLACE, 1.6, 0.4 + age * 0.012); }
            if (age == 14) {
                for (EntityLivingBase e : foes(at.addVector(0, 1, 0), R)) {
                    if (hurt(e, spell.harm, Staffs.middle(e).subtract(at), 0.15, 0.3) && e.isEntityAlive()) { say(HIT, e.getPositionVector(), null, e, Math.max(20, grip(e, 60))); }
                }
                sound(at, SoundEvents.ENTITY_GENERIC_EXPLODE, 0.8, 0.6);
            }
            if (age > 30 && age % 14 == 0) {
                List<EntityLivingBase> l = new ArrayList<EntityLivingBase>(foes(at.addVector(0, 1, 0), R));
                for (int i = 0; i < l.size() && i < 8; i++) { EntityLivingBase e = l.get(i); say(MORE, e.getPositionVector(), null, e, 0); hurt(e, 1.4, null, 0, 0); slow(e, 20, 1); }
                if (!l.isEmpty()) { sound(Staffs.middle(l.get(0)), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.5, 0.7); }
            }
            if (age > 30 && age % 20 == 0) {
                for (EntityLivingBase e : w.getEntitiesWithinAABB(EntityLivingBase.class, new AxisAlignedBB(at.x - R, at.y - 2, at.z - R, at.x + R, at.y + 6, at.z + R))) { if (flat(e, at) <= R && Staffs.kin(by, e) && Staffs.heal(this, e, 1.5F, 0.025F)) { say(LAUNCH, Staffs.middle(e), null, e, 0); } }
            }
            if (age == LIFE - 20) { sound(at.addVector(0, 5, 0), SoundEvents.BLOCK_GRASS_BREAK, 1.6, 0.6); }
            return age < LIFE;
        }
    }
}
