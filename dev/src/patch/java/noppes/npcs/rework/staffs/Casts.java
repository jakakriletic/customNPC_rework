package noppes.npcs.rework.staffs;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.block.BlockCrops;
import net.minecraft.block.BlockSapling;
import net.minecraft.block.IGrowable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IProjectile;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntityFireball;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.init.Blocks;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.EnderTeleportEvent;
import noppes.npcs.rework.dragon.Frost;

/** M41: what the first ten spells do in the world, and the list of all. Nothing of the land is broken; only water freezes for a while and crops grow. */
public final class Casts {
    // Numbers both sides use to fly the same way.
    public static final double BOULDER_FALL = 0.045, LANCE_FALL = 0.012, LANCE_SPEED = 2.1, BLADE_SPEED = 2.0, REAP_SPEED = 0.95, STEP_REACH = 14;
    public static final int REAP_LIFE = 18, SUN_RISE = 15, SUN_SHINE = 80, IMAGE = 22, RAY_START = 8, RAY_MOST = 68, BLADES = 5;
    public static final double WARD = 4, SUN = 5.5;

    // events, by spell
    public static final int STEP = 1, SNARE = 2, BURST = 3, LAUNCH = 4, STUCK = 5, PARRY = 6, RAYS = 7, SPLIT = 8, BLOOM = 9, STOP = 10, SOUL = 11, END = 12;

    private Casts() { }

    /** @return null when it cannot be done from here */
    static Cast of(Spell k, EntityLivingBase by, ItemStack s, Staffs.Aim a) {
        switch (k) {
            case BRIAR: return new Roots(by, s, a);
            case BOULDER: return new Boulder(by, s, a);
            case FORK: return new Lightning(by, s, a);
            case SUN: return new Sun(by, s, a);
            case MIRROR: { Vec3d to = step(by); return to == null ? null : new Mirror(by, s, to); }
            case LANCE: return new Lance(by, s, a);
            case WARD: return new Ward(by, s);
            case REAPING: return new Reaping(by, s, a);
            case SPLINTERS: return new WoodSpells.Splinters(by, s, a);
            case HORNETS: return new WoodSpells.Hornets(by, s, a);
            case BLOSSOM: return new WoodSpells.Blossom(by, s, a);
            case FIST: return new WoodSpells.Fist(by, s, a);
            case TREE: return new WoodSpells.Tree(by, s, a);
            case SKIP: return new StoneSpells.Skip(by, s, a);
            case FANGS: return new StoneSpells.Fangs(by, s, a);
            case BASTION: return new StoneSpells.Bastion(by, s, a);
            case FAULT: return new StoneSpells.Fault(by, s, a);
            case MOUNTAIN: return new StoneSpells.Mountain(by, s, a);
            case SPARK: return new StormSpells.Spark(by, s, a);
            case CLAP: return new StormSpells.Clap(by, s, a);
            case ROD: return new StormSpells.Rod(by, s, a);
            case STRIDE: return StormSpells.stride(by, s, a);
            case CLOUD: return new StormSpells.Cloud(by, s, a);
            case RETURN: return new IronSpells.Return(by, s, a);
            case LODESTONE: return new IronSpells.Lodestone(by, s, a);
            case SHACKLES: return new IronSpells.Shackles(by, s, a);
            case WHEEL: return new IronSpells.Wheel(by, s, a);
            case GIANT: return new IronSpells.Giant(by, s, a);
            case SUNBURST: return new SunSpells.Sunburst(by, s, a);
            case HALO: return new SunSpells.Halo(by, s, a);
            case MIDAS: return new SunSpells.Midas(by, s, a);
            case PHOENIX: return new SunSpells.Phoenix(by, s, a);
            case NOON: return new SunSpells.Noon(by, s, a);
            case SHARD: return new LightSpells.Shard(by, s, a);
            case FACETS: return new LightSpells.Facets(by, s, a);
            case GARDEN: return new LightSpells.Garden(by, s, a);
            case LATTICE: return new LightSpells.Lattice(by, s, a);
            case BRILLIANT: return new LightSpells.Brilliant(by, s, a);
            case COIN: return new JadeSpells.Coin(by, s, a);
            case TRADE: return JadeSpells.trade(by, s, a);
            case WHIRL: return new JadeSpells.Whirl(by, s, a);
            case TROUPE: return new JadeSpells.Troupe(by, s, a);
            case DRAGON: return new JadeSpells.Dragon(by, s, a);
            case ICICLES: return new WinterSpells.Icicles(by, s, a);
            case ROAD: return new WinterSpells.Road(by, s, a);
            case AVALANCHE: return new WinterSpells.Avalanche(by, s, a);
            case CROWN: return new WinterSpells.Crown(by, s, a);
            case ZERO: return new WinterSpells.Zero(by, s, a);
            case ARROW: return new MoonSpells.Arrow(by, s, a);
            case VEIL: return new MoonSpells.Veil(by, s, a);
            case STARS: return new MoonSpells.Stars(by, s, a);
            case STAG: return new MoonSpells.Stag(by, s, a);
            case MOON: return new MoonSpells.Moon(by, s, a);
            case SKULL: return new ShadowSpells.Skull(by, s, a);
            case HANDS: return new ShadowSpells.Hands(by, s, a);
            case LEASH: return new ShadowSpells.Leash(by, s, a);
            case MAW: return new ShadowSpells.Maw(by, s, a);
            case HORNED: return new ShadowSpells.Horned(by, s, a);
            default: return null;
        }
    }

    static Vec3d hand(EntityLivingBase e) { double y = Math.toRadians(e.rotationYaw); return new Vec3d(e.posX - Math.cos(y) * 0.35, e.posY + e.height * 0.85, e.posZ - Math.sin(y) * 0.35).add(e.getLookVec().scale(0.6)); }

    // ---- wood

    static final class Roots extends Cast {
        private double x, y, z, dx, dz;
        private int left = 18;
        private final Set<BlockPos> grown = new HashSet<BlockPos>();

