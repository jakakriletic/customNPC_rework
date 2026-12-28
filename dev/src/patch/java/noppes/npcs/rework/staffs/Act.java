package noppes.npcs.rework.staffs;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.MobEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;

/** M44: a spell that tells the clients about itself always in the same words: where from, where to, whom; and later what happened, where, which way, to whom. */
public abstract class Act extends Cast {
    // what happened; every spell takes them as it needs
    public static final int LAUNCH = 1, STRUCK = 2, MOVE = 3, END = 4, HIT = 5, MORE = 6;

    Act(EntityLivingBase by, Spell spell, ItemStack stack, Staffs.Aim a) { super(by, spell, stack); meant = a == null ? null : a.on; }

    void open(Vec3d at, Vec3d to, int num, List<? extends Entity> on) {
        PacketBuffer b = put(put(begin(), at), to);
        b.writeVarInt(num);
        b.writeByte(on == null ? 0 : on.size());
        if (on != null) { for (Entity e : on) { b.writeVarInt(e.getEntityId()); } }
        tell(at, b);
    }
    void say(int kind, Vec3d at, Vec3d way, Entity e, int num) {
        PacketBuffer b = way(put(event(kind), at), way == null ? Vec3d.ZERO : way);
        b.writeVarInt(e == null ? -1 : e.getEntityId()); b.writeVarInt(num);
        tell(at, b);
    }
    void sound(Vec3d at, SoundEvent s, double volume, double pitch) { Staffs.sound(w, at, s, (float) volume, (float) pitch); }

    // ---- where

    static Vec3d hand(EntityLivingBase e) { return Casts.hand(e); }
    /** From the hand, unless there is a wall between it and the eyes. */
    static Vec3d safeHand(EntityLivingBase e) { Vec3d h = Casts.hand(e); return Staffs.wall(e.world, e.getPositionEyes(1), h) != null ? e.getPositionEyes(1) : h; }
    /** The place on the ground he looks at, not farther than so. */
    static Vec3d floor(EntityLivingBase by, Staffs.Aim a, double reach) {
        if (a.on != null && a.on.getDistance(by) < reach + 2) { double g = Staffs.ground(by.world, a.on.posX, a.on.posY + 0.5, a.on.posZ, 6); return new Vec3d(a.on.posX, Double.isNaN(g) ? a.on.posY : g, a.on.posZ); }
        Vec3d to = a.eye.distanceTo(a.at) < reach ? a.at : a.eye.add(a.dir.scale(reach));
        if (a.side != null && a.side != EnumFacing.UP) { to = to.add(new Vec3d(a.side.getDirectionVec()).scale(0.4)); }
        double g = Staffs.ground(by.world, to.x, to.y + 0.3, to.z, 24);
        return new Vec3d(to.x, Double.isNaN(g) ? to.y : g, to.z);
    }
    /** Level, one block long. */
    static Vec3d ahead(EntityLivingBase by) { double r = Math.toRadians(by.rotationYaw); return new Vec3d(-Math.sin(r), 0, Math.cos(r)); }
    static Vec3d side(Vec3d d) { return new Vec3d(-d.z, 0, d.x); }
    double floorAt(double x, double top, double z, double deep) { return Staffs.ground(w, x, top, z, deep); }
    /** How high something can hang over a place, up to so many blocks. */
    double room(Vec3d at, double high) { RayTraceResult r = Staffs.wall(w, at.addVector(0, 0.6, 0), at.addVector(0, high + 1, 0)); return r == null ? high : Math.max(1.5, r.hitVec.y - at.y - 1); }
    boolean wet(BlockPos p) { return w.getBlockState(p).getMaterial() == net.minecraft.block.material.Material.WATER; }

    // ---- whom

    List<EntityLivingBase> foes(Vec3d at, double r) { return Staffs.foes(this, at, r, 0); }
    /** Those within so many blocks of a line. */
    List<EntityLivingBase> along(Vec3d a, Vec3d b, double r) {
        List<EntityLivingBase> l = new ArrayList<EntityLivingBase>();
        Vec3d d = b.subtract(a);
        double n = Math.max(1e-6, d.lengthSquared());
        for (EntityLivingBase e : w.getEntitiesWithinAABB(EntityLivingBase.class, new AxisAlignedBB(a.x, a.y, a.z, b.x, b.y, b.z).grow(r + 1.5))) {
            if (e == by || !e.isEntityAlive() || e != meant && !Staffs.foe(by, e)) { continue; }
            Vec3d m = Staffs.middle(e);
            double k = Math.max(0, Math.min(1, m.subtract(a).dotProduct(d) / n));
            if (m.distanceTo(a.add(d.scale(k))) <= r + e.width / 2) { l.add(e); }
        }
        return l;
    }
    boolean hurt(EntityLivingBase e, double damage, Vec3d dir, double push, double lift) { return Staffs.hurt(this, e, (float) damage, dir == null ? Vec3d.ZERO : dir, push, lift); }
    /** Everyone hostile round a place: so much in its middle, so much at its edge, and away from it. */
    int blast(Vec3d at, double r, double full, double edge, double push, double lift) {
        int n = 0;
        for (EntityLivingBase e : foes(at.addVector(0, 0.8, 0), r + 0.6)) {
            double d = Math.min(1, Math.max(0, flat(e, at) - e.width / 2) / r);
            if (hurt(e, full + (edge - full) * d, Staffs.middle(e).subtract(at), push * (1 - d * 0.5), lift * (1 - d * 0.5))) { n++; }
        }
        return n;
    }
    static double flat(Entity e, Vec3d at) { double x = e.posX - at.x, z = e.posZ - at.z; return Math.sqrt(x * x + z * z); }
    static void slow(EntityLivingBase e, int ticks, int much) { effect(e, MobEffects.SLOWNESS, ticks, much); }
    static void effect(EntityLivingBase e, Potion p, int ticks, int much) { if (e.isEntityAlive()) { e.addPotionEffect(new PotionEffect(p, ticks, much, false, false)); } }
    /** Sets somebody in motion, as far as he lets himself be moved. */
    static void move(EntityLivingBase e, double x, double y, double z) {
        double k = 1 - Math.min(1, e.getEntityAttribute(net.minecraft.entity.SharedMonsterAttributes.KNOCKBACK_RESISTANCE).getAttributeValue());
        if (e.width > 2.4 || !e.isNonBoss()) { k *= 0.15; }
        e.motionX += (x - e.motionX) * k; e.motionY += (y - e.motionY) * k; e.motionZ += (z - e.motionZ) * k;
        e.fallDistance = 0; e.isAirBorne = true; e.velocityChanged = true;
    }

