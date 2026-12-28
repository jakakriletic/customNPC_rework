package noppes.npcs.rework.staffs;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Vec3d;

/** M44: jade, mirrors and good luck. */
public final class JadeSpells {
    private JadeSpells() { }

    public static final class Coin extends Act.Shots {
        Coin(EntityLivingBase by, ItemStack s, Staffs.Aim a) { super(by, Spell.COIN, s, a); through = 2; fall = 0.01; bend = 0.25; life = 45; thick = 0.25; open(hand(by), a.at, 1, null); shoot(1.55, 0, 0); sound(hand(by), SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 0.4, 1.7); }
        @Override void hits(Shot s, EntityLivingBase e, Vec3d at) {
            boolean lucky = w.rand.nextInt(5) == 0;
            hurt(e, spell.harm * (lucky ? 2 : 1), s.v, push, 0);
            sound(at, SoundEvents.BLOCK_NOTE_BELL, 0.6, 1.2 + s.cut.size() * 0.2);
            if (lucky) { say(MORE, at, null, e, 0); sound(at, SoundEvents.ENTITY_PLAYER_LEVELUP, 0.35, 1.9); }
            EntityLivingBase next = null;
            for (EntityLivingBase o : Staffs.foes(this, at, 8, 1)) { if (!s.cut.contains(o)) { next = o; break; } }
            if (next == null) { s.over = true; return; }
            s.goal = next; s.age = 0;
            s.v = Staffs.middle(next).subtract(at).normalize().scale(1.55);
        }
    }

    static Cast trade(EntityLivingBase by, ItemStack s, Staffs.Aim a) {
        EntityLivingBase e = a.on;
        if (e == null || !e.isNonBoss() || e.width > 2 || e.isRiding() || a.eye.distanceTo(a.at) > 28 || !Casts.free(by, e.getPositionVector()) || !Casts.free(e, by.getPositionVector())) { return null; }
        return new Trade(by, s, a);
    }
    public static final class Trade extends Act {
        public static final int CONFUSED = 70;
        private final List<EntityLiving> friends = new ArrayList<EntityLiving>();
        Trade(EntityLivingBase by, ItemStack s, Staffs.Aim a) {
            super(by, Spell.TRADE, s, a);
            Vec3d mine = by.getPositionVector(), his = meant.getPositionVector();
            java.util.List<EntityLivingBase> l = new ArrayList<EntityLivingBase>();
            l.add(meant);
            open(mine, his, CONFUSED, l);
            if (by.isRiding()) { by.dismountRidingEntity(); }
            by.setPositionAndUpdate(his.x, his.y, his.z); by.fallDistance = 0;
            meant.setPositionAndUpdate(mine.x, mine.y, mine.z); meant.fallDistance = 0;
            for (EntityLiving e : w.getEntitiesWithinAABB(EntityLiving.class, by.getEntityBoundingBox().grow(12, 5, 12))) { if (e != meant && e.getAttackTarget() == by && e.isNonBoss() && !(e instanceof noppes.npcs.entity.EntityNPCInterface) && friends.size() < 12) { friends.add(e); } }
            hurt(meant, spell.harm, null, 0, 0);
            effect(meant, MobEffects.BLINDNESS, CONFUSED, 0); effect(meant, MobEffects.NAUSEA, CONFUSED, 0); slow(meant, CONFUSED, 2);
            if (meant instanceof EntityLiving && !(meant instanceof noppes.npcs.entity.EntityNPCInterface)) { ((EntityLiving) meant).setAttackTarget(null); ((EntityLiving) meant).getNavigator().clearPath(); }
            sound(mine, SoundEvents.ENTITY_VILLAGER_YES, 0.7, 1.2); sound(his, SoundEvents.ENTITY_ILLAGER_MIRROR_MOVE, 0.9, 1.1); sound(mine, SoundEvents.ENTITY_ILLAGER_MIRROR_MOVE, 0.9, 0.9);
        }
        /** For a moment his friends take him for the one who was there before. */
        @Override boolean tick() {
            for (EntityLiving e : friends) { if (e.isEntityAlive() && meant.isEntityAlive() && age % 10 == 0) { e.setAttackTarget(meant); } }
            if (age >= CONFUSED) { for (EntityLiving e : friends) { if (e.isEntityAlive() && e.getAttackTarget() == meant) { e.setAttackTarget(null); } } }
            return age < CONFUSED && meant.isEntityAlive();
        }
    }