        Roots(EntityLivingBase by, ItemStack s, Staffs.Aim a) {
            super(by, Spell.BRIAR, s);
            meant = a.on;
            Vec3d d = new Vec3d(a.at.x - by.posX, 0, a.at.z - by.posZ);
            if (d.lengthVector() < 0.3) { double r = Math.toRadians(by.rotationYaw); d = new Vec3d(-Math.sin(r), 0, Math.cos(r)); }
            d = d.normalize();
            dx = d.x; dz = d.z;
            x = by.posX + dx * 0.7; z = by.posZ + dz * 0.7; y = by.posY;
            double g = Staffs.ground(w, x, y + 1.2, z, 5);
            if (!Double.isNaN(g)) { y = g; }
            Vec3d at = new Vec3d(x, y, z);
            tell(at, way(put(begin(), at), d));
            Staffs.sound(w, at, SoundEvents.BLOCK_CHORUS_FLOWER_GROW, 0.9F, 0.55F);
        }

        @Override boolean tick() {
            if (left <= 0) { return false; }
            left--;
            EntityLivingBase goal = meant != null && meant.isEntityAlive() ? meant : null;
            if (goal == null) { for (EntityLivingBase e : Staffs.foes(this, new Vec3d(x + dx * 2, y + 0.5, z + dz * 2), 4, 0)) { goal = e; break; } }
            if (goal != null) {
                double gx = goal.posX - x, gz = goal.posZ - z, l = Math.sqrt(gx * gx + gz * gz);
                if (l > 0.1 && (gx * dx + gz * dz) / l > 0.2) { dx += (gx / l - dx) * 0.35; dz += (gz / l - dz) * 0.35; double n = Math.sqrt(dx * dx + dz * dz); dx /= n; dz /= n; }
            }
            double nx = x + dx * 0.95, nz = z + dz * 0.95, g = Staffs.ground(w, nx, y + 1.35, nz, 4.6);
            if (Double.isNaN(g)) { left = 0; return true; }
            x = nx; z = nz; y = g;
            Vec3d at = new Vec3d(x, y, z);
            tell(at, put(event(STEP), at));
            if (left % 2 == 0) { Staffs.sound(w, at, SoundEvents.BLOCK_WOOD_PLACE, 0.5F, 0.6F); Staffs.sound(w, at, SoundEvents.BLOCK_GRASS_BREAK, 0.6F, 0.7F); }
            grow(at);
            for (EntityLivingBase e : w.getEntitiesWithinAABB(EntityLivingBase.class, new AxisAlignedBB(x - 0.7, y - 0.6, z - 0.7, x + 0.7, y + 1.6, z + 0.7))) {
                if (spares(e) || !e.isEntityAlive() || !e.canBeCollidedWith()) { continue; }
                left = 0;
                for (EntityLivingBase o : w.getEntitiesWithinAABB(EntityLivingBase.class, e.getEntityBoundingBox().grow(1.7, 0.8, 1.7))) {
                    if (spares(o) || !o.isEntityAlive() || !o.canBeCollidedWith()) { continue; }
                    if (Staffs.hurt(this, o, 6, Vec3d.ZERO, 0, 0) && o.isEntityAlive()) {
                        int t = grip(o, 45);
                        PacketBuffer b = event(SNARE); b.writeVarInt(o.getEntityId()); b.writeShort(Math.max(t, 20));
                        tell(at, b);
                    }
                }
                Staffs.sound(w, at, SoundEvents.BLOCK_WOOD_BREAK, 1, 0.6F);
                break;
            }
            return true;
        }

        /** What is sown beside its way grows a little. */
        private void grow(Vec3d at) {
            for (BlockPos p : BlockPos.getAllInBox(new BlockPos(at.x - 1, at.y - 0.2, at.z - 1), new BlockPos(at.x + 1, at.y + 1, at.z + 1))) {
                IBlockState s = w.getBlockState(p);
                Block b = s.getBlock();
                if (!(b instanceof BlockCrops) && !(b instanceof BlockSapling) || !grown.add(p.toImmutable()) || w.rand.nextInt(3) == 0) { continue; }
                if (by instanceof EntityPlayer && !((EntityPlayer) by).canPlayerEdit(p, EnumFacing.UP, stack)) { continue; }
                if (((IGrowable) b).canGrow(w, p, s, false)) { ((IGrowable) b).grow(w, w.rand, p, s); w.playEvent(2005, p, 0); }
            }
        }
    }

    // ---- stone

    static final class Boulder extends Cast {
        private Vec3d at, v;

        Boulder(EntityLivingBase by, ItemStack s, Staffs.Aim a) {
            super(by, Spell.BOULDER, s);
            meant = a.on;
            at = overhead(by);
            if (Staffs.wall(w, by.getPositionEyes(1), at) != null) { at = by.getPositionEyes(1); }
            v = lob(at, a.at);
            PacketBuffer b = way(put(begin(), at), v);
            int[] ids = stuff(w, by.getPositionVector());
            for (int i : ids) { b.writeVarInt(i); }
            tell(at, b);
            Staffs.sound(w, at, SoundEvents.ENTITY_IRONGOLEM_ATTACK, 0.9F, 0.55F);
        }