    // ---- what flies

    /** Anything that flies: straight or in a bow, after somebody, from one to the next, off the ground, or through them all. Both sides reckon its way alike. */
    static class Shots extends Act {
        static final class Shot { Vec3d at, v; EntityLivingBase goal; int age, no, left, leaps; boolean over; final List<EntityLivingBase> cut = new ArrayList<EntityLivingBase>(); }
        final List<Shot> all = new ArrayList<Shot>();
        /** Its fall in a tick, how fast it turns to its goal, how thick it is; how many it goes through, how often it leaps off the ground. */
        double fall, bend, thick = 0.2, push = 0.12, lift;
        int life = 40, through, leaps;
        /** Only takes those who are hostile; else whoever is in the way and no friend. */
        boolean picks;

        Shots(EntityLivingBase by, Spell k, ItemStack s, Staffs.Aim a) { super(by, k, s, a); }

        Shot shoot(Vec3d at, Vec3d v, EntityLivingBase goal) {
            Shot s = new Shot();
            s.at = at; s.v = v; s.goal = goal; s.no = all.size(); s.left = through; s.leaps = leaps;
            all.add(s);
            say(LAUNCH, at, v, goal, s.no);
            return s;
        }
        /** Towards what he looks at now. */
        Shot shoot(double speed, double aside, double up) {
            Staffs.Aim a = Staffs.look(by, 48, 2.5);
            Vec3d from = safeHand(by).add(side(ahead(by)).scale(aside)).addVector(0, up, 0), d = a.at.subtract(from);
            double t = Math.max(1, d.lengthVector() / speed);
            if (a.on != null) { meant = a.on; }
            Vec3d v = d.lengthVector() < 0.6 ? a.dir.scale(speed) : d.normalize().scale(speed);
            return shoot(from, v.addVector(0, fall * (Math.min(t, 30) + 1) / 2, 0), a.on);
        }
        @Override boolean tick() { return fly(); }
        boolean fly() {
            boolean any = false;
            for (int i = 0; i < all.size(); i++) { Shot s = all.get(i); if (!s.over) { step(s); any |= !s.over; } }
            return any;
        }
        private void step(Shot s) {
            s.v = Casts.bend(s.at, s.v, s.goal != null && s.goal.isEntityAlive() ? Staffs.middle(s.goal) : null, bend).addVector(0, -fall, 0);
            Vec3d to = s.at.add(s.v);
            RayTraceResult r = Staffs.wall(w, s.at, to);
            Vec3d end = r == null ? to : r.hitVec;
            EntityLivingBase e = Casts.first(this, s.at, end, thick, s.cut, picks);
            if (e != null) {
                Vec3d q = Casts.near(e, s.at, end);
                s.cut.add(e);
                hits(s, e, q);
                boolean on = !s.over && s.left-- > 0;
                if (!on) { s.over = true; }
                say(STRUCK, q, s.v, e, s.no << 1 | (on ? 0 : 1));
                s.at = q;
                return;
            }
            if (r != null) {
                if (r.sideHit == EnumFacing.UP && s.leaps > 0) { s.leaps--; s.at = end.addVector(0, 0.06, 0); s.v = new Vec3d(s.v.x * 0.92, Math.abs(s.v.y) * 0.72 + 0.09, s.v.z * 0.92); leapt(s); say(STRUCK, s.at, s.v, null, s.no << 1); return; }
                s.over = true; s.at = end; lands(s, r);
                say(STRUCK, end, s.v, null, s.no << 1 | 1);
                return;
            }
            s.at = to;
            if (++s.age > life) { s.over = true; say(END, s.at, s.v, null, s.no); }
        }
        void hits(Shot s, EntityLivingBase e, Vec3d at) { hurt(e, spell.harm, s.v, push, lift); }
        void lands(Shot s, RayTraceResult r) { }
        void leapt(Shot s) { }
    }
}