    public static final class Whirl extends Act {
        public static final int LIFE = 110;
        public static final double R = 2.6;
        private Vec3d at;
        Whirl(EntityLivingBase by, ItemStack s, Staffs.Aim a) {
            super(by, Spell.WHIRL, s, a);
            Vec3d q = by.getPositionVector().add(ahead(by).scale(2.5));
            double g = floorAt(q.x, by.posY + 1.6, q.z, 5);
            at = new Vec3d(q.x, Double.isNaN(g) ? by.posY : g, q.z);
            open(at, ahead(by), LIFE, null);
            sound(at, SoundEvents.ENTITY_ENDERDRAGON_FLAP, 0.9, 0.6);
        }
        @Override boolean tick() {
            Vec3d to = floor(by, Staffs.look(by, 32, 2), 28), d = new Vec3d(to.x - at.x, 0, to.z - at.z);
            double l = d.lengthVector();
            if (l > 0.2) { Vec3d q = at.add(d.scale(Math.min(1, 0.34 / l))); double g = floorAt(q.x, at.y + 1.8, q.z, 5); if (!Double.isNaN(g) && Staffs.wall(w, at.addVector(0, 1.7, 0), new Vec3d(q.x, at.y + 1.7, q.z)) == null) { at = new Vec3d(q.x, g, q.z); } }
            say(MOVE, at, null, null, 0);
            if (age % 7 == 0) { sound(at, SoundEvents.ENTITY_ENDERDRAGON_FLAP, 0.6, 0.8 + w.rand.nextFloat() * 0.4); }
            for (EntityLivingBase e : foes(at.addVector(0, 1.6, 0), R + 1.4)) {
                double x = e.posX - at.x, z = e.posZ - at.z, r = Math.max(0.3, Math.sqrt(x * x + z * z)), high = e.posY - at.y;
                if (r > R + e.width / 2 + 0.4) { continue; }
                double tx = -z / r, tz = x / r, in = (r - 1.3) * 0.22;
                move(e, tx * 0.42 - x / r * in, high < 3 ? 0.2 : -0.05, tz * 0.42 - z / r * in);
                if (age % 6 == 0) { hurt(e, spell.harm, null, 0, 0); }
                if (age >= LIFE - 1) { move(e, x / r * 0.9, 0.5, z / r * 0.9); }
            }
            return age < LIFE;
        }
    }

    public static final class Troupe extends Act.Shots {
        public static final int LIFE = 140, MANY = 4;
        private final List<Vec3d> places = new ArrayList<Vec3d>();
        private final Map<EntityLiving, Integer> fooled = new WeakHashMap<EntityLiving, Integer>();
        Troupe(EntityLivingBase by, ItemStack s, Staffs.Aim a) {
            super(by, Spell.TROUPE, s, null);
            bend = 0.12; picks = true; life = 26; thick = 0.2; push = 0.05;
            open(by.getPositionVector(), a.at, LIFE, null);
            for (int i = 0; i < MANY; i++) {
                double u = Math.toRadians(by.rotationYaw + 45 + i * 90);
                for (double r = 2.8; r > 1.1; r -= 0.5) {
                    double x = by.posX - Math.sin(u) * r, z = by.posZ + Math.cos(u) * r, g = floorAt(x, by.posY + 1.4, z, 3.5);
                    if (Double.isNaN(g) || !Casts.free(by, new Vec3d(x, g, z)) || Staffs.wall(w, by.getPositionEyes(1), new Vec3d(x, g + 1.4, z)) != null) { continue; }
                    places.add(new Vec3d(x, g, z));
                    say(MORE, new Vec3d(x, g, z), a.dir, null, places.size() - 1);
                    break;
                }
            }
            for (EntityLiving e : w.getEntitiesWithinAABB(EntityLiving.class, by.getEntityBoundingBox().grow(16, 6, 16))) { if (e.getAttackTarget() == by && e.isNonBoss() && fooled.size() < 20 && !places.isEmpty()) { fooled.put(e, w.rand.nextInt(places.size())); } }
            sound(by.getPositionVector(), SoundEvents.ENTITY_ILLAGER_MIRROR_MOVE, 1, 1); sound(by.getPositionVector(), SoundEvents.ENTITY_ILLAGER_PREPARE_MIRROR, 0.8, 1.3);
        }
        @Override boolean tick() {
            if (age < LIFE) {
                for (Map.Entry<EntityLiving, Integer> f : fooled.entrySet()) {
                    EntityLiving e = f.getKey();
                    if (!e.isEntityAlive() || f.getValue() >= places.size()) { continue; }
                    Vec3d q = places.get(f.getValue());
                    e.getLookHelper().setLookPosition(q.x, q.y + 1.5, q.z, 30, 30);
                    if (age % 5 == 0) { e.getNavigator().tryMoveToXYZ(q.x, q.y, q.z, 1.05); }
                }
                if (age > 12) {
                    for (int i = 0; i < places.size(); i++) {
                        if ((age + i * 6) % 25 != 0) { continue; }
                        Vec3d q = places.get(i).addVector(0, 1.45, 0);
                        for (EntityLivingBase e : Staffs.foes(this, q, 17, 1)) {
                            Vec3d d = Staffs.middle(e).subtract(q).normalize();
                            say(HIT, places.get(i), d, e, i);
                            shoot(q.add(d.scale(0.5)), d.scale(1.35), e);
                            sound(q, SoundEvents.BLOCK_NOTE_CHIME, 0.35, 1.5 + i * 0.12);
                            break;
                        }
                    }
                }
            }
            if (age == LIFE) { for (int i = 0; i < places.size(); i++) { say(END, places.get(i), null, null, 1000 + i); sound(places.get(i), SoundEvents.BLOCK_GLASS_BREAK, 0.7, 1.2 + i * 0.1); } }
            return fly() | age < LIFE;
        }
    }