        @Override boolean tick() {
            v = v.addVector(0, -BOULDER_FALL, 0);
            Vec3d b = at.add(v);
            RayTraceResult r = Staffs.wall(w, at, b);
            Vec3d end = r == null ? b : r.hitVec;
            EntityLivingBase struck = first(this, at, end, 0.55);
            if (struck != null) { end = near(struck, at, end); }
            if (r == null && struck == null) { at = b; return age < 90; }
            if (r != null && struck == null) { end = end.add(new Vec3d(r.sideHit.getDirectionVec()).scale(0.15)); }
            tell(end, put(event(BURST), end));
            for (EntityLivingBase e : w.getEntitiesWithinAABB(EntityLivingBase.class, new AxisAlignedBB(end.x, end.y, end.z, end.x, end.y, end.z).grow(2.8))) {
                if (spares(e) || !e.isEntityAlive()) { continue; }
                double d = Staffs.middle(e).distanceTo(end);
                if (d > 2.8 + e.width / 2 || e != struck && Staffs.wall(w, end, Staffs.middle(e)) != null) { continue; }
                Staffs.hurt(this, e, e == struck ? 11 : (float) (7 - d * 1.3), e == struck ? v : Staffs.middle(e).subtract(end), 0.55, 0.32);
            }
            Staffs.sound(w, end, SoundEvents.ENTITY_GENERIC_EXPLODE, 0.45F, 1.25F);
            Staffs.sound(w, end, SoundEvents.BLOCK_STONE_BREAK, 1.4F, 0.5F);
            Staffs.sound(w, end, SoundEvents.BLOCK_GRAVEL_BREAK, 1.2F, 0.6F);
            return false;
        }
    }
    /** Where the boulder hangs before it is thrown. */
    public static Vec3d overhead(EntityLivingBase e) { double y = Math.toRadians(e.rotationYaw); return new Vec3d(e.posX - Math.cos(y) * 0.75 - Math.sin(y) * 0.9, e.posY + e.height + 0.75, e.posZ - Math.sin(y) * 0.75 + Math.cos(y) * 0.9); }
    /** So that it comes down where he looks, up to about 40 blocks away. */
    private static Vec3d lob(Vec3d from, Vec3d to) {
        Vec3d d = to.subtract(from);
        double t = Math.max(3, d.lengthVector() / 1.35);
        return new Vec3d(d.x / t, d.y / t + BOULDER_FALL * (t + 1) / 2, d.z / t);
    }
    /** What the ground is made of: the top and two blocks below; plain stone where there is nothing. */
    public static int[] stuff(World w, Vec3d at) {
        int[] ids = new int[3];
        BlockPos p = new BlockPos(at.x, at.y - 0.05, at.z);
        for (int i = 0, n = 0; n < 3 && i < 6; i++) {
            IBlockState s = w.getBlockState(p.down(i));
            if (s.getMaterial().isLiquid() || !s.isFullCube() || s.getRenderType() != net.minecraft.util.EnumBlockRenderType.MODEL) { continue; }
            ids[n++] = Block.getStateId(s);
        }
        for (int i = 0; i < 3; i++) { if (ids[i] == 0) { ids[i] = i > 0 && ids[i - 1] != 0 ? ids[i - 1] : Block.getStateId((i == 1 ? Blocks.COBBLESTONE : Blocks.STONE).getDefaultState()); } }
        return ids;
    }

    /** The first one a thing of some thickness meets on its way. */
    static EntityLivingBase first(Cast c, Vec3d a, Vec3d b, double thick) { return first(c, a, b, thick, null, false); }
    /** @param not whom it went through already  @param picks only those who are hostile */
    static EntityLivingBase first(Cast c, Vec3d a, Vec3d b, double thick, List<EntityLivingBase> not, boolean picks) {
        EntityLivingBase on = null;
        double best = Double.MAX_VALUE;
        for (EntityLivingBase e : c.w.getEntitiesWithinAABB(EntityLivingBase.class, new AxisAlignedBB(a.x, a.y, a.z, b.x, b.y, b.z).grow(thick + 1))) {
            if (!e.isEntityAlive() || !e.canBeCollidedWith() || c.spares(e) || not != null && not.contains(e) || picks && e != c.meant && !Staffs.foe(c.by, e)) { continue; }
            AxisAlignedBB box = e.getEntityBoundingBox().grow(thick);
            RayTraceResult h = box.calculateIntercept(a, b);
            if (h == null && !box.contains(a)) { continue; }
            double d = h == null ? 0 : h.hitVec.squareDistanceTo(a);
            if (d < best) { best = d; on = e; }
        }
        return on;
    }
    static Vec3d near(EntityLivingBase e, Vec3d a, Vec3d b) { RayTraceResult h = e.getEntityBoundingBox().grow(0.3).calculateIntercept(a, b); return h == null ? a : h.hitVec; }

    // ---- bronze

    static final class Lightning extends Cast {
        private static final float[] HARM = {9, 6.5F, 5, 4, 3, 3};

