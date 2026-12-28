package noppes.npcs.rework.staffs;

import java.util.List;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.Vec3d;

/** M44: diamonds and what light does in them. */
public final class LightSpells {
    private LightSpells() { }

    public static final class Shard extends Act.Shots {
        Shard(EntityLivingBase by, ItemStack s, Staffs.Aim a) { super(by, Spell.SHARD, s, a); through = 2; life = 16; thick = 0.25; open(hand(by), a.at, 1, null); shoot(2.6, 0, 0).goal = null; sound(hand(by), SoundEvents.BLOCK_GLASS_HIT, 0.8, 1.9); sound(hand(by), SoundEvents.BLOCK_NOTE_CHIME, 0.35, 1.9); }
        @Override void hits(Shot s, EntityLivingBase e, Vec3d at) { hurt(e, spell.harm - (s.cut.size() - 1), s.v, push, 0); sound(at, SoundEvents.BLOCK_GLASS_BREAK, 0.5, 1.8); }
        @Override void lands(Shot s, net.minecraft.util.math.RayTraceResult r) { sound(s.at, SoundEvents.BLOCK_GLASS_BREAK, 0.35, 1.9); }
    }

    public static final class Facets extends Act {
        public static final int LIFE = 400, MANY = 4;
        /** So much of a blow one of them takes. */
        private static final float TAKES = 7;
        private int left = MANY;
        Facets(EntityLivingBase by, ItemStack s, Staffs.Aim a) {
            super(by, Spell.FACETS, s, null);
            for (Cast c : Staffs.casts()) { if (c.by == by && c instanceof Facets) { c.age = 100000; ((Facets) c).say(END, by.getPositionVector(), null, null, 0); } }
            open(by.getPositionVector(), by.getPositionVector(), LIFE, null);
            sound(by.getPositionVector(), SoundEvents.BLOCK_GLASS_PLACE, 1, 1.6); sound(by.getPositionVector(), SoundEvents.BLOCK_NOTE_BELL, 0.5, 1.6);
        }
        @Override boolean tick() { return by.isEntityAlive() && left > 0 && age < LIFE; }
        @Override float suffers(DamageSource s, float much) {
            if (left <= 0 || much < 0.5F || s.canHarmInCreative() || s == DamageSource.STARVE || s == DamageSource.DROWN) { return much; }
            left--;
            Vec3d from = s.getImmediateSource() == null ? Staffs.middle(by).addVector(0, 1, 0) : Staffs.middle(s.getImmediateSource());
            say(HIT, from, null, null, left);
            sound(Staffs.middle(by), SoundEvents.BLOCK_GLASS_BREAK, 0.9, 1.4); sound(Staffs.middle(by), SoundEvents.BLOCK_NOTE_CHIME, 0.6, 1.2 + left * 0.15);
            return Math.max(0, much - TAKES);
        }
    }

    public static final class Garden extends Act {
        public static final int LIFE = 130;
        public static final double R = 3.6;
        private final Vec3d at;
        Garden(EntityLivingBase by, ItemStack s, Staffs.Aim a) {
            super(by, Spell.GARDEN, s, a);
            at = floor(by, a, 24);
            open(at, at, LIFE, null);
            sound(at, SoundEvents.BLOCK_GLASS_PLACE, 1.4, 0.6); sound(at, SoundEvents.BLOCK_STONE_BREAK, 1, 0.8);
        }
        @Override boolean tick() {
            if (age == 3) { blast(at, R, spell.harm, spell.harm * 0.8, 0.05, 0.36); sound(at, SoundEvents.BLOCK_GLASS_BREAK, 1.2, 0.8); }
            if (age > 12 && age % 15 == 0 && age < LIFE - 10) { for (EntityLivingBase e : foes(at.addVector(0, 0.8, 0), R + 0.4)) { hurt(e, 1.5, null, 0, 0); slow(e, 20, 2); say(HIT, Staffs.middle(e), null, e, 0); sound(Staffs.middle(e), SoundEvents.BLOCK_GLASS_HIT, 0.5, 1.6); } }
            if (age == LIFE - 8) { sound(at, SoundEvents.BLOCK_GLASS_BREAK, 1, 1.2); }
            return age < LIFE;
        }
    }