    public static final class Dragon extends Act {
        public static final int GATE = 22, LIFE = 200;
        private static final double SPEED = 0.72;
        private Vec3d at, v;
        private final Vec3d gate, spot;
        private final Map<EntityLivingBase, Integer> bitten = new WeakHashMap<EntityLivingBase, Integer>();
        Dragon(EntityLivingBase by, ItemStack s, Staffs.Aim a) {
            super(by, Spell.DRAGON, s, a);
            Vec3d d = ahead(by), q = by.getPositionVector().subtract(d.scale(1.5));
            gate = q.addVector(0, room(q, 4.6), 0);
            spot = floor(by, a, 34).addVector(0, 1.4, 0);
            at = gate; v = spot.subtract(gate).normalize().scale(SPEED);
            open(gate, d, LIFE, null);
            sound(gate, SoundEvents.BLOCK_END_PORTAL_SPAWN, 0.5, 1.4); sound(gate, SoundEvents.BLOCK_NOTE_BELL, 1, 0.6);
        }
        @Override boolean tick() {
            if (age < GATE) { return true; }
            if (age == GATE) { sound(gate, SoundEvents.ENTITY_ENDERDRAGON_GROWL, 0.8, 1.5); }
            EntityLivingBase goal = null;
            if (age < LIFE - 36) {
                double best = 1e9;
                for (EntityLivingBase e : foes(spot, 15)) { Integer t = bitten.get(e); if (t != null && age - t < 24) { continue; } double x = Staffs.middle(e).distanceTo(at); if (x < best) { best = x; goal = e; } }
            }
            double u = age * 0.09;
            Vec3d to = age >= LIFE - 36 ? spot.addVector(0, 26, 0) : goal != null ? Staffs.middle(goal) : spot.addVector(Math.cos(u) * 5.5, 2.4 + Math.sin(u * 1.7) * 1.3, Math.sin(u) * 5.5);
            v = Casts.bend(at, v, to, goal != null ? 0.17 : 0.12);
            if (at.y + v.y < floorOr(at) + 0.7 && v.y < 0) { v = new Vec3d(v.x, 0.08, v.z).normalize().scale(SPEED); }
            Vec3d was = at;
            at = at.add(v);
            say(MOVE, at, v, null, 0);
            if (age % 24 == 0) { sound(at, SoundEvents.ENTITY_ENDERDRAGON_FLAP, 0.6, 1.3); }
            for (EntityLivingBase e : along(was, at, 1.5)) {
                Integer t = bitten.get(e);
                if (t != null && age - t < 22) { continue; }
                bitten.put(e, age);
                say(HIT, Staffs.middle(e), v, e, 0);
                hurt(e, spell.harm, v, 0.35, 0.28);
                sound(Staffs.middle(e), SoundEvents.EVOCATION_FANGS_ATTACK, 0.8, 0.9);
            }
            return age < LIFE;
        }
        private double floorOr(Vec3d p) { double g = floorAt(p.x, p.y + 0.5, p.z, 6); return Double.isNaN(g) ? -99 : g; }
    }
}