        Lightning(EntityLivingBase by, ItemStack s, Staffs.Aim a) {
            super(by, Spell.FORK, s);
            meant = a.on != null && a.at.distanceTo(a.eye) < 21 ? a.on : null;
            Vec3d end = meant != null ? a.at : a.eye.distanceTo(a.at) < 20 ? a.at : a.eye.add(a.dir.scale(20));
            List<EntityLivingBase> l = new ArrayList<EntityLivingBase>();
            if (meant != null) { l.add(meant); }
            int most = meant != null && meant.isWet() ? 6 : 4;
            for (EntityLivingBase last = meant; last != null && l.size() < most; ) {
                EntityLivingBase next = null;
                for (EntityLivingBase e : Staffs.foes(this, Staffs.middle(last), last.isWet() ? 9 : 6.5, 1)) { if (!l.contains(e)) { next = e; break; } }
                if (next != null) { l.add(next); }
                last = next;
            }
            PacketBuffer b = put(begin(), end);
            b.writeByte(l.size());
            for (EntityLivingBase e : l) { b.writeVarInt(e.getEntityId()); put(b, Staffs.middle(e)); }
            tell(end, b);
            Vec3d from = a.eye;
            for (int i = 0; i < l.size(); i++) {
                EntityLivingBase e = l.get(i);
                Vec3d m = Staffs.middle(e);
                if (Staffs.hurt(this, e, HARM[i] * (e.isWet() ? 1.25F : 1), m.subtract(from), 0.22, 0.1) && e.isEntityAlive()) { e.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, 12, 3, false, false)); }
                Staffs.sound(w, m, SoundEvents.ENTITY_LIGHTNING_IMPACT, 0.35F, 1.7F + i * 0.1F);
                from = m;
            }
            Staffs.sound(w, a.eye, SoundEvents.ENTITY_LIGHTNING_IMPACT, 0.7F, 1.45F);
            Staffs.sound(w, a.eye, SoundEvents.ENTITY_FIREWORK_BLAST, 0.8F, 1.6F);
        }
        @Override boolean tick() { return false; }
    }

    // ---- iron

    static final class Blades extends Cast {
        private static final class Blade { Vec3d at, v; EntityLivingBase goal; int age; boolean over; }
        private final Blade[] flying = new Blade[BLADES];
        private int ready, wait = 9, toFly = -1, thrown;

        Blades(EntityLivingBase by, ItemStack s) { super(by, Spell.BLADES, s); }

        private boolean holds() { return by.isHandActive() && Staffs.gathers(by) == spell; }
        /** @return whether there was anything to throw */
        boolean release() {
            if (toFly >= 0) { return false; }
            if (ready == 0) { toFly = 0; return false; }
            toFly = ready;
            tell(by.getPositionVector(), begin());
            return true;
        }
        private void forged() { PacketBuffer b = Staffs.packet(Staffs.FORGED); b.writeVarInt(by.getEntityId()); b.writeByte(ready); tell(by.getPositionVector(), b); }

        @Override boolean tick() {
            if (!by.isEntityAlive()) { return false; }
            if (toFly < 0) {
                if (!holds()) { ready = 0; forged(); return false; }
                if (ready < BLADES && --wait <= 0) { ready++; wait = 7; forged(); Staffs.sound(w, by.getPositionEyes(1), SoundEvents.BLOCK_ANVIL_PLACE, 0.16F, 1.55F + ready * 0.09F); }
                parry();
                return true;
            }
            if (thrown < toFly && age % 2 == 0) { launch(thrown++); }
            boolean any = thrown < toFly;
            for (int i = 0; i < thrown; i++) { Blade b = flying[i]; if (b != null && !b.over) { fly(i, b); any |= !b.over; } }
            return any;
        }

        private void launch(int i) {
            Staffs.Aim a = Staffs.look(by, 48, 3);
            Blade b = flying[i] = new Blade();
            b.at = slot(by, i, toFly); b.goal = a.on;
            if (Staffs.wall(w, a.eye, b.at) != null) { b.at = a.eye; }
            if (a.on != null) { meant = a.on; }
            b.v = a.at.subtract(b.at).normalize().scale(BLADE_SPEED);
            PacketBuffer p = event(LAUNCH); p.writeByte(i); p.writeByte(toFly); p.writeVarInt(a.on == null ? 0 : a.on.getEntityId());
            tell(b.at, way(put(p, b.at), b.v));
            Staffs.sound(w, b.at, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.55F, 1.5F);
        }

        private void fly(int i, Blade b) {
            b.v = turn(b.at, b.v, b.goal != null && b.goal.isEntityAlive() ? Staffs.middle(b.goal) : null, b.age);
            Vec3d to = b.at.add(b.v);
            RayTraceResult r = Staffs.wall(w, b.at, to);
            Vec3d end = r == null ? to : r.hitVec;
            EntityLivingBase e = first(this, b.at, end, 0.2);
            if (e != null || r != null || ++b.age > 40) {
                if (e != null) { end = near(e, b.at, end); Staffs.hurt(this, e, 4, b.v, 0.12, 0); }
                PacketBuffer p = event(STUCK); p.writeByte(i); p.writeVarInt(e == null ? 0 : e.getEntityId()); p.writeBoolean(r != null || e != null);
                tell(end, way(put(p, end), b.v));
                Staffs.sound(w, end, e != null ? SoundEvents.ENTITY_PLAYER_ATTACK_STRONG : SoundEvents.BLOCK_ANVIL_LAND, e != null ? 0.7F : 0.18F, e != null ? 1.3F : 1.9F);
                b.over = true;
                return;
            }
            b.at = to;
        }

        private void parry() {
            if (ready == 0) { return; }
            for (Entity e : w.getEntitiesWithinAABBExcludingEntity(by, by.getEntityBoundingBox().grow(3.2))) {
                if (!shot(e) || owner(e) == by) { continue; }
                Vec3d v = new Vec3d(e.motionX, e.motionY, e.motionZ), d = Staffs.middle(by).subtract(e.getPositionVector());
                if (v.lengthVector() < 0.15 || v.dotProduct(d) <= 0) { continue; }
                PacketBuffer p = Staffs.packet(Staffs.EVENT); p.writeVarInt(-by.getEntityId()); p.writeByte(PARRY); p.writeByte(--ready);
                tell(e.getPositionVector(), put(p, e.getPositionVector()));
                e.setDead();
                wait = 14;
                Staffs.sound(w, e.getPositionVector(), SoundEvents.ITEM_SHIELD_BLOCK, 0.8F, 1.6F);
                Staffs.sound(w, e.getPositionVector(), SoundEvents.BLOCK_ANVIL_LAND, 0.25F, 1.9F);
                if (ready == 0) { return; }
            }
        }
    }
    /** Where the blades wait: a fan over his shoulders. */
    public static Vec3d slot(EntityLivingBase e, int i, int of) {
        double a = Math.toRadians((i - (of - 1) / 2.0) * 34), y = Math.toRadians(e.rotationYaw), side = Math.sin(a) * 1.25, back = -0.35;
        return new Vec3d(e.posX - Math.cos(y) * side - Math.sin(y) * back, e.posY + e.height * 0.8 + Math.cos(a) * 1.05, e.posZ - Math.sin(y) * side + Math.cos(y) * back);
    }
    /** A blade bends its way towards whom it was thrown at. */
    public static Vec3d turn(Vec3d at, Vec3d v, Vec3d goal, int age) {
        if (goal == null) { return v; }
        Vec3d d = goal.subtract(at);
        if (d.lengthVector() < 0.5 || d.dotProduct(v) < 0) { return v; }
        Vec3d n = v.normalize(), m = n.add(d.normalize().subtract(n).scale(0.3));
        return m.normalize().scale(BLADE_SPEED);
    }
    /** The same for everything else that follows somebody: as fast as before, a part of the way round towards him. */
    public static Vec3d bend(Vec3d at, Vec3d v, Vec3d goal, double k) {
        if (goal == null || k <= 0) { return v; }
        double l = v.lengthVector();
        Vec3d d = goal.subtract(at);
        if (l < 1e-6 || d.lengthSquared() < 0.01) { return v; }
        Vec3d n = v.scale(1 / l).add(d.normalize().subtract(v.scale(1 / l)).scale(k));
        return n.lengthSquared() < 1e-6 ? v : n.normalize().scale(l);
    }
    static boolean shot(Entity e) {
        if (e.isDead) { return false; }
        if (e instanceof EntityArrow) { return e.motionX * e.motionX + e.motionY * e.motionY + e.motionZ * e.motionZ > 0.02; }
        return e instanceof IProjectile || e instanceof EntityFireball || e instanceof net.minecraft.entity.projectile.EntityShulkerBullet;
    }
    static Entity owner(Entity e) { return e instanceof EntityArrow ? ((EntityArrow) e).shootingEntity : e instanceof EntityThrowable ? ((EntityThrowable) e).getThrower() : e instanceof EntityFireball ? ((EntityFireball) e).shootingEntity : null; }

    // ---- gold

    static final class Sun extends Cast {
        private final Vec3d at;

        Sun(EntityLivingBase by, ItemStack s, Staffs.Aim a) {
            super(by, Spell.SUN, s);
            Vec3d to = a.eye.distanceTo(a.at) < 24 ? a.at : a.eye.add(a.dir.scale(24));
            if (a.side != null) { to = to.add(new Vec3d(a.side.getDirectionVec()).scale(0.3)); }
            double g = Staffs.ground(w, to.x, to.y + 0.3, to.z, 12);
            if (Double.isNaN(g)) { g = to.y - 1; }
            // Under a roof it hangs lower.
            RayTraceResult roof = Staffs.wall(w, new Vec3d(to.x, g + 0.5, to.z), new Vec3d(to.x, g + 5.2, to.z));
            at = new Vec3d(to.x, roof == null ? g + 4.2 : Math.max(g + 1.4, roof.hitVec.y - 1), to.z);
            PacketBuffer b = put(begin(), at);
            b.writeDouble(g);
            tell(at, b);
            Staffs.sound(w, by.getPositionEyes(1), SoundEvents.ITEM_FIRECHARGE_USE, 0.6F, 1.3F);
        }

        @Override boolean tick() {
            if (age == SUN_RISE - 5) { Staffs.sound(w, at, SoundEvents.ITEM_TOTEM_USE, 0.25F, 1.7F); Staffs.sound(w, at, SoundEvents.BLOCK_FIRE_AMBIENT, 1.2F, 0.7F); }
            if (age >= SUN_RISE && (age - SUN_RISE) % 10 == 0 && age < SUN_RISE + SUN_SHINE) {
                List<EntityLivingBase> l = new ArrayList<EntityLivingBase>();
                for (EntityLivingBase e : Staffs.foes(this, at.addVector(0, -2, 0), SUN + 1.5, 0)) {
                    double x = e.posX - at.x, z = e.posZ - at.z;
                    if (x * x + z * z > SUN * SUN || Staffs.wall(w, at, Staffs.middle(e)) != null && Staffs.wall(w, at, e.getPositionEyes(1)) != null) { continue; }
                    l.add(e);
                    if (l.size() >= 6) { break; }
                }
                if (!l.isEmpty()) {
                    PacketBuffer b = event(RAYS);
                    b.writeByte(l.size());
                    for (EntityLivingBase e : l) { b.writeVarInt(e.getEntityId()); }
                    tell(at, b);
                    for (EntityLivingBase e : l) { Staffs.hurt(this, e, e.isEntityUndead() ? 2.4F : 1.7F, Vec3d.ZERO, 0, 0); e.setFire(2); }
                    Staffs.sound(w, at, SoundEvents.ENTITY_BLAZE_SHOOT, 0.22F, 1.8F);
                }
            }
            if (age == SUN_RISE + SUN_SHINE) { Staffs.sound(w, at, SoundEvents.BLOCK_FIRE_EXTINGUISH, 0.5F, 0.8F); }
            return age < SUN_RISE + SUN_SHINE;
        }
    }

    // ---- diamond

    static final class Prism extends Cast {
        private int used;
        private int[] split = {};

        Prism(EntityLivingBase by, ItemStack s) { super(by, Spell.PRISM, s); }

        @Override boolean tick() {
            boolean on = by.isEntityAlive() && by.isHandActive() && Staffs.gathers(by) == spell;
            EntityPlayer p = by instanceof EntityPlayer ? (EntityPlayer) by : null;
            if (on && age == RAY_START && p != null && !Staffs.drain(p, spell, stack, 2)) { on = false; }
            if (on && age > RAY_START && (age - RAY_START) % 20 == 0 && p != null && !Staffs.drain(p, spell, stack, 2)) { on = false; }
            if (!on || age >= RAY_MOST) {
                if (by.isHandActive() && Staffs.gathers(by) == spell) { by.resetActiveHand(); }
                if (used > 0 && p != null) { Wizard.of(p).rests(p, spell, spell.rest + used / 2); p.getCooldownTracker().setCooldown(stack.getItem(), 7); }
                return false;
            }
            if (age < RAY_START) { return true; }
            used++;
            if (age == RAY_START) { Staffs.sound(w, by.getPositionEyes(1), SoundEvents.BLOCK_GLASS_BREAK, 0.35F, 1.9F); }
            if ((age - RAY_START) % 4 != 0) { return true; }
            Staffs.Aim a = Staffs.look(by, 24, 0);
            meant = a.on;
            List<EntityLivingBase> l = new ArrayList<EntityLivingBase>();
            if (a.on != null) {
                for (EntityLivingBase e : Staffs.foes(this, Staffs.middle(a.on), 8, 1)) { if (e != a.on && l.size() < 3) { l.add(e); } }
                Staffs.hurt(this, a.on, 1.9F, a.dir, 0.05, 0);
                for (EntityLivingBase e : l) { Staffs.hurt(this, e, 1.1F, Vec3d.ZERO, 0, 0); }
            }
            int[] ids = new int[a.on == null ? 0 : l.size() + 1];
            for (int i = 0; i < ids.length; i++) { ids[i] = i == 0 ? a.on.getEntityId() : l.get(i - 1).getEntityId(); }
            if (!Arrays.equals(ids, split)) {
                split = ids;
                PacketBuffer b = Staffs.packet(Staffs.EVENT); b.writeVarInt(-by.getEntityId()); b.writeByte(SPLIT); b.writeByte(ids.length);
                for (int i : ids) { b.writeVarInt(i); }
                tell(by.getPositionVector(), b);
            }
            return true;
        }
    }

    // ---- emerald

    /** Where a step takes him, null when there is no room. The client asks as well, to show the place. */
    public static Vec3d step(EntityLivingBase e) { return step(e, STEP_REACH); }
    static Vec3d step(EntityLivingBase e, double reach) {
        World w = e.world;
        Vec3d eye = e.getPositionEyes(1), d = e.getLookVec(), to = eye.add(d.scale(reach));
        RayTraceResult r = Staffs.wall(w, eye, to);
        double far = reach;
        if (r != null) {
            far = r.hitVec.distanceTo(eye);
            if (r.sideHit == EnumFacing.UP) { if (free(e, r.hitVec)) { return far < 1.5 ? null : r.hitVec; } }
            else if (r.sideHit != EnumFacing.DOWN) {
                // Up on the ledge he looks at.
                Vec3d in = r.hitVec.subtract(new Vec3d(r.sideHit.getDirectionVec()).scale(0.5));
                double g = Staffs.ground(w, in.x, r.hitVec.y + 2.2, in.z, 2.6);
                if (!Double.isNaN(g) && g >= r.hitVec.y - 0.1 && free(e, new Vec3d(in.x, g, in.z)) && Staffs.wall(w, eye, new Vec3d(r.hitVec.x + r.sideHit.getFrontOffsetX() * 0.2, g + 0.5, r.hitVec.z + r.sideHit.getFrontOffsetZ() * 0.2)) == null) { return new Vec3d(in.x, g, in.z); }
            }
        }
        for (double t = far - 0.35; t > 1.5; t -= 0.3) {
            Vec3d p = eye.add(d.scale(t));
            double level = e.posY + d.y * t, g = Staffs.ground(w, p.x, p.y, p.z, 3.2);
            // Not into the air when the ground is near.
            if (!Double.isNaN(g) && g > level - 1.6 && free(e, new Vec3d(p.x, g, p.z))) { return new Vec3d(p.x, g, p.z); }
            for (double y : new double[] {level, p.y - 0.9, p.y - e.height + 0.1}) { if (free(e, new Vec3d(p.x, y, p.z))) { return new Vec3d(p.x, y, p.z); } }
        }
        return null;
    }
    static boolean free(EntityLivingBase e, Vec3d p) {
        AxisAlignedBB b = new AxisAlignedBB(p.x - e.width / 2, p.y + 0.01, p.z - e.width / 2, p.x + e.width / 2, p.y + e.height, p.z + e.width / 2);
        return p.y > 1 && e.world.isBlockLoaded(new BlockPos(p)) && e.world.getCollisionBoxes(e, b).isEmpty();
    }

    static final class Mirror extends Cast {
        private Vec3d from;
        /** Those who were after him: as long as the image stands they go for it. */
        private final List<EntityLiving> fooled = new ArrayList<EntityLiving>();

        Mirror(EntityLivingBase by, ItemStack s, Vec3d to) {
            super(by, Spell.MIRROR, s);
            from = by.getPositionVector();
            EnderTeleportEvent ev = new EnderTeleportEvent(by, to.x, to.y, to.z, 0);
            if (MinecraftForge.EVENT_BUS.post(ev)) { from = null; return; }
            to = new Vec3d(ev.getTargetX(), ev.getTargetY(), ev.getTargetZ());
            PacketBuffer b = put(put(begin(), from), to);
            b.writeFloat(by.renderYawOffset); b.writeFloat(by.rotationYaw); b.writeFloat(by.rotationPitch); b.writeFloat(by.limbSwing); b.writeFloat(by.limbSwingAmount);
            tell(from, b);
            for (EntityLiving e : w.getEntitiesWithinAABB(EntityLiving.class, by.getEntityBoundingBox().grow(14, 5, 14))) { if (e.getAttackTarget() == by && e.isNonBoss() && fooled.size() < 16) { fooled.add(e); } }
            if (by.isRiding()) { by.dismountRidingEntity(); }
            by.setPositionAndUpdate(to.x, to.y, to.z);
            by.fallDistance = 0;
            Staffs.sound(w, from, SoundEvents.ENTITY_ILLAGER_MIRROR_MOVE, 0.9F, 1.2F);
            Staffs.sound(w, to, SoundEvents.ENTITY_ENDERMEN_TELEPORT, 0.4F, 1.6F);
        }
        @Override boolean tick() {
            if (from == null) { return false; }
            if (age < IMAGE) {
                for (EntityLiving e : fooled) {
                    if (!e.isEntityAlive()) { continue; }
                    e.getLookHelper().setLookPosition(from.x, from.y + by.height * 0.8, from.z, 30, 30);
                    if (age % 4 == 0) { e.getNavigator().tryMoveToXYZ(from.x, from.y, from.z, 1.1); }
                }
                return true;
            }
            Vec3d m = from.addVector(0, by.height / 2, 0);
            for (EntityLivingBase e : w.getEntitiesWithinAABB(EntityLivingBase.class, new AxisAlignedBB(from.x, from.y, from.z, from.x, from.y + by.height, from.z).grow(3))) {
                if (spares(e) || !e.isEntityAlive() || Staffs.middle(e).distanceTo(m) > 3 + e.width / 2 || Staffs.wall(w, m, Staffs.middle(e)) != null) { continue; }
                Staffs.hurt(this, e, 8, Staffs.middle(e).subtract(m), 0.4, 0.2);
            }
            Staffs.sound(w, m, SoundEvents.BLOCK_GLASS_BREAK, 1, 1.25F);
            Staffs.sound(w, m, SoundEvents.BLOCK_NOTE_CHIME, 0.7F, 1.6F);
            return false;
        }
    }

    // ---- frost

    static final class Lance extends Cast {
        private Vec3d at, v;

        Lance(EntityLivingBase by, ItemStack s, Staffs.Aim a) {
            super(by, Spell.LANCE, s);
            meant = a.on;
            at = hand(by);
            if (Staffs.wall(w, by.getPositionEyes(1), at) != null) { at = by.getPositionEyes(1); }
            Vec3d d = a.at.subtract(at);
            double t = Math.max(1, d.lengthVector() / LANCE_SPEED);
            v = new Vec3d(d.x / t, d.y / t + LANCE_FALL * (Math.min(t, 24) + 1) / 2, d.z / t);
            if (d.lengthVector() < LANCE_SPEED) { v = d.normalize().scale(LANCE_SPEED); }
            tell(at, way(put(begin(), at), v));
            Staffs.sound(w, at, SoundEvents.ENTITY_SNOWBALL_THROW, 0.9F, 0.7F);
            Staffs.sound(w, at, SoundEvents.BLOCK_GLASS_PLACE, 1, 1.4F);
        }

        @Override boolean tick() {
            v = v.addVector(0, -LANCE_FALL, 0);
            Vec3d b = at.add(v);
            // Water stops it too: it freezes.
            RayTraceResult r = w.rayTraceBlocks(at, b, true, true, false);
            Vec3d end = r == null ? b : r.hitVec;
            EntityLivingBase struck = first(this, at, end, 0.25);
            if (struck != null) { end = near(struck, at, end); }
            if (r == null && struck == null) { at = b; return age < 60; }
            EnumFacing side = struck == null ? r.sideHit : EnumFacing.UP;
            if (struck != null) { double g = Staffs.ground(w, end.x, end.y, end.z, 2.5); if (!Double.isNaN(g)) { end = new Vec3d(end.x, g, end.z); } }
            PacketBuffer p = event(BLOOM); p.writeByte(side.ordinal()); p.writeBoolean(struck != null && Double.isNaN(Staffs.ground(w, end.x, end.y + 0.1, end.z, 0.5)));
            tell(end, put(p, end));
            Vec3d m = end.add(new Vec3d(side.getDirectionVec()).scale(0.4));
            for (EntityLivingBase e : w.getEntitiesWithinAABB(EntityLivingBase.class, new AxisAlignedBB(end.x, end.y, end.z, end.x, end.y, end.z).grow(3.3))) {
                if (spares(e) || !e.isEntityAlive()) { continue; }
                double d = Staffs.middle(e).distanceTo(m);
                if (d > 3.3 + e.width / 2 || e != struck && Staffs.wall(w, m, Staffs.middle(e)) != null) { continue; }
                Staffs.hurt(this, e, e == struck ? 8 : 4.5F, Vec3d.ZERO, 0, 0);
                if (e.isEntityAlive()) { e.extinguish(); if (!Frost.seize(by, e, e == struck ? 50 : 34)) { e.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, 50, 2, false, false)); } }
            }
            if (!(by instanceof EntityPlayer) || ((EntityPlayer) by).canPlayerEdit(new BlockPos(end), EnumFacing.UP, stack)) { Frost.freezeWater(w, end, 3); }
            Staffs.sound(w, end, SoundEvents.BLOCK_GLASS_BREAK, 1.1F, 0.75F);
            Staffs.sound(w, end, SoundEvents.ENTITY_ILLAGER_CAST_SPELL, 0.4F, 1.7F);
            return false;
        }
    }

    // ---- mithril

    static final class Ward extends Cast {
        private final Vec3d at;
        private final int life;
        private final Map<Entity, Boolean> known = new java.util.WeakHashMap<Entity, Boolean>();

        Ward(EntityLivingBase by, ItemStack s) {
            super(by, Spell.WARD, s);
            double g = Staffs.ground(w, by.posX, by.posY + 0.5, by.posZ, 4);
            at = new Vec3d(by.posX, Double.isNaN(g) ? by.posY : g, by.posZ);
            for (Cast c : Staffs.casts()) { if (c.by == by && c instanceof Ward) { ((Ward) c).age = 100000; tell(((Ward) c).at, c.event(END)); } }
            boolean night = !w.isDaytime() && w.canSeeSky(new BlockPos(at.x, at.y + 1, at.z));
            life = night ? 230 : 150;
            PacketBuffer b = put(begin(), at);
            b.writeShort(life);
            tell(at, b);
            Staffs.sound(w, at, SoundEvents.EVOCATION_ILLAGER_CAST_SPELL, 0.5F, 1.6F);
            Staffs.sound(w, at, SoundEvents.BLOCK_NOTE_BELL, 0.6F, 0.9F);
        }

        @Override boolean tick() {
            if (age >= life) { return false; }
            if (age < 8) { return true; }
            for (Entity e : w.getEntitiesWithinAABB(Entity.class, new AxisAlignedBB(at.x - WARD - 2.5, at.y - 1, at.z - WARD - 2.5, at.x + WARD + 2.5, at.y + 5, at.z + WARD + 2.5))) {
                if (known.containsKey(e) || !shot(e)) { continue; }
                double x = e.posX - at.x, z = e.posZ - at.z, nx = x + e.motionX, nz = z + e.motionZ, r = WARD * WARD;
                Entity o = owner(e);
                if (o != null && Staffs.kin(by, o)) { known.put(e, true); continue; }
                if (x * x + z * z < r) { if (x * x + z * z < (WARD - 1.5) * (WARD - 1.5)) { known.put(e, true); continue; } }
                else if (nx * nx + nz * nz > r) { continue; }
                known.put(e, true);
                PacketBuffer b = event(STOP);
                tell(at, put(b, e.getPositionVector()));
                Staffs.sound(w, e.getPositionVector(), SoundEvents.BLOCK_NOTE_BELL, 0.5F, 1.5F);
                if (e instanceof EntityArrow) { e.motionX = -e.motionX * 0.06; e.motionY = 0.05; e.motionZ = -e.motionZ * 0.06; e.velocityChanged = true; ((EntityArrow) e).setDamage(0); } else { e.setDead(); }
            }
            if (age % 30 == 15) {
                for (EntityLivingBase e : w.getEntitiesWithinAABB(EntityLivingBase.class, new AxisAlignedBB(at.x - WARD, at.y - 1, at.z - WARD, at.x + WARD, at.y + 3, at.z + WARD))) {
                    double x = e.posX - at.x, z = e.posZ - at.z;
                    if (x * x + z * z > WARD * WARD || !e.isEntityAlive() || !Staffs.kin(by, e)) { continue; }
                    if (!Staffs.heal(this, e, 1, 0.02F)) { continue; }
                    PacketBuffer b = event(SOUL); b.writeVarInt(e.getEntityId());
                    tell(at, b);
                }
            }
            return true;
        }
    }

    // ---- demonic

    static final class Reaping extends Cast {
        private Vec3d at, d;
        private int freed;
        private final Set<EntityLivingBase> cut = new HashSet<EntityLivingBase>();
        private final List<int[]> souls = new ArrayList<int[]>();
        private boolean over;

        Reaping(EntityLivingBase by, ItemStack s, Staffs.Aim a) {
            super(by, Spell.REAPING, s);
            meant = a.on;
            at = new Vec3d(by.posX, by.posY + by.height * 0.6, by.posZ);
            d = a.at.subtract(at);
            d = d.lengthVector() < 0.5 ? a.dir : d.normalize();
            at = at.add(d.scale(0.6));
            tell(at, way(put(begin(), at), d));
            Staffs.sound(w, at, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.1F, 0.5F);
            Staffs.sound(w, at, SoundEvents.ENTITY_WITHER_SHOOT, 0.25F, 0.6F);
        }

        /** Half of its breadth, for both sides. */
        @Override boolean tick() {
            for (java.util.Iterator<int[]> i = souls.iterator(); i.hasNext(); ) { int[] s = i.next(); if (--s[0] <= 0) { i.remove(); if (by.isEntityAlive()) { by.heal(1.5F); Staffs.sound(w, by.getPositionEyes(1), SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 0.25F, 0.6F); } } }
            if (over || age >= REAP_LIFE) { return !souls.isEmpty(); }
            Vec3d b = at.add(d.scale(REAP_SPEED));
            RayTraceResult r = Staffs.wall(w, at, b);
            if (r != null && r.sideHit == EnumFacing.UP && Math.abs(d.y) < 0.95) {
                // Along the ground, not into it.
                d = new Vec3d(d.x, 0, d.z).normalize();
                at = new Vec3d(at.x, r.hitVec.y + 0.35, at.z);
                tell(at, way(put(event(STEP), at), d));
                b = at.add(d.scale(REAP_SPEED));
                r = Staffs.wall(w, at, b);
            }
            if (r != null) { over = true; tell(r.hitVec, put(event(END), r.hitVec)); Staffs.sound(w, r.hitVec, SoundEvents.ENTITY_WITHER_BREAK_BLOCK, 0.2F, 1.3F); return !souls.isEmpty(); }
            at = b;
            double half = wide(age) + 0.2;
            Vec3d side = new Vec3d(-d.z, 0, d.x).normalize();
            for (EntityLivingBase e : w.getEntitiesWithinAABB(EntityLivingBase.class, new AxisAlignedBB(at.x, at.y, at.z, at.x, at.y, at.z).grow(half + 1, 2, half + 1))) {
                if (spares(e) || !e.isEntityAlive() || !e.canBeCollidedWith() || cut.contains(e)) { continue; }
                Vec3d m = Staffs.middle(e).subtract(at);
                double s = Math.abs(m.dotProduct(side)), f = m.dotProduct(d);
                if (s > half + e.width / 2 || f < -1.1 - e.width / 2 || f > 0.6 + e.width / 2 || at.y < e.getEntityBoundingBox().minY - 0.6 || at.y > e.getEntityBoundingBox().maxY + 0.6) { continue; }
                if (Staffs.wall(w, at, Staffs.middle(e)) != null) { continue; }
                cut.add(e);
                if (!Staffs.hurt(this, e, 9, d, 0.18, 0.08)) { continue; }
                Staffs.sound(w, Staffs.middle(e), SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, 0.7F, 0.6F);
                if (freed++ < 4) {
                    int way = (int) (18 + Math.min(16, Staffs.middle(e).distanceTo(by.getPositionVector())));
                    souls.add(new int[] {way});
                    PacketBuffer p = event(SOUL); p.writeByte(way);
                    tell(at, put(p, Staffs.middle(e)));
                    Staffs.sound(w, Staffs.middle(e), SoundEvents.ENTITY_VEX_AMBIENT, 0.4F, 0.6F);
                }
            }
            return true;
        }
    }
    public static double wide(double age) { return 1.3 + Math.min(1.5, age * 0.14); }
}