    public static final class Lattice extends Act {
        public static final int UP = 20, LIFE = 88;
        public static final double R = 5;
        private final Vec3d at;
        private List<EntityLivingBase> in;
        Lattice(EntityLivingBase by, ItemStack s, Staffs.Aim a) { super(by, Spell.LATTICE, s, a); at = floor(by, a, 26); open(at, at, LIFE, null); sound(at, SoundEvents.BLOCK_NOTE_CHIME, 1, 0.7); sound(at, SoundEvents.ENTITY_ILLAGER_PREPARE_MIRROR, 0.7, 1.5); }
        @Override boolean tick() {
            if (age < UP && age % 4 == 0) { sound(at, SoundEvents.BLOCK_NOTE_BELL, 0.5, 0.8 + age * 0.045); }
            if (age == UP) { in = foes(at.addVector(0, 0.8, 0), R); }
            if (age >= UP && age <= UP + 56) {
                // Who is in it stays in it.
                for (EntityLivingBase e : in) { double d = flat(e, at); if (e.isEntityAlive() && d > R * 0.86 && d < R + 4) { move(e, (at.x - e.posX) / d * 0.3, Math.min(e.motionY, 0.1), (at.z - e.posZ) / d * 0.3); } }
                if ((age - UP) % 11 == 4) {
                    int k = (age - UP) / 11;
                    say(MORE, at, null, null, k);
                    for (EntityLivingBase e : foes(at.addVector(0, 0.8, 0), R)) { hurt(e, spell.harm, null, 0, 0); say(HIT, Staffs.middle(e), null, e, k); }
                    sound(at, SoundEvents.ENTITY_FIREWORK_TWINKLE, 0.7, 1.4); sound(at, SoundEvents.BLOCK_NOTE_CHIME, 0.8, 0.9 + k * 0.15);
                }
            }
            if (age == LIFE - 8) { sound(at, SoundEvents.BLOCK_GLASS_BREAK, 1, 1.4); }
            return age < LIFE;
        }
    }

    public static final class Brilliant extends Act.Shots {
        public static final int WHOLE = 36, MANY = 28;
        public static final double BEND = 0.36;
        public static final double R = 14;
        private final Vec3d at;
        private int turn;
        Brilliant(EntityLivingBase by, ItemStack s, Staffs.Aim a) {
            super(by, Spell.BRILLIANT, s, a);
            bend = BEND; picks = true; life = 44; thick = 0.3; push = 0.05;
            Vec3d q = floor(by, a, 32);
            at = q.addVector(0, room(q, 7), 0);
            open(at, q, WHOLE, null);
            sound(at, SoundEvents.BLOCK_PORTAL_TRIGGER, 0.6, 1.8);
        }
        @Override boolean tick() {
            if (age < WHOLE) { if (age % 6 == 0) { sound(at, SoundEvents.BLOCK_NOTE_CHIME, 0.6 + age * 0.01, 0.7 + age * 0.03); } return true; }
            if (age == WHOLE) { say(MORE, at, null, null, 0); sound(at, SoundEvents.BLOCK_GLASS_BREAK, 2, 0.7); sound(at, SoundEvents.BLOCK_GLASS_BREAK, 2, 1.2); sound(at, SoundEvents.ENTITY_FIREWORK_LARGE_BLAST, 1.2, 1.3); }
            if (all.size() < MANY && age % 2 == 0) {
                List<EntityLivingBase> l = foes(at.addVector(0, -4, 0), R);
                for (int i = 0; i < 4; i++) {
                    EntityLivingBase e = l.isEmpty() ? null : l.get(turn++ % l.size());
                    double u = all.size() * 2.39996, y = -0.25 + 0.5 * w.rand.nextDouble();
                    shoot(at.addVector(Math.cos(u) * 0.8, y, Math.sin(u) * 0.8), new Vec3d(Math.cos(u) * 0.9, y + 0.15, Math.sin(u) * 0.9).normalize(), e);
                }
            }
            return fly() || all.size() < MANY;
        }
        @Override void hits(Shot s, EntityLivingBase e, Vec3d q) { super.hits(s, e, q); sound(q, SoundEvents.BLOCK_GLASS_BREAK, 0.45, 1.7); }
    }
}
